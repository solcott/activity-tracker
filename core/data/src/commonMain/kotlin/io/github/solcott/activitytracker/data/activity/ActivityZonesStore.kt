package io.github.solcott.activitytracker.data.activity

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.profile.AthleteSpaces
import io.github.solcott.activitytracker.data.profile.TrainingNarrowing
import io.github.solcott.activitytracker.data.profile.ownTrainingVisibility
import io.github.solcott.activitytracker.data.profile.queuedTrainingVisibility
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityZonesRecord
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.TrainingLoad
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.ZoneSnapshot
import io.github.solcott.activitytracker.lexicon.app.isEmpty
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.lexicon.app.narrower
import io.github.solcott.activitytracker.lexicon.app.rank
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import kotlin.time.Clock
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/** Where an activity's zones go: the narrowest of its heart rate visibility, its power visibility and the athlete's training's. */
object ZonesPlacement {
    /**
     * The visibility for zones of an activity whose heart rate and power are at most at [charts] (the narrower of the two, [zonesTier])
     * when training is at [training]. Without training details (null), zones can't be placed wider than [current], where they are now, or
     * Only me for new ones.
     */
    fun target(charts: String, training: String?, current: String? = null): String =
        Visibility.narrower(Visibility.known(charts), Visibility.known(training ?: current ?: Visibility.SELF))
}

/**
 * The signed-in athlete's `feed.activityZones` records. Zone bounds reveal thresholds, so each is stored at [ZonesPlacement.target] of its
 * activity's heart rate and power tiers and the athlete's training, read fresh for every write. Every write that could leave zones too wide
 * fails toward narrower: narrowing training moves zones first ([narrowTo]), and a sweep once a session ([sweepOnce]) moves any another
 * device left wide and drops copies an interrupted move left behind. All of it runs under one lock, so two moves never race on a record.
 */
@SingleIn(SessionScope::class)
@ContributesBinding(SessionScope::class)
@Inject
@Suppress("TooManyFunctions") // Placement, moves, the backfill and the sweep share the lock and the listing.
class ActivityZonesStore(
    private val db: AppDatabase,
    private val writer: OutboxWriter,
    private val clients: SessionClients,
    private val clock: Clock,
    logger: Logger,
) : TrainingNarrowing {
    private val log = logger.withTag("ActivityZonesStore")
    private val mutex = Mutex()
    private var swept = false

    /** The training's visibility read once for a batch of puts ([withTrainingReadOnce]); null outside one. */
    private var batchTraining: Result<String?>? = null

    /**
     * Runs [block] with the training's visibility read once for every [put] in it, rather than once per put: a logbook import queues
     * hundreds. Outside a batch each put reads it fresh.
     */
    suspend fun <T> withTrainingReadOnce(block: suspend () -> T): T {
        batchTraining = runSuspendCatching { training() }
        try {
            return block()
        } finally {
            batchTraining = null
        }
    }

    /**
     * Queues [activity]'s zones and [trainingLoad] at the place for heart rate and power at most at [charts] and the training as saved now:
     * a record with only the training load when there are no zones. Doesn't drain the outbox. When the training can't be read (offline),
     * they go to Only me; when the session can't write zones to the space they need, they're dropped rather than published wider.
     */
    suspend fun put(activity: AtUri, charts: String, heartRate: ZoneSnapshot?, power: ZoneSnapshot?, trainingLoad: TrainingLoad? = null) {
        val load = trainingLoad?.takeUnless { it.isEmpty }
        if (heartRate == null && power == null && load == null) return
        val training = (batchTraining ?: runSuspendCatching { training() }).getOrElse { Visibility.SELF }
        val target = ZonesPlacement.target(charts, training)
        if (!canWrite(target)) {
            log.w { "Dropping the zones of $activity: this session can't write them to the $target space" }
            return
        }
        val record =
            ActivityZonesRecord(activity, createdAt = clock.now(), heartRateZones = heartRate, powerZones = power, trainingLoad = load)
        writer.put(Nsid.FEED_ACTIVITY_ZONES, requireNotNull(activity.rkey), ActivityZonesRecord.serializer(), record, space = place(target))
    }

    /**
     * Moves [activity]'s zones, now, to the place for heart rate and power at most at [charts] and the training as saved now: wider only up
     * to the training, never wider than they are without training details. Copies left elsewhere by an earlier interrupted move go too.
     * Throws, moving nothing, when the session can't write zones to that place, rather than leaving them wider than the charts.
     */
    suspend fun move(activity: AtUri, charts: String) = mutex.withLock {
        val rkey = requireNotNull(activity.rkey)
        // Every place and the training are independent reads.
        val (copies, training) =
            coroutineScope {
                val reads = PLACES.map { at -> async { clients.readOwn(Nsid.FEED_ACTIVITY_ZONES, rkey, place(at))?.let { at to it } } }
                val training = async { training() }
                reads.awaitAll().filterNotNull() to training.await()
            }
        val (narrowest, record) = copies.maxByOrNull { (at, _) -> Visibility.rank(at) } ?: return@withLock
        val target = ZonesPlacement.target(charts, training, current = narrowest)
        requireCanWrite(target)
        if (copies.none { it.first == target }) clients.writeOwn(Nsid.FEED_ACTIVITY_ZONES, rkey, record, place(target))
        for ((at, _) in copies) if (at != target) clients.deleteOwn(Nsid.FEED_ACTIVITY_ZONES, rkey, place(at))
    }

    /** Queues removing [activity]'s zones from every place they could be. Doesn't drain the outbox. */
    suspend fun delete(activity: AtUri) {
        val rkey = requireNotNull(activity.rkey)
        writer.delete(Nsid.FEED_ACTIVITY_ZONES, rkey)
        if (clients.canUseSpaces) AthleteSpaces.TIERS.forEach { writer.delete(Nsid.FEED_ACTIVITY_ZONES, rkey, clients.tiers.uri(it)) }
    }

    /**
     * As a queued profile save is about to store training at [visibility] (it runs in the outbox, [queuedBefore] being its row): every
     * zones record stored wider moves down to it now, written where it goes before it's deleted where it was. Throws
     * [PendingWritesException], moving nothing, while a zones write or activity move queued before the save is still unsent (refused, or
     * held), since it could still place zones at the old tier; the save is then refused, so the training keeps its old visibility. Records
     * with a write queued after the save are skipped: they're placed by the queued training ([training]). Running it again moves only
     * what's still too wide.
     */
    override suspend fun narrowTo(visibility: String, queuedBefore: Long) = mutex.withLock {
        val tier = Visibility.known(visibility)
        val queued = queuedRows()
        val before = queued.count { it.id < queuedBefore }
        if (before > 0) throw PendingWritesException(before)
        val skipped = queued.mapTo(mutableSetOf()) { it.rkey }
        for (at in PLACES.filter { Visibility.rank(it) < Visibility.rank(tier) }) {
            for ((rkey, record) in list(Nsid.FEED_ACTIVITY_ZONES, at)) {
                if (rkey in skipped) continue
                requireCanWrite(tier)
                if (clients.readOwn(Nsid.FEED_ACTIVITY_ZONES, rkey, place(tier)) == null) {
                    clients.writeOwn(Nsid.FEED_ACTIVITY_ZONES, rkey, record, place(tier))
                }
                clients.deleteOwn(Nsid.FEED_ACTIVITY_ZONES, rkey, place(at))
            }
        }
    }

    /**
     * Once a session, moves any zones stored wider than their heart rate and power tiers and the training as saved now allow (another
     * device may have published at an old training tier), and drops copies an interrupted move left in a second place. Never widens. Best
     * effort: a failure is logged and left for the next session, and the moves it queued drain with the outbox.
     */
    suspend fun sweepOnce() {
        if (swept || !clients.canUseSpaces) return
        runSuspendCatching { mutex.withLock { if (!swept) sweep().also { swept = true } } }
            .onFailure { e -> log.w(e) { "Couldn't sweep the athlete's zones" } }
    }

    private suspend fun sweep() {
        val training = training()
        val zones = PLACES.associateWith { list(Nsid.FEED_ACTIVITY_ZONES, it) }
        val charts = chartsTiers()
        val queued = queuedRkeys()
        for (rkey in zones.values.flatMap { it.keys }.toSet() - queued) {
            val copies = PLACES.filter { rkey in zones.getValue(it) }
            val narrowest = copies.last()
            // Never wider than the narrowest copy: the sweep only narrows.
            val target = Visibility.narrower(ZonesPlacement.target(charts[rkey] ?: narrowest, training), narrowest)
            if (!canWrite(target)) continue
            if (target !in copies)
                writer.put(
                    Nsid.FEED_ACTIVITY_ZONES,
                    rkey,
                    JsonObject.serializer(),
                    zones.getValue(narrowest).getValue(rkey),
                    space = place(target),
                )
            for (at in copies) if (at != target) writer.delete(Nsid.FEED_ACTIVITY_ZONES, rkey, place(at))
        }
    }

    /**
     * By activity rkey, the narrower of where its heart rate and its power are stored: the narrowest streams record whose channels hold
     * either, or details record whose fields do. Data held in two places mid-move counts at the narrower. An activity from before detail
     * categories has one streams record, which so stands for both, as do streams holding neither. One with no streams or details is absent.
     */
    private suspend fun chartsTiers(): Map<String, String> {
        val charts = mutableMapOf<String, String>()
        val anyStreams = mutableMapOf<String, String>()
        for (at in PLACES) {
            for ((rkey, record) in list(Nsid.FEED_ACTIVITY_STREAMS, at)) {
                anyStreams[rkey] = at
                val channels = record["channels"]?.let { runCatching { it.jsonArray.map { c -> c.jsonPrimitive.content } }.getOrNull() }
                if (channels.orEmpty().any { DetailCategory.ofChannel(it) in ZONE_CATEGORIES }) charts[rkey] = at
            }
            if (at == Visibility.PUBLIC || !clients.canWriteToSpaces(Nsid.FEED_ACTIVITY_DETAILS)) continue
            for ((rkey, record) in list(Nsid.FEED_ACTIVITY_DETAILS, at)) {
                val details = AtJson.decodeOrNull(ActivityDetailsRecord.serializer(), record) ?: continue
                if (DetailCategory.SUMMARY_FIELDS.any { it.category in ZONE_CATEGORIES && it.inDetails(details) }) charts[rkey] = at
            }
        }
        // Streams with neither (an old activity's one record, say) stand for both, as they did before categories.
        return anyStreams + charts
    }

    /** Rkeys with a zones write queued, or a move of their activity, which moves its zones itself. */
    private suspend fun queuedRkeys(): Set<String> = queuedRows().mapTo(mutableSetOf()) { it.rkey }

    private suspend fun queuedRows() =
        db.outbox().pending(clients.did.value).filter { it.collection == Nsid.FEED_ACTIVITY_ZONES || it.operation == ActivityMoves.KIND }

    /**
     * The training's visibility as saved now, or as a queued profile save will leave it when that's narrower: zones placed before the save
     * is sent go no wider than either.
     */
    private suspend fun training(): String? {
        val saved = clients.ownTrainingVisibility()
        val queued = db.queuedTrainingVisibility(clients.did.value, clock) ?: return saved
        return if (saved == null) queued else Visibility.narrower(saved, queued)
    }

    /** The athlete's own [collection] records at [at], by rkey. A tier space that doesn't exist yet holds none. */
    private suspend fun list(collection: String, at: String): Map<String, JsonObject> = clients.listOwn(collection, place(at))

    private fun place(visibility: String): SpaceUri? = clients.placeOf(visibility)

    private fun canWrite(visibility: String) = place(visibility) == null || clients.canWriteToSpaces(Nsid.FEED_ACTIVITY_ZONES)

    /** Refuses, as the PDS would, a session that can't write zones at [visibility]: one whose grant predates their space record. */
    internal fun requireCanWrite(visibility: String) {
        if (!canWrite(visibility)) throw scopeMissing(ZONES_SCOPE_MESSAGE)
    }

    private companion object {
        /** Widest first, so the last copy of a record is its narrowest. */
        val PLACES = listOf(Visibility.PUBLIC) + AthleteSpaces.TIERS

        /** The categories zones reveal: heart rate zones and power zones. */
        val ZONE_CATEGORIES = setOf(DetailCategory.HEART_RATE, DetailCategory.POWER)
        const val ZONES_SCOPE_MESSAGE = "Sign in again to hide your zones"
    }
}

/** Some of the athlete's [pending] writes haven't been sent yet (offline, or the PDS refused them for now); retrying later sends them. */
class PendingWritesException(val pending: Int) : Exception("$pending writes are still waiting to be sent")
