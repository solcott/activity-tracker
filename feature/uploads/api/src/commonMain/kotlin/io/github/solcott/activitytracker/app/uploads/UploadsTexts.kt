package io.github.solcott.activitytracker.app.uploads

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.DayText
import io.github.solcott.activitytracker.app.text.DurationText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.activity.ImportSaveStatus
import io.github.solcott.activitytracker.data.activity.RejectedChange
import io.github.solcott.activitytracker.data.activity.UploadImport
import io.github.solcott.activitytracker.data.activity.UploadItem
import io.github.solcott.activitytracker.data.activity.UploadQueueView
import io.github.solcott.activitytracker.data.activity.UploadSource
import io.github.solcott.activitytracker.data.activity.UploadState
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime

/**
 * What the upload queue says of its items, pauses and questions (data/upload-queue), chosen here for the shared and the native UI
 * (dev/shared-display-text). A day in a name or a pause is read in the [TimeZone] and beside the current [Instant] each UI passes.
 */
@Suppress("TooManyFunctions") // One per thing the queue says, so both UIs ask the same.
object UploadsTexts {
    /**
     * "Waiting", "Uploading, 2 of 5", "Uploaded" (with what of it was left out), "Refused by the server", "Waiting for you to sign in
     * again" (refused for a permission the session lacks, auth/permission-sets) or why it was skipped.
     */
    fun state(item: UploadItem): AppText =
        when (item.state) {
            UploadState.Waiting -> AppText.named("uploads_state_waiting")
            UploadState.Uploading -> AppText.named("uploads_state_uploading", AppText.whole(item.sent), AppText.whole(item.total))
            UploadState.Uploaded -> uploaded(item)
            UploadState.Refused -> refusedState(item.needsSignIn, item.invalidRecord)
            UploadState.Skipped -> AppText.named("uploads_state_skipped")
        }

    private fun uploaded(item: UploadItem): AppText =
        AppText.named(
            when {
                item.lengthsKept -> "uploads_state_lengths_kept"
                item.tanksKept -> "uploads_state_tanks_kept"
                else -> "uploads_state_uploaded"
            },
        )

    /** A refused change's state: refused by the server, or waiting for the athlete to sign in again. */
    fun changeState(change: RejectedChange): AppText = refusedState(change.needsSignIn, change.invalidRecord)

    /** Sign in again read aloud with what it sends: "Sign in again to send A like". */
    fun signInAgain(name: AppText): AppText = AppText.named("uploads_sign_in_again_named", name)

    /** An item by its title, or its sport and its day in [zone]; an edit says it updates the activity ("Updating Lunch Swim"). */
    fun itemName(item: UploadItem, zone: TimeZone): AppText {
        val name = activityName(item.title, item.sport, item.startedAt, zone)
        return if (item.isEdit) AppText.named("uploads_updating", name) else name
    }

    /** A refused change: an activity by its title, or its sport and day in [zone]; anything else by its kind ("A like"). */
    fun changeName(change: RejectedChange, zone: TimeZone): AppText =
        when (change.kind) {
            RejectedChange.Kind.Activity -> activityName(change.title, change.sport, change.startedAt, zone)
            RejectedChange.Kind.Like -> AppText.named("unsent_change_like")
            RejectedChange.Kind.Repost -> AppText.named("unsent_change_repost")
            RejectedChange.Kind.Comment -> AppText.named("unsent_change_comment")
            RejectedChange.Kind.CommentHide -> AppText.named("unsent_change_comment_hide")
            RejectedChange.Kind.Block -> AppText.named("unsent_change_block")
            RejectedChange.Kind.Mute -> AppText.named("unsent_change_mute")
            RejectedChange.Kind.Segment -> AppText.named("unsent_change_segment")
            RejectedChange.Kind.SegmentStar -> AppText.named("unsent_change_segment_star")
            RejectedChange.Kind.Visibility ->
                change.label?.let { AppText.named("unsent_change_visibility", AppText.written(it)) }
                    ?: AppText.named("unsent_change_visibility_untitled")
            RejectedChange.Kind.Profile -> AppText.named("unsent_change_profile")
            RejectedChange.Kind.Follow -> AppText.named("unsent_change_follow")
            RejectedChange.Kind.FollowRequest -> AppText.named("unsent_change_follow_request")
            RejectedChange.Kind.Gear -> AppText.named("unsent_change_gear")
            RejectedChange.Kind.Goal ->
                change.label?.let { AppText.named("unsent_change_goal", AppText.written(it)) }
                    ?: AppText.named("unsent_change_goal_untitled")
            RejectedChange.Kind.Invite -> AppText.named("unsent_change_invite")
            RejectedChange.Kind.Settings ->
                when (change.settingsPage) {
                    RejectedChange.SettingsPage.ActivityDefaults -> AppText.named("unsent_change_settings_activity_defaults")
                    RejectedChange.SettingsPage.SegmentsAndGroups -> AppText.named("unsent_change_settings_segments")
                    RejectedChange.SettingsPage.Clubs -> AppText.named("unsent_change_settings_clubs")
                    RejectedChange.SettingsPage.TrainingZones -> AppText.named("unsent_change_settings_zones")
                    null -> AppText.named("unsent_change_settings")
                }
            RejectedChange.Kind.Other -> AppText.named("unsent_change_other")
        }

    /** Cancel read aloud with what it cancels: "Cancel Morning Ride". */
    fun cancel(name: AppText): AppText = AppText.named("uploads_cancel_named", name)

    /** Send again read aloud with what it sends: "Send A like again". */
    fun sendAgain(name: AppText): AppText = AppText.named("uploads_send_again_named", name)

    /**
     * The server's pause, while one is shown: "Uploads paused by the server until 3:40 PM", or "until tomorrow at" when it ends after
     * [now]'s day in [zone]; null with none.
     */
    fun serverPaused(state: UploadsState, now: Instant, zone: TimeZone): AppText? =
        state.serverPausedUntil?.let { until ->
            DayText.until(until, now, zone, today = "uploads_server_paused", tomorrow = "uploads_server_paused_tomorrow")
        }

    /** "About 40 min left", "About 3 h left" or "About 2 days left" (the estimate is rough); null with no estimate. */
    fun timeLeft(state: UploadsState): AppText? = state.timeLeft?.let { AppText.named("uploads_time_left", DurationText.approximate(it)) }

    /** "Uploading 40 routes for segments and groups…", while copies of routes are still to send; null with none. */
    fun routeCopies(queue: UploadQueueView): AppText? = AppText.countOrNull("uploads_route_copies", queue.routeCopies)

    /** "Uploading 3 other changes…" (likes, comments, deletes, settings), while any is still to send; null with none. */
    fun otherChanges(queue: UploadQueueView): AppText? = AppText.countOrNull("uploads_other_changes", queue.otherChanges)

    /** What cancelling the rest of the import being confirmed drops: also its activities not saved yet, while it's still saving. */
    fun cancelRestMessage(state: UploadsState): AppText =
        AppText.named(if (state.cancelRestSaving) "uploads_cancel_rest_message_saving" else "uploads_cancel_rest_message")

    private fun activityName(title: String?, sport: String?, startedAt: Instant?, zone: TimeZone): AppText =
        when {
            title != null -> AppText.written(title)
            sport != null && startedAt != null ->
                AppText.named(
                    "unsent_change_activity_named",
                    LabelText.sport(sport),
                    DateText.of(startedAt.toLocalDateTime(zone).date),
                )
            else -> AppText.named("unsent_change_activity")
        }
}

/** What the upload queue says of an import's group (data/upload-queue), for the shared and the native UI (dev/shared-display-text). */
@Suppress("TooManyFunctions") // One per line an import's group shows.
object UploadImportTexts {
    /**
     * "Strava export", "Strava and Garmin exports", "Account export", the files picked: "ride.fit", "ride.fit and 11 more", or workouts
     * other apps shared: "3 workouts from other apps".
     */
    fun source(source: UploadSource): AppText =
        when (source) {
            is UploadSource.Export ->
                when (source.kinds.size) {
                    0 -> AppText.named("uploads_source_exports_unknown")
                    1 -> AppText.named("uploads_source_export", AppText.written(source.kinds.single()))
                    else -> AppText.named("uploads_source_exports", list(source.kinds))
                }
            is UploadSource.Shared -> AppText.Plural("uploads_source_shared", source.count, persistentListOf(AppText.whole(source.count)))
            is UploadSource.Files -> {
                val more = source.count - 1
                if (more <= 0) {
                    AppText.written(source.first)
                } else {
                    AppText.Plural("uploads_source_files", more, persistentListOf(AppText.written(source.first), AppText.whole(more)))
                }
            }
        }

    /** When it was saved, beside [now]'s day in [zone]: "Saved Today at 7:05 AM". */
    fun saved(group: UploadImport, now: Instant, zone: TimeZone): AppText =
        AppText.named("uploads_import_saved", DayText.dayAndTime(group.savedAt, now, zone))

    /** "Saving 500 of 1,362" while its save runs, or that it stopped short (an error); null once saved. */
    fun saveStatus(group: UploadImport): AppText? =
        when (val save = group.save) {
            is ImportSaveStatus.Saving -> AppText.named("uploads_import_saving", AppText.whole(save.done), AppText.whole(save.total))
            is ImportSaveStatus.Stopped -> AppText.named("uploads_import_stopped", AppText.whole(save.saved), AppText.whole(save.total))
            null -> null
        }

    /** "412 of 1,362 uploaded". */
    fun progress(group: UploadImport): AppText =
        AppText.named("uploads_import_progress", AppText.whole(group.uploaded), AppText.whole(group.saved))

    /** "1 refused · 3 skipped", either alone, or null with neither. */
    fun counts(group: UploadImport): AppText? {
        val refused = AppText.countOrNull("uploads_import_refused", group.refused)
        val skipped = AppText.countOrNull("uploads_import_skipped", group.skipped)
        return when {
            refused != null && skipped != null -> AppText.dotted(refused, skipped)
            else -> refused ?: skipped
        }
    }

    /** The count an import leads with, larger than its label: how many are uploaded, "412". */
    fun uploadedCount(group: UploadImport): AppText = AppText.whole(group.uploaded)

    /** Under the count: of how many saved, "of 1,362 uploaded". */
    fun uploadedOf(group: UploadImport): AppText = AppText.named("uploads_import_of", AppText.whole(group.saved))

    /** How far the import is, for its bar: uploaded of saved, 0 to 1. */
    fun fraction(group: UploadImport): Float = if (group.saved > 0) group.uploaded.toFloat() / group.saved else 0f

    /** Whether the import shows what needs the athlete: something was refused or skipped. */
    fun showsNeedsYou(group: UploadImport): Boolean = group.refused > 0 || group.skipped > 0

    /** The refused activities, each with Send again: what needs the athlete. A copy, for Swift. */
    fun needsYou(group: UploadImport): List<UploadItem> = group.live.filter { it.state == UploadState.Refused }

    /** The line for activities skipped because their files couldn't be read again; null for none. */
    fun skipped(group: UploadImport): AppText? = AppText.countOrNull("uploads_import_skipped_reason", group.skipped)

    /** The import's activities by the month they started (UTC), newest first, with how far each month is. */
    fun months(group: UploadImport): List<UploadMonth> =
        (group.live + group.finished)
            .mapNotNull { item -> item.startedAt?.let { monthOf(it) to item } }
            .groupBy({ it.first }, { it.second })
            .entries
            .sortedByDescending { it.key }
            .map { (month, items) ->
                UploadMonth(
                    month = month,
                    total = items.size,
                    uploaded = items.count { it.state == UploadState.Uploaded },
                    uploading = items.count { it.state == UploadState.Uploading },
                    refused = items.count { it.state == UploadState.Refused },
                )
            }

    /** Whether the import shows its progress By month: its activities span more than one month. */
    fun showsByMonth(group: UploadImport): Boolean = months(group).size > 1

    private fun monthOf(at: Instant): LocalDate = at.toLocalDateTime(TimeZone.UTC).date.let { LocalDate(it.year, it.month, 1) }

    /** A month's name, "Oct 2024". */
    fun monthName(month: UploadMonth): AppText = DateText.monthYear(month.month.year, month.month.month.number)

    /** How a month stands: "Uploaded", "Uploading 12 of 40", "Waiting", or "1 refused" when one was. */
    fun monthState(month: UploadMonth): AppText =
        when {
            month.refused > 0 -> AppText.count("uploads_import_refused", month.refused)
            month.uploaded == month.total -> AppText.named("uploads_month_done")
            month.uploading > 0 || month.uploaded > 0 ->
                AppText.named("uploads_month_uploading", AppText.whole(month.uploaded), AppText.whole(month.total))
            else -> AppText.named("uploads_month_waiting")
        }

    /** "Show all (26)": every one of its live activities. */
    fun showAll(group: UploadImport): AppText = AppText.named("uploads_show_all", AppText.whole(group.live.size))

    /** Cancel rest read aloud with the import's source: "Cancel the rest of Strava export". */
    fun cancelRest(group: UploadImport): AppText = AppText.named("uploads_cancel_rest_named", source(group.source))

    /** "A, B and C": every name but the last joined by commas, then "and" the last. */
    private fun list(names: List<String>): AppText {
        val head = AppText.joined(names.dropLast(1).map(AppText::written)) ?: return AppText.written(names.last())
        return AppText.named("uploads_list_last", head, AppText.written(names.last()))
    }
}

/** One month of an import (data/upload-queue): its first day, how many of its activities there are, and how many are uploaded so far. */
@Immutable
data class UploadMonth(val month: LocalDate, val total: Int, val uploaded: Int, val uploading: Int, val refused: Int) {
    /** How far the month is, 0 to 1. */
    val fraction: Float
        get() = if (total > 0) uploaded.toFloat() / total else 0f

    /** Whether the month's state reads in the error colour: one of its activities was refused. */
    val hasRefused: Boolean
        get() = refused > 0
}

/**
 * A refused write's state: refused by the server, waiting for the athlete to sign in again (auth/permission-sets), or refused by the app
 * before sending, its record not matching its lexicon (data/record-validation), which names no field or rule.
 */
private fun refusedState(needsSignIn: Boolean, invalidRecord: Boolean): AppText =
    AppText.named(
        when {
            needsSignIn -> "uploads_state_needs_sign_in"
            invalidRecord -> "uploads_state_invalid_record"
            else -> "uploads_state_refused"
        },
    )
