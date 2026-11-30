package io.github.solcott.activitytracker.app.profile

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize

/**
 * What moves when the profile crosses 840dp (one column ↔ header pane beside the list): the header, the Activities and Posts choice and
 * each visible card glide from where they were to where they now sit, on Material's spatial spring, so the reflow reads as the same page
 * rearranging rather than a new one. Everything else (status rows, scrollbars) crossfades with the layouts. Android's Remove animations
 * setting turns the springs off, so the change is then a cut.
 */
@Stable
internal class ProfileLayoutMotion(private val shared: SharedTransitionScope, private val visibility: AnimatedVisibilityScope) {
    /**
     * Glides the element with [key] from where it was to where it now sits. It takes its new size at once (text reflows to the new width
     * straight away) and only its position moves, so the lists it sits in lay out at their final sizes and their targets never shift under
     * it. [above] draws it over the other moving elements: the header, which the cards pass under.
     */
    @OptIn(ExperimentalSharedTransitionApi::class)
    @Composable
    fun moving(key: String, above: Boolean = false): Modifier {
        val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Rect>()
        return with(shared) {
            Modifier.sharedElement(
                rememberSharedContentState(key),
                visibility,
                boundsTransform = BoundsTransform { _, _ -> spec },
                zIndexInOverlay = if (above) 1f else 0f,
            )
        }
    }
}

/**
 * The size each layout last had while it was the one shown, so the outgoing layout can stay at that size while it fades
 * ([holdingLastSize]). Without this the outgoing layout would be laid out at the new window size at once, and the elements moving out of it
 * would start from where they'd be at the new size rather than from where the viewer last saw them. A plain holder: only layout reads it.
 */
internal class LayoutSizes {
    private val sizes = mutableMapOf<Boolean, IntSize>()

    /** Keeps [isPaned]'s size while it's the layout coming in or shown, and holds the last one while it goes. */
    fun Modifier.holdingLastSize(isPaned: Boolean, scope: AnimatedVisibilityScope): Modifier = layout { measurable, constraints ->
        val leaving = scope.transition.targetState == EnterExitState.PostExit
        val held = sizes[isPaned]?.takeIf { leaving }
        val placeable = measurable.measure(if (held != null) Constraints.fixed(held.width, held.height) else constraints)
        if (!leaving) sizes[isPaned] = IntSize(placeable.width, placeable.height)
        layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, 0) }
    }
}

/** [moving] with [motion], or nothing when the profile isn't inside a layout change (previews, tests). */
@Composable
internal fun ProfileLayoutMotion?.modifierFor(key: String, above: Boolean = false): Modifier = this?.moving(key, above) ?: Modifier

/** Shared-bounds keys: the list keys, prefixed so they can't collide with the header's. */
internal object MotionKeys {
    const val HEADER = "motion:header"
    const val TABS = "motion:tabs"

    fun activity(uri: String) = "motion:activity:$uri"

    fun post(uri: String) = "motion:post:$uri"
}

/**
 * Carries the reading position across the switch: the one column holds the header at index 0 and the lists after it, the pane's list holds
 * the lists alone. Each layout's list starts where the other's last was ([intoPane], [intoColumn]), so the first card in view stays the
 * first card in view; a column still showing its header opens the pane's list at its top. A plain holder: written while composing, read
 * only when a layout's list state is first made.
 */
internal class ProfileListPositions {
    var column: LazyListState? = null
    var paneList: LazyListState? = null

    fun intoPane(): LazyListState {
        val from = column ?: return LazyListState()
        val index = from.firstVisibleItemIndex
        return if (index == 0) LazyListState() else LazyListState(index - 1, from.firstVisibleItemScrollOffset)
    }

    fun intoColumn(): LazyListState {
        val from = paneList ?: return LazyListState()
        val index = from.firstVisibleItemIndex
        val offset = from.firstVisibleItemScrollOffset
        return if (index == 0 && offset == 0) LazyListState() else LazyListState(index + 1, offset)
    }
}
