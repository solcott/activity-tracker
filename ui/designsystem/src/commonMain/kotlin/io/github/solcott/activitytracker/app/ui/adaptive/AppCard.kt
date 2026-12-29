package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.theme.LocalDarkTheme

/**
 * A surface for one group of content, like a metric's card on an activity's page: an outlined Material card. It fills the width and clips
 * [content] to its shape; pad the content inside it. A row spanning it fills it to its edges on hover, rounded by that clip
 * ([HighlightPlacement.Fill]; DESIGN.md "Card rows").
 */
@Composable
fun AppCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val clip = remember { FocusRingClip(CardCorner) }
    Surface(
        modifier.fillMaxWidth().onPlaced { clip.coordinates = it },
        shape = CardShape,
        color = AppCardColors.container,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        CompositionLocalProvider(LocalFocusRingClip provides clip, LocalOnPage provides false, content = content)
    }
}

/**
 * An [AppCard] that opens something when tapped: [onClick] runs, and its press and hover layer stays inside the card's corners. Pad the
 * content inside it.
 */
@Composable
fun AppCard(onClick: () -> Unit, modifier: Modifier = Modifier, onClickLabel: String? = null, content: @Composable () -> Unit) {
    val clip = remember { FocusRingClip(CardCorner) }
    Surface(
        modifier
            .fillMaxWidth()
            .onPlaced { clip.coordinates = it }
            .clip(CardShape)
            .clickable(
                interactionSource = null,
                indication = FocusRing.indication(CardShape),
                onClickLabel = onClickLabel,
                role = Role.Button,
                onClick = onClick,
            )
            .handCursor(),
        shape = CardShape,
        color = AppCardColors.container,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        CompositionLocalProvider(LocalFocusRingClip provides clip, LocalOnPage provides false, content = content)
    }
}

/**
 * A card's colours (DESIGN.md Colors): [container] is Card White on light (the lowest surface container) and Night Container on dark (the
 * middle one, a step above the ground), and [tile] is one step up from either, for a tile drawn inside a card.
 */
object AppCardColors {
    val container: Color
        @Composable
        @ReadOnlyComposable
        get() = if (LocalDarkTheme.current) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest

    val tile: Color
        @Composable
        @ReadOnlyComposable
        get() = if (LocalDarkTheme.current) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer
}

private val CardCorner = 16.dp
private val CardShape = RoundedCornerShape(CardCorner)
