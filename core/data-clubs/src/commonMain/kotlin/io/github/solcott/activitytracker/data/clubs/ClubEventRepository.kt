package io.github.solcott.activitytracker.data.clubs

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.space.SpaceRead
import io.github.solcott.activitytracker.atproto.xrpc.CursorPage
import io.github.solcott.activitytracker.atproto.xrpc.collectPages
import io.github.solcott.activitytracker.data.AppSpaceScopes
import io.github.solcott.activitytracker.data.activity.clubEventsSpace
import io.github.solcott.activitytracker.data.activity.requireClubEventsFor
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ClubEventDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubEventsWhen
import io.github.solcott.activitytracker.lexicon.app.ClubRsvpDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.CourseGrantRequest
import io.github.solcott.activitytracker.lexicon.app.GetCalendarFeed
import io.github.solcott.activitytracker.lexicon.app.GetEvent
import io.github.solcott.activitytracker.lexicon.app.GetEventActivities
import io.github.solcott.activitytracker.lexicon.app.GetEvents
import io.github.solcott.activitytracker.lexicon.app.GetUpcomingEvents
import io.github.solcott.activitytracker.lexicon.app.MIN_CAP
import io.github.solcott.activitytracker.lexicon.app.ResetCalendarFeed
import io.github.solcott.activitytracker.lexicon.app.UpcomingClubEvent
import io.github.solcott.activitytracker.lexicon.app.cancelled
import io.github.solcott.activitytracker.lexicon.app.rkey
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.lexicon.community.CalendarEventMode
import io.github.solcott.activitytracker.lexicon.community.CalendarEventRecord
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.lexicon.community.CalendarLocation
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpRecord
import io.github.solcott.activitytracker.lexicon.community.MAX_DESCRIPTION_GRAPHEMES
import io.github.solcott.activitytracker.lexicon.community.MAX_NAME_GRAPHEMES
import io.github.solcott.activitytracker.lexicon.community.of
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import io.github.solcott.activitytracker.lexicon.graphemeCount
import io.github.solcott.activitytracker.lexicon.keepingUnknown
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import io.github.solcott.uistate.pageOf
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonObject

/** A pace group as an organiser writes it: [pace] in mm/s, or none. */
data class PaceGroupDraft(val id: String, val name: String, val pace: Int? = null)

/** Where a club event meets, in 1e-7 degrees, and the place's name. */
data class MeetingPointDraft(val latE7: Int, val lngE7: Int, val name: String)

/**
 * A race's course and window as the organiser's form holds them (clubs/race-events): course segments in race order, each a `feed.segment`;
 * one with an empty CID is a stored segment, kept with its stored reference when its URI matches. [courseGrant] asks operators for a course
 * grant over the course and window (segments/trail-updates), saved with the event; null asks for none, and withdraws one asked before.
 */
data class RaceDraft(
    val course: List<StrongRef>,
    val windowStart: Instant,
    val windowEnd: Instant,
    val courseGrant: CourseGrantRequest? = null,
) {
    /**
     * Within the lexicon's limits and the AppView's: 1 to 20 segments, and a window ending after it starts, at most 31 days long; a course
     * grant request with a contact, both texts within their limits.
     */
    val isValid: Boolean
        get() =
            course.size in 1..ClubEventDetailsRecord.Race.MAX_COURSE &&
                windowEnd > windowStart &&
                windowEnd - windowStart <= MAX_WINDOW &&
                (courseGrant == null || courseGrantFits(courseGrant))

    companion object {
        /** The longest window a race may have. */
        val MAX_WINDOW: Duration = 31.days

        /** Whether [request] has a contact and both its texts fit the lexicon's limits, as they're saved (trimmed). */
        fun courseGrantFits(request: CourseGrantRequest): Boolean {
            val contact = request.contact.trim()
            return contact.isNotEmpty() &&
                graphemeCount(contact) <= CourseGrantRequest.MAX_CONTACT_GRAPHEMES &&
                graphemeCount(request.about.orEmpty().trim()) <= CourseGrantRequest.MAX_ABOUT_GRAPHEMES
        }
    }
}

/**
 * A club event as the organiser's form holds it (clubs/club-events): [startsAt] is the first occurrence's start, which a weekly series
 * repeats on the same weekday and local time in [timeZone], the meeting point's IANA zone.
 */
data class ClubEventDraft(
    val name: String,
    val description: String,
    /** A `ClubEventKind` value. */
    val kind: String,
    /** A segment sport group; required for a workout. */
    val sportGroup: String?,
    val startsAt: Instant,
    val duration: Duration,
    val timeZone: String,
    val meetingPoint: MeetingPointDraft,
    /** A `feed.segment` or `feed.path`; when editing, one with an empty CID is the stored route, kept when its URI matches. */
    val route: StrongRef? = null,
    val paceGroups: List<PaceGroupDraft> = emptyList(),
    val cap: Int? = null,
    /** Repeat weekly, [SERIES_WEEKS] weeks ahead, kept topped up. Only for a new event. */
    val weekly: Boolean = false,
    /** Makes a workout a race; only a race organizer's club may (clubs/race-events). */
    val race: RaceDraft? = null,
) {
    /** Whether the draft is within the lexicon's limits: what the form's Save asks. */
    val isValid: Boolean
        get() {
            val title = name.trim()
            return title.isNotEmpty() &&
                graphemeCount(title) <= CalendarEventRecord.MAX_NAME_GRAPHEMES &&
                graphemeCount(description.trim()) <= CalendarEventRecord.MAX_DESCRIPTION_GRAPHEMES &&
                duration.isPositive() &&
                paceGroups.size <= ClubEventDetailsRecord.MAX_PACE_GROUPS &&
                paceGroups.all {
                    it.name.isNotBlank() && graphemeCount(it.name.trim()) <= ClubEventDetailsRecord.PaceGroup.MAX_NAME_GRAPHEMES
                } &&
                (cap == null || cap in ClubEventDetailsRecord.MIN_CAP..ClubEventDetailsRecord.MAX_CAP) &&
                (race == null || (race.isValid && kind == ClubEventKind.WORKOUT && sportGroup != null))
        }

    companion object {
        /** How far ahead a weekly series is written, and kept topped up. */
        const val SERIES_WEEKS = 8
    }
}

/** Which occurrences of a series an edit or cancel applies to. */
enum class SeriesScope {
    THIS,
    THIS_AND_FOLLOWING,
}

/**
 * A club's events (clubs/club-events):
 * - reads from the AppView: a page of a club's events ([eventsPage], [seriesPage]), one event with its attendees ([eventOutcome]), the
 *   activities linked to it ([activitiesPage]) and what's coming up across the athlete's clubs ([upcoming]);
 * - as the club, through the athlete's session as it ([GroupSessions]): saving ([save]), cancelling ([cancel]), deleting ([delete]) and
 *   ending a series ([endSeries]), and topping series up ([topUpSeries]). Direct, not queued: a failure shows;
 * - as the athlete, into their own copy of the club's events space: answering ([rsvp]), refused up front when the session's `space:` scope
 *   doesn't cover it;
 * - their private calendar feed URL ([calendarFeed], [resetCalendarFeed]).
 */
@SingleIn(SessionScope::class)
@Inject
@Suppress("TooManyFunctions") // The reads, the organiser's writes as the club, the member's answer and the feed URL.
class ClubEventRepository(private val clients: SessionClients, private val sessions: GroupSessions, private val clock: Clock) {
    /** Whether the session may answer events: its `space:` grant covers RSVPs. Without, the RSVP bar asks to sign in again. */
    val canRsvp: Boolean
        get() = clients.canWriteToClubEvents(Nsid.CALENDAR_RSVP)

    /**
     * Whether the athlete's session as [club] may write its events (the widened club scope): without one, or with one granted before
     * events, New event and the organiser's actions ask them to sign in as the club again.
     */
    suspend fun canOrganise(club: Did): Boolean =
        sessions.scope(club)?.let { AppSpaceScopes.canWrite(it, Nsid.SPACE_CLUB_EVENTS, Nsid.CALENDAR_EVENT) } ?: false

    /**
     * Whether [club] has its events space, as the athlete's PDS answers: a refusal counts as on, since a viewer the club doesn't admit
     * reads events through the AppView, which says on its own when it can't.
     */
    suspend fun hasEvents(club: Did): Boolean = clients.spaces.exists(clubEventsSpace(club)) !is SpaceRead.NotFound

    /** A page of [club]'s [whenListed] events (a [ClubEventsWhen] value) after [cursor]. */
    suspend fun eventsPage(club: Did, whenListed: String, cursor: String?): Outcome<Page<ClubEventView, Unit>> = outcomeOf {
        val page = clients.appView.query(GetEvents.method, GetEvents.Params(club, whenListed = whenListed, cursor = cursor))
        pageOf(page.events, page.cursor)
    }

    /** A page of one series' upcoming dates in [club], cancelled ones included. */
    suspend fun seriesPage(club: Did, series: String, cursor: String?): Outcome<Page<ClubEventView, Unit>> = outcomeOf {
        val page = clients.appView.query(GetEvents.method, GetEvents.Params(club, series = series, cursor = cursor))
        pageOf(page.events, page.cursor)
    }

    /** The event [uri], with its club and, for a member, its attendees. */
    fun eventOutcome(uri: AtUri): Flow<Outcome<GetEvent.Output>> = outcomeFlow { event(uri) }

    suspend fun event(uri: AtUri): GetEvent.Output = clients.appView.query(GetEvent.method, GetEvent.Params(uri))

    /** A page of Who went: the activities linked to [event] that the athlete may see. */
    suspend fun activitiesPage(event: AtUri, cursor: String?): Outcome<Page<ActivityView, Unit>> = outcomeOf {
        val page = clients.appView.query(GetEventActivities.method, GetEventActivities.Params(event, cursor = cursor))
        pageOf(page.activities, page.cursor)
    }

    /** Coming up across the athlete's clubs, at most [GetUpcomingEvents.MAX_LIMIT], soonest first. */
    fun upcoming(): Flow<Outcome<List<UpcomingClubEvent>>> = outcomeFlow {
        clients.appView.query(GetUpcomingEvents.method, GetUpcomingEvents.Params(GetUpcomingEvents.MAX_LIMIT)).events
    }

    /**
     * Saves [draft] in [club] as the club. A new event ([editing] null) is one event, or with [ClubEventDraft.weekly] a series of
     * [ClubEventDraft.SERIES_WEEKS] weekly occurrences sharing a series id, keyed by [seriesRkey] so writing one again changes nothing new.
     * Editing rewrites [editing], or with [SeriesScope.THIS_AND_FOLLOWING] it and its series' later upcoming dates, each keeping its own
     * date and moved by the same change of start. A changed time on an event with answers ([hasAnswers]) is marked rescheduled. Refused
     * first without a session as the club that may write events ([ClubEventsScopeMissingException]). Returns the first event's URI.
     */
    suspend fun save(
        club: Did,
        draft: ClubEventDraft,
        editing: ClubEventView? = null,
        scope: SeriesScope = SeriesScope.THIS,
        hasAnswers: (ClubEventView) -> Boolean = { it.goingCount > 0 },
    ): AtUri {
        require(draft.isValid) { "The event is outside the limits" }
        requireOrganiser(club)
        return if (editing == null) create(club, draft) else edit(club, draft, editing, scope, hasAnswers)
    }

    private suspend fun create(club: Did, draft: ClubEventDraft): AtUri {
        val zone = ClubEventTimes.zoneOf(draft.timeZone)
        val now = clock.now()
        val seriesId = if (draft.weekly) Tid.next(clock) else null
        val starts = if (seriesId != null) weeklyStarts(draft.startsAt, zone, ClubEventDraft.SERIES_WEEKS) else listOf(draft.startsAt)
        val keys = starts.map { start -> if (seriesId != null) seriesRkey(seriesId, start, zone) else Tid.next(clock) }
        starts.zip(keys).forEach { (start, rkey) ->
            put(club, rkey, eventRecord(draft, start, CalendarEventStatus.SCHEDULED, now), detailsRecord(draft, seriesId, now))
        }
        return AtUri.of(club, Nsid.CALENDAR_EVENT, keys.first())
    }

    private suspend fun edit(
        club: Did,
        draft: ClubEventDraft,
        editing: ClubEventView,
        scope: SeriesScope,
        hasAnswers: (ClubEventView) -> Boolean,
    ): AtUri {
        val now = clock.now()
        val shift = draft.startsAt - editing.startsAt
        for (target in targets(club, editing, scope)) {
            val start = if (target.uri == editing.uri) draft.startsAt else target.startsAt + shift
            val timeChanged = start != target.startsAt || draft.duration != target.endsAt - target.startsAt
            val status =
                when {
                    target.cancelled -> CalendarEventStatus.CANCELLED
                    timeChanged && hasAnswers(target) -> CalendarEventStatus.RESCHEDULED
                    else -> CalendarEventStatus.of(target.status)
                }
            val (storedEvent, storedDetails) = stored(club, target.rkey)
            val event = eventRecord(draft, start, status, now).keeping(storedEvent)
            // The view names a route without its CID: a route the form kept is the stored one.
            val route = draft.route?.takeIf { it.cid.value.isNotEmpty() } ?: storedDetails?.route?.takeIf { it.uri == draft.route?.uri }
            // The view names course segments without their CIDs: one the form kept is the stored reference.
            val race =
                draft.race?.let { r ->
                    val stored = storedDetails?.race?.course.orEmpty().associateBy { it.uri }
                    r.copy(course = r.course.mapNotNull { ref -> ref.takeIf { it.cid.value.isNotEmpty() } ?: stored[ref.uri] })
                }
            val details = detailsRecord(draft.copy(route = route, race = race), target.seriesId ?: storedDetails?.seriesId, now)
            // The fields another version or app wrote stay (data/outbox).
            val kept = AtJson.keepingUnknown(ClubEventDetailsRecord.serializer(), details, storedDetails)
            put(club, target.rkey, event, kept.copy(createdAt = storedDetails?.createdAt ?: now))
        }
        return editing.uri
    }

    /** [event], or with [SeriesScope.THIS_AND_FOLLOWING] it and its series' later dates. */
    private suspend fun targets(club: Did, event: ClubEventView, scope: SeriesScope): List<ClubEventView> {
        val series = event.seriesId?.takeIf { scope == SeriesScope.THIS_AND_FOLLOWING } ?: return listOf(event)
        return seriesDates(club, series).filter { it.startsAt >= event.startsAt }.ifEmpty { listOf(event) }
    }

    /**
     * Cancels [event] (and with [SeriesScope.THIS_AND_FOLLOWING] its series' later upcoming dates): each stays, marked cancelled, and its
     * RSVPs close.
     */
    suspend fun cancel(event: ClubEventView, scope: SeriesScope = SeriesScope.THIS) {
        requireOrganiser(event.club)
        targets(event.club, event, scope).forEach { setStatus(it, CalendarEventStatus.CANCELLED) }
    }

    /** Deletes [event] and its details as the club: the AppView then drops its RSVPs and links. */
    suspend fun delete(event: ClubEventView) {
        requireOrganiser(event.club)
        deleteEvent(event.club, event.rkey)
    }

    /**
     * Ends [series] in [club] from now: its upcoming occurrences that nobody has answered are deleted, and those with answers cancelled, so
     * no one's answer vanishes without a word.
     */
    suspend fun endSeries(club: Did, series: String) {
        requireOrganiser(club)
        for (occurrence in seriesDates(club, series)) {
            val answered = !event(occurrence.uri).attendees.isNullOrEmpty() || occurrence.goingCount > 0
            if (answered) setStatus(occurrence, CalendarEventStatus.CANCELLED) else deleteEvent(club, occurrence.rkey)
        }
    }

    /**
     * Tops each of [club]'s series up to [ClubEventDraft.SERIES_WEEKS] weeks ahead (clubs/club-events "Weekly series"): after a series'
     * latest upcoming date, a copy a week later each week until the window is full, keyed by [seriesRkey] so an occurrence is never written
     * twice. A series whose latest date is cancelled has ended and isn't topped up. Does nothing without a session as the club that may
     * write events. Returns how many occurrences were written.
     */
    suspend fun topUpSeries(club: Did): Int {
        if (!canOrganise(club)) return 0
        val horizon = clock.now() + (ClubEventDraft.SERIES_WEEKS * DAYS_PER_WEEK).days
        val series = allPages { cursor -> clients.appView.query(GetEvents.method, GetEvents.Params(club, cursor = cursor)) }
        return series.mapNotNull { it.seriesId }.distinct().sumOf { topUp(club, it, horizon) }
    }

    /** Writes [series]' weekly copies after its latest date up to [horizon]; none when it has ended or its records can't be read. */
    private suspend fun topUp(club: Did, series: String, horizon: Instant): Int {
        val latest = seriesDates(club, series).maxByOrNull { it.startsAt }?.takeUnless { it.cancelled }
        val (event, details) = latest?.let { stored(club, it.rkey) } ?: (null to null)
        if (latest == null || event == null || details == null) return 0
        val zone = ClubEventTimes.zoneOf(latest.timeZone)
        val duration = latest.endsAt - latest.startsAt
        val now = clock.now()
        var written = 0
        var start = weeklyStarts(latest.startsAt, zone, 2).last()
        while (start <= horizon) {
            val copy = event.copy(createdAt = now, startsAt = start, endsAt = start + duration, status = CalendarEventStatus.SCHEDULED)
            put(club, seriesRkey(series, start, zone), copy, details.copy(createdAt = now))
            written++
            start = weeklyStarts(start, zone, 2).last()
        }
        return written
    }

    /**
     * Answers [event] as the athlete (clubs/club-events "Members RSVP in their own copy"): a `calendar.rsvp` keyed with the event's own key
     * in their copy of its club's events space, replacing any answer before, and beside it the chosen [paceGroup] (taken away when there is
     * none). Refused before anything is written when the session's scope doesn't cover the space (sign in again).
     */
    suspend fun rsvp(event: ClubEventView, answer: RsvpAnswer, paceGroup: String?) {
        clients.requireClubEventsFor(Nsid.CALENDAR_RSVP)
        clients.requireClubEventsFor(Nsid.CLUB_RSVP_DETAILS)
        val space = clubEventsSpace(event.club)
        val rsvp = CalendarRsvpRecord(StrongRef(event.uri, event.cid), status = answer.status)
        clients.spaces.putRecord(space, Nsid.CALENDAR_RSVP, event.rkey, AtJson.encodeToJsonElement(CalendarRsvpRecord.serializer(), rsvp))
        val group = paceGroup?.takeIf { answer != RsvpAnswer.NOT_GOING && event.paceGroups.any { g -> g.id == it } }
        if (group != null) {
            val details = ClubRsvpDetailsRecord(group, createdAt = clock.now())
            clients.spaces.putRecord(
                space,
                Nsid.CLUB_RSVP_DETAILS,
                event.rkey,
                AtJson.encodeToJsonElement(ClubRsvpDetailsRecord.serializer(), details),
            )
        } else if (event.viewer?.paceGroup != null) {
            clients.spaces.deleteRecord(space, Nsid.CLUB_RSVP_DETAILS, event.rkey)
        }
    }

    /** The athlete's private calendar feed URL for [club], made the first time. */
    suspend fun calendarFeed(club: Did): String = clients.appView.procedure(GetCalendarFeed.method, GetCalendarFeed.Input(club)).url

    /** A new private calendar feed URL for [club]; the old one stops answering. */
    suspend fun resetCalendarFeed(club: Did): String =
        clients.appView.procedure(ResetCalendarFeed.method, ResetCalendarFeed.Input(club)).url

    private suspend fun requireOrganiser(club: Did) {
        if (!canOrganise(club)) throw ClubEventsScopeMissingException(club)
    }

    /** Every upcoming date of [series] in [club], cancelled ones included. */
    private suspend fun seriesDates(club: Did, series: String): List<ClubEventView> = allPages { cursor ->
        clients.appView.query(GetEvents.method, GetEvents.Params(club, series = series, cursor = cursor))
    }

    private suspend fun allPages(read: suspend (String?) -> GetEvents.Output): List<ClubEventView> =
        collectPages(MAX_PAGES) { cursor ->
            val page = read(cursor)
            CursorPage(page.events, page.cursor)
        }

    private suspend fun put(club: Did, rkey: String, event: CalendarEventRecord, details: ClubEventDetailsRecord) {
        val space = clubEventsSpace(club)
        sessions.asClub(club) {
            it.putRecord(space, Nsid.CALENDAR_EVENT, rkey, AtJson.encodeToJsonElement(CalendarEventRecord.serializer(), event))
            it.putRecord(space, Nsid.CLUB_EVENT_DETAILS, rkey, AtJson.encodeToJsonElement(ClubEventDetailsRecord.serializer(), details))
        }
    }

    /** Rewrites [event]'s record with [status], keeping the rest as the club last wrote it. */
    private suspend fun setStatus(event: ClubEventView, status: String) {
        val (record, _) = stored(event.club, event.rkey)
        val space = clubEventsSpace(event.club)
        val updated = checkNotNull(record) { "${event.uri} isn't in the club's events space" }.copy(status = status)
        sessions.asClub(event.club) {
            it.putRecord(space, Nsid.CALENDAR_EVENT, event.rkey, AtJson.encodeToJsonElement(CalendarEventRecord.serializer(), updated))
        }
    }

    /**
     * The course grant request [club]'s race at [rkey] carries (segments/trail-updates), read from the club's events space as the event's
     * details are: the AppView serves its text to no client, so Edit event reads it here to fill the form. Null when the race asks for
     * none; a refusal throws [ClubEventsScopeMissingException].
     */
    suspend fun courseGrantRequest(club: Did, rkey: String): CourseGrantRequest? = stored(club, rkey).second?.race?.courseGrant

    /**
     * The club's own event and details at [rkey], read as the athlete with a member's credential (as a pin's are): the club session's grant
     * reads nothing without one. Null for a record that isn't there or doesn't decode; a refusal throws.
     */
    private suspend fun stored(club: Did, rkey: String): Pair<CalendarEventRecord?, ClubEventDetailsRecord?> {
        suspend fun <T> read(collection: String, decode: (JsonObject) -> T?): T? = readStored(club, collection, rkey)?.let(decode)
        val event = read(Nsid.CALENDAR_EVENT) { AtJson.decodeOrNull(CalendarEventRecord.serializer(), it) }
        val details = read(Nsid.CLUB_EVENT_DETAILS) { AtJson.decodeOrNull(ClubEventDetailsRecord.serializer(), it) }
        return event to details
    }

    /**
     * The club's own record [collection]/[rkey] in its events space, read with a member's credential; null when it isn't there, and a
     * refusal throws [ClubEventsScopeMissingException]. A test's fake host answers it in place of a credential exchange.
     */
    var readStored: suspend (club: Did, collection: String, rkey: String) -> JsonObject? = { club, collection, rkey ->
        when (val read = clients.spaces.getRecord(clubEventsSpace(club), club, collection, rkey)) {
            is SpaceRead.Found -> read.value.value
            SpaceRead.NotFound -> null
            SpaceRead.NoAccess -> throw ClubEventsScopeMissingException(club)
        }
    }

    /** This record with what another app added to [stored] kept: its links, its unknown fields and its first creation time. */
    private fun CalendarEventRecord.keeping(stored: CalendarEventRecord?): CalendarEventRecord =
        if (stored == null) this
        else
            copy(
                createdAt = stored.createdAt,
                uris = stored.uris,
                locations = locations.orEmpty() + stored.locations.orEmpty().filterNot { it is CalendarLocation.Geo },
                unknownFields = stored.unknownFields,
            )

    private suspend fun deleteEvent(club: Did, rkey: String) {
        val space = clubEventsSpace(club)
        sessions.asClub(club) {
            it.deleteRecord(space, Nsid.CLUB_EVENT_DETAILS, rkey)
            it.deleteRecord(space, Nsid.CALENDAR_EVENT, rkey)
        }
    }

    private fun eventRecord(draft: ClubEventDraft, start: Instant, status: String, now: Instant) =
        CalendarEventRecord(
            name = draft.name.trim(),
            createdAt = now,
            description = draft.description.trim().ifEmpty { null },
            startsAt = start,
            endsAt = start + draft.duration,
            mode = CalendarEventMode.IN_PERSON,
            status = status,
            locations = listOf(CalendarLocation.Geo.of(draft.meetingPoint.latE7, draft.meetingPoint.lngE7, draft.meetingPoint.name.trim())),
            rsvpExpected = true,
        )

    private fun detailsRecord(draft: ClubEventDraft, seriesId: String?, now: Instant) =
        ClubEventDetailsRecord(
            kind = draft.kind,
            timeZone = draft.timeZone,
            createdAt = now,
            sportGroup = draft.sportGroup,
            route = draft.route,
            paceGroups =
                draft.paceGroups.map { ClubEventDetailsRecord.PaceGroup(it.id, name = it.name.trim(), pace = it.pace) }.ifEmpty { null },
            cap = draft.cap,
            seriesId = seriesId,
            race =
                draft.race
                    ?.takeIf { it.course.isNotEmpty() }
                    ?.let { race ->
                        ClubEventDetailsRecord.Race(
                            race.course,
                            windowStart = race.windowStart,
                            windowEnd = race.windowEnd,
                            courseGrant =
                                race.courseGrant?.let { CourseGrantRequest(it.contact.trim(), about = it.about?.trim()?.ifEmpty { null }) },
                        )
                    },
        )

    companion object {
        private const val MAX_PAGES = 20
        private const val DAYS_PER_WEEK = 7
        private const val BYTE_MASK = 0xffL
        private const val FNV_PRIME = 0x100000001b3L
        private const val MICROS_PER_DAY = 86_400_000_000L
        private const val CLOCK_IDS = 1024

        /**
         * The key of [series]' occurrence on [start]'s local date in [zone]: a TID whose time is that date's start in microseconds plus an
         * offset within the day from [series], and whose clock id also comes from [series]. The same series and date give the same key, so
         * a top-up rewrites an occurrence rather than adding one; two series meeting the same day get different keys.
         */
        fun seriesRkey(series: String, start: Instant, zone: TimeZone): String {
            val date = start.toLocalDateTime(zone).date
            val hash = fnv1a(series)
            val withinDay = (hash ushr 1) % MICROS_PER_DAY
            return Tid.of(date.toEpochDays() * MICROS_PER_DAY + withinDay, (hash and (CLOCK_IDS - 1).toLong()).toInt())
        }

        /** [count] weekly starts from [first]: the same local time on the same weekday in [zone], across daylight saving changes. */
        fun weeklyStarts(first: Instant, zone: TimeZone, count: Int): List<Instant> {
            val local = first.toLocalDateTime(zone)
            return (0 until count).map { week ->
                val date: LocalDate = local.date.plus(DatePeriod(days = week * DAYS_PER_WEEK))
                date.atTime(local.time).toInstant(zone)
            }
        }

        private fun fnv1a(text: String): Long {
            var hash = -0x340d631b7bdddcdbL
            for (byte in text.encodeToByteArray()) {
                hash = hash xor (byte.toLong() and BYTE_MASK)
                hash *= FNV_PRIME
            }
            return hash
        }

        /** How long a new event lasts unless the organiser says otherwise. */
        val DEFAULT_DURATION: Duration = 120.minutes
    }
}
