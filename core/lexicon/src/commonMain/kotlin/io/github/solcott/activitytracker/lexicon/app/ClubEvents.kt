package io.github.solcott.activitytracker.lexicon.app

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.XrpcProcedure
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.lexicon.community.of
import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Club events (clubs/club-events): the community calendar's events a club writes into its events space, a `calendar.collection` space
 * ([Nsid.SPACE_CLUB_EVENTS]), with our own details beside them, and members' RSVPs.
 */

/** Known values of [ClubEventDetailsRecord.kind] and [ClubEventView.kind]. An open string: unknown reads as [WORKOUT]. */
object ClubEventKind {
    /** A group ride, run or ski day, which recorded activities are linked to. */
    const val WORKOUT = "workout"
    /** Trail work or a clean-up. */
    const val WORKDAY = "workday"
    const val SOCIAL = "social"

    /** Every kind, in the order a form offers them. */
    val all = listOf(WORKOUT, WORKDAY, SOCIAL)

    /** [kind] as a reader treats it. */
    fun of(kind: String?): String = kind?.takeIf { it in all } ?: WORKOUT
}

/**
 * `app.activitytracker.club.eventDetails`: what a club event needs beyond the community calendar's, written as the club into its own copy
 * of its [Nsid.SPACE_CLUB_EVENTS] space, keyed with the event's own key. Only the club's own copy counts.
 */
@Immutable
@Serializable
data class ClubEventDetailsRecord(
    /** A [ClubEventKind] value. */
    val kind: String,
    /** The meeting point's IANA time zone, such as `America/Denver`. */
    val timeZone: String,
    val createdAt: Instant,
    /** A segment sport group ([SegmentSportGroup]); required for a workout. */
    val sportGroup: String? = null,
    /** A `feed.segment` or `feed.path`. */
    val route: StrongRef? = null,
    /** At most [MAX_PACE_GROUPS], in order. */
    val paceGroups: List<PaceGroup>? = null,
    /** [MIN_CAP] to [MAX_CAP]; null means no cap. */
    val cap: Int? = null,
    /** Shared by a weekly series' occurrences. */
    val seriesId: String? = null,
    @SerialName($$"$type") val type: String = Nsid.CLUB_EVENT_DETAILS,
) {
    /** `app.activitytracker.club.eventDetails#paceGroup`. */
    @Immutable
    @Serializable
    data class PaceGroup(
        /** Stable within the event; [ClubRsvpDetailsRecord.paceGroup] names it. At most [MAX_ID_LENGTH] characters. */
        val id: String,
        /** At most [MAX_PACE_GROUP_NAME_GRAPHEMES] graphemes. */
        val name: String,
        /** Target average speed, in mm/s. */
        val pace: Int? = null,
    )

    companion object {
        const val MAX_PACE_GROUPS = 6
        const val MAX_PACE_GROUP_NAME_GRAPHEMES = 40
        const val MAX_PACE_GROUP_NAME_LENGTH = 400
        const val MAX_ID_LENGTH = 64
        const val MIN_CAP = 1
        const val MAX_CAP = 500
    }
}

/**
 * `app.activitytracker.club.rsvpDetails`: the pace group a member chose with their `calendar.rsvp`, in their own copy of the club's
 * [Nsid.SPACE_CLUB_EVENTS] space, keyed like the RSVP.
 */
@Immutable
@Serializable
data class ClubRsvpDetailsRecord(
    /** The id of one of the event's [ClubEventDetailsRecord.PaceGroup]s. */
    val paceGroup: String,
    val createdAt: Instant,
    @SerialName($$"$type") val type: String = Nsid.CLUB_RSVP_DETAILS,
)

/** `app.activitytracker.club.defs#meetingPoint`: in 1e-7 degrees. */
@Immutable @Serializable data class ClubEventMeetingPoint(val lat: Int, val lng: Int, val name: String? = null)

/** Known values of [ClubEventRoute.kind]. */
object ClubEventRouteKind {
    const val SEGMENT = "segment"
    const val PATH = "path"
}

/** `app.activitytracker.club.defs#eventRoute`: [line] is a Google encoded polyline at precision 5. */
@Immutable @Serializable data class ClubEventRoute(val uri: AtUri, val kind: String, val name: String? = null, val line: String? = null)

/** `app.activitytracker.club.defs#paceGroupView`: [pace] in mm/s. */
@Immutable @Serializable data class PaceGroupView(val id: String, val name: String, val goingCount: Int, val pace: Int? = null)

/** `app.activitytracker.club.defs#eventViewerState`: a confirmed member's own answer. */
@Immutable
@Serializable
data class ClubEventViewerState(
    /** A `CalendarRsvpStatus` value; null when they haven't answered. */
    val rsvp: String? = null,
    val paceGroup: String? = null,
    /** 1 is next, when they answered Going past the cap. */
    val waitlistPlace: Int? = null,
)

/** `app.activitytracker.club.defs#eventView`: a club event as the viewer may see it. */
@Immutable
@Serializable
data class ClubEventView(
    /** Repo-style (`at://<club>/community.lexicon.calendar.event/<key>`). */
    val uri: AtUri,
    val cid: Cid,
    val club: Did,
    val name: String,
    val startsAt: Instant,
    val endsAt: Instant,
    /** A `CalendarEventStatus` value. */
    val status: String,
    /** A [ClubEventKind] value. */
    val kind: String,
    /** IANA; UTC for an event without details. */
    val timeZone: String,
    val paceGroups: List<PaceGroupView>,
    val goingCount: Int,
    val canRsvp: Boolean,
    val canEdit: Boolean,
    val indexedAt: Instant,
    val description: String? = null,
    val meetingPoint: ClubEventMeetingPoint? = null,
    val sportGroup: String? = null,
    val route: ClubEventRoute? = null,
    val cap: Int? = null,
    val seriesId: String? = null,
    /** In the upcoming list only: the series' other upcoming dates. */
    val moreDates: Int? = null,
    val viewer: ClubEventViewerState? = null,
    /** The club's own labels (clubs/club-moderation); null when none. One the club took down isn't served. */
    val labels: List<LabelView>? = null,
) {
    val cancelled: Boolean
        get() = CalendarEventStatus.of(status) == CalendarEventStatus.CANCELLED

    /** Shown as Time changed. */
    val rescheduled: Boolean
        get() = CalendarEventStatus.of(status) == CalendarEventStatus.RESCHEDULED

    /** Going has reached the cap. */
    val full: Boolean
        get() = cap != null && goingCount >= cap

    /** The event's own key. */
    val rkey: String
        get() = uri.rkey.orEmpty()
}

/** `app.activitytracker.club.defs#attendeeView`. */
@Immutable
@Serializable
data class ClubEventAttendee(
    val actor: ProfileViewBasic,
    /** Going or interested (Maybe). */
    val rsvp: String,
    val waitlisted: Boolean,
    val paceGroup: String? = null,
)

/** `app.activitytracker.club.defs#upcomingEventView`. */
@Immutable @Serializable data class UpcomingClubEvent(val event: ClubEventView, val club: ClubViewBasic)

/** `app.activitytracker.feed.defs#activityClubEvent`: the club event an activity is linked to. */
@Immutable @Serializable data class ActivityClubEvent(val uri: AtUri, val name: String, val club: Did, val clubName: String)

/** Values of [GetEvents.Params.whenListed]. */
object ClubEventsWhen {
    const val UPCOMING = "upcoming"
    const val PAST = "past"
}

/**
 * A club's events: upcoming (each series once, at its next uncancelled date, with [ClubEventView.moreDates]), one series' upcoming dates,
 * or the last 90 days' past ones. `NotAllowed` to a viewer who may not see the club's events.
 */
object GetEvents {
    @Serializable
    data class Params(
        val club: Did,
        @SerialName("when") val whenListed: String? = null,
        val series: String? = null,
        val limit: Int? = null,
        val cursor: String? = null,
    )

    @Serializable data class Output(val events: List<ClubEventView>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.CLUB_GET_EVENTS, Params.serializer(), Output.serializer())
}

/** One club event, with its attendees for confirmed members; `NotFound` when the viewer may not see it or it's gone. */
object GetEvent {
    @Serializable
    data class Params(
        /** The `community.lexicon.calendar.event`. */
        val uri: AtUri,
    )

    @Serializable
    data class Output(
        val event: ClubEventView,
        val club: ClubViewBasic,
        val clubCover: String? = null,
        /** Null for a non-member. */
        val attendees: List<ClubEventAttendee>? = null,
    )

    val method = XrpcQuery(Nsid.CLUB_GET_EVENT, Params.serializer(), Output.serializer())
}

/** Who went: the activities linked to a club event that the viewer, a confirmed member, may see. */
object GetEventActivities {
    @Serializable data class Params(val uri: AtUri, val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val activities: List<ActivityView>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.CLUB_GET_EVENT_ACTIVITIES, Params.serializer(), Output.serializer())
}

/** Coming up: the next uncancelled events across the viewer's clubs, soonest first, at most [MAX_LIMIT]. */
object GetUpcomingEvents {
    const val MAX_LIMIT = 3

    @Serializable data class Params(val limit: Int? = null)

    @Serializable data class Output(val events: List<UpcomingClubEvent>)

    val method = XrpcQuery(Nsid.CLUB_GET_UPCOMING_EVENTS, Params.serializer(), Output.serializer())
}

/** The viewer's private calendar feed URL for a club, created the first time. */
object GetCalendarFeed {
    @Serializable data class Input(val club: Did)

    @Serializable data class Output(val url: String)

    val method = XrpcProcedure(Nsid.CLUB_GET_CALENDAR_FEED, Input.serializer(), Output.serializer())
}

/** Replaces the viewer's private calendar feed URL for a club; the old one stops answering. */
object ResetCalendarFeed {
    val method = XrpcProcedure(Nsid.CLUB_RESET_CALENDAR_FEED, GetCalendarFeed.Input.serializer(), GetCalendarFeed.Output.serializer())
}
