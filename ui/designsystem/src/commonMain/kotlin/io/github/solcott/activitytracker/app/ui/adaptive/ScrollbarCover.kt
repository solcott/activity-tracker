package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.Dp

/**
 * How much of the window's end edge [state]'s scrollbar covers: its thickness on desktop and web while the column scrolls, else nothing.
 * For what runs edge to edge ([pageBleed]) and would otherwise sit under it.
 */
@Composable @ReadOnlyComposable expect fun scrollbarCover(state: ScrollState): Dp
