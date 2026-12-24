package io.github.solcott.activitytracker.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.StripMotion
import kotlin.math.roundToInt

/**
 * What takes a [MapSheetLayout]'s sheet in its list's place while [shown]: [content] on a sheet of its own height, which [onHeight] is
 * told, closed by a pull down ([onPullDown]).
 */
@Immutable
class MapSheetCard(
    val shown: Boolean,
    val onPullDown: () -> Unit,
    val onHeight: (Dp) -> Unit = {},
    val content: @Composable () -> Unit,
) {
    companion object {
        /** A sheet with no card to show. */
        val None = MapSheetCard(shown = false, onPullDown = {}, content = {})
    }
}

/** Explore's [card] as a sheet, sliding in from the bottom while it's shown and following a pull down. */
@OptIn(ExperimentalMaterial3Api::class) // BottomSheetDefaults, as the list's sheet.
@Composable
internal fun CardSheet(card: MapSheetCard, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    var pulled by remember { mutableFloatStateOf(0f) }
    val drag = rememberDraggableState { pulled = (pulled + it).coerceAtLeast(0f) }
    SideEffect(card.shown) { if (card.shown) pulled = 0f }
    AnimatedVisibility(
        card.shown,
        modifier,
        enter = slideInVertically(StripMotion.slide) { it },
        exit = slideOutVertically(StripMotion.slide) { it },
    ) {
        Surface(
            Modifier.fillMaxWidth()
                .onSizeChanged { card.onHeight(with(density) { it.height.toDp() }) }
                .offset { IntOffset(0, pulled.roundToInt()) }
                .draggable(
                    drag,
                    Orientation.Vertical,
                    onDragStopped = { velocity ->
                        val far = with(density) { pulled > CARD_PULL.toPx() || velocity > CARD_FLING.toPx() }
                        if (far) card.onPullDown() else animate(pulled, 0f) { value, _ -> pulled = value }
                    },
                ),
            shape = BottomSheetDefaults.ExpandedShape,
            color = BottomSheetDefaults.ContainerColor,
            shadowElevation = BottomSheetDefaults.Elevation,
        ) {
            Column {
                // Shows the card can be pulled down; its own button is what closes it for a screen reader.
                Box(Modifier.fillMaxWidth().padding(top = CARD_GRABBER_TOP), contentAlignment = Alignment.Center) { Grabber() }
                card.content()
            }
        }
    }
}

/** The bar that says a sheet can be dragged. */
@Composable
internal fun Grabber(color: Color? = null) {
    Box(
        Modifier.size(GRABBER_WIDTH, GRABBER_HEIGHT)
            .background(color ?: MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.shapes.extraLarge),
    )
}

/** How far below a card sheet's top edge its grabber sits, and how far a pull or how fast a flick down closes it. */
private val CARD_GRABBER_TOP = 12.dp
private val CARD_PULL = 56.dp
private val CARD_FLING = 800.dp

// Material's bottom sheet drag handle (BottomSheetDefaults.DragHandle), drawn here so the handle keeps this sheet's own description and
// action rather than Material's.
private val GRABBER_WIDTH = 32.dp
private val GRABBER_HEIGHT = 4.dp
