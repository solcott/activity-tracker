package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DurationText
import io.github.solcott.activitytracker.app.ui.StatusKind
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationView
import io.github.solcott.activitytracker.lexicon.app.RaceFinish
import io.github.solcott.activitytracker.lexicon.app.RaceSegmentView
import io.github.solcott.activitytracker.lexicon.app.RaceState
import io.github.solcott.activitytracker.lexicon.app.RaceView
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.TrackMath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** A race's band and marks (clubs/race-events) at each of its window's boundaries, read at a given time. */
class RaceTextsTest {
    /** Sat, May 16, 7:00 AM to 2:00 PM MDT. */
    private val opens = Instant.parse("2026-05-16T13:00:00Z")
    private val closes = Instant.parse("2026-05-16T20:00:00Z")

    private fun race(state: String = RaceState.UPCOMING, listed: Int = 18) =
        RaceView(emptyList(), windowStart = opens, windowEnd = closes, state = state, listedCount = listed)

    private fun event(race: RaceView? = race(), status: String = CalendarEventStatus.SCHEDULED) =
        ClubEventView(
            uri = AtUri.of(Did("did:plc:wasatch"), Nsid.CALENDAR_EVENT, "3krace"),
            cid = Cid("bafyrace"),
            club = Did("did:plc:wasatch"),
            name = "Corner Canyon Classic",
            startsAt = opens - 30.minutes,
            endsAt = closes,
            status = status,
            kind = ClubEventKind.WORKOUT,
            timeZone = "America/Denver",
            paceGroups = emptyList(),
            goingCount = 30,
            canRsvp = true,
            canEdit = false,
            indexedAt = opens - 10.days,
            race = race,
        )

    @Test
    fun beforeTheWindowItStartsInDaysOverWhenTheCourseIsOpenOnTheEventsClock() {
        val band = assertNotNull(RaceTexts.band(event(), opens - 3.days))
        assertEquals(RaceState.UPCOMING, band.state)
        assertEquals(AppText.named("race_starts_in", AppText.count("duration_days", 3)), band.title)
        val line = assertNotNull(band.line)
        assertEquals(RaceTexts.courseOpen(event(), race()), line)
        // On the event's day: "Course open 7:00 AM – 2:00 PM MDT", each time on the event's clock (UTC-6) and its zone named, with no day,
        // which the event's date line right above already says.
        val text = line.toString()
        assertTrue("race_course_open" in text && "utcOffsetMinutes=-360" in text && "America/Denver" in text, text)
        assertFalse("club_event_date_line" in text || "race_window_point" in text, text)
        assertEquals(RaceTexts.courseOpen(event(), race()), RaceTexts.band(event(), null)?.title, "without a time it says only that")
        assertFalse(band.live)
    }

    @Test
    fun aCourseOpenOnAnotherDayThanTheEventKeepsItsDays() {
        // The event a day before the window opens: the band names the window's day.
        val early = event().copy(startsAt = opens - 1.days, endsAt = opens - 1.days + 1.hours)
        val line = RaceTexts.courseOpen(early, race()).toString()
        assertTrue("race_course_open" in line && "club_event_date_line" in line, line)
        // A window over days names both.
        val long = race().copy(windowEnd = opens + 14.days)
        assertTrue("race_window_point" in RaceTexts.courseOpen(event(long), long).toString())
    }

    @Test
    fun aMinuteBeforeTheWindowItStillStarts() {
        val band = assertNotNull(RaceTexts.band(event(), opens - 30.seconds))
        assertEquals(RaceState.UPCOMING, band.state)
        assertEquals(AppText.named("race_starts_in", AppText.count("duration_minutes", 1)), band.title)
    }

    @Test
    fun atTheWindowsOpeningItIsLive() {
        val band = assertNotNull(RaceTexts.band(event(race(RaceState.UPCOMING)), opens))
        assertEquals(RaceState.LIVE, band.state, "the device's clock moves it on, whatever the AppView last said")
        assertTrue(band.live)
        assertEquals(AppText.named("race_live_left", DurationText.hoursMinutes(7 * 60)), band.title)
        assertEquals(AppText.count("race_listed", 18), band.line)
    }

    @Test
    fun liveItSaysTheTimeLeftAndHowManyAreListed() {
        val band = assertNotNull(RaceTexts.band(event(race(RaceState.LIVE, listed = 0)), closes - 3.hours - 12.minutes))
        assertEquals(AppText.named("race_live_left", DurationText.hoursMinutes(3 * 60 + 12)), band.title)
        assertEquals(AppText.named("race_none_listed"), band.line)
        // The last seconds read as a minute, never none.
        assertEquals(
            AppText.named("race_live_left", AppText.count("duration_minutes", 1)),
            RaceTexts.band(event(race(RaceState.LIVE)), closes - 5.seconds)?.title,
        )
    }

    @Test
    fun atTheWindowsCloseItShowsResults() {
        val band = assertNotNull(RaceTexts.band(event(race(RaceState.LIVE)), closes))
        assertEquals(RaceState.RESULTS, band.state)
        assertEquals(AppText.named("race_results"), band.title)
        assertEquals(AppText.count("race_listed", 18), band.line)
    }

    @Test
    fun aCancelledRaceIsCancelledWhateverTheTime() {
        val band = assertNotNull(RaceTexts.band(event(race(RaceState.CANCELLED), CalendarEventStatus.CANCELLED), opens + 1.hours))
        assertEquals(RaceState.CANCELLED, band.state)
        assertTrue(band.cancelled)
        assertEquals(ClubEventTexts.cancelled, band.title)
        assertNull(ClubEventTexts.liveMark(event(race(RaceState.CANCELLED), CalendarEventStatus.CANCELLED), opens + 1.hours))
    }

    @Test
    fun withoutATimeTheAppViewsStateStands() {
        assertEquals(RaceState.LIVE, RaceTexts.band(event(race(RaceState.LIVE)), null)?.state)
        assertEquals(RaceState.UPCOMING, ClubEventTexts.raceState(race("someday"), null))
    }

    @Test
    fun anEventThatIsntARaceHasNoBandOrMarks() {
        assertNull(RaceTexts.band(event(race = null), opens))
        assertNull(ClubEventTexts.raceMark(event(race = null)))
        assertNull(ClubEventTexts.liveMark(event(race = null), opens))
    }

    @Test
    fun aRacesCardShowsRaceAndLiveOnlyWhileItIsOpen() {
        assertEquals(ClubEventTexts.race, ClubEventTexts.raceMark(event()))
        assertNull(ClubEventTexts.liveMark(event(), opens - 1.minutes))
        assertEquals(StatusKind.Live, ClubEventTexts.liveMark(event(), opens + 1.minutes)?.kind)
        assertNull(ClubEventTexts.liveMark(event(), closes))
    }

    @Test
    fun aWindowOverDaysNamesBothDays() {
        val long =
            event(RaceView(emptyList(), windowStart = opens, windowEnd = opens + 14.days, state = RaceState.UPCOMING, listedCount = 0))
        val line = RaceTexts.windowLine(long, long.race!!)
        assertTrue("race_window_point" in line.toString())
    }

    @Test
    fun aOneDayRaceSaysItsDayOnceAndItsRowsNone() {
        val first = RaceFinish(AtUri("at://did:plc:bob/${Nsid.FEED_ACTIVITY}/1"), startedAt = opens, elapsedSeconds = 6_138)
        val second = first.copy(startedAt = opens + 2.hours, elapsedSeconds = 6_400)
        val shared = assertNotNull(RaceTexts.sharedDay(listOf(first, second)))
        assertEquals(RaceTexts.day(first), shared)
        assertNull(RaceTexts.rowDay(second, shared))
    }

    @Test
    fun aRaceOverDaysKeepsEachRowsDay() {
        val first = RaceFinish(AtUri("at://did:plc:bob/${Nsid.FEED_ACTIVITY}/1"), startedAt = opens, elapsedSeconds = 6_138)
        val later = first.copy(startedAt = opens + 2.days)
        assertNull(RaceTexts.sharedDay(listOf(first, later)))
        assertEquals(RaceTexts.day(later), RaceTexts.rowDay(later, null))
        assertNull(RaceTexts.sharedDay(emptyList()))
    }

    @Test
    fun theGapToFirstReadsAsAClockTime() {
        val first = RaceFinish(AtUri("at://did:plc:bob/${Nsid.FEED_ACTIVITY}/1"), startedAt = opens, elapsedSeconds = 6_138)
        val own = first.copy(elapsedSeconds = 6_138 + 972)
        assertEquals(AppText.named("board_gap", AppText.written("16:12")), RaceTexts.gap(own, first))
    }

    @Test
    fun theCourseJoinsItsSegmentsInOrderBreakingWhereOneDoesntStartWhereTheLastEnded() {
        fun segment(vararg points: GeoPoint) =
            RaceSegmentView(
                AtUri("at://did:plc:alice/${Nsid.FEED_SEGMENT}/s${points.size}"),
                name = "s",
                distanceMeters = 1_000,
                line = TrackMath.encodePoints(points.toList()),
            )
        val a = GeoPoint(40.50, -111.83)
        val b = GeoPoint(40.49, -111.82)
        val c = GeoPoint(40.48, -111.81)
        // The second starts where the first ended; the third 1 km on.
        val far = GeoPoint(40.47, -111.81)
        val course =
            assertNotNull(
                RaceTexts.courseLine(
                    RaceView(
                        listOf(segment(a, b), segment(b, c), segment(far, GeoPoint(40.46, -111.80))),
                        windowStart = opens,
                        windowEnd = closes,
                        state = RaceState.UPCOMING,
                        listedCount = 0,
                    ),
                ),
            )
        assertEquals(listOf(3), course.gaps, "a break after the second segment's last point only")
        val map = assertNotNull(course.routeMap)
        assertEquals(a.lat, map.start!!.lat, 1e-5)
        assertEquals(40.46, map.end!!.lat, 1e-5)
    }

    @Test
    fun aClubIsARaceOrganizerByItsKindOrTheOrganizationItActsFor() {
        val club =
            ClubViewBasic(
                did = Did("did:plc:wasatch"),
                handle = Handle("wasatch.test"),
                displayName = "Wasatch Trail Series",
                sports = emptyList(),
                kind = ClubKind.CLUB,
                joinPolicy = "open",
                visibility = "public",
                memberCount = 1,
                access = "full",
            )
        assertFalse(RaceTexts.isRaceOrganizer(club))
        assertTrue(RaceTexts.isRaceOrganizer(club.copy(kind = ClubKind.RACE_ORGANIZER)))
        assertTrue(
            RaceTexts.isRaceOrganizer(
                club.copy(
                    staffOf =
                        OrganizationView(Did("did:plc:org"), handle = Handle("wasatchtrails.org"), kind = OrganizationKind.RACE_ORGANIZER),
                ),
            ),
        )
    }
}
