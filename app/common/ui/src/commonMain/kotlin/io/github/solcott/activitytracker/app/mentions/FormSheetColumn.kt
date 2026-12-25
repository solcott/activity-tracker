package io.github.solcott.activitytracker.app.mentions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.LocalFootCover
import io.github.solcott.activitytracker.app.ui.adaptive.coveredByFoot

/**
 * What scrolls in a sheet that takes mentions, [padding] in from its edges and [gap] between its parts: under the list its [MentionHost]
 * shows over the sheet's foot it stays as tall as it was, and its last rows can scroll above the list.
 */
@Composable
fun FormSheetColumn(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(16.dp),
    gap: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val room = with(LocalDensity.current) { (LocalFootCover.current?.room ?: 0).toDp() }
    Column(
        modifier.coveredByFoot().verticalScroll(rememberScrollState()).padding(padding).padding(bottom = room),
        verticalArrangement = Arrangement.spacedBy(gap),
        content = content,
    )
}
