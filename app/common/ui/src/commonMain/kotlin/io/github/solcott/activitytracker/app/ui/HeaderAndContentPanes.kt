package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.SidePaneWidth
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth
import kotlinx.collections.immutable.persistentListOf

/**
 * A profile's or club's page from 840dp: [panes], its header's [SidePaneWidth] pane beside its content's at most [contentMaxWidth], each
 * scrolling on its own ([header], [content]). On the web the site footer follows both columns once the page ends ([PanesThenFooter],
 * ui/web-shell); under the shell's heading they sit inside its row, elsewhere centred.
 */
@Composable
fun HeaderAndContentPanes(
    header: LazyListState,
    content: LazyListState,
    contentMaxWidth: Dp,
    modifier: Modifier = Modifier,
    panes: @Composable RowScope.() -> Unit,
) {
    PanesThenFooter(persistentListOf(header, content), modifier) { row ->
        Row(
            row.readableWidth(SidePaneWidth + PANE_GAP + contentMaxWidth, inset = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(PANE_GAP),
            content = panes,
        )
    }
}

private val PANE_GAP = 8.dp
