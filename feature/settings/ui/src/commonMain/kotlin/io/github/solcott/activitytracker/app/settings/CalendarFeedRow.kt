package io.github.solcott.activitytracker.app.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.ErrorRetryRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppConfirmDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppDestructiveButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.string

/**
 * A club strip's Calendar feed (clubs/club-events, design "Settings → Clubs → Calendar feed"): a row that opens to the club's private feed
 * URL, selectable, with Copy and an outlined Reset that asks first.
 */
@Composable
internal fun CalendarFeedRow(feeds: CalendarFeedFields, club: String) {
    val open = feeds.isOpen(club)
    AppListRow(
        CalendarFeedTexts.title.string(),
        onClick = { feeds.eventSink(CalendarFeedEvent.Toggle(club)) },
        placement = HighlightPlacement.Fill,
    )
    if (!open) return
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        feeds.error?.let { ErrorRetryRow(it, onRetry = { feeds.eventSink(CalendarFeedEvent.Retry) }) }
        feeds.url?.let { url ->
            SelectionContainer {
                Text(url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (feeds.loading) AppProgressIndicator(small = true)
        var copied by remember(feeds.url) { mutableStateOf(false) }
        @Suppress("DEPRECATION") val clipboard = LocalClipboardManager.current
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppSecondaryButton(
                onClick = {
                    feeds.url?.let { clipboard.setText(AnnotatedString(it)) }
                    copied = true
                },
                enabled = feeds.canAct,
            ) {
                Text(CalendarFeedTexts.copy.string())
            }
            AppDestructiveButton(onClick = { feeds.eventSink(CalendarFeedEvent.AskReset) }, enabled = feeds.canAct) {
                Text(CalendarFeedTexts.reset.string())
            }
        }
        if (copied) Text(CalendarFeedTexts.copied.string(), style = MaterialTheme.typography.bodySmall)
    }
    if (feeds.confirmingReset) {
        AppConfirmDialog(
            title = CalendarFeedTexts.resetTitle.string(),
            message = CalendarFeedTexts.resetBody.string(),
            confirmLabel = CalendarFeedTexts.reset.string(),
            destructive = true,
            onConfirm = { feeds.eventSink(CalendarFeedEvent.ConfirmReset(true)) },
            onDismiss = { feeds.eventSink(CalendarFeedEvent.ConfirmReset(false)) },
        )
    }
}
