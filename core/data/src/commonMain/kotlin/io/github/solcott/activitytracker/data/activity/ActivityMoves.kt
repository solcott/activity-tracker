package io.github.solcott.activitytracker.data.activity

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.db.OutboxHold
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.DetailsView
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

/**
 * What a queued visibility change is to do (feed/activity-visibility, feed/detail-visibility): move [uri] to [to]. The activity the athlete
 * changed carries each category's tier ([tiers]) and, when the edit changed it, its [gear]; a recording or member that moves with it has
 * neither and keeps its categories, capped at [to]. Without [widenCoreCharts] the athlete wasn't asked whether an activity from before
 * categories may show its core charts more widely ([ActivityManager.coreChartsWiden], offline): a move that would widen them leaves them
 * where they are.
 */
@Serializable
internal data class MovePayload(
    val uri: String,
    val to: String,
    val tiers: Map<String, String>? = null,
    val gear: List<String>? = null,
    val widenCoreCharts: Boolean = true,
)

/** A visibility change still queued: the activity is shown at [to], each category at [tiers] (null for one that moves with another). */
data class PendingMove(val to: String, val tiers: Map<String, String>?)

/**
 * Changes who may see the athlete's activities (feed/activity-visibility, feed/detail-visibility), through the outbox (data/outbox).
 * [queue] checks what the session can do, queues the move and shows it at once; the outbox applies it ([apply]) when the PDS can be
 * reached, reading every place and saving the new layout in two phases ([ActivityPlaces.save]): every write before a removal, so a field is
 * always stored somewhere and never wider than chosen. An attempt that stops partway is applied again from what the places hold then, which
 * finishes it, on this device, without the athlete saving again.
 */
@SingleIn(SessionScope::class)
@Inject
class ActivityMoves(
    private val db: AppDatabase,
    private val clients: SessionClients,
    private val places: ActivityPlaces,
    private val zones: ActivityZonesStore,
    private val feed: FeedRepository,
    private val clock: Clock,
) : OutboxOperation {
    override val kind = KIND
    override val changeKind = RejectedChange.Kind.Visibility

    /** The athlete's visibility changes still queued, by activity: what their own views show until each is sent. */
    val pending: Flow<Map<AtUri, PendingMove>> =
        db.outbox().operations(clients.did.value, KIND).map { rows ->
            rows
                .mapNotNull { row -> row.payload?.let { AtJson.decodeFromString(MovePayload.serializer(), it) } }
                .associate { AtUri(it.uri) to PendingMove(it.to, it.tiers) }
        }

    /**
     * Queues moving [activity] to [choice], with [gear] in place of its gear when given, and its recordings and combined members with it,
     * keeping their categories. Refuses, queueing nothing, what the session can't write: a non-public visibility without spaces, a narrower
     * category without details, zones it would have to hide without the grant. The athlete's views show the change at once.
     */
    suspend fun queue(activity: ActivityView, choice: VisibilityChoice, gear: List<AtUri>? = null, widenCoreCharts: Boolean = true) {
        val capped = choice.capped()
        val to = Visibility.known(capped.activity)
        val full = activity.effectiveRecord().withGear(gear)
        clients.requireSpacesFor(to)
        clients.requireDetailsGrant(full, capped.tiers, to)
        if (clients.placeOf(zonesTier(capped.tiers)) != null && !clients.canWriteToSpaces(Nsid.FEED_ACTIVITY_ZONES)) {
            throw scopeMissing("Sign in again to hide your zones")
        }
        val followers = (activity.recordings.orEmpty().map { it.uri } + activity.record.combined?.members.orEmpty()).distinct()
        enqueue(MovePayload(activity.uri.value, to, capped.tiers, gear?.map { it.value }, widenCoreCharts), label = activity.record.title)
        for (uri in followers - activity.uri) enqueue(MovePayload(uri.value, to), label = activity.record.title)

        val desired = Shares.of(to, capped.tiers)
        val saved = Visibility.all.associateWith { desired[it].records(full, null, activity.uri) }
        val record = saved[to]?.activity
        val details = Visibility.all.mapNotNull { tier -> saved[tier]?.details?.let { DetailsView(tier, it) } }.ifEmpty { null }
        if (record != null) feed.rewrites.set(activity.uri, record)
        for (uri in followers + activity.uri) feed.rewrites.setVisibility(uri, to)
        feed.updateCached(activity.uri) { view -> view.copy(visibility = to, record = record ?: view.record, details = details) }
        for (uri in followers) feed.updateCached(uri) { it.copy(visibility = to) }
    }

    /**
     * Queues moving [uri] to [to] as a recording or member moves with the activity it belongs to: keeping its categories, capped at [to]
     * (combining an activity into one at another visibility).
     */
    internal suspend fun queueFollow(uri: AtUri, to: String, label: String?) {
        clients.requireSpacesFor(to)
        enqueue(MovePayload(uri.value, Visibility.known(to)), label)
        feed.rewrites.setVisibility(uri, Visibility.known(to))
        feed.updateCached(uri) { it.copy(visibility = Visibility.known(to)) }
    }

    private suspend fun enqueue(payload: MovePayload, label: String?) = db.queueMove(clients.did.value, payload, label, clock)

    override suspend fun apply(row: OutboxEntity) {
        val payload = AtJson.decodeFromString(MovePayload.serializer(), requireNotNull(row.payload))
        val uri = AtUri(payload.uri)
        val to = payload.to
        val stored = places.read(uri)
        // Nowhere at all: deleted since, so there's nothing to move.
        val from = stored.recordTiers.lastOrNull() ?: return
        val (summary, channels) = stored.narrowestTiers()
        fun capped(tiers: Map<String, String>) = DetailCategory.tiers(to, tiers)
        // Core charts go with the activity, unless that widens them and the athlete wasn't asked (offline): then they stay.
        val keepsCore = !payload.widenCoreCharts && !stored.isSplit && Visibility.rank(to) < Visibility.rank(stored.coreTier ?: to)
        val desired =
            payload.tiers?.let { Shares.of(to, it, it, if (keepsCore) requireNotNull(stored.coreTier) else to) }
                ?: Shares.of(to, capped(summary), capped(channels), Visibility.narrower(stored.coreTier ?: to, to))
        val before = zonesTier(DetailCategory.tiers(from, summary + channels))
        val after = zonesTier(payload.tiers ?: capped(summary + channels))
        // Zones first: a session that can't move them stops here, before the charts are narrower than their zones.
        if (before != after) zones.move(uri, after)
        places.save(stored, desired, stored.full?.withGear(payload.gear?.map(::AtUri)))
    }

    /** The gear the last queued move of [uri] gives it, or null when no queued move changes its gear. */
    suspend fun queuedGear(uri: AtUri): List<AtUri>? =
        db.outbox()
            .pendingHeld(clients.did.value, OutboxHold.of(Nsid.FEED_ACTIVITY, requireNotNull(uri.rkey)))
            .filter { it.operation == KIND }
            .mapNotNull { row -> row.payload?.let { AtJson.decodeFromString(MovePayload.serializer(), it) } }
            .lastOrNull { it.uri == uri.value && it.gear != null }
            ?.gear
            ?.map(::AtUri)

    /** Whether a visibility change of [uri] is still waiting to upload: true from [queue] until its last write is sent. */
    fun waiting(uri: AtUri): Flow<Boolean> = pending.map { uri in it }.distinctUntilChanged()

    override suspend fun discarded(row: OutboxEntity): List<AtUri> {
        val uri = AtUri(AtJson.decodeFromString(MovePayload.serializer(), requireNotNull(row.payload)).uri)
        feed.rewrites.forget(uri)
        return listOf(uri)
    }

    companion object {
        const val KIND = "moveActivity"
    }
}

/** Queues [payload] as a [ActivityMoves.KIND] operation of [did]'s, named [label] in the upload queue. */
internal suspend fun AppDatabase.queueMove(did: String, payload: MovePayload, label: String?, clock: Clock) {
    outbox()
        .insert(
            OutboxEntity(
                did = did,
                operation = ActivityMoves.KIND,
                collection = Nsid.FEED_ACTIVITY,
                rkey = requireNotNull(AtUri(payload.uri).rkey),
                recordJson = null,
                payload = AtJson.encodeToString(MovePayload.serializer(), payload),
                createdAt = clock.now().toEpochMilliseconds(),
                label = label,
            ),
        )
}

/**
 * Queues the repair of [stored], which an interrupted move left split or in two places, as a move to its narrowest record's place that
 * keeps each category at the narrowest place it's in ([StoredActivity.narrowestShares]): never wider than anything is now. Skipped while an
 * operation or write of the activity is queued, which will leave it as the athlete wants.
 */
internal suspend fun AppDatabase.queueRepair(did: String, stored: StoredActivity, clock: Clock) {
    val rkey = requireNotNull(stored.uri.rkey)
    if (outbox().pendingHeld(did, OutboxHold.of(Nsid.FEED_ACTIVITY, rkey)).isNotEmpty()) return
    val to = stored.recordTiers.lastOrNull() ?: return
    queueMove(did, MovePayload(stored.uri.value, to), stored.full?.title, clock)
}

/** This record with [gear] in place of its own, or as it is when [gear] is null. */
internal fun ActivityRecord.withGear(gear: List<AtUri>?): ActivityRecord =
    if (gear == null) this else copy(gear = gear.distinct().take(ActivityRecord.MAX_GEAR).ifEmpty { null })

/**
 * Refuses a session whose grant doesn't cover `feed.activityDetails` when [record] has a summary field in a category [tiers] puts narrower
 * than the activity's [tier]: only summary fields go in details records, so a narrower category it has none of (an unset Gear) needs none.
 */
internal fun SessionClients.requireDetailsGrant(record: ActivityRecord, tiers: Map<String, String>, tier: String) {
    val held = DetailCategory.SUMMARY_FIELDS.filter { it.isSet(record) }.map { it.category }.toSet()
    if (tiers.filterKeys { it in held }.values.any { it != tier }) requireSpacesFor(Visibility.SELF, Nsid.FEED_ACTIVITY_DETAILS)
}
