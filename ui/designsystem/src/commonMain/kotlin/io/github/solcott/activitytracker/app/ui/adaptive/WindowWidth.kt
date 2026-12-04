package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.data.layout.SIDE_PANE_MIN_HEIGHT
import io.github.solcott.activitytracker.data.layout.SIDE_PANE_MIN_WIDTH

/**
 * How wide a screen's window is, the one thing that picks its layout (ui/window-layout): a phone and a narrow desktop or web window are
 * both [Compact], so a screen lays out by width the same way on every platform. Platform look stays in the `ui/adaptive` wrappers.
 *
 * A window too short for a side pane is never [Expanded], however wide: a phone on its side is [Medium].
 */
enum class WindowWidth {
    /** Under 600dp: one column. */
    Compact,
    /** 600dp to under 840dp, or wider in a window under 500dp tall: two columns. */
    Medium,
    /** 840dp and wider, and at least 500dp tall: a side pane beside the content. */
    Expanded;

    companion object {
        val MEDIUM_MIN: Dp = 600.dp
        val EXPANDED_MIN: Dp = SIDE_PANE_MIN_WIDTH.dp

        /**
         * The least height a side pane is laid out in: over every phone on its side (about 440dp at most) and under the shortest tablet.
         * The native pages' `sidePaneFits` and the presenter host's `settingsSplitFits` ask the same of a native shell.
         */
        val EXPANDED_MIN_HEIGHT: Dp = SIDE_PANE_MIN_HEIGHT.dp

        /** [height] is the height the screen is given; left out, or unbounded as in a preview that wraps its content, it counts as tall. */
        fun of(width: Dp, height: Dp = Dp.Infinity): WindowWidth =
            when {
                width < MEDIUM_MIN -> Compact
                width < EXPANDED_MIN || height < EXPANDED_MIN_HEIGHT -> Medium
                else -> Expanded
            }
    }
}

/** Measures the size it's given, at a screen's root, and lays [content] out for its [WindowWidth]. */
@Composable
fun WithWindowWidth(modifier: Modifier = Modifier, content: @Composable (WindowWidth) -> Unit) {
    BoxWithConstraints(modifier) { content(WindowWidth.of(maxWidth, maxHeight)) }
}
