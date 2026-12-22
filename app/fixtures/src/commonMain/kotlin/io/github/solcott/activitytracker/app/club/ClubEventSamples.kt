package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.People
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.contentSamples
import io.github.solcott.activitytracker.app.fixtures.fakeActivity
import io.github.solcott.activitytracker.app.fixtures.fakeActivityRecord
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.fixtures.pagedSamples
import io.github.solcott.activitytracker.data.clubs.RsvpAnswer
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubEventAttendee
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventMeetingPoint
import io.github.solcott.activitytracker.lexicon.app.ClubEventRoute
import io.github.solcott.activitytracker.lexicon.app.ClubEventRouteKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubEventViewerState
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.PaceGroupView
import io.github.solcott.activitytracker.lexicon.app.PlaceView
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.rkey
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate

// Club events (clubs/club-events): Lone Peak Riders' Events tab, an event's page and the New event form. Fixed.NOW is Monday June 1,
// 6:00 AM in Draper (MDT, UTC-6).

private const val CLUB = "did:plc:lonepeak"

// New event's first date and start (6:30 AM), and the fast group's pace in mm/s.
private val NEW_EVENT_DATE = LocalDate(2026, 6, 6)
private const val NEW_EVENT_START = 6 * 60 + 30
private const val FAST_PACE_MM_S = 7_500

/** The Corner Canyon trailhead, where Lone Peak Riders meet. */
val fakeMeetingPoint = ClubEventMeetingPoint(lat = 404_950_000, lng = -1_118_300_000, name = "Corner Canyon trailhead")

/** The Tuesday ride's three groups. */
val fakePaceGroups =
    listOf(
        PaceGroupView("fast", name = "Fast", goingCount = 4, pace = 7_500),
        PaceGroupView("steady", name = "Steady", goingCount = 6, pace = 6_100),
        PaceGroupView("chatty", name = "Chatty", goingCount = 2, pace = 4_700),
    )

/** A Lone Peak Riders event as `club.getEvents` lists it, starting [startsAt] and lasting [length]. */
@Suppress("LongParameterList")
fun fakeClubEvent(
    rkey: String = "3kevent1",
    name: String = "Tuesday night ride",
    startsAt: Instant = Instant.parse("2026-06-03T00:30:00Z"),
    length: Duration = 2.hours,
    kind: String = ClubEventKind.WORKOUT,
    sportGroup: String? = SegmentSportGroup.RIDE,
    status: String = CalendarEventStatus.SCHEDULED,
    goingCount: Int = 12,
    cap: Int? = null,
    paceGroups: List<PaceGroupView> = fakePaceGroups,
    seriesId: String? = null,
    moreDates: Int? = null,
    viewer: ClubEventViewerState? = ClubEventViewerState(CalendarRsvpStatus.GOING, paceGroup = "steady"),
    description: String? = "Two laps of the Corner Canyon loop. Lights after 8:30.",
    timeZone: String = "America/Denver",
    meetingPoint: ClubEventMeetingPoint? = fakeMeetingPoint,
    route: ClubEventRoute? = null,
): ClubEventView =
    ClubEventView(
        uri = Fixed.uri(Did(CLUB), Nsid.CALENDAR_EVENT, rkey),
        cid = Fixed.cid(rkey),
        club = Did(CLUB),
        name = name,
        startsAt = startsAt,
        endsAt = startsAt + length,
        status = status,
        kind = kind,
        timeZone = timeZone,
        paceGroups = paceGroups,
        goingCount = goingCount,
        canRsvp = viewer != null,
        canEdit = true,
        indexedAt = Fixed.NOW - 3.days,
        description = description,
        meetingPoint = meetingPoint,
        sportGroup = sportGroup,
        route = route,
        cap = cap,
        seriesId = seriesId,
        moreDates = moreDates,
        viewer = viewer,
    )

object ClubEventSamples {
    private val club: ClubView = fakeClubView()

    /** The Tuesday ride, a weekly series with seven more dates. */
    val tuesday = fakeClubEvent(seriesId = "tue", moreDates = 7)

    /** Saturday's dawn patrol: capped at 10 and full, the viewer a Maybe. */
    val dawnPatrol =
        fakeClubEvent(
            rkey = "3kevent2",
            name = "Saturday dawn patrol",
            startsAt = Instant.parse("2026-06-06T12:30:00Z"),
            goingCount = 10,
            cap = 10,
            paceGroups = emptyList(),
            viewer = ClubEventViewerState(CalendarRsvpStatus.INTERESTED),
            route =
                ClubEventRoute(
                    AtUri("at://did:plc:alice/${Nsid.FEED_SEGMENT}/3kseg"),
                    kind = ClubEventRouteKind.SEGMENT,
                    name = "Ghost Falls",
                    line = Fixed.POLYLINE,
                ),
        )

    /** A cancelled social. */
    val cancelledSocial =
        fakeClubEvent(
            rkey = "3kevent3",
            name = "Pizza after the ride",
            startsAt = Instant.parse("2026-06-05T02:00:00Z"),
            kind = ClubEventKind.SOCIAL,
            sportGroup = null,
            status = CalendarEventStatus.CANCELLED,
            goingCount = 0,
            paceGroups = emptyList(),
            viewer = ClubEventViewerState(),
        )

    /** A trail workday whose time changed. */
    val workday =
        fakeClubEvent(
            rkey = "3kevent4",
            name = "Trail workday: Rattler drainage",
            startsAt = Instant.parse("2026-06-13T15:00:00Z"),
            length = 4.hours,
            kind = ClubEventKind.WORKDAY,
            sportGroup = null,
            status = CalendarEventStatus.RESCHEDULED,
            goingCount = 5,
            paceGroups = emptyList(),
            viewer = null,
        )

    /** Upcoming, soonest first. */
    val upcoming: ImmutableList<ClubEventView> = persistentListOf(tuesday, cancelledSocial, dawnPatrol, workday)

    /** Past, newest first. */
    val past: ImmutableList<ClubEventView> =
        persistentListOf(
            fakeClubEvent(rkey = "3kpast1", name = "Saturday dawn patrol", startsAt = Instant.parse("2026-05-30T12:30:00Z"), viewer = null),
            fakeClubEvent(rkey = "3kpast2", startsAt = Instant.parse("2026-05-27T00:30:00Z"), seriesId = "tue", viewer = null),
        )

    /** The Tuesday ride's dates, the third cancelled. */
    val seriesDates: ImmutableList<ClubEventView> =
        (0 until 5)
            .map { week ->
                fakeClubEvent(
                    rkey = "3ktue$week",
                    startsAt = tuesday.startsAt + (week * 7).days,
                    seriesId = "tue",
                    goingCount = 12 - week * 2,
                    status = if (week == 2) CalendarEventStatus.CANCELLED else CalendarEventStatus.SCHEDULED,
                    viewer = ClubEventViewerState(if (week < 2) CalendarRsvpStatus.GOING else null),
                )
            }
            .toImmutableList()

    @Suppress("LongParameterList")
    private fun onEvents(
        events: io.github.solcott.uistate.PagedState<ClubEventView, Unit> = PagedStates.end(upcoming, Unit),
        pastEvents: io.github.solcott.uistate.PagedState<ClubEventView, Unit> = PagedStates.loaded(past, Unit, PagedStates.NEXT),
        club: ClubView = this.club,
        eventsOn: Boolean? = true,
        canCreate: Boolean = true,
        needsClubSignIn: Boolean = false,
        openSeries: ClubEventView? = null,
    ) =
        ClubState(
            CLUB,
            ContentStates.loaded(club),
            ClubSamples.members,
            chosenTab = ClubTab.Events,
            viewerDid = Fixed.ALICE.value,
            shownHere = true,
            events = events,
            pastEvents = pastEvents,
            eventsOn = eventsOn,
            canCreateEvent = canCreate,
            eventsNeedClubSignIn = needsClubSignIn,
            openSeries = openSeries,
            seriesDates = if (openSeries != null) PagedStates.end(seriesDates, Unit) else PagedStates.loading(),
        )

    /** An organiser on Events, with the upcoming list in each loading state. */
    val events: Map<String, ClubState>
        get() =
            pagedSamples(upcoming, Unit) {
                // Past events load once the upcoming list ends; an empty club has none either.
                val past =
                    if (it.items.isEmpty() && it.endReached) PagedStates.end<ClubEventView, Unit>(emptyList(), Unit)
                    else PagedStates.loading()
                onEvents(events = it, pastEvents = past)
            }

    /** The Events tab's other states. */
    val variants: Map<String, ClubState>
        get() =
            mapOf(
                "withPast" to onEvents(),
                "member" to onEvents(club = fakeClubView(fakeClub(roles = listOf(ClubRole.MEMBER))), canCreate = false),
                "off" to onEvents(club = fakeClubView(fakeClub(roles = listOf(ClubRole.MEMBER))), eventsOn = false, canCreate = false),
                "turnOn" to onEvents(eventsOn = false),
                "turnOnSignIn" to onEvents(eventsOn = false, needsClubSignIn = true),
                "seriesDates" to onEvents(openSeries = tuesday),
                // A race open now, with its Race and Live marks (clubs/race-events).
                "race" to onEvents(events = PagedStates.end(listOf(RaceSamples.liveCard) + upcoming, Unit)),
                "nonMember" to
                    onEvents(
                        club = fakeClubView(fakeClub(roles = null)),
                        canCreate = false,
                        events = PagedStates.end(upcoming.map { it.copy(viewer = null) }, Unit),
                    ),
            )

    private val attendees: ImmutableList<ClubEventAttendee> =
        listOf(
                Triple(Fixed.ALICE, "steady", CalendarRsvpStatus.GOING),
                Triple(Fixed.BOB, "fast", CalendarRsvpStatus.GOING),
                Triple(Fixed.CAROL, "steady", CalendarRsvpStatus.INTERESTED),
                Triple(People.DAVE, "chatty", CalendarRsvpStatus.GOING),
                Triple(People.ERIN, null, CalendarRsvpStatus.GOING),
                Triple(People.FAY, "fast", CalendarRsvpStatus.GOING),
            )
            .map { (who, group, rsvp) -> ClubEventAttendee(fakeProfileBasic(who), rsvp = rsvp, waitlisted = false, paceGroup = group) }
            .plus(ClubEventAttendee(fakeProfileBasic(People.GUS), rsvp = CalendarRsvpStatus.GOING, waitlisted = true))
            .toImmutableList()

    private fun page(event: ClubEventView = tuesday, member: Boolean = true) =
        ClubEventPage(event, club.basic, club.cover, attendees.takeIf { member })

    @Suppress("LongParameterList")
    private fun onEvent(
        event: ClubEventView = tuesday,
        member: Boolean = true,
        organiser: Boolean = true,
        past: Boolean = false,
        choosingGroupFor: RsvpAnswer? = null,
        refused: Boolean = false,
        confirm: ClubEventConfirm? = null,
        needsClubSignIn: Boolean = false,
        error: UiError? = null,
    ) =
        ClubEventState(
            club = CLUB,
            rkey = event.rkey,
            content = ContentStates.loaded(page(event, member)),
            activities =
                if (past) PagedStates.end(listOf(fakeActivity(record = fakeActivityRecord(title = event.name))), Unit)
                else PagedStates.loading(),
            viewerDid = Fixed.ALICE.value,
            past = past,
            answer = event.viewer?.rsvp,
            paceGroup = event.viewer?.paceGroup,
            choosingGroupFor = choosingGroupFor,
            refused = refused,
            confirm = confirm,
            needsClubSignIn = needsClubSignIn,
            organiser = organiser,
            error = error,
        )

    /** A member's page for the Tuesday ride, in each loading state. */
    val event: Map<String, ClubEventState>
        get() =
            contentSamples<ClubEventPage?, ClubEventState>(null, page()) { content ->
                onEvent().copy(content = content)
            }

    /** The event page's other states. */
    val eventVariants: Map<String, ClubEventState>
        get() =
            mapOf(
                "full" to onEvent(dawnPatrol, organiser = false),
                "cancelled" to onEvent(cancelledSocial),
                "rescheduled" to onEvent(workday, organiser = false),
                "nonMember" to onEvent(tuesday.copy(viewer = null), member = false, organiser = false),
                "otherAppPlace" to onEvent(tuesday.copy(place = "12300 S Rambling Rd, Draper, UT")),
                "placeOnly" to onEvent(tuesday.copy(meetingPoint = null, place = "Draper City Park pavilion")),
                "past" to onEvent(past[0], past = true),
                "chooseGroup" to onEvent(tuesday.copy(viewer = ClubEventViewerState()), choosingGroupFor = RsvpAnswer.GOING),
                "refused" to onEvent(refused = true),
                "confirmDelete" to onEvent(confirm = ClubEventConfirm.Delete),
                "clubSignIn" to onEvent(needsClubSignIn = true),
                "notFound" to onEvent().copy(content = ContentStates.loaded(null), notFound = true),
            )

    /** New event, before anything is typed. */
    fun newEvent(): ClubEventEditState =
        ClubEventEditState(
            club = CLUB,
            title = textFieldStateOf(""),
            about = textFieldStateOf(""),
            date = NEW_EVENT_DATE,
            startMinute = NEW_EVENT_START,
            timeZone = "America/Denver",
            zones = persistentListOf("America/Denver", "America/Los_Angeles", "UTC"),
            meetingName = textFieldStateOf(""),
            placeSearch = PlaceSearchFields(query = textFieldStateOf("")),
            sportGroup = SegmentSportGroup.RIDE,
        )

    /** New event filled in: a weekly ride with two pace groups and a cap. */
    fun filled(): ClubEventEditState =
        newEvent()
            .copy(
                title = textFieldStateOf("Saturday dawn patrol"),
                about = textFieldStateOf("Meet at the trailhead. Lights for the first half hour."),
                pinLat = fakeMeetingPoint.lat,
                pinLng = fakeMeetingPoint.lng,
                meetingName = textFieldStateOf("Corner Canyon trailhead"),
                routes = persistentListOf(EventRouteChoice("at://did:plc:alice/${Nsid.FEED_SEGMENT}/3kseg", "bafyseg", "Ghost Falls")),
                paceGroups =
                    persistentListOf(
                        PaceGroupField("fast", textFieldStateOf("Fast"), FAST_PACE_MM_S),
                        PaceGroupField("steady", textFieldStateOf("Steady"), null),
                    ),
                cap = 12,
                weekly = true,
            )

    /** The form's states. */
    val edit: Map<String, ClubEventEditState>
        get() =
            mapOf(
                SampleKind.LOADED to filled(),
                "empty" to newEvent(),
                "searching" to
                    newEvent()
                        .copy(
                            placeSearch =
                                PlaceSearchFields(
                                    query = textFieldStateOf("corner can"),
                                    places =
                                        persistentListOf(
                                            PlaceView("Corner Canyon trailhead, Draper, Utah", lat = 404_950_000, lng = -1_118_300_000),
                                            PlaceView("Corner Canyon Road, Draper, Utah", lat = 404_900_000, lng = -1_118_200_000),
                                        ),
                                    attribution = "© OpenStreetMap contributors",
                                ),
                        ),
                "editingScope" to filled().copy(editing = true, inSeries = true, askingScope = true, weekly = false),
                "clubSignIn" to filled().copy(needsClubSignIn = true),
                "saveFailed" to filled().copy(error = UiError(UiError.Kind.SaveClubEvent)),
                SampleKind.LOADING to newEvent().copy(editing = true, content = ContentStates.loading(Unit)),
            )
}
