package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.People
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.fixtures.pagedSamples
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubEventAttendee
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubEventViewerState
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.GetRaceBoard
import io.github.solcott.activitytracker.lexicon.app.LeaderboardAgeGroup
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.RaceEntry
import io.github.solcott.activitytracker.lexicon.app.RaceFinish
import io.github.solcott.activitytracker.lexicon.app.RaceSegmentView
import io.github.solcott.activitytracker.lexicon.app.RaceState
import io.github.solcott.activitytracker.lexicon.app.RaceView
import io.github.solcott.activitytracker.lexicon.app.RaceViewerState
import io.github.solcott.activitytracker.lexicon.app.SegmentBoard
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.TrackMath
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.uistate.PagedState
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate

// Races (clubs/race-events, segments/race-boards): Corner Canyon Classic, Wasatch Trail Series' race on Sat, May 16, 7:00 AM to 2:00 PM
// in Draper (MDT, UTC-6), its course four ride segments up the canyon. Each page's band is read at its own time: three days before, at
// 10:48 AM on race day, and the day after.

private const val CLUB = "did:plc:lonepeak"

/** When racing opens and closes: Sat, May 16, 7:00 AM and 2:00 PM MDT. */
private val WINDOW_START = Instant.parse("2026-05-16T13:00:00Z")
private val WINDOW_END = Instant.parse("2026-05-16T20:00:00Z")

/** A course segment's line, from [from] to [to] in 1e-4 degree steps' worth of points, at precision 5. */
private fun line(from: GeoPoint, to: GeoPoint): String =
    TrackMath.encodePoints(
        (0..LINE_STEPS).map { i ->
            GeoPoint(from.lat + (to.lat - from.lat) * i / LINE_STEPS, from.lng + (to.lng - from.lng) * i / LINE_STEPS)
        },
    )

private const val LINE_STEPS = 6

private val corners =
    listOf(
        GeoPoint(40.4950, -111.8300),
        GeoPoint(40.4890, -111.8220),
        GeoPoint(40.4820, -111.8250),
        GeoPoint(40.4760, -111.8160),
        GeoPoint(40.4700, -111.8200),
    )

/** Ghost Falls, Clark's, Rush and Canyon Hollow, in race order, each starting where the last ended. */
val fakeCourse: List<RaceSegmentView> =
    listOf("Ghost Falls" to 3_200, "Clark's" to 2_400, "Rush" to 1_900, "Canyon Hollow" to 4_100).mapIndexed { index, (name, meters) ->
        RaceSegmentView(
            uri = Fixed.uri(Fixed.ALICE, Nsid.FEED_SEGMENT, "3kcourse$index"),
            name = name,
            distanceMeters = meters,
            line = line(corners[index], corners[index + 1]),
        )
    }

/** A race's view as `club.getEvent` serves it. */
@Suppress("LongParameterList")
fun fakeRaceView(
    state: String = RaceState.UPCOMING,
    listedCount: Int = 18,
    viewer: RaceViewerState? = RaceViewerState(shownOnResults = false),
    windowStart: Instant = WINDOW_START,
    windowEnd: Instant = WINDOW_END,
    course: List<RaceSegmentView> = fakeCourse,
): RaceView = RaceView(course, windowStart = windowStart, windowEnd = windowEnd, state = state, listedCount = listedCount, viewer = viewer)

/** A finish of [elapsedSeconds], started at 7:12 AM on race day. */
fun fakeRaceFinish(elapsedSeconds: Int, rkey: String = "3kfinish$elapsedSeconds"): RaceFinish =
    RaceFinish(Fixed.uri(Fixed.ALICE, Nsid.FEED_ACTIVITY, rkey), startedAt = WINDOW_START + 12.minutes, elapsedSeconds = elapsedSeconds)

/** [athlete] [rank]th on the board with a finish of [elapsedSeconds]. */
fun fakeRaceEntry(rank: Int, athlete: ProfileViewBasic, elapsedSeconds: Int): RaceEntry =
    RaceEntry(rank, athlete = athlete, finish = fakeRaceFinish(elapsedSeconds, "3kfinish$rank"))

object RaceSamples {
    /** Corner Canyon Classic, a race the viewer answered Going to. */
    val classic: ClubEventView =
        fakeClubEvent(
            rkey = "3krace",
            name = "Corner Canyon Classic",
            startsAt = Instant.parse("2026-05-16T12:30:00Z"),
            length = 7.hours + 30.minutes,
            paceGroups = emptyList(),
            description =
                "Four segments up Corner Canyon, timed from Ghost Falls to the top of Canyon Hollow. Ride it any time in the window.",
            viewer = ClubEventViewerState(CalendarRsvpStatus.GOING),
        )

    /** The band's three times: three days before, 10:48 AM on race day (3 h 12 min left), and the day after. */
    val beforeRace: Instant = WINDOW_START - 3.days
    val raceMorning: Instant = WINDOW_END - 3.hours - 12.minutes
    val dayAfter: Instant = WINDOW_END + 1.days

    private val podium =
        persistentListOf(
            fakeRaceEntry(1, fakeProfileBasic(Fixed.BOB), 6_138),
            fakeRaceEntry(2, fakeProfileBasic(Fixed.CAROL), 6_402),
            fakeRaceEntry(3, fakeProfileBasic(People.DAVE, displayName = "Dave"), 6_515),
        )

    /** The viewer, 12th, 16 min 12 s behind the first. */
    private val twelfth =
        RaceViewerState(
            shownOnResults = true,
            optIn = Fixed.uri(Fixed.ALICE, Nsid.FEED_RACE_RESULTS_OPT_IN, "3kopt"),
            finish = fakeRaceFinish(6_138 + 972),
            rank = 12,
        )

    /** At 10:48 AM: two listed so far, the viewer second. */
    private val liveBoard =
        GetRaceBoard.Output(
            listOf(podium[0], fakeRaceEntry(2, fakeProfileBasic(Fixed.ALICE), 6_138 + 972)),
            board = SegmentSportGroup.RIDE,
            boards = listOf(SegmentSportGroup.RIDE),
            viewer = twelfth.copy(rank = 2),
        )

    private val resultsBoard =
        GetRaceBoard.Output(podium, board = SegmentSportGroup.RIDE, boards = listOf(SegmentSportGroup.RIDE), viewer = twelfth)

    @Suppress("LongParameterList")
    private fun page(
        race: RaceView,
        now: Instant,
        member: Boolean = true,
        raceBoard: GetRaceBoard.Output? = null,
        status: String = CalendarEventStatus.SCHEDULED,
        refused: Boolean = false,
    ): ClubEventState {
        val event = classic.copy(race = race, status = status, viewer = classic.viewer.takeIf { member })
        val club =
            fakeClub(name = "Wasatch Trail Series", roles = if (member) listOf(ClubRole.MEMBER) else null)
                .copy(kind = ClubKind.RACE_ORGANIZER)
        return ClubEventState(
            club = CLUB,
            rkey = "3krace",
            content =
                ContentStates.loaded(
                    ClubEventPage(event, club, fakeClubView().cover, persistentListOf<ClubEventAttendee>().takeIf { member }),
                ),
            viewerDid = Fixed.ALICE.value,
            answer = event.viewer?.rsvp,
            now = now,
            raceBoard = raceBoard,
            raceShown = race.viewer?.shownOnResults == true,
            raceRefused = refused,
        )
    }

    /** The race page in each state: upcoming three days out, live at 10:48 AM, results with the viewer 12th, cancelled, and others. */
    val page: Map<String, ClubEventState>
        get() =
            mapOf(
                "upcoming" to page(fakeRaceView(), beforeRace),
                "live" to page(fakeRaceView(RaceState.LIVE, listedCount = 2, viewer = twelfth), raceMorning, raceBoard = liveBoard),
                "results" to page(fakeRaceView(RaceState.RESULTS, viewer = twelfth), dayAfter, raceBoard = resultsBoard),
                "cancelled" to page(fakeRaceView(RaceState.CANCELLED), beforeRace, status = CalendarEventStatus.CANCELLED),
                "nonMember" to
                    page(
                        fakeRaceView(RaceState.LIVE, viewer = RaceViewerState(false)),
                        raceMorning,
                        member = false,
                        raceBoard = resultsBoard.copy(viewer = null),
                    ),
                "refused" to page(fakeRaceView(), beforeRace, refused = true),
            )

    /** A race open now, by the previews' clock ([Fixed.NOW]), as the Events tab lists it, with its Race and Live marks. */
    val liveCard: ClubEventView =
        classic.copy(
            uri = Fixed.uri(Did(CLUB), Nsid.CALENDAR_EVENT, "3kracenow"),
            startsAt = Fixed.NOW - 1.hours,
            endsAt = Fixed.NOW + 6.hours,
            race = fakeRaceView(RaceState.LIVE, windowStart = Fixed.NOW - 1.hours, windowEnd = Fixed.NOW + 6.hours),
        )

    // The board.

    private val entries =
        (podium +
                listOf(
                    fakeRaceEntry(4, fakeProfileBasic(People.ERIN, displayName = "Erin"), 6_620),
                    fakeRaceEntry(5, fakeProfileBasic(People.FAY, displayName = "Fay"), 6_744),
                    fakeRaceEntry(6, fakeProfileBasic(People.GUS, displayName = "Gus"), 6_901),
                ))
            .toImmutableList()

    private fun boardState(
        entries: PagedState<RaceEntry, RaceBoardMeta>,
        shown: Boolean = true,
        filters: RaceBoardFilterFields =
            RaceBoardFilterFields(board = SegmentSportGroup.RIDE, boards = persistentListOf(SegmentSportGroup.RIDE)),
    ) = RaceBoardState("Corner Canyon Classic", filters = filters, entries = entries, viewerDid = Fixed.ALICE.value, shown = shown)

    /** The board in each loading state, the viewer listed 12th and pinned with their gap to first. */
    val board: Map<String, RaceBoardState>
        get() =
            pagedSamples(entries, RaceBoardMeta(twelfth, SegmentSportGroup.RIDE, persistentListOf(SegmentSportGroup.RIDE))) {
                boardState(it)
            }

    /** The board's other states: not shown yet with a finish, filtered by an age group with an e-bike board, and the sign-in note. */
    val boardVariants: Map<String, RaceBoardState>
        get() {
            val notShown = RaceViewerState(shownOnResults = false, finish = fakeRaceFinish(7_110))
            val meta = RaceBoardMeta(notShown, SegmentSportGroup.RIDE, persistentListOf(SegmentSportGroup.RIDE))
            return mapOf(
                "notShown" to boardState(PagedStates.end(entries, meta), shown = false),
                "moved" to
                    boardState(
                        PagedStates.end(entries, meta.copy(viewer = RaceViewerState(shownOnResults = true, movedFinish = true))),
                        shown = true,
                    ),
                "filtered" to
                    boardState(
                        PagedStates.end(
                            entries.take(2),
                            RaceBoardMeta(null, SegmentSportGroup.RIDE, persistentListOf(SegmentSportGroup.RIDE, SegmentBoard.E_BIKE)),
                        ),
                        filters =
                            RaceBoardFilterFields(
                                board = SegmentSportGroup.RIDE,
                                boards = persistentListOf(SegmentSportGroup.RIDE, SegmentBoard.E_BIKE),
                                ageGroup = LeaderboardAgeGroup.FROM_45,
                            ),
                    ),
                "signIn" to boardState(PagedStates.end(entries, meta), shown = false).copy(canChoose = false),
            )
        }

    // Edit event's Race card.

    /** New event for a race organizer's club, a race with its four segments and a window; and with the switch off. */
    val edit: Map<String, ClubEventEditState>
        get() {
            val form =
                ClubEventSamples.filled()
                    .copy(
                        title = textFieldStateOf("Corner Canyon Classic"),
                        weekly = false,
                        paceGroups = persistentListOf(),
                        cap = null,
                        date = LocalDate(2026, 5, 16),
                        raceAllowed = true,
                        race = true,
                        course =
                            fakeCourse
                                .map {
                                    RaceCourseField(it.uri.value, "bafy${it.uri.value.takeLast(1)}", it.name, it.distanceMeters.toLong())
                                }
                                .toImmutableList(),
                        windowStartDate = LocalDate(2026, 5, 16),
                        windowStartMinute = 7 * 60,
                        windowEndDate = LocalDate(2026, 5, 16),
                        windowEndMinute = 14 * 60,
                        organizerVerified = true,
                    )
            return mapOf(
                "race" to form,
                "raceOff" to form.copy(race = false),
                "raceSearching" to
                    form.copy(
                        course = form.course.take(2).toImmutableList(),
                        courseSearch = textFieldStateOf("rush"),
                        courseResults = form.course.drop(2).take(1).toImmutableList(),
                    ),
                "raceNoCourse" to form.copy(course = persistentListOf()),
            )
        }
}
