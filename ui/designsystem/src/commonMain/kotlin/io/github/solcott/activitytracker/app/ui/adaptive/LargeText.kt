package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity

/**
 * The font scale from which a layout switches to its large-text form (a menu for a segmented choice, a card's parts stacked instead of side
 * by side): Android's largest step before its accessibility sizes.
 */
const val LARGE_TEXT_SCALE = 1.3f

/** Whether the text is scaled to [LARGE_TEXT_SCALE] or more. */
@Composable @ReadOnlyComposable fun isLargeText(): Boolean = LocalDensity.current.fontScale >= LARGE_TEXT_SCALE
