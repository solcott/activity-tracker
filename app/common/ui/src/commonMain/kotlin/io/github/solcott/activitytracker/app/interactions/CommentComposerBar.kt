package io.github.solcott.activitytracker.app.interactions

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.mentions.UnderMentionList
import io.github.solcott.activitytracker.app.mentions.rememberMentionHighlight
import io.github.solcott.activitytracker.app.ui.SidePaneWidth
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.ContentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableMaxWidth
import io.github.solcott.activitytracker.app.ui.adaptive.contentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform

/**
 * [CommentComposer] as the bar at a page's foot (the Comments screen, a club thread): over a hairline, kept above the keyboard and the
 * navigation bar, in the readable width, with the list an @ opens right above it (feed/mentions). [focusRequester] lets the page put the
 * cursor in the field, and [hint] names what it answers.
 */
@Composable
fun CommentComposerBar(
    state: CommentsState,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() },
    hint: String? = null,
    besidePane: Boolean = false,
) {
    val highlight = rememberMentionHighlight(state.mentions)
    // Under the web's heading the column keeps its place beside the pane, and the field with it.
    val paneRoom = if (besidePane && contentAlignment() !is ContentAlignment.Start) SidePaneWidth else 0.dp
    val row = Modifier.padding(end = paneRoom).readableWidth(max = ReadableMaxWidth + 32.dp, inset = 16.dp).padding(horizontal = 16.dp)
    // As wide as the field with a pointer, where it reads as the field's own menu; on a phone, as the row.
    val list = if (LocalUiPlatform.current.hasPointer) row.padding(end = SEND_WIDTH) else row
    UnderMentionList(state.mentions, highlight, modifier, list) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CommentComposer(state, highlight, row.padding(vertical = 8.dp), focusRequester, hint)
            }
        }
    }
}

/** "Comment deleted" with Undo, while the delete can be taken back, read out as it shows. */
@Composable
internal fun DeletedNotice(onUndo: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            CommentsTexts.deleted.string(),
            Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AppTextButton(onUndo) { Text(CommentsTexts.undo.string()) }
    }
}

/** Send, 40dp with a pointer, and the 4dp before it, beside the field. */
private val SEND_WIDTH = 44.dp
