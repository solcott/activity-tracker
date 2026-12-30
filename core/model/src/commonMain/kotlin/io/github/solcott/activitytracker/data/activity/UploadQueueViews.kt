package io.github.solcott.activitytracker.data.activity

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.AtUri
import kotlin.time.Instant

/** One activity saved or edited, in the upload queue (data/upload-queue). */
@Immutable
data class UploadItem(
    val id: Long,
    /** The activity, or null for a file skipped at save. */
    val uri: AtUri?,
    /** The import it belongs to, or null for the athlete's own. */
    val batchId: String?,
    /** An edit of an activity uploaded before, rather than a new one. */
    val isEdit: Boolean,
    val state: UploadState,
    val title: String?,
    val sport: String?,
    val subSport: String?,
    val startedAt: Instant?,
    /** Writes sent, of [total]. */
    val sent: Int,
    val total: Int,
    val finishedAt: Instant?,
    /**
     * Refused for a permission the session wasn't granted ([RejectedChange.needsSignIn], auth/permission-sets): signing in again sends it,
     * so it offers that in place of Send again and Cancel.
     */
    val needsSignIn: Boolean = false,
    /** Refused by the app before sending ([RejectedChange.invalidRecord], data/record-validation): it says it couldn't publish it. */
    val invalidRecord: Boolean = false,
    /** An edit whose length changes were left out, since the swim's lengths changed elsewhere first (feed/length-editor). */
    val lengthsKept: Boolean = false,
    /** An edit whose tank changes were left out, since the dive's recorded tanks changed elsewhere first (feed/dive-editor). */
    val tanksKept: Boolean = false,
) {
    /** Waiting and refused items can be cancelled; once a write of it is sent or sending, an activity can't (data/upload-queue). */
    val cancellable: Boolean
        get() = uri != null && (state == UploadState.Waiting || state == UploadState.Refused && !needsSignIn)
}

/** What an import was saved from (feed/batch-import): the account exports recognized, or else the files picked. */
@Immutable
sealed interface UploadSource {
    /** Account exports, by kind (`Strava`, `Garmin`), in the order first read. */
    data class Export(val kinds: List<String>) : UploadSource

    /** Files with no export recognized: the [first] one's name, of [count]. */
    data class Files(val first: String, val count: Int) : UploadSource

    /** Workouts other apps shared, brought in together (feed/formy-adoption): [count] of them. */
    data class Shared(val count: Int) : UploadSource

    /** How it's stored ([UploadBatchEntity.source]). */
    fun encode(): String =
        when (this) {
            is Export -> "$EXPORT${kinds.joinToString(",")}"
            is Files -> "$FILES$count:$first"
            is Shared -> "$SHARED$count"
        }

    companion object {
        private const val EXPORT = "export:"
        private const val FILES = "files:"
        private const val SHARED = "shared:"

        /** [encode]'s value read back; anything else reads as one file of that name. */
        fun decode(value: String): UploadSource =
            when {
                value.startsWith(EXPORT) -> Export(value.removePrefix(EXPORT).split(',').filter { it.isNotEmpty() })
                value.startsWith(SHARED) -> Shared(value.removePrefix(SHARED).toIntOrNull() ?: 1)
                value.startsWith(FILES) -> {
                    val rest = value.removePrefix(FILES)
                    val count = rest.substringBefore(':').toIntOrNull()
                    if (count == null) Files(rest, 1) else Files(rest.substringAfter(':'), count)
                }
                else -> Files(value, 1)
            }
    }
}

/**
 * One saved import and its activities: [live] ones in the order they'll be sent, then [finished] ones, newest first. [saved] counts its
 * activities logged so far while the save runs, or for good when the save stopped short.
 */
@Immutable
data class UploadImport(
    val id: String,
    val source: UploadSource,
    val savedAt: Instant,
    val saved: Int,
    val skipped: Int,
    val uploaded: Int,
    val refused: Int,
    val live: List<UploadItem>,
    val finished: List<UploadItem>,
    /** Whether its save is still running or stopped short; null once every selected activity is saved or skipped, or it's cancelled. */
    val save: ImportSaveStatus? = null,
)

/** How far an import's save got (data/upload-queue), beside its uploads. */
@Immutable
sealed interface ImportSaveStatus {
    /** Still saving: [done] activities saved or skipped, of [total] selected. */
    data class Saving(val done: Int, val total: Int) : ImportSaveStatus

    /** Stopped after [saved] of [total] and can't resume: the athlete picks the files again to import the rest. */
    data class Stopped(val saved: Int, val total: Int) : ImportSaveStatus
}

/**
 * The upload queue as listed (data/upload-queue): the item uploading now, the athlete's own live items in the order they'll be sent, each
 * import's group, the athlete's own finished items newest first, and refused changes that aren't activities logged (likes, comments…).
 */
@Immutable
data class UploadQueueView(
    val current: UploadItem?,
    val own: List<UploadItem>,
    val imports: List<UploadImport>,
    val finished: List<UploadItem>,
    val refusedOther: List<RejectedChange>,
    /** Segment tracks still to send: the trimmed copies of the athlete's routes that segments and groups are found by. */
    val routeCopies: Int = 0,
    /** Changes still to send that are neither listed nor [routeCopies]: likes, comments, deletes, settings. */
    val otherChanges: Int = 0,
) {
    /** Whether nothing is listed or counted, so a queue that only counts changes never reads as having nothing to upload. */
    val isEmpty: Boolean
        get() =
            current == null &&
                own.isEmpty() &&
                imports.isEmpty() &&
                finished.isEmpty() &&
                refusedOther.isEmpty() &&
                routeCopies + otherChanges == 0

    /** Whether anything is finished, for Clear. */
    val hasFinished: Boolean
        get() = finished.isNotEmpty() || imports.any { it.finished.isNotEmpty() }
}

/** Across the imports still uploading: [uploaded] of the [saved] activities, for Android's progress notification (data/upload-queue). */
@Immutable data class ImportProgress(val uploaded: Int, val saved: Int)

/**
 * The feed's upload row (data/outbox): activities uploading, the athlete's [own] apart from [imported] ones, [other] changes uploading,
 * [refused] changes, and both pauses.
 */
@Immutable
data class UploadSummary(
    val own: Int = 0,
    val imported: Int = 0,
    val other: Int = 0,
    val refused: Int = 0,
    val importsPaused: Boolean = false,
    /** Until when the server paused the upload, while anything is uploading. */
    val serverPausedUntil: Instant? = null,
) {
    val uploading: Boolean
        get() = own + imported + other > 0
}
