package io.github.solcott.activitytracker.app.feed

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import io.github.solcott.activitytracker.app.shell.ShellAddChoices
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.YourWeekCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.shellAddItems
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.activity.WeekSummary

/** The upload rows over the timeline (data/outbox): the changes the server refused, and what is uploading with its pauses. */
internal fun LazyListScope.uploadRows(state: FeedState) {
    val uploads = state.uploads
    FeedUploadTexts.refused(uploads)?.let { refused ->
        item(key = "rejected") {
            AppTextButton(onClick = { state.eventSink(FeedEvent.OpenUploads) }) {
                Text(refused.string(), color = MaterialTheme.colorScheme.error)
            }
        }
    }
    FeedUploadTexts.uploading(uploads)?.let { uploading ->
        item(key = "uploading") {
            AppTextButton(onClick = { state.eventSink(FeedEvent.OpenUploads) }) {
                Column {
                    Text(uploading.string(), style = MaterialTheme.typography.bodySmall)
                    FeedUploadTexts.importsPaused(uploads)?.let { paused ->
                        Text(
                            paused.string(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FeedUploadTexts.pausedUntil(uploads, LocalClock.current.now(), LocalTimeZone.current)?.let { until ->
                        Text(
                            until.string(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** The Your week card, the feed's first item (ui/app-shell): its folded Add opens the shell's Add, or here the same choices. */
internal fun LazyListScope.yourWeek(state: FeedState, week: WeekSummary) {
    item(key = "yourWeek") {
        val items = shellAddItems(state.canRecord) { state.eventSink(FeedEvent.Add(it)) }
        YourWeekCard(week, ShellAddChoices.label().string(), items)
    }
}
