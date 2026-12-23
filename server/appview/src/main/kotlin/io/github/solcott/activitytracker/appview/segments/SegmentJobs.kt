package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.Paths
import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.SegmentJobFailures
import io.github.solcott.activitytracker.appview.db.SegmentMatchJobs
import io.github.solcott.activitytracker.appview.db.SegmentTracks
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.heldTrack
import kotlinx.coroutines.channels.Channel
import org.jetbrains.exposed.v1.core.ColumnSet
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.exists
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.intLiteral
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.longLiteral
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.notExists
import org.jetbrains.exposed.v1.core.plus
import org.jetbrains.exposed.v1.core.stringLiteral
import org.jetbrains.exposed.v1.core.times
import org.jetbrains.exposed.v1.jdbc.Query
import org.jetbrains.exposed.v1.jdbc.batchUpsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert

/** The queued job of [kind] for [subject]: a job's identity in [SegmentMatchJobs]. */
internal fun queuedJob(kind: String, subject: String): Op<Boolean> =
    (SegmentMatchJobs.kind eq kind) and (SegmentMatchJobs.subjectUri eq subject)

/** The job of [kind] for [subject] that gave up: its identity in [SegmentJobFailures]. */
internal fun failedJob(kind: String, subject: String): Op<Boolean> =
    (SegmentJobFailures.kind eq kind) and (SegmentJobFailures.subjectUri eq subject)

/**
 * The [SegmentMatcher]'s durable queue ([SegmentMatchJobs]). The indexer enqueues in the transaction of the change that calls for a match,
 * (each call must run in one), and each enqueue wakes the matcher. A job is keyed by its kind and subject, so enqueueing one already
 * waiting just makes it due now.
 */
@Suppress("TooManyFunctions") // One enqueue per job kind, and the operator operations (admin/job-queues).
class SegmentJobs(
    /** Whether terrain tiles are configured, so new and re-lined segments are given terrain elevation (segments/segment-elevation). */
    val terrain: Boolean = false,
) {
    /** Signals the matcher that a job was enqueued. */
    internal val wakeups = Channel<Unit>(Channel.CONFLATED)

    /** Match the segment track at [trackUri] against the segments it passes, replacing its activity's efforts. */
    fun enqueueTrack(trackUri: String, now: Long) = enqueue(TRACK, trackUri, now)

    /** Match a new or changed segment against the usable segment tracks that pass near it. */
    fun enqueueSegment(segmentUri: String, now: Long) = enqueue(SEGMENT, segmentUri, now)

    /** Sample terrain elevation along a new or re-lined segment's line; nothing without terrain tiles. */
    fun enqueueElevation(segmentUri: String, now: Long) {
        if (terrain) enqueue(ELEVATION, segmentUri, now)
    }

    /** Sample terrain along a new or re-lined path's pieces (segments/path-profile); nothing without terrain tiles. */
    fun enqueuePathElevation(pathUri: String, now: Long) {
        if (terrain) enqueue(PATH_ELEVATION, pathUri, now)
    }

    /**
     * Sample terrain along every path matching [where], in one statement; nothing without terrain tiles. Paths already queued keep their
     * place. Returns how many were queued.
     */
    fun enqueuePathElevations(where: Op<Boolean>, now: Long): Int {
        if (!terrain) return 0
        val queued =
            SegmentMatchJobs.select(SegmentMatchJobs.kind).where {
                (SegmentMatchJobs.kind eq PATH_ELEVATION) and (SegmentMatchJobs.subjectUri eq Paths.uri)
            }
        return insertJobs(
            Paths.select(stringLiteral(PATH_ELEVATION), Paths.uri, longLiteral(now), intLiteral(0)).where(where and notExists(queued)),
        )
    }

    /**
     * Sample terrain elevation along every segment matching [where], in one statement; nothing without terrain tiles. Segments already
     * queued for it keep their place, so a restart doesn't push them back. Returns how many were queued.
     */
    fun enqueueElevations(where: Op<Boolean>, now: Long): Int {
        if (!terrain) return 0
        val segments =
            Segments.select(stringLiteral(ELEVATION), Segments.uri, longLiteral(now), intLiteral(0)).where(unqueuedElevations(where))
        return insertJobs(segments)
    }

    /** The segments matching [where] with no `elevation` job queued: what [enqueueElevations] would queue. */
    internal fun unqueuedElevations(where: Op<Boolean>): Op<Boolean> {
        val queued =
            SegmentMatchJobs.select(SegmentMatchJobs.kind).where {
                (SegmentMatchJobs.kind eq ELEVATION) and (SegmentMatchJobs.subjectUri eq Segments.uri)
            }
        return where and notExists(queued)
    }

    /**
     * Match every segment track some purpose may read now (`heldSegmentTracks`), or only those whose activity is of [sport], in one
     * statement (admin/job-queues). Tracks already queued keep their place. Returns how many were queued.
     */
    fun enqueueTracks(now: Long, sport: String? = null): Int {
        val tracks = unqueuedTracks(sport)
        return insertJobs(
            tracks.source.select(stringLiteral(TRACK), SegmentTracks.uri, longLiteral(now), intLiteral(0)).where(tracks.where),
        )
    }

    /** The held segment tracks, of [sport]'s activities when given, with no `track` job queued: what [enqueueTracks] would queue. */
    internal fun unqueuedTracks(sport: String?): Scope {
        val queued =
            SegmentMatchJobs.select(SegmentMatchJobs.kind).where {
                (SegmentMatchJobs.kind eq TRACK) and (SegmentMatchJobs.subjectUri eq SegmentTracks.uri)
            }
        val held = heldTrack() and notExists(queued)
        return if (sport == null) Scope(SegmentTracks, held)
        else
            Scope(
                SegmentTracks.join(Activities, JoinType.INNER, SegmentTracks.activityUri, Activities.uri),
                held and (Activities.sport eq sport),
            )
    }

    /**
     * Match every held segment track whose activity has an effort stored at another start than the activity's record tells now, in one
     * statement. Tracks already queued keep their place. Returns how many were queued.
     */
    fun enqueueMisdatedTracks(now: Long): Int {
        val misdated =
            SegmentEfforts.join(Activities, JoinType.INNER, SegmentEfforts.activityUri, Activities.uri).select(SegmentEfforts.id).where {
                (SegmentEfforts.trackUri eq SegmentTracks.uri) and
                    (SegmentEfforts.startedAt neq Activities.startedAt + SegmentEfforts.startOffsetS * longLiteral(MILLIS_PER_SECOND))
            }
        val tracks = unqueuedTracks(sport = null)
        return insertJobs(
            tracks.source
                .select(stringLiteral(TRACK), SegmentTracks.uri, longLiteral(now), intLiteral(0))
                .where(tracks.where and exists(misdated)),
        )
    }

    /** Rows of [source] matching [where]. */
    internal class Scope(val source: ColumnSet, val where: Op<Boolean>)

    private fun insertJobs(rows: Query): Int {
        val count =
            SegmentMatchJobs.insert(
                rows,
                listOf(SegmentMatchJobs.kind, SegmentMatchJobs.subjectUri, SegmentMatchJobs.enqueuedAt, SegmentMatchJobs.attempts),
            ) ?: 0
        if (count > 0) wakeups.trySend(Unit)
        return count
    }

    /**
     * Makes a retrying job due [now], keeping its attempts and last error so a further failure continues its backoff (admin/job-queues).
     * False when no such job is retrying. A run of it in progress doesn't dequeue it, since it's due at another time now.
     */
    fun retryNow(kind: String, subject: String, now: Long): Boolean {
        val updated =
            SegmentMatchJobs.update({ queuedJob(kind, subject) and SegmentMatchJobs.firstFailedAt.isNotNull() }) {
                it[enqueuedAt] = now
            }
        if (updated > 0) wakeups.trySend(Unit)
        return updated > 0
    }

    /**
     * Queues the job that gave up for [kind] and [subject] afresh and removes it as a failed job. False when there's no such failed job.
     */
    fun requeue(kind: String, subject: String, now: Long): Boolean {
        val deleted = SegmentJobFailures.deleteWhere { failedJob(kind, subject) }
        if (deleted > 0) enqueue(kind, subject, now)
        return deleted > 0
    }

    /** Requeues the [limit] oldest failed jobs of [kind], as [requeue] does each; how many. */
    fun requeueFailed(kind: String, now: Long, limit: Int = REQUEUE_LIMIT): Int {
        val subjects =
            SegmentJobFailures.select(SegmentJobFailures.subjectUri)
                .where { SegmentJobFailures.kind eq kind }
                .orderBy(SegmentJobFailures.failedAt to SortOrder.ASC, SegmentJobFailures.subjectUri to SortOrder.ASC)
                .limit(limit)
                .map { it[SegmentJobFailures.subjectUri] }
        if (subjects.isEmpty()) return 0
        SegmentJobFailures.deleteWhere { (SegmentJobFailures.kind eq kind) and (subjectUri inList subjects) }
        SegmentMatchJobs.batchUpsert(subjects, shouldReturnGeneratedValues = false) { subject ->
            this[SegmentMatchJobs.kind] = kind
            this[SegmentMatchJobs.subjectUri] = subject
            this[SegmentMatchJobs.enqueuedAt] = now
            this[SegmentMatchJobs.attempts] = 0
            this[SegmentMatchJobs.lastError] = null
            this[SegmentMatchJobs.firstFailedAt] = null
        }
        wakeups.trySend(Unit)
        return subjects.size
    }

    /** Count each new or changed staged candidate's riders among the usable segment tracks that pass near it, in one batched statement. */
    fun enqueueCandidates(candidateIds: Collection<String>, now: Long) {
        if (candidateIds.isEmpty()) return
        SegmentMatchJobs.batchUpsert(candidateIds, shouldReturnGeneratedValues = false) { id ->
            this[SegmentMatchJobs.kind] = CANDIDATE
            this[SegmentMatchJobs.subjectUri] = id
            this[SegmentMatchJobs.enqueuedAt] = now
            this[SegmentMatchJobs.attempts] = 0
            this[SegmentMatchJobs.lastError] = null
            this[SegmentMatchJobs.firstFailedAt] = null
        }
        wakeups.trySend(Unit)
    }

    /** Recompute the visibility of an activity's efforts from its indexed record, details and streams. */
    fun enqueueTiers(activityUri: String, now: Long) = enqueue(TIERS, activityUri, now)

    /** Match a new or moved dive site against the usable dive tracks that pass near it (sites/site-visits). */
    fun enqueueSite(siteUri: String, now: Long) = enqueue(SITE, siteUri, now)

    /**
     * Place an activity at a crag again after its crag pick changed (sites/crags): its held track is matched again, or, with none, the pick
     * alone gives its visit.
     */
    fun enqueueCrag(activityUri: String, now: Long) = enqueue(CRAG, activityUri, now)

    /**
     * Place an activity at a venue again after its venue pick changed (sites/venues): its held track is matched again, or, with none, the
     * pick alone gives its visit. Runs the same placement as [enqueueCrag], which places both picks.
     */
    fun enqueueVenue(activityUri: String, now: Long) = enqueue(VENUE, activityUri, now)

    /**
     * Recompute every imported line's fit and each dataset's quality (segments/trail-data-quality): one job however often it's queued, due
     * [now] or at once if it's already waiting.
     */
    fun enqueueQuality(now: Long) = enqueue(QUALITY, QUALITY_SUBJECT, now)

    /** Pair a groupable segment track's activity with other athletes' done together with it (feed/group-activities). */
    fun enqueueGroup(trackUri: String, now: Long) = enqueue(GROUP, trackUri, now)

    /**
     * Find club event links again (clubs/club-events): [subject] is a groupable segment track, whose activity's links are replaced, or a
     * club event (`community.lexicon.calendar.event`), whose attendees' tracks are linked again.
     */
    fun enqueueEventLinks(subject: String, now: Long) = enqueue(EVENT, subject, now)

    private fun enqueue(kind: String, subject: String, now: Long) {
        SegmentMatchJobs.upsert {
            it[SegmentMatchJobs.kind] = kind
            it[subjectUri] = subject
            it[enqueuedAt] = now
            it[attempts] = 0
            it[lastError] = null
            it[firstFailedAt] = null
        }
        wakeups.trySend(Unit)
    }

    companion object {
        private const val MILLIS_PER_SECOND = 1000L
        const val TRACK = "track"
        const val SEGMENT = "segment"
        const val CANDIDATE = "candidate"
        const val TIERS = "tiers"
        const val GROUP = "group"
        const val SITE = "site"
        const val ELEVATION = "elevation"
        const val PATH_ELEVATION = "path-elevation"
        const val QUALITY = "quality"
        const val EVENT = "event"
        const val CRAG = "crag"
        const val VENUE = "venue"

        /** The `quality` job's one subject: it covers every dataset. */
        const val QUALITY_SUBJECT = "datasets"

        /** Every kind, for the metrics' per-kind gauges. */
        val KINDS = listOf(TRACK, SEGMENT, CANDIDATE, TIERS, GROUP, EVENT, SITE, CRAG, VENUE, ELEVATION, PATH_ELEVATION, QUALITY)

        /** The kinds that sample terrain, which run only with terrain tiles. */
        val TERRAIN_KINDS = setOf(ELEVATION, PATH_ELEVATION)

        /** The most failed jobs [requeueFailed] requeues at once, so one request's transaction stays small. */
        const val REQUEUE_LIMIT = 500
    }
}
