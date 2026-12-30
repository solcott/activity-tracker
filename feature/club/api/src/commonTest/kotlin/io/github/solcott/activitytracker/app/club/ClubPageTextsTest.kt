package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.ClubStatsTotal
import io.github.solcott.activitytracker.lexicon.app.ClubThreadView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.rkey
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate

/** What the club page's This week card and thread page say (clubs/club-page, design D3, D6, D9). */
class ClubPageTextsTest {
    // Thursday, December 3, 2026; its week runs from Monday, November 30 to Sunday, December 6.
    private val thursday = LocalDate(2026, 12, 3)

    private fun event(rkey: String, startsAt: String, status: String = CalendarEventStatus.SCHEDULED) =
        ClubEventView(
            uri = AtUri.of(Did("did:plc:lonepeak"), Nsid.CALENDAR_EVENT, rkey),
            cid = Cid("bafyrei$rkey"),
            club = Did("did:plc:lonepeak"),
            name = "Ride $rkey",
            startsAt = Instant.parse(startsAt),
            endsAt = Instant.parse(startsAt) + 2.hours,
            status = status,
            kind = ClubEventKind.WORKOUT,
            timeZone = "America/Denver",
            paceGroups = emptyList(),
            goingCount = 3,
            canRsvp = true,
            canEdit = false,
            indexedAt = Instant.parse(startsAt),
        )

    // Tuesday 6:30 PM and Saturday 8 AM in Denver.
    private val tuesday = event("tue", "2026-12-02T01:30:00Z")
    private val saturday = event("sat", "2026-12-05T15:00:00Z")

    @Test
    fun theHeadersFiguresAreMembersActivitiesAndDistance() {
        val total = ClubStatsTotal(distance = 413_000, movingTime = 50_000, elevationGain = 3_000, count = 48, members = 17)
        val members = LabeledText(AppText.plural("club_week_members", 17), AppText.whole(17))
        val activities = LabeledText(AppText.plural("club_week_activities", 48), AppText.whole(48))
        assertEquals(
            listOf(members, activities, LabeledText(AppText.named("stat_distance"), StatText.distance(413_000.0, UnitSystem.Metric, 0))),
            ClubPageTexts.weekFigures(total, ClubStatSport.RIDE, UnitSystem.Metric),
        )
        // A sport without distance leaves it out.
        assertEquals(listOf(members, activities), ClubPageTexts.weekFigures(total, ClubStatSport.OTHER, UnitSystem.Metric))
    }

    @Test
    fun oneMemberAndOneActivityReadAsOne() {
        val total = ClubStatsTotal(distance = 0, movingTime = 3_600, elevationGain = 0, count = 1, members = 1)
        assertEquals(
            listOf(
                LabeledText(AppText.plural("club_week_members", 1), AppText.whole(1)),
                LabeledText(AppText.plural("club_week_activities", 1), AppText.whole(1)),
            ),
            ClubPageTexts.weekFigures(total, ClubStatSport.OTHER, UnitSystem.Metric),
        )
    }

    @Test
    fun aWeekWithNothingCountedHasNoFigures() {
        val nothing = ClubStatsTotal(0, movingTime = 0, elevationGain = 0, count = 0, members = 0)
        assertTrue(ClubPageTexts.weekFigures(nothing, ClubStatSport.RIDE, UnitSystem.Metric).isEmpty())
        assertTrue(ClubPageTexts.weekFigures(null, null, UnitSystem.Metric).isEmpty())
    }

    /** Totals alone leave nothing under the header, which shows them as its figures. */
    @Test
    fun totalsAloneShowNoRowsUnderTheHeader() {
        val totals = ClubWeek(today = thursday, total = ClubStatsTotal(1_000, movingTime = 600, elevationGain = 0, count = 1, members = 1))
        assertFalse(totals.hasRows)
        assertTrue(totals.copy(next = saturday).hasRows)
        assertTrue(totals.copy(offersSetGoal = true).hasRows)
    }

    @Test
    fun theStripRunsMondayToSundayMarkingEventDaysAndToday() {
        val week = ClubWeek(today = thursday, events = persistentListOf(tuesday, saturday), eventsKnown = true)
        val days = ClubPageTexts.weekDays(week)
        assertEquals(LocalDate(2026, 11, 30), days.first().date)
        assertEquals((1..7).map { AppText.named("weekday_initial_$it") }, days.map { it.label })
        assertEquals(listOf(1, 5), days.withIndex().filter { it.value.marked }.map { it.index })
        assertEquals(listOf(3), days.withIndex().filter { it.value.today }.map { it.index })
        assertEquals(listOf(0, 1, 2), days.withIndex().filter { it.value.past }.map { it.index })
        assertEquals(AppText.named("week_strip_day", AppText.named("weekday_long_2"), AppText.written("Ride tue")), days[1].spoken)
        assertNull(days[2].spoken)
    }

    @Test
    fun theStripReadsAsOneSentence() {
        val week = ClubWeek(today = thursday, events = persistentListOf(tuesday, saturday), eventsKnown = true)
        assertEquals(
            AppText.named(
                "club_week_spoken",
                AppText.named("text_list_pair", AppText.named("weekday_long_2"), AppText.named("weekday_long_6")),
                AppText.named("weekday_long_4"),
            ),
            ClubPageTexts.weekSpoken(week),
        )
    }

    @Test
    fun aWeekWithNoEventsSaysSo() {
        val week = ClubWeek(today = thursday, eventsKnown = true)
        assertEquals(AppText.named("club_week_spoken_none", AppText.named("weekday_long_4")), ClubPageTexts.weekSpoken(week))
        assertFalse(week.showsStrip)
        assertFalse(week.hasRows)
        assertTrue(ClubPageTexts.weekDays(week).none { it.marked })
    }

    @Test
    fun theWeekKeepsOnlyThisWeeksUncancelledEvents() {
        val lastWeek = event("old", "2026-11-25T15:00:00Z")
        val cancelled = event("off", "2026-12-03T15:00:00Z", CalendarEventStatus.CANCELLED)
        val kept = ClubWeek.eventsThisWeek(listOf(saturday, lastWeek, cancelled, tuesday, saturday), thursday)
        assertEquals(listOf("tue", "sat"), kept.map { it.rkey })
        val week = ClubWeek(today = thursday, events = kept.toImmutableList(), eventsKnown = true)
        assertEquals(listOf(saturday), week.eventsOn(LocalDate(2026, 12, 5)))
    }

    @Test
    fun theReplyFieldNamesTheThreadsAuthor() {
        val thread =
            ClubThreadView(
                uri = AtUri.of(Did("did:plc:carol"), Nsid.CLUB_THREAD, "3kt"),
                cid = Cid("bafyreit"),
                club = Did("did:plc:lonepeak"),
                author = ProfileViewBasic(Did("did:plc:carol"), handle = Handle("carol.test"), displayName = "Carol"),
                title = "Saturday's route",
                createdAt = Instant.parse("2026-12-04T15:00:00Z"),
                indexedAt = Instant.parse("2026-12-04T15:00:00Z"),
                lastActivity = Instant.parse("2026-12-04T15:00:00Z"),
            )
        assertEquals(AppText.named("club_thread_reply_hint", AppText.written("Carol")), ClubPageTexts.replyHint(thread))
        // Its row says its words on one line, whose mention stays where it is; none for a thread with a title alone.
        assertNull(ClubPageTexts.threadWords(thread))
        val written = MentionText("Upper lot\nwith @dana").withMention(15, 20, "@dana", "did:plc:dana")
        val named = thread.copy(text = written.text, facets = written.facets())
        val words = assertNotNull(ClubPageTexts.threadWords(named))
        assertEquals("Upper lot with @dana", words.text)
        assertEquals(listOf("did:plc:dana"), words.links.map { it.target })
    }
}
