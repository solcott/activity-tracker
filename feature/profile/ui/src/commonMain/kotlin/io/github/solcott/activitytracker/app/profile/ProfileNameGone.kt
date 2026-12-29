package io.github.solcott.activitytracker.app.profile

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.rememberHeadlineGone

/** Tells [onChange] whether the athlete's name, at the top of [list]'s header, has scrolled away. */
@Composable
internal fun ReportNameGone(list: LazyListState, onChange: (Boolean) -> Unit) {
    val gone by rememberHeadlineGone(list, headlineBottom = with(LocalDensity.current) { NAME_BOTTOM.roundToPx() })
    SideEffect(gone) { onChange(gone) }
}

/** How far under the header's top the name beside the photo ends. */
private val NAME_BOTTOM = 56.dp
