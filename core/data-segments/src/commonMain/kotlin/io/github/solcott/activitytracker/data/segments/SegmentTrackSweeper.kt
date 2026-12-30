package io.github.solcott.activitytracker.data.segments

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.ActivityTrackStore
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.PrivacyZones
import io.github.solcott.activitytracker.data.activity.RouteTrim
import io.github.solcott.activitytracker.data.activity.SegmentTrackSweep
import io.github.solcott.activitytracker.data.activity.listOwn
import io.github.solcott.activitytracker.data.activity.placeOf
import io.github.solcott.activitytracker.data.activity.selfSpace
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.profile.AthleteSpaces
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Brings the athlete's segment tracks in line with their settings ([TrackConsent]). While segment matching or grouping is on, [sweep]
 * writes one for every activity with a full track that has none, or one trimmed by zones other than those saved now, from that track,
 * keeping its leaderboard and group exclusions; while both are off, it deletes every one. Nothing marks a sweep done: whatever an
 * interrupted one left still differs, so the next session, on any device, finishes it. Writes go through the outbox; only segment-track
 * writes are sent, and one browser tab sweeps at a time, so two never queue the same track.
 */
@SingleIn(SessionScope::class)
@ContributesBinding(SessionScope::class)
@Inject
@Suppress("LongParameterList") // Injected collaborators.
class SegmentTrackSweeper(
    private val db: AppDatabase,
    private val clients: SessionClients,
    private val prefs: SegmentPrefsRepository,
    private val groups: GroupPrefsRepository,
    private val consent: TrackConsent,
    private val store: SegmentTrackStore,
    private val tracks: ActivityTrackStore,
    private val privacy: PrivacyZones,
    private val outbox: OutboxProcessor,
    logger: Logger,
) : SegmentTrackSweep {
    private val log = logger.withTag("SegmentTrackSweeper")
    private val mutex = Mutex()

    private val self
        get() = clients.selfSpace

    /** Writes or deletes segment tracks as the settings, read now, say. Best effort: a failure waits for the next run. */
    override suspend fun sweep() {
        if (!consent.canUse) return
        runSuspendCatching { mutex.withLock { clients.pacing.sweepingAlone { sweepLocked() } } }
            .onFailure { e -> log.w(e) { "Couldn't sweep the athlete's segment tracks" } }
    }

    /**
     * Sweeps after every save of either setting this session ([SegmentPrefsRepository.saved], [GroupPrefsRepository.saved]), a newer save
     * replacing a sweep still running, for as long as it's collected.
     */
    override suspend fun sweepOnSave() {
        merge(prefs.saved.filterNotNull(), groups.saved.filterNotNull()).collectLatest { sweep() }
    }

    private suspend fun sweepLocked() {
        when (consent.refresh()) {
            TrackConsent.Wanted.YES -> privacy.readFresh()?.let { write(it) }
            TrackConsent.Wanted.NO -> deleteAll()
            // Never asked: none was ever written. Unreadable: nothing is certain, so nothing changes.
            TrackConsent.Wanted.NEVER,
            TrackConsent.Wanted.UNKNOWN -> return
        }
        outbox.drainIfUploader { it.collection == Nsid.FEED_SEGMENT_TRACK }
    }

    private suspend fun write(zones: RouteTrim.Known) {
        val stored = store.list()
        val queued = queuedRkeys()
        val withTracks = clients.listOwn(Nsid.FEED_ACTIVITY_TRACK, self).keys
        val due = withTracks.filter { rkey -> rkey !in queued && stored[rkey].let { it == null || it.zonesRevision != zones.revision } }
        if (due.isEmpty()) return
        val combined = combinedRkeys()
        for (chunk in due.chunked(CONCURRENT_TRACKS)) {
            val routes = coroutineScope { chunk.map { async { tracks.read(activityUri(it))?.path() } }.awaitAll() }
            for ((rkey, route) in chunk.zip(routes)) {
                if (route.isNullOrEmpty()) continue
                val pieces = zones.settings.pieces(route, combined = rkey in combined)
                // A re-trim keeps the athlete's leaderboard and group exclusions.
                val excluded = stored[rkey]?.excluded == true
                val groupExcluded = stored[rkey]?.groupExcluded == true
                if (pieces.isNotEmpty())
                    store.put(activityUri(rkey), segmentTrackData(pieces, route.first().time), zones.revision, excluded, groupExcluded)
                else if (rkey in stored) store.delete(activityUri(rkey))
            }
        }
    }

    private suspend fun deleteAll() {
        val queuedPuts =
            db.outbox()
                .pending(clients.did.value)
                .filter { it.collection == Nsid.FEED_SEGMENT_TRACK }
                .groupBy { it.rkey }
                .filterValues { it.last().operation == OutboxProcessor.OP_PUT }
                .keys
        (store.list().keys + queuedPuts).forEach { store.delete(activityUri(it)) }
    }

    /** Rkeys with a segment-track write still queued: the publish that queued it already chose. */
    private suspend fun queuedRkeys(): Set<String> =
        db.outbox().pending(clients.did.value).filter { it.collection == Nsid.FEED_SEGMENT_TRACK }.mapTo(mutableSetOf()) { it.rkey }

    /** The athlete's combined activities, wherever each is stored: their segment tracks break per member, as their polylines do. */
    private suspend fun combinedRkeys(): Set<String> =
        PLACES.flatMapTo(mutableSetOf()) { at ->
            clients
                .listOwn(Nsid.FEED_ACTIVITY, clients.placeOf(at))
                .filterValues { value -> AtJson.decodeOrNull(ActivityRecord.serializer(), value)?.combined != null }
                .keys
        }

    private fun activityUri(rkey: String) = AtUri.of(clients.did, Nsid.FEED_ACTIVITY, rkey)

    private companion object {
        val PLACES = listOf(Visibility.PUBLIC) + AthleteSpaces.TIERS
        const val CONCURRENT_TRACKS = 4
    }
}
