package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity

/**
 * The font scale from which a layout switches to its large-text form (a card's parts stacked instead of side by side): Android's largest
 * step before its accessibility sizes.
 */
const val LARGE_TEXT_SCALE = 1.3f

/** The font scale from which a page header's words and figures take its whole width: text set at 150%. */
const val LARGER_TEXT_SCALE = 1.5f

/** Whether the text is scaled to [LARGE_TEXT_SCALE] or more. */
@Composable @ReadOnlyComposable fun isLargeText(): Boolean = LocalDensity.current.fontScale >= LARGE_TEXT_SCALE
