package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.api.SpaceBlobs
import io.github.solcott.activitytracker.appview.api.combinedIntoOf
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityCrags
import io.github.solcott.activitytracker.appview.db.SegmentCandidateCells
import io.github.solcott.activitytracker.appview.db.SegmentCandidateRiders
import io.github.solcott.activitytracker.appview.db.SegmentCandidateRows
import io.github.solcott.activitytracker.appview.db.SegmentCellIndex
import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.SegmentJobFailures
import io.github.solcott.activitytracker.appview.db.SegmentPrefs
import io.github.solcott.activitytracker.appview.db.SegmentTrackCells
import io.github.solcott.activitytracker.appview.db.SegmentTracks
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.SiteCells
import io.github.solcott.activitytracker.appview.db.SiteVisits
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.db.activityOfTrack
import io.github.solcott.activitytracker.appview.db.groupableTracks
import io.github.solcott.activitytracker.appview.db.heldSegmentTracks
import io.github.solcott.activitytracker.appview.db.matchingOn
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.db.usableSegmentTracks
import io.github.solcott.activitytracker.appview.index.LIVE_STATUSES
import io.github.solcott.activitytracker.appview.index.SiteKinds
import io.github.solcott.activitytracker.appview.index.VisitRule
import io.github.solcott.activitytracker.appview.index.dropPairsOfActivities
import io.github.solcott.activitytracker.appview.index.dropSegmentUseOfActivity
import io.github.solcott.activitytracker.appview.index.dropSegmentUseOfTracks
import io.github.solcott.activitytracker.appview.index.recheckSiteDuplicatesOf
import io.github.solcott.activitytracker.appview.index.rederiveGoalMarks
import io.github.solcott.activitytracker.appview.index.replaceCells
import io.github.solcott.activitytracker.appview.index.siteCentre
import io.github.solcott.activitytracker.appview.index.trackOf
import io.github.solcott.activitytracker.appview.ops.RoundGuard
import io.github.solcott.activitytracker.appview.ops.WorkerHandle
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.SegmentSport
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SegmentTrackData
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.passTolerance
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.location.GainLoss
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentCells
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.SegmentPass
import io.github.solcott.activitytracker.location.TimedPoint
import io.github.solcott.activitytracker.location.e7ToDegrees
import io.github.solcott.activitytracker.location.medianOf
import io.github.solcott.activitytracker.terrain.TerrainTiles
import java.time.ZoneOffset
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.between
import org.jetbrains.exposed.v1.core.compoundOr
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.exists
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.notExists
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.core.stringLiteral
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.andWhere
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.slf4j.LoggerFactory

/**
 * Turns usable segment tracks into segment efforts (segments/segment-efforts), off the request path, from the jobs indexing queues
 * ([SegmentJobs]):
 * - `track`: fetches the track's blob from the athlete's `self` space, records its cells, and replaces its activity's efforts with its
 *   passes over the segments of its sport group that share a cell with it;
 * - `segment`: queues a `track` job for each usable track sharing a cell with a new or changed segment;
 * - `candidate`: the same for a new or changed staged candidate (segments/segment-candidates);
 * - `tiers`: recomputes the visibility of an activity's efforts and pairs from its indexed record, details and streams;
 * - `group`: pairs a groupable track's activity with other athletes' done together with it (feed/group-activities, [GroupPairing]);
 * - `event`: links a groupable track's activity to the club events its athlete answered (clubs/club-events, [EventLinker]).
 *
 * Only proposed and active segments are matched (segments/segment-records). A proposed segment becomes active once efforts on it come from
 * [activeAthletes] distinct athletes, checked as each activity's efforts are written and again by the hourly status pass, which also
 * archives segments still proposed [ARCHIVE_AFTER] after they were first indexed.
 *
 * A `track` job also records which staged candidates of its group the track passes from start to end, by the same test as efforts, and a
 * candidate becomes ridden once [candidateRiders] distinct athletes pass it; ridden is never undone.
 *
 * A track is read only while its athlete's matching ([usableSegmentTracks]) or grouping ([groupableTracks]) is on, and used for each
 * purpose only under its own consent, checked again before anything is written: its cells are kept for either, efforts and candidate riders
 * only while matching is on, and a `group` job is queued only while it's groupable. An activity that isn't indexed yet, or is a valid
 * member of a combined activity, has no efforts. A failed fetch is retried with backoff, then given up. A blob that isn't a valid track
 * ([piecesOf]) isn't retried: its activity's efforts, its cells and its candidate riders are dropped.
 */
@Suppress("TooManyFunctions", "LongParameterList") // The loop, the four jobs, the status and naming passes, the reads they share; config.
class SegmentMatcher(
    private val db: Database,
    private val jobs: SegmentJobs,
    private val blobs: SpaceBlobs,
    private val clock: Clock = Clock.System,
    private val activeAthletes: Int = DEFAULT_ACTIVE_ATHLETES,
    private val candidateRiders: Int = DEFAULT_ACTIVE_ATHLETES,
    names: SegmentNameRules = SegmentNameRules(),
    /** Trail detail suggestion thresholds (segments/trail-detail-suggestions). */
    trailDetails: TrailDetailRules = TrailDetailRules(),
    /** The segment importer's account (`SEGMENT_IMPORTER_DID`), whose segments are active without riders (segments/segment-records). */
    private val segmentImporter: Did? = null,
    /** Terrain tiles (`TERRAIN_TILES_DIR`), which give segments terrain elevation (segments/segment-elevation); null for none. */
    private val terrain: TerrainTiles? = null,
    /** Told how each job attempt ends, for the metrics. */
    outcomes: SegmentJobOutcomes = SegmentJobOutcomes.None,
    /** How many jobs run at once (`SEGMENT_JOB_PARALLELISM`; dev/segment-job-claims): [SegmentLane.of] lays them out. */
    parallelism: Int = 1,
    /** This machine's name in runner ids ([SegmentClaims.machine]). */
    private val machine: String = SegmentClaims.machine(null),
    /** How long a claim lasts unless renewed. */
    lease: Duration = SegmentClaims.LEASE,
    /** How often a running job renews its claim. */
    renewEvery: Duration = SegmentClaims.RENEW_EVERY,
) {
    private val log = LoggerFactory.getLogger(SegmentMatcher::class.java)
    private val passes = SegmentPasses(db, jobs, clock, activeAthletes, names, segmentImporter, trailDetails)
    private val pairing = GroupPairing(db, blobs, clock)
    private val events = EventLinker(db, blobs, clock)
    private val pathTerrain = terrain?.let { PathTerrainSampler(db, it) }
    private val jobRunner = SegmentJobRunner(db, clock, SegmentClaims(lease), outcomes, renewEvery, ::execute)
    private val lanes = SegmentLane.of(parallelism)

    /** Each of the other lanes' runners whose last drain failed, by runner id, with its failure ([runLane]). */
    private val laneFailures = ConcurrentHashMap<String, Exception>()

    /** Line fit and dataset quality (segments/trail-data-quality): the refit step of each round, and the `quality` job. */
    val quality = DatasetQualityPasses(db, jobs, clock, activeAthletes, segmentImporter)

    /**
     * Runs until cancelled: the one-off backfills, then the serial lane's due jobs, waking on each enqueue or every [POLL_INTERVAL], and
     * the status pass, then the naming pass and the pruning of old failed jobs, on start and every [STATUS_INTERVAL]. Each round is
     * reported to [worker]: a success when every step in it did, else its last failure. The other lanes' runners ([SegmentLane.of]) work
     * beside it, each polling every [POLL_INTERVAL]; while any of their last drains failed, each round fails too, so a success of the
     * serial lane never hides them.
     */
    suspend fun run(worker: WorkerHandle = WorkerHandle.None): Nothing = coroutineScope {
        val guard = RoundGuard(worker, log)
        guard("Backfilling segment tracks") { backfill() }
        guard("Activating the importer's segments") { activateImporterSegments() }
        guard("Activating the importer's dive sites") { activateImporterSites() }
        guard("Backfilling terrain elevation") { backfillTerrain() }
        val serial = lanes.first()
        for (lane in lanes.drop(1)) repeat(lane.runners) { n -> launch { runLane(lane, lane.runner(machine, n)) } }
        rounds(guard, serial)
    }

    /** The serial lane's rounds of [run], until cancelled. */
    private suspend fun rounds(guard: RoundGuard, serial: SegmentLane): Nothing {
        var statusesAt: Long? = null
        while (true) {
            guard.round {
                val now = clock.now().toEpochMilliseconds()
                val last = statusesAt
                if (last == null || now - last >= STATUS_INTERVAL.inWholeMilliseconds) {
                    guard("Updating segment statuses") { updateStatuses() }
                    guard("Updating segment names") { updateNames() }
                    guard("Updating trail details") { updateTrailDetails() }
                    guard("Pruning failed segment jobs") { pruneFailedJobs() }
                    guard("Queueing dataset quality") { quality.queueQualityIfStale() }
                    statusesAt = now
                }
                guard("Running segment jobs") { jobRunner.drain(serial, serial.runner(machine, 0)) }
                guard("Running the other lanes' segment jobs") { laneFailures.values.firstOrNull()?.let { throw it } }
                guard("Refitting imported lines") { quality.refitLines() }
            }
            withTimeoutOrNull(POLL_INTERVAL) { jobs.wakeups.receive() }
        }
    }

    /**
     * The one-off backfill of segment statuses, run on start before the first status pass can archive any: makes the segment importer's
     * proposed segments active, those indexed before its segments started active. Indexing makes its new ones active ([liveStatus]), so
     * later passes find none. Exposed for tests.
     */
    suspend fun activateImporterSegments() {
        val importer = segmentImporter ?: return
        db.tx {
            Segments.update({
                (Segments.authorDid eq importer.value) and (Segments.status eq SegmentStatus.PROPOSED) and noFixedStatusPin()
            }) {
                it[status] = SegmentStatus.ACTIVE
            }
        }
    }

    /**
     * The same one-off backfill for dive sites (sites/site-records): makes the importer's proposed sites active, those indexed before its
     * sites started active. Indexing makes its new ones active ([liveStatus]), so later passes find none. Exposed for tests.
     */
    suspend fun activateImporterSites() {
        val importer = segmentImporter ?: return
        db.tx {
            Sites.update({ (Sites.authorDid eq importer.value) and (Sites.status eq SegmentStatus.PROPOSED) }) {
                it[status] = SegmentStatus.ACTIVE
            }
        }
    }

    /**
     * The status pass: the segment step ([SegmentPasses.updateSegmentStatuses]: promotes, archives and rechecks duplicates), then the
     * dive-site step, in one transaction. Exposed for tests.
     */
    suspend fun updateStatuses() {
        val now = clock.now().toEpochMilliseconds()
        db.tx {
            with(passes) { updateSegmentStatuses(now, null) }
            updateSiteStatuses(now)
        }
    }

    /**
     * The status pass's site step (sites/site-records): promotes every proposed site already visited by enough athletes, then archives
     * those still proposed their kind's archive delay (180 days for dive sites) after they were first indexed, which keep their visits but
     * get no new ones, and checks again the sites that duplicated them.
     */
    private fun JdbcTransaction.updateSiteStatuses(now: Long) {
        promoteSites(Sites.select(Sites.uri).where { Sites.status eq SegmentStatus.PROPOSED }.map { it[Sites.uri] })
        val stale =
            SiteKinds.all.flatMap { kind ->
                Sites.select(Sites.uri)
                    .where {
                        (Sites.kind eq kind.kind) and
                            (Sites.status eq SegmentStatus.PROPOSED) and
                            (Sites.firstIndexedAt less now - kind.archiveAfter.inWholeMilliseconds)
                    }
                    .map { it[Sites.uri] }
            }
        if (stale.isEmpty()) return
        Sites.update({ Sites.uri inList stale }) { it[status] = SegmentStatus.ARCHIVED }
        recheckSiteDuplicatesOf(stale, jobs, now, segmentImporter)
    }

    /** The naming pass ([SegmentNaming]), run after each status pass. Exposed for tests. */
    suspend fun updateNames() = passes.updateNames()

    /** The trail detail adoption pass ([TrailDetailAdoption]), run after the naming pass. Exposed for tests. */
    suspend fun updateTrailDetails() = passes.updateTrailDetails()

    /** Queues a `track` job for each held track that was never matched (has no cells), such as those from before matching existed. */
    suspend fun backfill() {
        val now = clock.now().toEpochMilliseconds()
        db.tx {
            heldSegmentTracks()
                .andWhere {
                    notExists(SegmentTrackCells.select(SegmentTrackCells.cell).where { SegmentTrackCells.trackUri eq SegmentTracks.uri })
                }
                .map { it[SegmentTracks.uri] }
                .forEach { jobs.enqueueTrack(it, now) }
        }
    }

    /**
     * Queues an `elevation` job for every segment with no terrain elevation, or no maximum grade, whose box touches the tiles'
     * [TerrainTiles.coverage], when terrain tiles are configured: those indexed before them, and those they didn't cover, in case tiles
     * were added since. Segments the tiles don't reach aren't queued, so a large table outside them costs one statement. Queues a
     * `path-elevation` job for each path not wholly sampled that they touch the same way (segments/path-profile). Exposed for tests.
     */
    suspend fun backfillTerrain() {
        val tiles = terrain ?: return
        val areas = tiles.coverage
        if (areas.isEmpty()) return
        val now = clock.now().toEpochMilliseconds()
        val touchesTiles =
            areas
                .map { area ->
                    (Segments.maxLatE7 greaterEq area.minLatE7) and
                        (Segments.minLatE7 lessEq area.maxLatE7) and
                        (Segments.maxLngE7 greaterEq area.minLngE7) and
                        (Segments.minLngE7 lessEq area.maxLngE7)
                }
                .compoundOr()
        // A covered segment sampled before maximum grades were has terrain but none; sampling it again gives it one.
        val unsampled = Segments.terrainGainM.isNull() or Segments.terrainMaxGrade.isNull()
        val queued = db.tx { jobs.enqueueElevations(unsampled and touchesTiles, now) }
        log.info("Queued {} segments for terrain elevation across {} tiled areas", queued, areas.size)
        // Paths too (segments/path-profile): those not sampled yet, or with a piece the tiles didn't cover last time.
        val paths = pathTerrain?.unsampled()?.let { where -> db.tx { jobs.enqueuePathElevations(where, now) } } ?: 0
        log.info("Queued {} paths for terrain elevation", paths)
    }

    /**
     * Samples the terrain along the segment at [segmentUri]'s line and stores its gain, loss and profile, all null when the tiles don't
     * cover it. A segment whose box doesn't touch the tiles at all is cleared without decoding its line.
     */
    private suspend fun sampleTerrain(segmentUri: String) {
        val tiles = terrain ?: return
        val row =
            db.tx {
                Segments.select(Segments.line, Segments.minLatE7, Segments.maxLatE7, Segments.minLngE7, Segments.maxLngE7)
                    .where { Segments.uri eq segmentUri }
                    .firstOrNull()
            } ?: return
        val line = row[Segments.line]
        val touches = tiles.touches(row[Segments.minLatE7], row[Segments.maxLatE7], row[Segments.minLngE7], row[Segments.maxLngE7])
        val elevation = if (touches) SegmentGeometry.decodePolyline(line)?.let(tiles::terrainOf) else null
        db.tx {
            // Only if the line is still the one sampled: a re-line queues another job.
            Segments.update({ (Segments.uri eq segmentUri) and (Segments.line eq line) }) {
                it[terrainGainM] = elevation?.gain
                it[terrainLossM] = elevation?.loss
                it[terrainProfile] = elevation?.profileDm?.joinToString(",")
                it[terrainMaxGrade] = elevation?.maxGradeTenths
            }
        }
    }

    /**
     * Runs every lane's due jobs, a batch at a time, oldest first, with all of its runners, and returns how many ran. Exposed for tests.
     */
    suspend fun runDue(): Int = coroutineScope {
        lanes
            .flatMap { lane -> (0 until lane.runners).map { n -> async { jobRunner.drain(lane, lane.runner(machine, n)) } } }
            .awaitAll()
            .sum()
    }

    /**
     * A runner of [lane] other than the serial one: drains it, then waits [POLL_INTERVAL], until cancelled. Its last drain's failure stays
     * in [laneFailures] until a drain of its succeeds, for the serial rounds to report.
     */
    private suspend fun runLane(lane: SegmentLane, runner: String): Nothing {
        while (true) {
            try {
                jobRunner.drain(lane, runner)
                laneFailures.remove(runner)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                log.warn("Running {} segment jobs failed; retrying: {}", lane.name, e.message)
                laneFailures[runner] = e
            }
            delay(POLL_INTERVAL)
        }
    }

    /** A segment or staged candidate a track is matched against: its [id], line, kind, and whether its fit is measured. */
    private class MatchLine(val id: String, val line: String, val kind: String, val imported: Boolean)

    /** Does [job]'s work; [SegmentJobRunner] claims it first and records how it ended. */
    private suspend fun execute(job: QueuedJob) {
        when (job.kind) {
            SegmentJobs.TRACK -> matchTrack(job.subject)
            SegmentJobs.SEGMENT -> matchSegment(job.subject)
            SegmentJobs.CANDIDATE -> matchCandidate(job.subject)
            SegmentJobs.TIERS -> db.tx { retier(job.subject) }
            SegmentJobs.GROUP -> pairing.match(job.subject)
            SegmentJobs.EVENT -> events.link(job.subject)
            SegmentJobs.SITE -> matchSite(job.subject)
            SegmentJobs.CRAG -> matchCragPick(job.subject)
            SegmentJobs.ELEVATION -> sampleTerrain(job.subject)
            SegmentJobs.PATH_ELEVATION -> pathTerrain?.sample(job.subject)
            SegmentJobs.QUALITY -> quality.computeQuality()
        }
    }

    /** Deletes failed jobs that gave up more than [SegmentJobFailures.RETENTION] ago; how many. Exposed for tests. */
    suspend fun pruneFailedJobs(): Int {
        val cutoff = (clock.now() - SegmentJobFailures.RETENTION).toEpochMilliseconds()
        return db.tx { SegmentJobFailures.deleteWhere { failedAt less cutoff } }
    }

    /**
     * What a `track` job needs before fetching: the held track, the sport group its activity can match, and which purposes may use it now.
     * Compared again before writing, so a consent change while the blob was fetched writes nothing.
     */
    private data class TrackToMatch(
        val author: Did,
        val activity: String,
        val dataCid: String,
        /** The sport group its activity can match segments of; null for a dive, which matches only dive sites. */
        val group: SegmentSport.Grouped?,
        /** The site kinds its activity may visit (sites/site-visits, [SiteKinds.visitedBy]); empty when none. */
        val siteKinds: List<String>,
        val segments: Boolean,
        val grouping: Boolean,
    )

    /**
     * A pass over [segment], starting [offset] whole seconds into the activity, its [elevation] by the track's altitude, and its [fit] to
     * the line when the segment is the importer's (segments/trail-data-quality).
     */
    private data class Pass(val segment: String, val offset: Long, val pass: SegmentPass, val elevation: GainLoss?, val fit: Int? = null)

    private suspend fun matchTrack(trackUri: String) {
        val track = db.tx { trackToMatch(trackUri) } ?: return
        val space = SpaceUri.of(track.author, Nsid.SPACE_ATHLETE, AthleteSpace.SELF)
        val blob = checkNotNull(blobs.fetch(space, track.author, track.dataCid)) { "the space doesn't have blob ${track.dataCid}" }
        val pieces =
            try {
                segmentTrackPieces(blob.bytes)
            } catch (e: IllegalArgumentException) {
                // Never valid however often it's fetched, so it gives nothing, and nothing an earlier version gave stays.
                log.info("Segment track {} isn't a valid track, so it gives no efforts or pairs: {}", trackUri, e.message)
                db.tx {
                    if (trackToMatch(trackUri) != track) return@tx
                    dropSegmentUseOfActivity(track.activity)
                    SegmentTrackCells.deleteWhere { SegmentTrackCells.trackUri eq trackUri }
                    dropPairsOfActivities(listOf(track.activity))
                }
                return
            }
        val cells = pieces.flatMapTo(mutableSetOf()) { piece -> SegmentCells.cellsOf(piece.map { it.point }) }
        db.tx {
            // Matching may have gone off, or the track changed, while the blob was fetched.
            if (trackToMatch(trackUri) != track) return@tx
            replaceCells(SegmentTrackCells, SegmentTrackCells.trackUri, SegmentTrackCells.cell, trackUri, cells)
            if (track.segments) {
                val group = track.group
                if (group != null) {
                    replaceEfforts(trackUri, track, group, pieces, cells)
                    replaceCandidateRiders(trackUri, track, group, pieces, cells)
                }
                replaceVisit(trackUri, track, pieces, cells)
            } else {
                dropSegmentUseOfActivity(track.activity)
            }
            // Pairing fetches other athletes' tracks too, so it's a job of its own.
            if (track.grouping) {
                jobs.enqueueGroup(trackUri, clock.now().toEpochMilliseconds())
                jobs.enqueueEventLinks(trackUri, clock.now().toEpochMilliseconds())
            } else {
                dropPairsOfActivities(listOf(track.activity))
            }
        }
    }

    /**
     * The track at [trackUri] if some purpose may read it now and its activity can have efforts or pairs; otherwise null, after deleting
     * the efforts, candidate riders and pairs it no longer gives.
     */
    @Suppress("ReturnCount") // Each reason a track gives nothing.
    private fun JdbcTransaction.trackToMatch(trackUri: String): TrackToMatch? {
        fun none(activity: String? = null): TrackToMatch? {
            dropSegmentUseOfTracks(listOf(trackUri))
            val pairsOf = activity ?: activityOfTrack(trackUri)
            if (pairsOf != null) dropPairsOfActivities(listOf(pairsOf))
            // With no track held, a crag pick alone may still place the activity (sites/crags).
            if (heldSegmentTracks().andWhere { SegmentTracks.uri eq trackUri }.empty()) enqueueCragPickOf(activityOfTrackUri(trackUri))
            return null
        }
        val track = heldSegmentTracks().andWhere { SegmentTracks.uri eq trackUri }.firstOrNull() ?: return none()
        val activity = track[SegmentTracks.activityUri]
        val row =
            Activities.select(Activities.sport, Activities.subSport).where { Activities.uri eq activity }.firstOrNull()
                ?: return none(activity)
        if (combinedIntoOf(listOf(activity)).isNotEmpty()) return none(activity)
        val group = SegmentSport.of(row[Activities.sport], row[Activities.subSport])
        val siteKinds = SiteKinds.visitedBy(row[Activities.sport], row[Activities.subSport])
        if (group == null && siteKinds.isEmpty()) return none(activity)
        val segments = !usableSegmentTracks().andWhere { SegmentTracks.uri eq trackUri }.empty()
        // A dive has no sport group, so nothing to pair; it's read only for dive sites, under segment matching.
        val grouping = group != null && !groupableTracks().andWhere { SegmentTracks.uri eq trackUri }.empty()
        if (group == null && !segments) return none(activity)
        return TrackToMatch(
            Did(track[SegmentTracks.authorDid]),
            activity,
            track[SegmentTracks.dataCid],
            group,
            siteKinds,
            segments,
            grouping,
        )
    }

    /**
     * Replaces [track]'s activity's efforts with its passes over the live segments of its group in [cells], so its efforts on a segment
     * archived since go, and promotes the segments it now has efforts on.
     */
    private fun JdbcTransaction.replaceEfforts(
        trackUri: String,
        track: TrackToMatch,
        grouped: SegmentSport.Grouped,
        pieces: List<List<TimedPoint>>,
        cells: Set<Long>,
    ) {
        val segments =
            if (cells.isEmpty()) emptyList()
            else
                Segments.join(SegmentCellIndex, JoinType.INNER, Segments.uri, SegmentCellIndex.segmentUri)
                    .select(Segments.uri, Segments.line, Segments.kind, Segments.authorDid)
                    .where {
                        (SegmentCellIndex.cell inList cells) and
                            (Segments.sport eq grouped.group) and
                            (Segments.status inList LIVE_STATUSES)
                    }
                    .withDistinct()
                    .map {
                        MatchLine(
                            it[Segments.uri],
                            it[Segments.line],
                            it[Segments.kind],
                            segmentImporter.isImporter(it[Segments.authorDid]),
                        )
                    }
        val activity = Activities.selectAll().where { Activities.uri eq track.activity }.first()
        val visibility = effortVisibility(activityTiers(activity))
        val day = startedOn(activity)
        // Passes starting in the same second on one segment are one effort, and that second is part of its id.
        val efforts =
            segments
                .flatMap { segment ->
                    val decoded = SegmentGeometry.decodePolyline(segment.line).orEmpty()
                    val ref = SegmentGeometry.resample(decoded)
                    pieces.flatMap { piece ->
                        passes(piece, ref, grouped.group, segment.kind).map { pass ->
                            // Only the importer's lines are measured, so nothing new is derived from athletes' segments.
                            val fit = if (segment.imported) passFit(piece, listOf(pass), decoded) else null
                            Pass(segment.id, pass.start.roundToLong(), pass, passElevation(piece, pass), fit)
                        }
                    }
                }
                .distinctBy { it.segment to it.offset }
        rewriteEfforts({ activityUri eq track.activity }) {
            insertEfforts(efforts, trackUri, track, grouped, visibility, day, activity[Activities.startedAt])
        }
        refreshBoardEfforts(BoardScope.Activity(track.activity))
        promoteSegments(efforts.map { it.segment }.toSet(), activeAthletes)
        // Efforts come in after the activity's own upsert, so a segment time goal's met mark is derived again here (goals/goal-marks).
        rederiveGoalMarks(track.author.value, clock)
    }

    /** Writes [efforts] of [track]'s activity, which started at [activityStart] (epoch ms), returning the segments they're on. */
    @Suppress("LongParameterList") // The efforts and what each row repeats.
    private fun insertEfforts(
        efforts: List<Pass>,
        trackUri: String,
        track: TrackToMatch,
        grouped: SegmentSport.Grouped,
        visibility: String,
        startedOn: String,
        activityStart: Long,
    ): List<String> {
        SegmentEfforts.batchInsert(efforts) { effort ->
            val (uri, offset, pass) = effort
            this[SegmentEfforts.id] = "${track.activity} $uri $offset"
            this[SegmentEfforts.segmentUri] = uri
            this[SegmentEfforts.activityUri] = track.activity
            this[SegmentEfforts.trackUri] = trackUri
            this[SegmentEfforts.authorDid] = track.author.value
            this[SegmentEfforts.sport] = grouped.group
            this[SegmentEfforts.eBike] = grouped.eBike
            this[SegmentEfforts.startOffsetS] = offset
            this[SegmentEfforts.elapsedS] = pass.elapsedSeconds
            this[SegmentEfforts.visibility] = visibility
            this[SegmentEfforts.startedOn] = startedOn
            this[SegmentEfforts.startedAt] = activityStart + offset * MILLIS_PER_SECOND
            this[SegmentEfforts.elevationGainM] = effort.elevation?.gain
            this[SegmentEfforts.elevationLossM] = effort.elevation?.loss
            this[SegmentEfforts.fitM] = effort.fit?.toShort()
        }
        return efforts.map { it.segment }
    }

    /**
     * Replaces [trackUri]'s candidate riders with the staged candidates of [track]'s group in [cells] that one of its [pieces] passes from
     * start to end, and makes each of those ridden once [candidateRiders] distinct athletes pass it.
     */
    private fun JdbcTransaction.replaceCandidateRiders(
        trackUri: String,
        track: TrackToMatch,
        grouped: SegmentSport.Grouped,
        pieces: List<List<TimedPoint>>,
        cells: Set<Long>,
    ) {
        val candidates =
            if (cells.isEmpty()) emptyList()
            else
                SegmentCandidateRows.join(SegmentCandidateCells, JoinType.INNER, SegmentCandidateRows.id, SegmentCandidateCells.candidateId)
                    .select(SegmentCandidateRows.id, SegmentCandidateRows.line, SegmentCandidateRows.kind)
                    .where { (SegmentCandidateCells.cell inList cells) and (SegmentCandidateRows.sport eq grouped.group) }
                    .withDistinct()
                    .map { MatchLine(it[SegmentCandidateRows.id], it[SegmentCandidateRows.line], it[SegmentCandidateRows.kind], true) }
        // Each passed candidate with the track's fit to it over all its passes (segments/trail-data-quality).
        val passed = candidates.mapNotNull { candidate ->
            val decoded = SegmentGeometry.decodePolyline(candidate.line).orEmpty()
            val ref = SegmentGeometry.resample(decoded)
            val byPiece = pieces.map { it to passes(it, ref, grouped.group, candidate.kind) }.filter { it.second.isNotEmpty() }
            if (byPiece.isEmpty()) return@mapNotNull null
            val distances = byPiece.mapNotNull { (piece, over) -> passFit(piece, over, decoded) }
            candidate.id to medianOf(distances.map(Int::toDouble))?.roundToInt()
        }
        deleteCandidateRiders { SegmentCandidateRiders.trackUri eq trackUri }
        SegmentCandidateRiders.batchInsert(passed) { (id, fit) ->
            this[SegmentCandidateRiders.candidateId] = id
            this[SegmentCandidateRiders.trackUri] = trackUri
            this[SegmentCandidateRiders.authorDid] = track.author.value
            this[SegmentCandidateRiders.fitM] = fit?.toShort()
        }
        markLinesForRefit(passed.filter { it.second != null }.map { it.first }, drop = false)
        for ((id, _) in passed) {
            val riders =
                SegmentCandidateRiders.select(SegmentCandidateRiders.authorDid)
                    .where { SegmentCandidateRiders.candidateId eq id }
                    .withDistinct()
                    .count()
            if (riders >= candidateRiders) SegmentCandidateRows.update({ SegmentCandidateRows.id eq id }) { it[ridden] = true }
        }
    }

    /**
     * [piece]'s passes over [ref], a segment or candidate of [group] and [kind], within that segment's tolerance
     * (segments/segment-efforts).
     */
    private fun passes(piece: List<TimedPoint>, ref: List<GeoPoint>, group: String, kind: String): List<SegmentPass> {
        val tolerance = SegmentSportGroup.passTolerance(group, kind)
        return SegmentGeometry.passes(
            piece,
            ref,
            startRadius = tolerance.startM.toDouble(),
            endRadius = tolerance.endM.toDouble(),
            corridor = tolerance.corridorM.toDouble(),
        )
    }

    /**
     * Replaces [track]'s activity's visits (sites/site-visits) with those its sites' kinds' visit rules give, and promotes the sites it now
     * visits: by [VisitRule.ENTRY], one to the live site whose centre is nearest its entry (the first position of its first piece) among
     * those whose radius contains it; by [VisitRule.APPROACH] (sites/summits), one to each live site in [cells] whose centre the track
     * comes within its radius of, at the first time it did, kept in whole seconds from the track's start; by [VisitRule.DWELL]
     * (sites/crags), one to the crag [cragVisit] gives. None when its activity may visit no kind. Each visit keeps the activity's local
     * date and its tiers ([visitTiers]).
     */
    private fun JdbcTransaction.replaceVisit(trackUri: String, track: TrackToMatch, pieces: List<List<TimedPoint>>, cells: Set<Long>) {
        SiteVisits.deleteWhere { activityUri eq track.activity }
        ActivityCrags.deleteWhere { activityUri eq track.activity }
        if (track.siteKinds.isEmpty()) return
        val activity = Activities.selectAll().where { Activities.uri eq track.activity }.first()
        val tiers = activityTiers(activity)
        val visited =
            listOfNotNull(entryVisit(track, pieces)?.let { it to null }) +
                approachVisits(track, pieces, cells) +
                listOfNotNull(cragVisit(trackUri, track, pieces, tiers)?.let { it to null })
        if (visited.isEmpty()) return
        insertVisits(track.activity, trackUri, track.author, startedOn(activity), tiers, visited)
    }

    /** Inserts [activity]'s [visited] sites, each with when it was reached, and promotes them. */
    private fun JdbcTransaction.insertVisits(
        activity: String,
        trackUri: String,
        author: Did,
        day: String,
        tiers: ActivityTiers,
        visited: List<Pair<ResultRow, Long?>>,
    ) {
        SiteVisits.batchInsert(visited, shouldReturnGeneratedValues = false) { (site, reached) ->
            this[SiteVisits.activityUri] = activity
            this[SiteVisits.siteUri] = site[Sites.uri]
            this[SiteVisits.trackUri] = trackUri
            this[SiteVisits.authorDid] = author.value
            this[SiteVisits.startedOn] = day
            this[SiteVisits.reachedS] = reached
            visitTiers(tiers, site[Sites.kind])(this)
        }
        promoteSites(visited.map { it.first[Sites.uri] })
    }

    /**
     * The crag [track] visits (sites/crags): the athlete's pick when it names a live crag of a kind the activity may visit within
     * [CragDwell.NEAR_M] of the track, none for a pick of none, and otherwise the one the dwell rule chooses. Lists the crags near the
     * track in [ActivityCrags] for the athlete's Crag strip.
     */
    private fun JdbcTransaction.cragVisit(
        trackUri: String,
        track: TrackToMatch,
        pieces: List<List<TimedPoint>>,
        tiers: ActivityTiers,
    ): ResultRow? {
        val kinds = track.siteKinds.filter { it in DWELL_KINDS }
        val box = CragDwell.searchBox(pieces)
        if (kinds.isEmpty() || box == null) return null
        val rows = liveSitesInBox(box, kinds).associateBy { it[Sites.uri] }
        val placement =
            CragDwell.place(
                pieces,
                rows.values.map { CragDwell.Crag(it[Sites.uri], it.siteCentre(), it[Sites.radiusM].toDouble(), it[Sites.firstIndexedAt]) },
            )
        ActivityCrags.batchInsert(placement.near, shouldReturnGeneratedValues = false) { near ->
            this[ActivityCrags.activityUri] = track.activity
            this[ActivityCrags.siteUri] = near.crag.uri
            this[ActivityCrags.trackUri] = trackUri
            this[ActivityCrags.authorDid] = track.author.value
            this[ActivityCrags.distanceM] = near.distance
            this[ActivityCrags.chosen] = near.crag == placement.chosen
        }
        val pick = tiers.exactRecord.crag
        val near = placement.near.map { it.crag.uri }.toSet()
        val chosen =
            when {
                pick == null -> placement.chosen?.uri
                pick.site == null -> null
                pick.site?.value in near -> pick.site?.value
                else -> placement.chosen?.uri
            }
        return chosen?.let(rows::get)
    }

    /** The live sites of [kinds] whose centre lies in [box] (south, west, north and east, in degrees). */
    private fun liveSitesInBox(box: DoubleArray, kinds: List<String>): List<ResultRow> {
        val (south, west, north, east) = box.map { (it * E7).roundToLong().toInt() }
        return Sites.select(Sites.uri, Sites.kind, Sites.latE7, Sites.lngE7, Sites.radiusM, Sites.firstIndexedAt)
            .where {
                (Sites.status inList LIVE_STATUSES) and
                    (Sites.kind inList kinds) and
                    Sites.latE7.between(south, north) and
                    Sites.lngE7.between(west, east)
            }
            .toList()
    }

    /**
     * Places [activity] at the crag it picked when it has no usable track (sites/crags), or queues its held track instead, which places it
     * with the pick. A pick alone gives a visit only while the athlete's segment matching is on, to a live crag of a kind the activity may
     * visit, for an activity that isn't a valid member of a combined one; it's kept under the track's URI the activity would have, so the
     * track's own matching later replaces it.
     */
    private suspend fun matchCragPick(activity: String) {
        val now = clock.now().toEpochMilliseconds()
        db.tx {
            val trackUri = trackOf(activity)
            if (usableSegmentTracks().andWhere { SegmentTracks.uri eq trackUri }.any()) {
                jobs.enqueueTrack(trackUri, now)
                return@tx
            }
            SiteVisits.deleteWhere { activityUri eq activity }
            ActivityCrags.deleteWhere { activityUri eq activity }
            // A track held for grouping alone means matching is off: no visit.
            if (heldSegmentTracks().andWhere { SegmentTracks.uri eq trackUri }.any()) return@tx
            val row = unclaimedActivityRow(activity) ?: return@tx
            val author = Did(AtUri(activity).authority)
            if (SegmentPrefs.select(SegmentPrefs.did).where { matchingOn(stringLiteral(author.value)) }.empty()) return@tx
            val kinds = SiteKinds.visitedBy(row[Activities.sport], row[Activities.subSport]).filter { it in DWELL_KINDS }
            if (kinds.isEmpty()) return@tx
            val tiers = activityTiers(row)
            val pick = tiers.exactRecord.crag?.site?.value ?: return@tx
            val site =
                Sites.select(Sites.uri, Sites.kind)
                    .where { (Sites.uri eq pick) and (Sites.status inList LIVE_STATUSES) and (Sites.kind inList kinds) }
                    .firstOrNull() ?: return@tx
            insertVisits(activity, trackUri, author, startedOn(row), tiers, listOf(site to null))
        }
    }

    /** The activity a segment track's URI belongs to: the one sharing its rkey. */
    private fun activityOfTrackUri(trackUri: String): String? {
        val uri = AtUri(trackUri)
        return uri.rkey?.let { AtUri.of(Did(uri.authority), Nsid.FEED_ACTIVITY, it).value }
    }

    /** Queues a `crag` job for the activity at [activity], when it's indexed and its sport may visit a crag. */
    private fun JdbcTransaction.enqueueCragPickOf(activity: String?) {
        if (activity == null) return
        val row = Activities.select(Activities.sport, Activities.subSport).where { Activities.uri eq activity }.firstOrNull() ?: return
        if (SiteKinds.visitedBy(row[Activities.sport], row[Activities.subSport]).any { it in DWELL_KINDS }) {
            jobs.enqueueCrag(activity, clock.now().toEpochMilliseconds())
        }
    }

    /** The live site of an entry-rule kind [track] may visit whose centre is nearest its entry, among those whose radius holds it. */
    private fun entryVisit(track: TrackToMatch, pieces: List<List<TimedPoint>>): ResultRow? {
        val kinds = track.siteKinds.filter { it in ENTRY_KINDS }
        val entry = pieces.firstOrNull { it.isNotEmpty() }?.first()?.point
        if (kinds.isEmpty() || entry == null) return null
        return liveSitesIn(listOf(SegmentCells.cellOf(entry.lat, entry.lng)), kinds)
            .map { it to SegmentGeometry.distanceMeters(it.siteCentre(), entry) }
            .filter { (row, distance) -> distance <= row[Sites.radiusM] }
            .minWithOrNull(compareBy({ it.second }, { it.first[Sites.firstIndexedAt] }, { it.first[Sites.uri] }))
            ?.first
    }

    /**
     * Each live site of an approach-rule kind [track] may visit, in [cells], that its [pieces] come within the site's radius of, with the
     * whole seconds from the track's start to the first time they did, in the order reached.
     */
    private fun approachVisits(track: TrackToMatch, pieces: List<List<TimedPoint>>, cells: Set<Long>): List<Pair<ResultRow, Long>> {
        val kinds = track.siteKinds.filter { it in APPROACH_KINDS }
        val start = pieces.firstOrNull { it.isNotEmpty() }?.first()?.t
        if (kinds.isEmpty() || cells.isEmpty() || start == null) return emptyList()
        return liveSitesIn(cells, kinds)
            .mapNotNull { row ->
                SegmentGeometry.firstApproach(pieces, row.siteCentre(), row[Sites.radiusM].toDouble())?.let { t ->
                    row to (t - start).roundToLong().coerceAtLeast(0)
                }
            }
            .sortedWith(compareBy({ it.second }, { it.first[Sites.uri] }))
    }

    /** The live sites of [kinds] with a cell among [cells], each once: their URI, kind, centre, radius and when first indexed. */
    private fun liveSitesIn(cells: Collection<Long>, kinds: List<String>): List<ResultRow> =
        Sites.join(SiteCells, JoinType.INNER, Sites.uri, SiteCells.siteUri)
            .select(Sites.uri, Sites.kind, Sites.latE7, Sites.lngE7, Sites.radiusM, Sites.firstIndexedAt)
            .where { (SiteCells.cell inList cells) and (Sites.status inList LIVE_STATUSES) and (Sites.kind inList kinds) }
            .withDistinct()
            .toList()

    /**
     * Sets a site visit's tiered columns from [activity], as written and as re-tiered: its tier (the narrowest of the activity's and its
     * Map category's), and, for a visit to a site of [kind] dive, the dive's conditions from every held tier with its Dive category's tier,
     * the only tier they're served at. A visit to a site of any other kind has no conditions, and its own tier stands for theirs.
     */
    private fun visitTiers(activity: ActivityTiers, kind: String): (UpdateBuilder<*>) -> Unit {
        val visitTier = activity.narrowestOf(DetailCategory.MAP)
        if (kind != SiteKind.DIVE) {
            return {
                it[SiteVisits.visibility] = visitTier
                it[SiteVisits.minTemperature] = null
                it[SiteVisits.visibilityCm] = null
                it[SiteVisits.maxDepthCm] = null
                it[SiteVisits.diveTier] = visitTier
            }
        }
        val conditions = activity.exactRecord.dive ?: ActivityDive()
        val diveTier = activity.narrowestOf(DetailCategory.DIVE)
        return {
            it[SiteVisits.visibility] = visitTier
            it[SiteVisits.minTemperature] = conditions.minTemperature
            it[SiteVisits.visibilityCm] = conditions.visibility
            it[SiteVisits.maxDepthCm] = conditions.maxDepth
            it[SiteVisits.diveTier] = diveTier
        }
    }

    /**
     * Queues a `track` job for each usable track, of a sport the site's kind admits, sharing a cell with the site at [siteUri], unless it's
     * no longer live.
     */
    private suspend fun matchSite(siteUri: String) {
        val now = clock.now().toEpochMilliseconds()
        db.tx {
            val kind =
                Sites.select(Sites.kind)
                    .where { (Sites.uri eq siteUri) and (Sites.status inList LIVE_STATUSES) }
                    .firstOrNull()
                    ?.get(Sites.kind)
                    ?.let(SiteKinds::of) ?: return@tx
            enqueueTracksIn(
                SiteCells.select(SiteCells.cell).where { SiteCells.siteUri eq siteUri }.map { it[SiteCells.cell] },
                now,
                exists(
                    Activities.select(Activities.uri).where {
                        (Activities.uri eq SegmentTracks.activityUri) and (Activities.sport inList kind.sports)
                    },
                ),
            )
        }
    }

    /**
     * Makes each of [uris] that is a proposed site active once visits to it come from enough distinct athletes: its kind's count, else
     * [activeAthletes].
     */
    private fun JdbcTransaction.promoteSites(uris: Collection<String>) {
        if (uris.isEmpty()) return
        val byKind = Sites.select(Sites.uri, Sites.kind).where { Sites.uri inList uris }.groupBy({ it[Sites.kind] }, { it[Sites.uri] })
        for ((kind, its) in byKind) {
            val athletes = SiteKinds.of(kind)?.activeAthletes ?: activeAthletes
            promoteBy(its, Sites.uri, Sites.status, SiteVisits.siteUri, SiteVisits.authorDid, athletes)
        }
    }

    /** Queues a `track` job for each usable track sharing a cell with the segment at [segmentUri], unless it's no longer live. */
    private suspend fun matchSegment(segmentUri: String) {
        val now = clock.now().toEpochMilliseconds()
        db.tx {
            val live = Segments.select(Segments.uri).where { (Segments.uri eq segmentUri) and (Segments.status inList LIVE_STATUSES) }.any()
            if (!live) return@tx
            enqueueTracksIn(
                SegmentCellIndex.select(SegmentCellIndex.cell)
                    .where { SegmentCellIndex.segmentUri eq segmentUri }
                    .map { it[SegmentCellIndex.cell] },
                now,
            )
        }
    }

    /** Queues a `track` job for each usable track sharing a cell with the staged candidate [candidateId], unless it's gone. */
    private suspend fun matchCandidate(candidateId: String) {
        val now = clock.now().toEpochMilliseconds()
        db.tx {
            enqueueTracksIn(
                SegmentCandidateCells.select(SegmentCandidateCells.cell)
                    .where { SegmentCandidateCells.candidateId eq candidateId }
                    .map { it[SegmentCandidateCells.cell] },
                now,
            )
        }
    }

    /** Queues a `track` job for each usable track with a cell in [cells] that also meets [also], when given. */
    private fun JdbcTransaction.enqueueTracksIn(cells: List<Long>, now: Long, also: Op<Boolean>? = null) {
        if (cells.isEmpty()) return
        usableSegmentTracks()
            .andWhere {
                val inCells =
                    exists(
                        SegmentTrackCells.select(SegmentTrackCells.cell).where {
                            (SegmentTrackCells.trackUri eq SegmentTracks.uri) and (SegmentTrackCells.cell inList cells)
                        },
                    )
                if (also == null) inCells else inCells and also
            }
            .map { it[SegmentTracks.uri] }
            .forEach { jobs.enqueueTrack(it, now) }
    }

    /** Re-tiers [activity]'s efforts and pairs; an activity gone or now a valid member loses them. */
    private fun JdbcTransaction.retier(activity: String) {
        val row = unclaimedActivityRow(activity)
        if (row == null) {
            dropSegmentUseOfActivity(activity)
            dropPairsOfActivities(listOf(activity))
            return
        }
        val tiers = activityTiers(row)
        val visibility = effortVisibility(tiers)
        SegmentEfforts.update({ SegmentEfforts.activityUri eq activity }) { it[SegmentEfforts.visibility] = visibility }
        refreshBoardEfforts(BoardScope.Activity(activity))
        // A visit's tiers depend on its site's kind (a dive's conditions), and an activity may have visits to sites of several kinds.
        SiteVisits.join(Sites, JoinType.INNER, SiteVisits.siteUri, Sites.uri)
            .select(SiteVisits.siteUri, Sites.kind)
            .where { SiteVisits.activityUri eq activity }
            .groupBy({ it[Sites.kind] }, { it[SiteVisits.siteUri] })
            .forEach { (kind, sites) ->
                val visits = visitTiers(tiers, kind)
                SiteVisits.update({ (SiteVisits.activityUri eq activity) and (SiteVisits.siteUri inList sites) }) { visits(it) }
            }
        retierPairs(tiers)
    }

    /** The narrowest of the activity's visibility and its Map and Pace/Speed categories', from the indexed rows. */
    private fun effortVisibility(activity: ActivityTiers): String = activity.narrowestOf(DetailCategory.MAP, DetailCategory.SPEED)

    /** The activity's local date, from its start and UTC offset. */
    private fun startedOn(activity: ResultRow): String {
        val record = AtJson.decodeFromString(ActivityRecord.serializer(), activity[Activities.record])
        val offset = ZoneOffset.ofTotalSeconds((record.utcOffset ?: 0) * SECONDS_PER_MINUTE)
        return java.time.Instant.ofEpochMilli(record.startedAt.toEpochMilliseconds()).atOffset(offset).toLocalDate().toString()
    }

    private val TimedPoint.point
        get() = GeoPoint(lat, lng)

    companion object {
        /** How many distinct athletes' efforts make a proposed segment active, unless configured otherwise. */
        const val DEFAULT_ACTIVE_ATHLETES = 3

        /** How long a segment may stay proposed before it's archived. */
        val ARCHIVE_AFTER = 180.days

        private val STATUS_INTERVAL = 1.hours
        private const val SECONDS_PER_MINUTE = 60
        private const val MILLIS_PER_SECOND = 1000L
        private val POLL_INTERVAL = 2.seconds

        /** The site kinds visited by entry position, and by closest approach (sites/summits). */
        private val ENTRY_KINDS = SiteKinds.ruledBy(VisitRule.ENTRY).toSet()
        private val APPROACH_KINDS = SiteKinds.ruledBy(VisitRule.APPROACH).toSet()

        /** The site kinds visited by dwell time, crags (sites/crags). */
        private val DWELL_KINDS = SiteKinds.ruledBy(VisitRule.DWELL).toSet()

        private const val E7 = 1e7
    }
}

/**
 * A segment track blob's pieces, or [IllegalArgumentException] when it isn't a valid track: it doesn't decode, a piece's arrays (its
 * altitudes included, when it has them) don't line up, or a piece's times are negative or go backwards. Times may repeat, since they're
 * whole seconds. A missing altitude sample stays null.
 */
internal fun segmentTrackPieces(bytes: ByteArray): List<List<TimedPoint>> =
    AtJson.decodeFromString(SegmentTrackData.serializer(), bytes.decodeToString()).pieces.map { piece ->
        require(piece.lat.size == piece.t.size && piece.lng.size == piece.t.size) { "a piece's arrays don't line up" }
        require(piece.t.all { it >= 0 }) { "a piece's times are negative" }
        require(piece.t.zipWithNext().all { (a, b) -> b >= a }) { "a piece's times go backwards" }
        val alt = piece.alt
        require(alt == null || alt.size == piece.t.size) { "a piece's altitudes don't line up" }
        piece.t.indices.map {
            TimedPoint(
                piece.lat[it].e7ToDegrees(),
                piece.lng[it].e7ToDegrees(),
                piece.t[it].toDouble(),
                alt?.get(it)?.let { cm -> cm / CM_PER_M },
            )
        }
    }

private const val CM_PER_M = 100.0

/**
 * The pieces ([segmentTrackPieces]) of [author]'s segment track blob [dataCid], read from their `self` space, or null when the space
 * doesn't have it or it isn't a valid track, which [onInvalid] hears. For readers that skip a track they can't read; the `track` job, which
 * retries a missing blob and drops what an invalid one gave, reads it itself.
 */
internal suspend fun SpaceBlobs.segmentTrackPiecesOf(
    author: Did,
    dataCid: String,
    onInvalid: (IllegalArgumentException) -> Unit,
): List<List<TimedPoint>>? {
    val blob = fetch(SpaceUri.of(author, Nsid.SPACE_ATHLETE, AthleteSpace.SELF), author, dataCid) ?: return null
    return try {
        segmentTrackPieces(blob.bytes)
    } catch (e: IllegalArgumentException) {
        onInvalid(e)
        null
    }
}
