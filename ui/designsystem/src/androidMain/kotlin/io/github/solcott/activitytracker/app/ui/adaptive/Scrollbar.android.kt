package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable actual fun AppVerticalScrollbar(state: LazyListState, modifier: Modifier) = Unit

@Composable actual fun AppVerticalScrollbar(state: LazyGridState, modifier: Modifier) = Unit

@Composable actual fun AppVerticalScrollbar(state: ScrollState, modifier: Modifier) = Unit

@Composable @ReadOnlyComposable actual fun scrollbarCover(state: ScrollState): Dp = 0.dp
