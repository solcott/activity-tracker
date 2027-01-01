package io.github.solcott.activitytracker.app.feed

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.YourWeekCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.activity.WeekSummary

/**
 * The upload row over the timeline (data/outbox), which opens the upload queue: the changes the server refused first, marked with a warning
 * sign, then what is uploading with its pauses, and "Review" or "View" at its end.
 */
internal fun LazyListScope.uploadRow(state: FeedState) {
    val uploads = state.uploads
    val action = FeedUploadTexts.action(uploads) ?: return
    item(key = "uploads") {
        val refused = FeedUploadTexts.refused(uploads)
        AppItemRow(
            title = {
                if (refused != null) Text(refused.string(), style = MaterialTheme.typography.bodyMedium)
                FeedUploadTexts.uploading(uploads)?.let { UploadLine(it, first = refused == null) }
            },
            onClick = { state.eventSink(FeedEvent.OpenUploads) },
            placement = HighlightPlacement.Bleed,
            leading = refused?.let { { PlatformIcon(AppIcon.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) } },
            trailing = {
                Text(action.string(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            },
        ) {
            FeedUploadTexts.importsPaused(uploads)?.let { UploadLine(it) }
            FeedUploadTexts.pausedUntil(uploads, LocalClock.current.now(), LocalTimeZone.current)?.let { UploadLine(it) }
        }
    }
}

/** A line of the upload row, quiet under the one that says the most ([first]). */
@Composable
private fun UploadLine(text: AppText, first: Boolean = false) =
    Text(
        text.string(),
        style = if (first) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
        color = if (first) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
    )

/** The Your week card, the feed's first item (ui/app-shell); folded, it has no Add of its own, since the page has one. */
internal fun LazyListScope.yourWeek(week: WeekSummary) {
    item(key = "yourWeek") { YourWeekCard(week) }
}
