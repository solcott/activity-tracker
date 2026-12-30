package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * What the page around Discover gives it: its [contentPadding] (the bar's), rows of its own to lead the list and scroll with it ([lead]:
 * the Clubs tab's notice for a new athlete), and a request to focus the field ([focus], answered with [onFocused]), and the space over the
 * field ([top]).
 */
@Stable
class ClubDiscoverFrame(
    val contentPadding: PaddingValues = PaddingValues(),
    val focus: Boolean = false,
    val onFocused: () -> Unit = {},
    val lead: LazyListScope.() -> Unit = {},
    val top: Dp = 8.dp,
)

/** The [ClubDiscoverFrame] of the page Discover is drawn in. */
val LocalClubDiscoverFrame = compositionLocalOf { ClubDiscoverFrame() }
