package io.github.solcott.activitytracker.data.activity

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.xrpc.RateLimit
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.BulkLeft
import io.github.solcott.activitytracker.data.db.ImportSaveCounts
import io.github.solcott.activitytracker.data.db.ImportSaveEntity
import io.github.solcott.activitytracker.data.db.KeyValueEntity
import io.github.solcott.activitytracker.data.db.OtherChanges
import io.github.solcott.activitytracker.data.db.UploadBatchEntity
import io.github.solcott.activitytracker.data.db.UploadItemEntity
import io.github.solcott.activitytracker.data.db.UploadItemRow
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.toDataError
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.atproto.UploadBlob
import io.github.solcott.dataresult.Origin
import io.github.solcott.dataresult.Outcome
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The athlete's view of their uploads (data/upload-queue): the queue derived from the upload log and the outbox, the feed's summary, the
 * time left for imports, cancelling what hasn't started, pausing imports, and keeping finished items for a week.
 */
@SingleIn(SessionScope::class)
@Inject
@Suppress("TooManyFunctions") // One method per thing the athlete does with the queue.
class UploadQueue(
    private val db: AppDatabase,
    private val clients: SessionClients,
    private val rejected: RejectedChanges,
    private val clock: Clock,
    private val saves: QueuedSaves,
) {
    private val did: String
        get() = clients.did.value

    private val pacing: AccountPacing
        get() = clients.pacing

    private val otherChanges: Flow<OtherChanges> = db.uploads().otherChanges(did, Nsid.FEED_SEGMENT_TRACK).withOtherTabs(pacing)

    val queue: Flow<UploadQueueView> =
        combine(
                db.uploads().items(did).withOtherTabs(pacing),
                db.uploads().batches(did).withOtherTabs(pacing),
                db.importSaves().counts(did).withOtherTabs(pacing),
                rejected.changes,
                pacing.sending,
            ) { items, batches, plans, refused, sending ->
                view(items, batches, plans.associateBy { it.batchId }, refused, sending)
            }
            .combine(otherChanges) { view, other -> view.copy(routeCopies = other.only, otherChanges = other.changes - other.only) }

    /** [queue] for a screen's content: loading, then each view read from the device, or why it couldn't be read. */
    val queueOutcomes: Flow<Outcome<UploadQueueView>> =
        queue
            .map<UploadQueueView, Outcome<UploadQueueView>> { Outcome.Data(it, Origin.Cache) }
            .onStart { emit(Outcome.Loading) }
            .catch { emit(Outcome.Error(it.toDataError(), Origin.Cache)) }

    val summary: Flow<UploadSummary> =
        combine(
                db.uploads().items(did).withOtherTabs(pacing),
                otherChanges,
                rejected.changes.map { changes -> changes.distinctBy { it.holdKey }.size },
                pacing.importsPaused,
                pacing.shownPause,
            ) { items, other, refused, paused, pause ->
                val uploading = items.filter { it.finishedAt == null && !it.skipped && it.rejected == 0 }
                val own = uploading.count { it.batchId == null }
                val imported = uploading.size - own
                UploadSummary(
                    own = own,
                    imported = imported,
                    other = other.changes,
                    refused = refused,
                    importsPaused = paused == true,
                    serverPausedUntil = pause?.takeIf { own + imported + other.changes > 0 },
                )
            }
            .distinctUntilChanged()

    /**
     * About how long the imports' writes left take (data/upload-queue), from the limits the PDS stated and the pace of the last
     * [AccountPacing.PACE_WINDOW]; null with neither, with nothing left, or while the athlete paused imports.
     */
    val estimate: Flow<Duration?> =
        combine(
            db.uploads().bulkLeft(did, BLOB_COLLECTIONS).withOtherTabs(pacing),
            pacing.rateLimits,
            pacing.bulkSent,
            pacing.importsPaused,
        ) { left, limits, sent, paused ->
            if (paused == true) null else timeLeft(left, limits.values, sent, clock.now())
        }

    /** [ImportProgress] while an import has activities to upload and the athlete hasn't paused imports; null otherwise. */
    val importProgress: Flow<ImportProgress?> =
        combine(queue, pacing.importsPaused) { view, paused ->
                val uploading = view.imports.filter { group -> group.live.isNotEmpty() || view.current?.batchId == group.id }
                if (paused == true || uploading.isEmpty()) null
                else ImportProgress(uploaded = uploading.sumOf { it.uploaded }, saved = uploading.sumOf { it.saved })
            }
            .distinctUntilChanged()

    /** Whether an import has activities waiting and the athlete hasn't paused imports: closing the app on desktop or web asks first. */
    val importsActive: Flow<Boolean> =
        combine(db.uploads().liveImported(did).withOtherTabs(pacing), pacing.importsPaused) { live, paused -> live > 0 && paused != true }
            .distinctUntilChanged()

    /** Loads whether the athlete paused imports, kept on the device across sessions, when this account's pacing doesn't know yet. */
    suspend fun loadPause() {
        if (pacing.importsPaused.value == null) pacing.pauseImports(db.keyValue().get(UploadLog.importsPausedKey(did)) != null)
    }

    /**
     * Holds back every import's writes until [resumeImports], the athlete's own still going (data/upload-queue). Once asked, it finishes
     * even if the screen that asked closes first, as do resuming, cancelling and clearing. Saved before it's told, so another browser tab
     * told of it reads it.
     */
    suspend fun pauseImports() {
        withContext(NonCancellable) {
            pacing.importsPauseSaving.withLock {
                db.keyValue().put(KeyValueEntity(UploadLog.importsPausedKey(did), "true"))
                pacing.pauseImports(true)
            }
        }
    }

    /** Sends imports again, once any pause the server asked for ends; the pacer wakes at once. */
    suspend fun resumeImports() {
        withContext(NonCancellable) {
            pacing.importsPauseSaving.withLock {
                db.keyValue().delete(UploadLog.importsPausedKey(did))
                pacing.pauseImports(false)
            }
        }
    }

    /**
     * Cancels the activity at [key], its rkey, or the refused change held by [key] (data/upload-queue): drops every queued write of it,
     * none of them sent, and its item. A new activity leaves the athlete's lists; a cancelled edit leaves the activity as last uploaded.
     * Refused, and returns false, once a write of it is sent or being sent, unless it's refused by the server, which holds back the rest.
     */
    suspend fun cancel(key: String): Boolean =
        withContext(NonCancellable) {
            rejected.discard(key) {
                val started = (db.uploads().live(did, key)?.sentWrites ?: 0) > 0
                started && db.outbox().pendingHeld(did, key).none { it.rejectedAt != null }
            }
        }

    /**
     * Cancels the rest of the import [batchId] (data/upload-queue): its activities not yet saved, which a running save stops before, and
     * each waiting and refused activity, keeping those started; returns how many activities it cancelled from the queue. A cancelled import
     * never reads as stopped.
     */
    suspend fun cancelRest(batchId: String): Int =
        withContext(NonCancellable) {
            if (db.importSaves().save(batchId) != null) {
                db.importSaves().setState(batchId, ImportSaveEntity.STATE_CANCELLED)
                // A runner on it drops the save itself between activities; otherwise nothing will, so it ends now.
                if (batchId !in saves.running.value) saves.end(batchId)
            }
            db.uploads().setBatchTotal(batchId, 0)
            db.uploads().liveOfBatch(did, batchId).mapNotNull { it.rkey }.count { cancel(it) }
        }

    /** Sends the refused change held by [key] (an activity's rkey) again. */
    suspend fun retry(key: String) {
        rejected.retry(key)
    }

    /** Drops items finished a week ago, and imports left with none: at session start and when the queue opens. */
    suspend fun prune() {
        UploadLog.prune(db, did, clock.now())
    }

    /** Drops every finished item now, and imports left with none. */
    suspend fun clearFinished() {
        withContext(NonCancellable) { UploadLog.clearFinished(db, did, clock.now()) }
    }

    private fun view(
        items: List<UploadItemRow>,
        batches: List<UploadBatchEntity>,
        plans: Map<String, ImportSaveCounts>,
        refused: List<RejectedChange>,
        sending: String?,
    ) = run {
        val needsSignIn = refused.filter { it.needsSignIn }.mapTo(mutableSetOf()) { it.holdKey }
        val invalid = refused.filter { it.invalidRecord }.mapTo(mutableSetOf()) { it.holdKey }
        val shown = items.map { it.toItem(sending, needsSignIn, invalid) }
        val byId = items.zip(shown).toMap()
        val live = items.filter { it.finishedAt == null && !it.skipped }.sortedBy { it.firstWrite ?: Long.MAX_VALUE }
        val current =
            live.firstOrNull { it.rkey != null && it.rkey == sending }
                ?: live.firstOrNull { byId.getValue(it).state == UploadState.Uploading }
        fun finishedOf(rows: List<UploadItemRow>) =
            rows.filter { it.finishedAt != null }.sortedByDescending { it.finishedAt }.map(byId::getValue)
        val logged = live.mapNotNullTo(mutableSetOf()) { it.rkey }
        UploadQueueView(
            current = current?.let(byId::getValue),
            own = live.filter { it.batchId == null && it != current }.map(byId::getValue),
            imports =
                batches.map { batch ->
                    val rows = items.filter { it.batchId == batch.id }
                    val shownRows = rows.map(byId::getValue)
                    UploadImport(
                        id = batch.id,
                        source = UploadSource.decode(batch.source),
                        savedAt = Instant.fromEpochMilliseconds(batch.savedAt),
                        saved = maxOf(batch.saved, rows.count { !it.skipped }),
                        skipped = batch.skipped,
                        uploaded = shownRows.count { it.state == UploadState.Uploaded },
                        refused = shownRows.count { it.state == UploadState.Refused },
                        live = live.filter { it.batchId == batch.id && it != current }.map(byId::getValue),
                        finished = finishedOf(rows),
                        save = saveStatus(batch, plans[batch.id]),
                    )
                },
            finished = finishedOf(items.filter { it.batchId == null }),
            refusedOther = refused.distinctBy { it.holdKey }.filter { it.holdKey !in logged },
        )
    }

    /**
     * [batch]'s save: saving while its [plan] runs, stopped when the plan stopped, or when no plan remains and it saved and skipped fewer
     * than it selected (a total of 0, from before imports were counted, never is).
     */
    private fun saveStatus(batch: UploadBatchEntity, plan: ImportSaveCounts?): ImportSaveStatus? =
        when {
            plan == null ->
                ImportSaveStatus.Stopped(batch.saved, batch.total).takeIf { batch.total > 0 && batch.saved + batch.skipped < batch.total }
            plan.state == ImportSaveEntity.STATE_RUNNING -> ImportSaveStatus.Saving(plan.done + plan.skipped, plan.total)
            plan.state == ImportSaveEntity.STATE_STOPPED -> ImportSaveStatus.Stopped(plan.done, plan.total)
            else -> null
        }

    private fun UploadItemRow.toItem(sending: String?, needsSignIn: Set<String>, invalid: Set<String>) =
        UploadItem(
            id = id,
            uri = rkey?.let { AtUri.of(clients.did, Nsid.FEED_ACTIVITY, it) },
            batchId = batchId,
            isEdit = kind == UploadItemEntity.KIND_EDIT,
            state = state(sending),
            title = title,
            sport = sport,
            subSport = subSport,
            startedAt = startedAt?.let(Instant::fromEpochMilliseconds),
            sent = sentWrites,
            total = totalWrites,
            finishedAt = finishedAt?.let(Instant::fromEpochMilliseconds),
            needsSignIn = rkey != null && rkey in needsSignIn && state(sending) == UploadState.Refused,
            invalidRecord = rkey != null && rkey in invalid && state(sending) == UploadState.Refused,
            lengthsKept = note == UploadItemEntity.NOTE_LENGTHS_KEPT,
            tanksKept = note == UploadItemEntity.NOTE_TANKS_KEPT,
        )

    companion object {
        /** The collections whose writes upload a blob first, which the PDS's blob limit counts. */
        val BLOB_COLLECTIONS =
            listOf(Nsid.FEED_ACTIVITY_STREAMS, Nsid.FEED_ACTIVITY_TRACK, Nsid.FEED_ACTIVITY_SOURCE, Nsid.FEED_SEGMENT_TRACK)
    }
}

/** The share of a stated limit bulk writes may use (data/outbox): the tenth left over is kept for the athlete's own. */
private const val BULK_SHARE = 0.9

/** About what a record write costs against the PDS's write limits, which count points (a create costs more than a delete). */
private const val POINTS_PER_WRITE = 2

/** Fewer writes than this in the pace window say nothing of the pace. */
private const val MIN_PACE_SAMPLES = 2

/**
 * About how long [left] takes (data/upload-queue): the later of what the stated [limits] allow (each at [BULK_SHARE] per window, a blob
 * limit counting [BulkLeft.blobs], a write limit every write) and the pace of [sent] at [now]; null with neither, or nothing left.
 */
fun timeLeft(left: BulkLeft, limits: Collection<RateLimit>, sent: List<Instant>, now: Instant): Duration? {
    if (left.writes == 0) return null
    val byLimits =
        limits
            .mapNotNull { limit ->
                val window = limit.windowSeconds?.seconds ?: return@mapNotNull null
                val units = if (limit.method == UploadBlob.NSID) left.blobs else left.writes * POINTS_PER_WRITE
                val perWindow = limit.limit * BULK_SHARE
                if (perWindow <= 0) null else window * (units / perWindow)
            }
            .maxOrNull()
    val recent = sent.filter { it > now - AccountPacing.PACE_WINDOW }
    val byPace =
        if (recent.size < MIN_PACE_SAMPLES) {
            null
        } else {
            val span = (now - recent.first()).coerceAtLeast(1.minutes)
            (span.inWholeMilliseconds.toDouble() / recent.size * left.writes).milliseconds
        }
    return listOfNotNull(byLimits, byPace).maxOrNull()
}
