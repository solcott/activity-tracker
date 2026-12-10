package io.github.solcott.activitytracker.data.activity

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.StringKey
import io.github.solcott.activitytracker.activityfile.SourceFile
import io.github.solcott.activitytracker.atproto.crypto.sha256Hex
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivitySourceRecord
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.ApplyWrites
import io.github.solcott.activitytracker.lexicon.atproto.ListRecords
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import io.github.solcott.activitytracker.lexicon.formy.FormyActivityRecord
import io.github.solcott.activitytracker.lexicon.formy.FormyMatch
import io.github.solcott.activitytracker.lexicon.formy.FormyWorkout
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * A queued [FormySync]: bring the for-my record at [rkey] in line with the activity there; [combined] names a combined activity to check.
 */
@Serializable internal data class FormySyncPayload(val rkey: String, val combined: String? = null)

/** Another app's for-my record of an activity: [host] names the app by its client id's host, null when it names none. */
data class OtherAppCopy(val host: String?)

/** A queued [FormyBulk]: write or delete every for-my record of ours as the stored setting says; [share] is what the athlete chose. */
@Serializable internal data class FormyBulkPayload(val share: Boolean)

/**
 * Keeps the athlete's `space.for-my.activity` records in step with their Public activities (feed/formy-mirror, design D2 and D5), through
 * the outbox. Every change that can alter what an activity's rkey should hold queues [queueSync] after its own writes, held by the
 * activity's rkey ([io.github.solcott.activitytracker.data.db.OutboxHold]), so it runs after them; a change of the setting queues
 * [queueSettingChange]. Both decide on each attempt from what the PDS holds then, so they're idempotent and resume where they stopped.
 */
@SingleIn(SessionScope::class)
@Inject
class FormyMirror(private val db: AppDatabase, private val clients: SessionClients, private val clock: Clock) {
    private val syncs = OutboxPayloads(db, clients.did.value, clock, FormySync.KIND, FormySyncPayload.serializer())
    private val bulks = OutboxPayloads(db, clients.did.value, clock, FormyBulk.KIND, FormyBulkPayload.serializer())

    /**
     * Whether the athlete shares with other apps, as this session last read or saved it ([SharePrefsRepository]); null until then. While
     * it's known off nothing is queued: the withdrawal that turned it off left no record of ours, and turning it on backfills them all.
     */
    var sharing: Boolean? = null

    /**
     * Queues bringing the for-my record at [uri]'s rkey in line with the activity there, unless sharing is known off ([sharing]).
     * [combined] names the combined activity [uri] was just made a member of, which [FormySync] checks still lists it.
     */
    suspend fun queueSync(uri: AtUri, label: String? = null, combined: AtUri? = null) {
        if (sharing == false) return
        val rkey = requireNotNull(uri.rkey)
        syncs.queue(Nsid.FORMY_ACTIVITY, rkey, FormySyncPayload(rkey, combined?.value), label)
    }

    /** Queues the backfill ([share]) or withdrawal of every for-my record of ours, dropping a queued one of either not yet sent. */
    suspend fun queueSettingChange(share: Boolean) {
        for (row in db.outbox().operations(clients.did.value, FormyBulk.KIND).first()) {
            if (row.rejectedAt == null && row.attempts == 0) db.outbox().delete(row.id)
        }
        bulks.queue(Nsid.FORMY_ACTIVITY, BULK_RKEY, FormyBulkPayload(share), RejectedChange.SettingsPage.ActivityDefaults.name)
    }

    /**
     * Another app's copy of the activity at [uri] (feed/formy-mirror): the for-my record at its rkey when another app wrote it, which
     * deleting the activity removes too; null when there's none or it's ours. Reads the PDS, so it throws offline.
     */
    suspend fun otherAppCopy(uri: AtUri): OtherAppCopy? {
        val record =
            formyRecordOf(clients.readOwn(Nsid.FORMY_ACTIVITY, requireNotNull(uri.rkey), null))?.takeUnless(clients::isOurFormy)
                ?: return null
        // The client id's host: an https URL by the lexicon, else nothing to name it by.
        val host =
            record.createdWith
                ?.clientId
                ?.takeIf { it.startsWith("https://") }
                ?.removePrefix("https://")
                ?.substringBefore('/')
                ?.substringBefore('?')
                ?.substringBefore('#')
                ?.substringAfterLast('@')
                ?.substringBefore(':')
        return OtherAppCopy(host?.takeIf { it.isNotBlank() })
    }

    /**
     * For each of [drafts], the rkey of another app's for-my record of the same workout that it should take, or null for a fresh one
     * (feed/formy-mirror, "Reuse another app's record for the same workout"). One listing covers them all, reaching back to a day before
     * the earliest start; each match is unique by the shared rules ([FormyMatch]), taken by one draft at most, and checked again: the
     * record is still another app's and no activity of ours is at its rkey. A draft that already has an rkey keeps it. Never slow: the
     * listing and every check share one [LOOKUP_TIMEOUT], and the drafts not matched once it runs out get fresh rkeys.
     */
    suspend fun reusedRkeys(drafts: List<ActivityDraft>): List<String?> {
        val reused = arrayOfNulls<String>(drafts.size)
        val open = drafts.filter { it.rkey == null }
        if (open.isEmpty()) return reused.toList()
        timed {
            val records = foreignSince(open.minOf { it.startedAt } - 1.days)
            if (records.isNullOrEmpty()) return@timed null
            val taken = mutableSetOf<String>()
            val now = clock.now()
            drafts.forEachIndexed { i, draft ->
                if (draft.rkey != null) return@forEachIndexed
                val probe = FormyWorkout(PROBE, candidate(draft, now))
                val rkey = FormyMatch.pairs(listOf(probe), records.filter { it.rkey !in taken })[PROBE]
                reused[i] = rkey?.takeIf { stillFree(it) }?.also(taken::add)
            }
        }
        return reused.toList()
    }

    /** [draft] in its for-my form, for matching only: its whole record as if Public, with its file's hash. */
    private suspend fun candidate(draft: ActivityDraft, now: Instant): FormyActivityRecord {
        val sha = draft.source?.file?.let { runSuspendCatching { sha256Hex(SourceFile.original(it.stored, it.compressed)) }.getOrNull() }
        val source = if (draft.source != null) FormySource.Imported(sha) else FormySource.Recorded
        return FormyProjection.of(draft.toRecord(now), exactStart = true, source = source, clientId = null)
    }

    /**
     * Another app's for-my records starting from [horizon]; null when they can't be read in time. The PDS lists records by rkey, newest TID
     * first, and a record is written after its workout starts, so once the listing passes the horizon's TID nothing further down the TID
     * range starts after it: the listing stops there and reads only the rkeys sorting below every TID ([TID_FLOOR]), where an app's own ids
     * (numbers, say) may lie. A record's own `createdAt` is never trusted for that: another app writes it.
     */
    private suspend fun foreignSince(horizon: Instant): List<FormyWorkout>? = runSuspendCatching {
        val horizonTid = Tid.of(horizon.epochSeconds.coerceAtLeast(0) * MICROS_PER_SECOND, 0)
        val found = mutableListOf<FormyWorkout>()
        var cursor: String? = null
        var pages = 0
        var belowTids = false
        do {
            val page = clients.pds.query(ListRecords.method, ListRecords.Params(clients.did.value, Nsid.FORMY_ACTIVITY, PAGE, cursor))
            found +=
                page.records.mapNotNull { r ->
                    val record = formyRecordOf(r.value)?.takeUnless(clients::isOurFormy)
                    val rkey = r.uri.rkey
                    if (record == null || rkey == null || record.startedAt < horizon) null else FormyWorkout(rkey, record)
                }
            val last = page.records.lastOrNull()?.uri?.rkey
            val passedHorizon = !belowTids && last != null && Tid.isValid(last) && last < horizonTid
            cursor =
                when {
                    page.records.isEmpty() -> null
                    passedHorizon -> TID_FLOOR.also { belowTids = true }
                    else -> page.cursor
                }
            pages++
        } while (cursor != null && pages < MAX_PAGES)
        found
    }
        .getOrNull()

    /** Whether [rkey] still holds another app's for-my record and no activity of ours, in the repo or any tier space. */
    private suspend fun stillFree(rkey: String): Boolean =
        runSuspendCatching {
            val record = formyRecordOf(clients.readOwn(Nsid.FORMY_ACTIVITY, rkey, null))
            val tiers = if (clients.canUseSpaces) (Visibility.all - Visibility.PUBLIC).map(clients::placeOf) else emptyList()
            record != null && !clients.isOurFormy(record) && (listOf(null) + tiers).all { activityAt(rkey, it) == null }
        }
            .getOrNull() == true

    /**
     * Refuses bringing another app's record in at [rkey] when one of our activities is already there, in the repo or any tier space
     * (feed/formy-adoption design 10): another device or a stale page brought it in first. Unlike [stillFree] it never passes a read it
     * couldn't make: a failure throws, so nothing is written over an activity it couldn't see.
     */
    suspend fun requireFree(rkey: String) {
        val tiers = if (clients.canUseSpaces) (Visibility.all - Visibility.PUBLIC).map(clients::placeOf) else emptyList()
        if ((listOf(null) + tiers).any { activityAt(rkey, it) != null }) throw AlreadyBroughtInException(rkey)
    }

    /** [block]'s result, or null once [LOOKUP_TIMEOUT] of real time passes: the clock a save waits by, whatever dispatcher it runs on. */
    @Suppress("InjectDispatcher") // Taken for its real clock alone: the lookup's work is a network call on any dispatcher.
    private suspend fun <T> timed(block: suspend () -> T?): T? =
        withContext(Dispatchers.Default) { withTimeoutOrNull(LOOKUP_TIMEOUT) { block() } }

    /** Our activity at [rkey] in [place], or null; a tier space not made yet holds none. */
    private suspend fun activityAt(rkey: String, place: SpaceUri?): JsonObject? =
        try {
            clients.readOwn(Nsid.FEED_ACTIVITY, rkey, place)
        } catch (e: XrpcException) {
            if (e.error != SpaceErrors.SPACE_NOT_FOUND) throw e
            null
        }

    companion object {
        /** The rkey a bulk row is queued under: it holds no record's rkey back. */
        internal const val BULK_RKEY = "bulk"

        /** How long the lookup before a save may take: a save never waits longer on it (design D6). */
        val LOOKUP_TIMEOUT = 3.seconds

        /** The rkey a draft is matched under: not a valid rkey, so it can never equal a record's. */
        private const val PROBE = "draft:"
        private const val PAGE = 100
        private const val MAX_PAGES = 20
        private const val MICROS_PER_SECOND = 1_000_000L

        /** The smallest TID: a listing from it as cursor gives only rkeys that sort below every TID. */
        private const val TID_FLOOR = "2222222222222"
    }
}

/** What the athlete's own for-my records and activities read as, for [FormySync] and [FormyBulk]. */
internal class FormyReads(private val clients: SessionClients, private val tracks: ActivityTrackStore) {
    fun isOurs(record: FormyActivityRecord?): Boolean = clients.isOurFormy(record)

    fun formy(value: JsonObject?): FormyActivityRecord? = formyRecordOf(value)

    /**
     * The for-my record [record] (the activity's repo copy) should be, given [source] and, for its route's altitude, its own track; null
     * when it shouldn't have one: a recording of another activity.
     */
    suspend fun projection(uri: AtUri, record: ActivityRecord, source: FormySource): FormyActivityRecord? {
        if (record.recordingOf != null) return null
        val track = if (record.polyline != null) tracks.read(uri) else null
        return FormyProjection.of(record, !FormyProjection.hidesStart(record), source, clients.formyClientId, track)
    }

    /** Where [uri]'s data came from, from its `feed.activitySource` (in `self`) and track. */
    suspend fun source(uri: AtUri, record: ActivityRecord): FormySource {
        val rkey = requireNotNull(uri.rkey)
        val stored = clients.readOwn(Nsid.FEED_ACTIVITY_SOURCE, rkey, clients.selfSpace)
        return sourceOf(stored, hasTrack = record.polyline != null || tracks.read(uri) != null)
    }

    /** The source a `feed.activitySource` record [stored] gives (null: none), for an activity with a track or not. */
    fun sourceOf(stored: JsonObject?, hasTrack: Boolean): FormySource =
        when {
            stored != null -> FormySource.Imported(AtJson.decodeOrNull(ActivitySourceRecord.serializer(), stored)?.sha256)
            hasTrack -> FormySource.Recorded
            else -> FormySource.Manual
        }
}

/**
 * The `syncFormy` operation: on each attempt reads the setting, the activity's repo copy and the for-my record at its rkey from the PDS,
 * then writes the projection or deletes our record. It never touches a for-my record another app wrote.
 */
@SingleIn(SessionScope::class)
@ContributesIntoMap(SessionScope::class)
@StringKey(FormySync.KIND)
@Inject
class FormySync(db: AppDatabase, private val clients: SessionClients, tracks: ActivityTrackStore, clock: Clock, logger: Logger) :
    OutboxOperation {
    override val kind = KIND
    override val changeKind = RejectedChange.Kind.Activity

    private val log = logger.withTag("FormySync")
    private val payloads = OutboxPayloads(db, clients.did.value, clock, KIND, FormySyncPayload.serializer())
    private val reads = FormyReads(clients, tracks)

    override suspend fun apply(row: OutboxEntity) {
        val payload = payloads.of(row)
        val rkey = payload.rkey
        val uri = AtUri.of(clients.did, Nsid.FEED_ACTIVITY, rkey)
        val sharing = SharePrefsRepository.storedOn(clients)
        val existing = clients.readOwn(Nsid.FORMY_ACTIVITY, rkey, null)
        val current = reads.formy(existing)
        // Another app's record (or one we can't read as ours): never ours to change.
        if (existing != null && !reads.isOurs(current)) return
        if (!sharing && existing == null) return
        val record =
            if (sharing) clients.readOwn(Nsid.FEED_ACTIVITY, rkey, null)?.let { AtJson.decodeOrNull(ActivityRecord.serializer(), it) }
            else null
        val wanted =
            if (record == null || isMember(rkey, payload.combined)) null else reads.projection(uri, record, reads.source(uri, record))
        when {
            wanted == null && existing != null -> clients.deleteOwn(Nsid.FORMY_ACTIVITY, rkey, null)
            wanted != null && wanted != current -> clients.writeOwn(Nsid.FORMY_ACTIVITY, rkey, encode(wanted), null)
            else -> log.d { "for-my record of $rkey already as it should be" }
        }
    }

    /** Whether the combined activity [combined] (in any place) still lists the activity at [rkey] as a member. */
    private suspend fun isMember(rkey: String, combined: String?): Boolean {
        val combinedRkey = combined?.let(::AtUri)?.rkey ?: return false
        val places = if (clients.canUseSpaces) Visibility.all.map(clients::placeOf) else listOf(null)
        return places.any { place ->
            clients
                .readOwn(Nsid.FEED_ACTIVITY, combinedRkey, place)
                ?.let { AtJson.decodeOrNull(ActivityRecord.serializer(), it) }
                ?.combined
                ?.members
                .orEmpty()
                .any { it.rkey == rkey }
        }
    }

    companion object {
        const val KIND = "syncFormy"
    }
}

/**
 * The `formyBulk` operation: turning the setting on writes a for-my record for every Public activity that qualifies, and turning it off
 * deletes every one of ours, in `applyWrites` batches. It decides from the stored setting and what the repo holds on each attempt, so an
 * attempt that stops partway is finished by the next, and other apps' records are never touched.
 */
@SingleIn(SessionScope::class)
@ContributesIntoMap(SessionScope::class)
@StringKey(FormyBulk.KIND)
@Inject
class FormyBulk(private val clients: SessionClients, tracks: ActivityTrackStore) : OutboxOperation {
    override val kind = KIND
    override val changeKind = RejectedChange.Kind.Settings

    private val reads = FormyReads(clients, tracks)

    override suspend fun apply(row: OutboxEntity) {
        val formy = clients.listOwn(Nsid.FORMY_ACTIVITY, null)
        val ours = formy.filterValues { reads.isOurs(reads.formy(it)) }
        val wanted = if (SharePrefsRepository.storedOn(clients)) wanted(formy.keys - ours.keys) else emptyMap()
        val writes = buildList {
            for ((rkey, record) in wanted) {
                val current = reads.formy(ours[rkey])
                if (record == current) continue
                val value = encode(record)
                add(
                    if (rkey in ours) ApplyWrites.update(Nsid.FORMY_ACTIVITY, rkey, value)
                    else ApplyWrites.create(Nsid.FORMY_ACTIVITY, rkey, value),
                )
            }
            for (rkey in ours.keys - wanted.keys) add(ApplyWrites.delete(Nsid.FORMY_ACTIVITY, rkey))
        }
        for (batch in writes.chunked(ApplyWrites.MAX_WRITES)) {
            clients.pds.procedure(ApplyWrites.method, ApplyWrites.Input(clients.did, batch))
        }
    }

    /**
     * The for-my record each Public activity should have, by rkey, newest first: not a recording or a combined activity's member, and not
     * at a rkey another app's record holds ([foreign]).
     */
    private suspend fun wanted(foreign: Set<String>): Map<String, FormyActivityRecord> {
        val activities =
            clients.listOwn(Nsid.FEED_ACTIVITY, null).mapNotNull { (rkey, value) ->
                AtJson.decodeOrNull(ActivityRecord.serializer(), value)?.let { rkey to it }
            }
        val members = activities.flatMap { (_, r) -> r.combined?.members.orEmpty().mapNotNull { it.rkey } }.toSet()
        val sources = clients.listOwn(Nsid.FEED_ACTIVITY_SOURCE, clients.selfSpace)
        return activities
            .filter { (rkey, _) -> rkey !in members && rkey !in foreign }
            .sortedByDescending { (rkey, _) -> rkey }
            .mapNotNull { (rkey, record) ->
                val uri = AtUri.of(clients.did, Nsid.FEED_ACTIVITY, rkey)
                val source = reads.sourceOf(sources[rkey], hasTrack = record.polyline != null)
                reads.projection(uri, record, source)?.let { rkey to it }
            }
            .toMap()
    }

    companion object {
        const val KIND = "formyBulk"
    }
}

/** [value] as a for-my record, or null when it doesn't decode (another app's, which we leave alone). */
internal fun formyRecordOf(value: JsonObject?): FormyActivityRecord? = value?.let {
    AtJson.decodeOrNull(FormyActivityRecord.serializer(), it)
}

/** Whether [record] is one this app wrote: its `createdWith` names our client (both absent in a local stack without one). */
internal fun SessionClients.isOurFormy(record: FormyActivityRecord?): Boolean =
    record != null && record.createdWith?.clientId == formyClientId

private fun encode(record: FormyActivityRecord): JsonObject =
    AtJson.encodeToJsonElement(FormyActivityRecord.serializer(), record).jsonObject

/** One of our activities is already at [rkey], where another app's shared record was being brought in (feed/formy-adoption). */
class AlreadyBroughtInException(val rkey: String) : IllegalStateException("An activity is already at $rkey")
