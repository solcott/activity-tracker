package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.api.SpaceBlobs
import io.github.solcott.activitytracker.appview.api.combinedIntoOf
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ClubEventActivities
import io.github.solcott.activitytracker.appview.db.ClubEvents
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.ClubRsvps
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.SegmentTracks
import io.github.solcott.activitytracker.appview.db.groupableTracks
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSport
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import io.github.solcott.activitytracker.location.TimedPoint
import io.github.solcott.activitytracker.location.TrackMath
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.exists
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.andWhere
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.slf4j.LoggerFactory

/**
 * The [SegmentMatcher]'s `event` job (clubs/club-events "Recorded activities are linked to the event"): links an attendee's activity to the
 * club events they answered. A link needs all of:
 * - the athlete answered Going or Maybe and is a confirmed member of a club the AppView fully reads;
 * - their track is groupable (grouping Connected or Anyone, the activity not left out of its group), so its data may be used at all;
 * - the event is an uncancelled workout with a sport group, the activity's [SegmentSport] group;
 * - the activity's exact start is within [WINDOW] of the event's start;
 * - its shown track comes within [MEETING_RADIUS_M] of the meeting point in its first [MEETING_SPAN_S], or it has an effort on the event's
 *   route segment.
 *
 * Unlike a pair, a link involves no other athlete, so it has no follow rule. Each link keeps the activity's partner tier
 * ([pairVisibility]), which `tiers` jobs keep current, and is rechecked when read. A track subject replaces its activity's links; an event
 * subject drops the event's links and queues nothing: it links its attendees' tracks again directly.
 */
internal class EventLinker(private val db: Database, private val blobs: SpaceBlobs, private val clock: Clock) {
    private val log = LoggerFactory.getLogger(EventLinker::class.java)

    /** One groupable track and what linking reads of its activity. */
    private data class Track(
        val uri: String,
        val author: Did,
        val activity: String,
        val dataCid: String,
        val group: String,
        /** Epoch millis. */
        val start: Long,
        val visibility: String,
    )

    /** An event [track]'s athlete answered that it could be linked to by time and sport. */
    private data class Event(val uri: String, val club: String, val lat: Int?, val lng: Int?, val route: String?)

    suspend fun link(subject: String) {
        val uri = runCatching { AtUri(subject) }.getOrNull() ?: return
        if (uri.collection == Nsid.CALENDAR_EVENT) linkEvent(subject) else linkTrack(subject)
    }

    /** Links again each attendee's groupable track that started near [eventUri], after dropping the event's links. */
    private suspend fun linkEvent(eventUri: String) {
        val tracks = db.tx {
            ClubEventActivities.deleteWhere { ClubEventActivities.eventUri eq eventUri }
            attendeeTracksOf(eventUri)
        }
        tracks.forEach { linkTrack(it) }
    }

    /** Replaces the links of [trackUri]'s activity with the events it went to. */
    private suspend fun linkTrack(trackUri: String) {
        val track =
            db.tx {
                trackOf(trackUri).also { if (it == null) dropLinksOfTrack(trackUri) }
            } ?: return
        val events = db.tx { eventsOf(track) }
        val routed = db.tx { events.filter { it.route != null && hasEffort(track.activity, it.route) }.map { it.uri }.toSet() }
        val needPoints = events.filter { it.uri !in routed && it.lat != null && it.lng != null }
        val start = if (needPoints.isEmpty()) emptyList() else startOf(track)
        val linked = events.filter { it.uri in routed || nearMeeting(start, it) }
        val now = clock.now().toEpochMilliseconds()
        db.tx {
            // Consent, the answer or the track may have changed while the blob was fetched.
            if (trackOf(trackUri) != track) return@tx
            val still = eventsOf(track).map { it.uri }.toSet()
            ClubEventActivities.deleteWhere { activityUri eq track.activity }
            ClubEventActivities.batchInsert(linked.filter { it.uri in still }, shouldReturnGeneratedValues = false) { event ->
                this[ClubEventActivities.eventUri] = event.uri
                this[ClubEventActivities.activityUri] = track.activity
                this[ClubEventActivities.clubDid] = event.club
                this[ClubEventActivities.athleteDid] = track.author.value
                this[ClubEventActivities.visibility] = track.visibility
                this[ClubEventActivities.linkedAt] = now
            }
        }
    }

    /** Whether any point of [start] lies within [MEETING_RADIUS_M] of [event]'s meeting point. */
    private fun nearMeeting(start: List<TimedPoint>, event: Event): Boolean {
        if (event.lat == null || event.lng == null) return false
        val la = event.lat / E7
        val ln = event.lng / E7
        return start.any { TrackMath.distanceMeters(it.lat, it.lng, la, ln) <= MEETING_RADIUS_M }
    }

    /** [track]'s points in the first [MEETING_SPAN_S] of what it shows (after any privacy zone at its start), or none when unreadable. */
    @Suppress("ReturnCount") // Its points, or why there are none.
    private suspend fun startOf(track: Track): List<TimedPoint> {
        val space = SpaceUri.of(track.author, Nsid.SPACE_ATHLETE, AthleteSpace.SELF)
        val blob = blobs.fetch(space, track.author, track.dataCid) ?: return emptyList()
        val points =
            try {
                segmentTrackPieces(blob.bytes).flatten()
            } catch (e: IllegalArgumentException) {
                log.info("Segment track {} isn't a valid track, so it links to no event: {}", track.uri, e.message)
                return emptyList()
            }
        val first = points.minOfOrNull { it.t } ?: return emptyList()
        return points.filter { it.t <= first + MEETING_SPAN_S }
    }

    private fun JdbcTransaction.hasEffort(activity: String, segment: String): Boolean =
        !SegmentEfforts.select(SegmentEfforts.id)
            .where { (SegmentEfforts.activityUri eq activity) and (SegmentEfforts.segmentUri eq segment) }
            .limit(1)
            .empty()

    private fun JdbcTransaction.dropLinksOfTrack(trackUri: String) {
        SegmentTracks.select(SegmentTracks.activityUri)
            .where { SegmentTracks.uri eq trackUri }
            .firstOrNull()
            ?.let { row ->
                ClubEventActivities.deleteWhere { activityUri eq row[SegmentTracks.activityUri] }
            }
    }

    /** The groupable track at [trackUri], if its activity is indexed, isn't a valid member of a combined one and has a sport group. */
    @Suppress("ReturnCount") // Each reason a track can't link.
    private fun JdbcTransaction.trackOf(trackUri: String): Track? {
        val track = groupableTracks().andWhere { SegmentTracks.uri eq trackUri }.firstOrNull() ?: return null
        val activity = track[SegmentTracks.activityUri]
        val row = Activities.selectAll().where { Activities.uri eq activity }.firstOrNull() ?: return null
        if (combinedIntoOf(listOf(activity)).isNotEmpty()) return null
        val group = SegmentSport.of(row[Activities.sport], row[Activities.subSport])?.group ?: return null
        val tiers = activityTiers(row)
        return Track(
            uri = trackUri,
            author = Did(track[SegmentTracks.authorDid]),
            activity = activity,
            dataCid = track[SegmentTracks.dataCid],
            group = group,
            start = tiers.exactRecord.startedAt.toEpochMilliseconds(),
            visibility = pairVisibility(tiers),
        )
    }

    /** The events [track]'s athlete answered Going or Maybe, as a confirmed member, that it could go to by time, sport and kind. */
    private fun JdbcTransaction.eventsOf(track: Track): List<Event> =
        ClubEvents.join(ClubRsvps, JoinType.INNER) {
                (ClubRsvps.clubDid eq ClubEvents.clubDid) and (ClubRsvps.eventRkey eq ClubEvents.rkey)
            }
            .select(ClubEvents.uri, ClubEvents.clubDid, ClubEvents.meetingLat, ClubEvents.meetingLng, ClubEvents.routeUri)
            .where {
                (ClubRsvps.authorDid eq track.author.value) and
                    linkable() and
                    (ClubEvents.sportGroup eq track.group) and
                    (ClubEvents.startsAt greaterEq track.start - WINDOW.inWholeMilliseconds) and
                    (ClubEvents.startsAt lessEq track.start + WINDOW.inWholeMilliseconds)
            }
            .map {
                Event(
                    it[ClubEvents.uri],
                    it[ClubEvents.clubDid],
                    it[ClubEvents.meetingLat],
                    it[ClubEvents.meetingLng],
                    it[ClubEvents.routeUri]?.takeIf { uri -> AtUri(uri).collection == Nsid.FEED_SEGMENT },
                )
            }

    /**
     * The groupable tracks of [eventUri]'s attendees (Going or Maybe, confirmed) whose activities' indexed start lies within a day of the
     * event's, which narrows to [WINDOW] on their exact starts when each is linked (an indexed start may be the local day's midnight).
     */
    private fun JdbcTransaction.attendeeTracksOf(eventUri: String): List<String> {
        val event =
            ClubEvents.select(ClubEvents.clubDid, ClubEvents.rkey, ClubEvents.startsAt)
                .where { (ClubEvents.uri eq eventUri) and ClubEvents.startsAt.isNotNull() }
                .firstOrNull()
        val start = event?.get(ClubEvents.startsAt) ?: return emptyList()
        val attendees =
            ClubRsvps.select(ClubRsvps.authorDid)
                .where {
                    (ClubRsvps.clubDid eq event[ClubEvents.clubDid]) and
                        (ClubRsvps.eventRkey eq event[ClubEvents.rkey]) and
                        (ClubRsvps.status inList ATTENDING)
                }
                .map { it[ClubRsvps.authorDid] }
        return if (attendees.isEmpty()) emptyList() else attendeeTracks(attendees, start)
    }

    private fun attendeeTracks(attendees: List<String>, start: Long): List<String> =
        groupableTracks()
            .adjustColumnSet { join(Activities, JoinType.INNER, SegmentTracks.activityUri, Activities.uri) }
            .andWhere {
                (SegmentTracks.authorDid inList attendees) and
                    (Activities.startedAt greaterEq start - START_SLACK.inWholeMilliseconds) and
                    (Activities.startedAt lessEq start + START_SLACK.inWholeMilliseconds)
            }
            .map { it[SegmentTracks.uri] }

    companion object {
        /** How far an activity's start may be from the event's. */
        val WINDOW = 30.minutes
        private val START_SLACK = 1.days
        const val MEETING_RADIUS_M = 500.0
        /** Seconds of the shown track that must pass the meeting point. */
        const val MEETING_SPAN_S = 900.0
        private const val E7 = 1e7

        /** RSVP statuses that count as going to an event. */
        val ATTENDING = listOf(CalendarRsvpStatus.GOING, CalendarRsvpStatus.INTERESTED)
    }
}

/**
 * The rule a link's event and answer must still meet (the outer query joins [ClubEvents] and [ClubRsvps]): the event is indexed, an
 * uncancelled workout, its club fully read, and the answer Going or Maybe from a confirmed member. Shared by [EventLinker] and the views,
 * which recheck links when read.
 */
internal fun linkable(): Op<Boolean> =
    ClubEvents.cid.isNotNull() and
        (ClubEvents.kind eq ClubEventKind.WORKOUT) and
        ClubEvents.sportGroup.isNotNull() and
        notCancelled() and
        (ClubRsvps.status inList EventLinker.ATTENDING) and
        exists(
            ClubMembers.select(ClubMembers.memberDid).where {
                (ClubMembers.clubDid eq ClubEvents.clubDid) and
                    (ClubMembers.memberDid eq ClubRsvps.authorDid) and
                    (ClubMembers.hasMembership eq true) and
                    (ClubMembers.confirmed eq true)
            },
        ) and
        exists(Clubs.select(Clubs.did).where { (Clubs.did eq ClubEvents.clubDid) and (Clubs.access eq ClubAccess.FULL) })

/** The outer query's [ClubEvents] row isn't cancelled (an absent status reads as scheduled). */
internal fun notCancelled(): Op<Boolean> = ClubEvents.status.isNull() or (ClubEvents.status neq CalendarEventStatus.CANCELLED)
