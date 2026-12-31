package io.github.solcott.activitytracker.data.activity

import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.StringKey
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.CardPreviewData.withSets
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.db.OutboxHold
import io.github.solcott.activitytracker.data.db.UploadItemEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feedstate.FeedState
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.CragPick
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.DetailsView
import io.github.solcott.activitytracker.lexicon.app.GetActivityStreams
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.Tick
import io.github.solcott.activitytracker.lexicon.app.VenuePick
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.WorkoutSet
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.lexicon.app.mergeStreams
import io.github.solcott.activitytracker.lexicon.app.narrower
import io.github.solcott.activitytracker.lexicon.app.rank
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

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
    /** The crag pick the edit chose (sites/crags), a Map category field; null when it didn't change it. */
    val crag: CragChange? = null,
    /** The ticks the edit chose (climbing/route-ticks), a Ticks category field; null when it didn't change them. */
    val ticks: TicksChange? = null,
    /** The venue pick the edit chose (sites/venues), a Map category field; null when it didn't change it. */
    val venue: VenueChange? = null,
    /** The sets the edit left (feed/set-editor), a Sets category channel with its summaries; null when it didn't change them. */
    val sets: SetsChange? = null,
    /**
     * The figures the edit changed on a manual entry (record/manual-entry), or typed into a recording when it [corrects] one
     * (feed/figure-corrections), each in its own category; null when it changed none.
     */
    val figures: FiguresChange? = null,
    val corrects: Boolean = false,
    /** Set by the first attempt at sending a corrected distance, for one after it was cut short. */
    val rescale: RescalePlan? = null,
    /** Set by the first attempt at sending corrected lengths, for the same reason. */
    val swim: SwimPlan? = null,
    /**
     * With [figures], the entry as the edit leaves it, for the athlete's own week until it's sent ([AthleteWeek]); never written itself,
     * though a rewrite of the record queued behind a correction takes the corrected figures from it.
     */
    val edited: EditedEntry? = null,
    /** Set on a new activity's [ticks] queued to wait for a route ([queueNewTicks]), which stay behind the athlete's later changes. */
    val newTicks: Boolean = false,
)

/** A crag pick as a move carries it: the crag's [site] URI, or null for None. */
@Serializable data class CragChange(val site: String?)

/** A venue pick as a move carries it (sites/venues): the venue's [site] URI, or null for None. Never a location: only the pick. */
@Serializable data class VenueChange(val site: String?)

/**
 * An activity's ticks as a move carries them, in the order climbed (climbing/route-ticks); empty for none. A tick of a route the athlete
 * added in the same edit names it with a blank CID ([PENDING_ROUTE_CID]), filled in from their repo when the move is sent, after the
 * route's own write.
 */
@Serializable
data class TicksChange(
    val ticks: List<Tick>,
    /**
     * Each tick's route as the edit showed it, by URI, so the athlete's own views show the ticks at once; never queued, since only the
     * views need it and the AppView serves the routes once it catches up.
     */
    @Transient val routes: Map<String, RouteViewBasic> = emptyMap(),
) {
    companion object {
        /** The CID a tick names its route by until the route's own write is sent. */
        val PENDING_ROUTE_CID = Cid("")
    }
}

/**
 * [ticks] with each blank route CID read from the athlete's repo, where the route the tick names was written first. Throws while one is
 * missing there and its write is still in [db]'s outbox, so the move waits for it rather than writing a tick no one can resolve; a tick
 * whose route is neither there nor queued (the athlete discarded its refused write) is dropped, so the move can still be sent.
 */
internal suspend fun SessionClients.withRouteCids(ticks: List<Tick>, db: AppDatabase): List<Tick> = ticks.mapNotNull { tick ->
    if (tick.route.cid != TicksChange.PENDING_ROUTE_CID) return@mapNotNull tick
    val rkey = requireNotNull(tick.route.uri.rkey)
    val cid = readOwnRepoRecord(Nsid.FEED_ROUTE, rkey)?.cid
    if (cid == null && db.outbox().pending(did.value, rkey).any { it.collection == Nsid.FEED_ROUTE })
        throw WaitsForWriteException("the route ${tick.route.uri} isn't in the repo yet")
    cid?.let { tick.copy(route = tick.route.copy(cid = it)) }
}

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
@ContributesIntoMap(SessionScope::class)
@StringKey(ActivityMoves.KIND)
@Inject
// What a move reads and writes, and the for-my record it syncs after (feed/formy-mirror); a function per part of a move.
@Suppress("LongParameterList", "TooManyFunctions")
class ActivityMoves(
    private val db: AppDatabase,
    private val clients: SessionClients,
    private val places: ActivityPlaces,
    private val zones: ActivityZonesStore,
    private val sources: ActivitySourceStore,
    private val tracks: ActivityTrackStore,
    private val feed: FeedState,
    private val clock: Clock,
    private val formy: FormyMirror,
) : OutboxOperation {
    override val kind = KIND
    override val changeKind = RejectedChange.Kind.Visibility

    private val payloads: OutboxPayloads<MovePayload> = db.movePayloads(clients.did.value, clock)

    /** The athlete's visibility changes still queued, by activity: what their own views show until each is sent. */
    val pending: Flow<Map<AtUri, PendingMove>> =
        payloads.pending.map { moves -> moves.associate { AtUri(it.uri) to PendingMove(it.to, it.tiers) } }

    /**
     * Queues moving [activity] to [choice], with the edit's other [changes], and its recordings and combined members with it, keeping their
     * categories. Refuses, queueing nothing, what the session can't write: a non-public visibility without spaces, a narrower category
     * without details, zones it would have to hide without the grant. The athlete's views show the change at once.
     */
    @Suppress("CyclomaticComplexMethod") // One optional change per field the edit places.
    suspend fun queue(
        activity: ActivityView,
        choice: VisibilityChoice,
        changes: ActivityChanges = ActivityChanges(),
        widenCoreCharts: Boolean = true,
    ) {
        val figures = changes.figures
        val recording = changes.recording
        val capped = choice.capped()
        val to = Visibility.known(capped.activity)
        // One save may have rewritten the record just before (its text, say): [activity] is as it was then, and what's shown mustn't be.
        val current = feed.rewrites.current(activity.uri) ?: activity.record
        val shown = activity.copy(record = current).effectiveRecord()
        // An edit still waiting may have put figures where [activity]'s details don't have them yet.
        val queued = heldMoves(activity.uri)
        val changed = listOfNotNull(queued.figures(), figures).reduceOrNull(FiguresChange::then)
        val corrects = recording != null || queued.any { it.corrects }
        // The form asked which figures can be typed as it opened, and it's asked again of what's stored when this is sent.
        val corrected = changed?.takeIf { corrects }?.let { shown.corrected(it, hasTrack = false, recording?.streams?.data) }
        val full =
            (corrected?.record ?: shown.withFigures(changed))
                .withGear(changes.gear)
                .withCrag(changes.crag)
                .withTicks(changes.ticks)
                .withVenue(changes.venue)
                .withSetsChange(changes.sets)
        requireCanWrite(full, capped.tiers, to)
        // An athlete shown no ticks chose no tier for them: ones still waiting for a route, or that [activity] is too old to have, keep
        // the tier they were saved with.
        val showedTicks = changes.ticks != null || full.ticks != null || activity.ticks != null
        val tiers = if (showedTicks) capped.tiers else capped.tiers - DetailCategory.TICKS
        val followers = (activity.recordings.orEmpty().map { it.uri } + activity.record.combined?.members.orEmpty()).distinct()
        enqueue(
            MovePayload(
                activity.uri.value,
                to,
                tiers,
                changes.gear?.map { it.value },
                widenCoreCharts,
                changes.crag,
                changes.ticks,
                changes.venue,
                changes.sets,
                figures,
                corrects = figures != null && recording != null,
                edited = figures?.let { EditedEntry(full, activity.combinedInto) },
            ),
            label = current.title,
        )
        for (uri in followers - activity.uri) enqueue(MovePayload(uri.value, to), label = current.title)
        // After each move, its for-my record follows (feed/formy-mirror): written once Public, never left once narrower.
        formy.queueSync(activity.uri, current.title, combined = activity.combinedInto)
        for (uri in followers - activity.uri) formy.queueSync(uri, current.title, combined = activity.uri)

        val desired = Shares.of(to, capped.tiers)
        val saved = Visibility.all.associateWith { desired[it].records(full, null, activity.uri) }
        val record = saved[to]?.activity
        val details = Visibility.all.mapNotNull { tier -> saved[tier]?.details?.let { DetailsView(tier, record = it) } }.ifEmpty { null }
        if (record != null) feed.rewrites.set(activity.uri, record)
        feed.rewrites.setDetails(activity.uri, details, started = figures != null)
        val shownTicks = changes.ticks?.let { shownTicks(activity, it) }
        if (shownTicks != null) feed.rewrites.setTicks(activity.uri, shownTicks)
        for (uri in followers + activity.uri) feed.rewrites.setVisibility(uri, to)
        feed.updateCached(activity.uri) { view ->
            val moved = view.copy(visibility = to, record = record ?: view.record, details = details)
            shownTicks?.let { moved.copy(ticks = it.views.ifEmpty { null }, tickSummary = it.summary.takeIf { s -> s.count > 0 }) } ?: moved
        }
        for (uri in followers) feed.updateCached(uri) { it.copy(visibility = to) }
        val read = recording?.streams
        val charts = corrected?.takeIf { it.changesCharts }?.data?.let { read?.copy(data = it) }
        showCharts(activity, changes.sets, charts, to, capped.tiers)
    }

    /**
     * Shows [activity]'s charts as an edit leaves them: with its [sets] changed, its figures' corrected [charts], both, or as they were.
     */
    private fun showCharts(
        activity: ActivityView,
        sets: SetsChange?,
        charts: GetActivityStreams.Output?,
        to: String,
        tiers: Map<String, String>,
    ) {
        if (sets != null) showSets(activity, if (charts == null) sets else sets.copy(shown = charts), to, tiers)
        else if (charts != null) showStreams(activity.uri, charts, charts.data, to, tiers)
    }

    /** Refuses a session that can't write [record] at [to] with each category at [tiers]. */
    private fun requireCanWrite(record: ActivityRecord, tiers: Map<String, String>, to: String) {
        clients.requireSpacesFor(to)
        clients.requireDetailsGrant(record, tiers, to)
        zones.requireCanWrite(zonesTier(tiers))
    }

    /** Shows [activity]'s charts with the sets [change] leaves it until the AppView serves them, each category at [tiers]. */
    private fun showSets(activity: ActivityView, change: SetsChange, to: String, tiers: Map<String, String>) {
        // Without the streams, all this knows is the sets: they go into what the page already shows from an earlier edit, or wait for the
        // AppView, rather than hide the recording's other charts.
        if (!change.streamsRead && !feed.localStreams.holds(activity.uri)) return
        val shown = if (change.streamsRead) change.shown else feed.localStreams.held(activity.uri)
        showStreams(activity.uri, shown, change.over(shown?.data, combined = activity.record.combined != null), to, tiers)
    }

    /** Shows [uri]'s charts as [data] until the AppView serves it, each category at [tiers], with the zones of what it [shown] before. */
    private fun showStreams(
        uri: AtUri,
        shown: GetActivityStreams.Output?,
        data: ActivityStreamData?,
        to: String,
        tiers: Map<String, String>,
    ) {
        val output = data?.let {
            ActivityStreams(it, to, tiers, shown?.heartRateZones, shown?.powerZones, shown?.trainingLoad).servedAs(uri)
        }
        if (output != null) feed.localStreams.set(uri, output) else feed.localStreams.remove(uri)
    }

    /**
     * Queues moving [uri] to [to] as a recording or member moves with the activity it belongs to: keeping its categories, capped at [to]
     * (combining an activity into one at another visibility).
     */
    internal suspend fun queueFollow(uri: AtUri, to: String, label: String?) {
        clients.requireSpacesFor(to)
        enqueue(MovePayload(uri.value, Visibility.known(to)), label)
        formy.queueSync(uri, label)
        feed.rewrites.setVisibility(uri, Visibility.known(to))
        feed.updateCached(uri) { it.copy(visibility = Visibility.known(to)) }
    }

    private suspend fun enqueue(payload: MovePayload, label: String?) {
        payloads.queueMove(payload, label)
        keepNewTicksLast(AtUri(payload.uri), payload)
    }

    /**
     * Moves the ticks of the new activity [uri] that wait for a route ([queueNewTicks]) behind what was just queued for it, so a refused
     * route holds up no later change: neither a narrowing nor a rewrite, which would also take the ticks off again. After the move [after],
     * they go where it leaves the activity, their own tier kept unless it chose one; a move with ticks of its own replaces them. Queued
     * again before the old row goes, so none is lost between; ticks applied twice are the same ticks.
     */
    internal suspend fun keepNewTicksLast(uri: AtUri, after: MovePayload? = null) {
        for ((row, waiting) in newTicks(uri)) {
            if (after?.ticks == null) {
                val own = waiting.tiers.orEmpty()
                val to = after?.to ?: waiting.to
                val tiers = own + after?.tiers.orEmpty()
                payloads.queueMove(waiting.copy(to = to, tiers = DetailCategory.tiers(to, tiers)), row.label)
            }
            db.outbox().delete(row.id)
        }
    }

    /** Drops the ticks of the new activity [uri] that wait for a route, since the activity is being deleted. */
    internal suspend fun dropNewTicks(uri: AtUri) = newTicks(uri).forEach { (row, _) -> db.outbox().delete(row.id) }

    private suspend fun newTicks(uri: AtUri): List<Pair<OutboxEntity, MovePayload>> =
        db.outbox()
            .pendingHeld(clients.did.value, OutboxHold.of(Nsid.FEED_ACTIVITY, requireNotNull(uri.rkey)))
            .filter { it.operation == KIND }
            .map { it to payloads.of(it) }
            .filter { (_, payload) -> payload.newTicks && payload.uri == uri.value }

    override suspend fun apply(row: OutboxEntity) {
        val payload = payloads.of(row)
        val uri = AtUri(payload.uri)
        val to = payload.to
        val stored = places.read(uri)
        // Nowhere at all: deleted since, so there's nothing to move.
        val from = stored.recordTiers.lastOrNull() ?: return
        // Read before anything is written: a correction that can't be judged stops here.
        val corrected = payload.figures?.takeIf { payload.corrects }?.let { corrected(row, payload, it, stored) }
        val (summary, channels) = stored.narrowestTiers()
        val desired = desiredShares(stored, payload)
        val before = zonesTier(DetailCategory.tiers(from, summary + channels))
        val after = zonesTier(payload.tiers ?: DetailCategory.tiers(to, summary + channels))
        // Our for-my record goes before anything narrows: the repo copy it was made from is about to (feed/formy-mirror). Another
        // app's record is theirs to keep.
        if (Visibility.known(to) != Visibility.PUBLIC && formy.sharing != false) clients.withdrawOurFormy(requireNotNull(uri.rkey))
        // Zones first: a session that can't move them stops here, before the charts are narrower than their zones.
        if (before != after) zones.move(uri, after)
        // Lengths left narrower than the activity take their summaries off its record, which would show them more widely; at its own tier
        // again, they give back the ones an earlier move took.
        val keepsCoreNarrower = Visibility.all.any { desired[it].core && Visibility.rank(it) > Visibility.rank(to) }
        val data = chartsAfter(payload, stored, corrected)
        val figures = payload.figures?.takeIf { !payload.corrects && isManual(uri, stored) }
        val record = corrected?.record ?: stored.full?.withFigures(figures)
        val full = record?.let { withSetSummaries(moved(it, payload), data, desired, payload) }
        val placed = full?.placed(keepsCoreNarrower, data)
        // Before the save, so an attempt cut short says it once more rather than never.
        // The record as it's placed: a rewrite queued behind it is at the activity's tier, where nothing kept narrower may go.
        val leftOut = corrected?.let(::leftOut)
        if (leftOut != null) keptRecorded(uri, placed?.let { desired[to].records(it, null, uri).activity }, leftOut)
        places.save(stored, desired, placed, data)
    }

    /** What of a correction was left out: the [note] the upload queue says it by, and the record with what's stored of it given [back]. */
    private class LeftOut(val note: String, val back: ActivityRecord.(stored: ActivityRecord) -> ActivityRecord)

    private fun leftOut(corrected: CorrectedActivity): LeftOut? =
        when {
            corrected.lengthsKept -> LeftOut(UploadItemEntity.NOTE_LENGTHS_KEPT) { LengthCorrections.withLengthsOf(this, it) }
            corrected.tanksKept -> LeftOut(UploadItemEntity.NOTE_TANKS_KEPT) { withDiveOf(it) }
            else -> null
        }

    /**
     * [uri]'s recorded lengths (feed/length-editor) or tanks (feed/dive-editor) changed before a correction of them was sent, so they stay
     * as [stored], its record, has them. A rewrite queued behind the correction took its values, and gives them back; the athlete's views
     * drop them, and the upload queue says so.
     */
    private suspend fun keptRecorded(uri: AtUri, stored: ActivityRecord?, leftOut: LeftOut) {
        val back = leftOut.back
        if (stored == null) return
        val did = clients.did.value
        val rkey = requireNotNull(uri.rkey)
        val rewrites =
            db.outbox().pendingHeld(did, OutboxHold.of(Nsid.FEED_ACTIVITY, rkey)).filter {
                it.operation == OutboxProcessor.OP_PUT && it.collection == Nsid.FEED_ACTIVITY && it.recordJson != null
            }
        val fixed = rewrites.map { row ->
            val queued = AtJson.decodeFromString(ActivityRecord.serializer(), requireNotNull(row.recordJson))
            queued.back(stored).also {
                db.outbox().setRecord(row.id, AtJson.encodeToString(ActivityRecord.serializer(), it))
            }
        }
        val shown = fixed.lastOrNull() ?: stored
        feed.rewrites.forget(uri)
        feed.localStreams.forget(uri)
        if (fixed.isNotEmpty()) feed.rewrites.set(uri, shown)
        feed.updateCached(uri) { it.copy(record = it.record.back(stored)) }
        UploadLog.noted(db, did, rkey, shown, leftOut.note, clock.now())
    }

    /** This record as it's stored: without the summaries of core charts kept narrower than it ([coreNarrower]), else with [data]'s. */
    private fun ActivityRecord.placed(coreNarrower: Boolean, data: ActivityStreamData?): ActivityRecord =
        if (coreNarrower) CardPreviewData.withoutCore(this) else CardPreviewData.withCore(this, data)

    /** The charts [payload] leaves [stored]: rescaled when it [corrected] the distance, with the sets it changed. */
    private fun chartsAfter(payload: MovePayload, stored: StoredActivity, corrected: CorrectedActivity?): ActivityStreamData? {
        val charts = if (corrected != null) corrected.data else stored.data
        return if (payload.sets == null) charts else payload.sets.over(charts, combined = stored.full?.combined != null)
    }

    /**
     * [stored], a recording, with [change] typed into it as far as what's stored now allows (feed/figure-corrections). A corrected distance
     * is rescaled from the total stored now; how is kept in [row] before anything is written, so an attempt after one cut short finishes
     * it. Throws when anything stored can't be read, as a figure there would be taken for one the device didn't record.
     */
    @Suppress("ReturnCount") // An activity that's gone, and an attempt that finishes another's.
    private suspend fun corrected(
        row: OutboxEntity,
        payload: MovePayload,
        change: FiguresChange,
        stored: StoredActivity,
    ): CorrectedActivity? {
        val full = stored.full ?: return null
        if (stored.unreadable) throw FiguresUnreadableException()
        val hasTrack = tracks.has(stored.uri)
        payload.rescale?.let { plan ->
            val rescale = plan.rescale()
            val parts =
                Visibility.all.mapNotNull { tier ->
                    val place = stored.places[tier]
                    place?.streams?.let { if (place.streamsBlob in plan.blobs) rescale.streams(it) else it }
                }
            val data = mergeStreams(parts)
            full.finishing(plan, change, hasTrack, data)?.let {
                return CorrectedActivity(it, data, rescale)
            }
        }
        val corrected = full.corrected(change, hasTrack, stored.data, payload.swim)
        val rescale =
            corrected.rescaled?.let { rescale ->
                val blobs = stored.places.values.mapNotNullTo(mutableSetOf()) { it.streamsBlob }
                RescalePlan(rescale.from, rescale.to, rescale.recorded, blobs, corrected.record.maxSpeed)
            }
        val planned = payload.copy(rescale = rescale ?: payload.rescale, swim = corrected.swim ?: payload.swim)
        if (planned != payload) payloads.update(row, planned)
        return corrected
    }

    /**
     * Whether [stored] is a manual entry as it stands now (record/manual-entry): a track or samples that reached it since the edit keep
     * their figures. Throws when that can't be read, so the move waits.
     */
    private suspend fun isManual(uri: AtUri, stored: StoredActivity): Boolean =
        stored.full?.let { ManualEntries.isManual(it, sources.info(uri) != null, tracks.has(uri), stored.data) } == true

    /**
     * [record] with [data]'s set summaries when the move changes its sets, or when it has none though its sets are stored (an activity from
     * before they were a detail, moved since): they go where the sets do, so not when that takes a details record this session can't write.
     */
    private fun withSetSummaries(record: ActivityRecord, data: ActivityStreamData?, desired: Shares, payload: MovePayload): ActivityRecord {
        val onRecord = DetailCategory.SETS in desired[payload.to].summary
        val missing = record.setPreview == null && (onRecord || clients.canWriteToSpaces(Nsid.FEED_ACTIVITY_DETAILS))
        return if (payload.sets != null || missing) record.withSets(data) else record
    }

    /**
     * Where [payload] puts each part of [stored]: its chosen tiers, else each category kept where it is now, capped at the new tier. Core
     * charts go with the activity, unless that widens them and the athlete wasn't asked (offline): then they stay.
     */
    private fun desiredShares(stored: StoredActivity, payload: MovePayload): Shares {
        val to = payload.to
        val (summary, channels) = stored.narrowestTiers()
        val keepsCore = !payload.widenCoreCharts && !stored.isSplit && Visibility.rank(to) < Visibility.rank(stored.coreTier ?: to)
        // A move queued before Sets was a category names no tier for them, nor does one for ticks its athlete wasn't shown: they stay
        // where they are.
        val unnamed = channels.filterKeys { it == DetailCategory.SETS } + summary.filterKeys { it == DetailCategory.TICKS }
        val chosen = payload.tiers?.let { DetailCategory.tiers(to, unnamed + it) }
        return chosen?.let { Shares.of(to, it, it, if (keepsCore) requireNotNull(stored.coreTier) else to) }
            ?: Shares.of(
                to,
                // Sets whose summaries an earlier version took off the record give them back where the sets are.
                DetailCategory.tiers(to, channels.filterKeys { it == DetailCategory.SETS } + summary),
                DetailCategory.tiers(to, channels),
                Visibility.narrower(stored.coreTier ?: to, to),
            )
    }

    /** [record] with the move's gear, crag, ticks and venue in place of its own; a ticked route published since names its served CID. */
    private suspend fun moved(record: ActivityRecord, payload: MovePayload): ActivityRecord {
        val ticks = payload.ticks?.let { TicksChange(clients.withRouteCids(it.ticks, db)) }
        return record.withGear(payload.gear?.map(::AtUri)).withCrag(payload.crag).withTicks(ticks).withVenue(payload.venue)
    }

    /**
     * [record], about to be queued as [uri]'s record, as the last queued move the athlete chose for it leaves it (data/outbox): with the
     * move's gear, crag, ticks, venue, figures and set summaries, and without the fields of categories it narrows, since the put is sent
     * after the move and would otherwise undo it. A ticked route whose CID can't be read yet keeps [record]'s ticks. [record] as it is when
     * no such move is queued.
     */
    internal suspend fun laidOver(uri: AtUri, record: ActivityRecord): ActivityRecord {
        val held = heldMoves(uri)
        // A new activity's waiting ticks are always sent after [record], and change nothing else.
        val payload = held.lastOrNull { it.tiers != null && !it.newTicks } ?: return record
        // A later move that only changed who sees the activity leaves an earlier one's sets.
        val sets = held.lastOrNull { it.sets != null }?.sets
        val ticks = payload.ticks?.let { change -> runSuspendCatching { TicksChange(clients.withRouteCids(change.ticks, db)) } }
        val figures = held.figures()
        val corrected = held.lastOrNull { it.corrects }?.edited?.record
        val full =
            (if (corrected != null && figures != null) record.withCorrectionsOf(corrected, figures) else record.withFigures(figures))
                .withGear(payload.gear?.map(::AtUri))
                .withCrag(payload.crag)
                .withTicks(ticks?.getOrNull())
                .withVenue(payload.venue)
                .withSetsChange(sets)
        val tiers = DetailCategory.tiers(payload.to, requireNotNull(payload.tiers))
        return Shares.of(payload.to, tiers)[payload.to].records(full, null, uri).activity ?: full
    }

    /** The gear the last queued move of [uri] gives it, or null when no queued move changes its gear. */
    suspend fun queuedGear(uri: AtUri): List<AtUri>? =
        payloads
            .held(OutboxHold.of(Nsid.FEED_ACTIVITY, requireNotNull(uri.rkey)))
            .lastOrNull { it.uri == uri.value && it.gear != null }
            ?.gear
            ?.map(::AtUri)

    /** The sets the last queued move of [uri] that changes them leaves it, or null when none does. */
    suspend fun queuedSets(uri: AtUri): List<WorkoutSet>? =
        payloads
            .held(OutboxHold.of(Nsid.FEED_ACTIVITY, requireNotNull(uri.rkey)))
            .lastOrNull { it.uri == uri.value && it.sets != null }
            ?.sets
            ?.sets

    /** The figures the queued moves of [uri] change, a later one's over an earlier one's, or null when none does (record/manual-entry). */
    suspend fun queuedFigures(uri: AtUri): FiguresChange? = heldMoves(uri).figures()

    private suspend fun heldMoves(uri: AtUri): List<MovePayload> =
        payloads.held(OutboxHold.of(Nsid.FEED_ACTIVITY, requireNotNull(uri.rkey))).filter { it.uri == uri.value }

    private fun List<MovePayload>.figures(): FiguresChange? = mapNotNull { it.figures }.reduceOrNull(FiguresChange::then)

    /** Whether a visibility change of [uri] is still waiting to upload: true from [queue] until its last write is sent. */
    fun waiting(uri: AtUri): Flow<Boolean> = payloads.waiting { it.uri == uri.value }

    override suspend fun discarded(row: OutboxEntity): List<AtUri> {
        val uri = AtUri(payloads.of(row).uri)
        feed.rewrites.forget(uri)
        feed.localStreams.forget(uri)
        return listOf(uri)
    }

    companion object {
        const val KIND = "moveActivity"
    }
}

/** [did]'s queued [ActivityMoves.KIND] operations. */
internal fun AppDatabase.movePayloads(did: String, clock: Clock): OutboxPayloads<MovePayload> =
    OutboxPayloads(this, did, clock, ActivityMoves.KIND, MovePayload.serializer())

/** Queues [payload], named [label] in the upload queue. */
internal suspend fun OutboxPayloads<MovePayload>.queueMove(payload: MovePayload, label: String?) =
    queue(Nsid.FEED_ACTIVITY, requireNotNull(AtUri(payload.uri).rkey), payload, label)

/**
 * Queues [ticks] for the new activity [uri], just queued without them as [draft] says it's stored, because a route they name hasn't been
 * sent yet (climbing/route-ticks): a move that changes nothing else, which waits for the route behind the athlete's later changes
 * ([ActivityMoves.keepNewTicksLast]).
 */
internal suspend fun AppDatabase.queueNewTicks(did: String, uri: AtUri, draft: ActivityDraft, ticks: List<Tick>, clock: Clock) =
    movePayloads(did, clock)
        .queueMove(
            MovePayload(uri.value, Visibility.known(draft.visibility), draft.tiers, ticks = TicksChange(ticks), newTicks = true),
            draft.title,
        )

/**
 * Queues the repair of [stored], which an interrupted move left split or in two places, as a move to its narrowest record's place that
 * keeps each category at the narrowest place it's in ([StoredActivity.narrowestShares]): never wider than anything is now. Skipped while an
 * operation or write of the activity is queued, which will leave it as the athlete wants.
 */
internal suspend fun AppDatabase.queueRepair(did: String, stored: StoredActivity, clock: Clock) {
    val rkey = requireNotNull(stored.uri.rkey)
    if (outbox().pendingHeld(did, OutboxHold.of(Nsid.FEED_ACTIVITY, rkey)).isNotEmpty()) return
    val to = stored.recordTiers.lastOrNull() ?: return
    movePayloads(did, clock).queueMove(MovePayload(stored.uri.value, to), stored.full?.title)
}

/** This record with [venue]'s pick in place of its own (sites/venues), or as it is when [venue] is null. */
internal fun ActivityRecord.withVenue(venue: VenueChange?): ActivityRecord =
    if (venue == null) this else copy(venue = VenuePick(site = venue.site?.let(::AtUri)))

/** This record with [crag]'s pick in place of its own (sites/crags), or as it is when [crag] is null. */
internal fun ActivityRecord.withCrag(crag: CragChange?): ActivityRecord =
    if (crag == null) this else copy(crag = CragPick(site = crag.site?.let(::AtUri)))

/** This record with [ticks] in place of its own (climbing/route-ticks), or as it is when [ticks] is null. */
internal fun ActivityRecord.withTicks(ticks: TicksChange?): ActivityRecord =
    if (ticks == null) this else copy(ticks = ticks.ticks.take(ActivityRecord.MAX_TICKS).ifEmpty { null })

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
