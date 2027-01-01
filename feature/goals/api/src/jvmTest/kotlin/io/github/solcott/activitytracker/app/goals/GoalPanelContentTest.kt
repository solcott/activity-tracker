package io.github.solcott.activitytracker.app.goals

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.resolve
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubGoalMeasure
import io.github.solcott.activitytracker.lexicon.app.ClubGoalRecord
import io.github.solcott.activitytracker.lexicon.app.ClubGoalStatus
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMeasure
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.GoalTarget
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/** What a goal's panel says (goals/goals-page), on the Goals page and on the goal's own. */
class GoalPanelContentTest {
    private val metric = UnitSystem.Metric

    // Thursday, in the week of Monday Dec 7 to Sunday Dec 13.
    private val today = LocalDate(2026, 12, 10)

    private fun AppText?.read(): String? = this?.resolve(EnglishStrings)

    private fun panel(goal: GoalView, isOwn: Boolean = true) = checkNotNull(GoalPanels.of(goal, today, metric, isOwn))

    @Test
    fun midweekSaysWhatsLeftAndFillsTheShare() {
        val panel = panel(weeklyRun(22_000))
        assertEquals("Run 40 km a week", panel.name.read())
        assertEquals("22 km", panel.figure.read())
        assertEquals("18 km to go · On pace", panel.trailing.read())
        assertEquals(0.55, panel.share)
        assertEquals(4.0 / 7, panel.pace)
        assertFalse(panel.met)
        assertNull(panel.audience)
        assertEquals("Run 40 km a week: 22 of 40 km · On pace", panel.spoken.read())
    }

    @Test
    fun aWeekIsBehindOnlyForDaysThatAreOver() {
        // Thursday: 12 km is two days' even pace, a day short of Wednesday night.
        val behind = panel(weeklyRun(12_000))
        assertEquals("28 km to go · 1 day behind", behind.trailing.read())
    }

    @Test
    fun sessionsCountWhatsLeftWithoutTheWord() {
        val panel = panel(goal(weekly(GoalKind.SESSIONS, 3), period(GoalOutcome.IN_PROGRESS, 2, 3)))
        assertEquals("2 runs", panel.figure.read())
        assertEquals("1 to go · 1 day ahead", panel.trailing.read())
    }

    @Test
    fun timeAndClimbingKeepTheirUnits() {
        val time = weekly(GoalKind.VOLUME, 5 * 3600).copy(measure = GoalMeasure.MOVING_TIME)
        val timed = panel(goal(time, period(GoalOutcome.IN_PROGRESS, 2 * 3600, 5 * 3600)))
        assertEquals("2 h", timed.figure.read())
        assertEquals("3 h to go · On pace", timed.trailing.read())
        val climb = weekly(GoalKind.VOLUME, 1_000).copy(measure = GoalMeasure.ELEVATION_GAIN)
        assertEquals("600 m to go · On pace", panel(goal(climb, period(GoalOutcome.IN_PROGRESS, 400, 1_000))).trailing.read())
    }

    @Test
    fun nothingYetKeepsTheNotchesWithNoFill() {
        val panel = panel(weeklyRun(0))
        assertEquals("0 km", panel.figure.read())
        assertEquals(0.0, panel.share)
        assertEquals(4.0 / 7, panel.pace)
    }

    @Test
    fun overTheTargetIsMetAndSaysTheTotalAgainstIt() {
        val panel = panel(weeklyRun(41_000, GoalOutcome.MET))
        assertTrue(panel.met)
        assertEquals("41 km", panel.figure.read())
        assertEquals("of 40 km", panel.trailing.read())
        assertEquals(1.0, panel.share)
        assertNull(panel.pace)
        assertEquals("Run 40 km a week: 41 of 40 km · Met", panel.spoken.read())
    }

    @Test
    fun notStartedSaysWhenWithNoFillOrNotches() {
        val record = weekly(GoalKind.VOLUME, 40_000).copy(measure = GoalMeasure.DISTANCE, start = "2027-01-01")
        val panel = panel(goal(record, null, GoalState.UPCOMING))
        assertEquals("Starts Jan 1, 2027", panel.trailing.read())
        assertEquals(0.0, panel.share)
        assertNull(panel.pace)
        // Outside This week, so it says who sees it.
        assertEquals(Visibility.SELF, panel.audience)
    }

    @Test
    fun skippedIsEmptyAndOffersItsAthleteUndo() {
        val skipped = weeklyRun(22_000, GoalOutcome.SKIPPED)
        val panel = panel(skipped)
        assertTrue(panel.setAside)
        assertEquals("22 km", panel.figure.read())
        assertEquals("Skipped this week", panel.trailing.read())
        assertEquals(0.0, panel.share)
        assertNull(panel.pace)
        assertTrue(panel.offersUndo)
        assertEquals("Run 40 km a week: 22 of 40 km · Skipped this week", panel.spoken.read())
        assertFalse(panel(skipped, isOwn = false).offersUndo)
    }

    @Test
    fun pausedSaysUntilWhenWithNoUndo() {
        val paused = weeklyRun(22_000, GoalOutcome.PAUSED).copy(state = GoalState.PAUSED, pausedUntil = "2027-01-04")
        val panel = panel(paused)
        assertTrue(panel.setAside)
        assertEquals("Paused until Jan 4, 2027", panel.trailing.read())
        assertFalse(panel.offersUndo)
    }

    @Test
    fun aLongerGoalSaysItsPaceAndWhoSeesIt() {
        val panel = panel(december(248_000))
        assertEquals("248 km", panel.figure.read())
        assertEquals("3 days ahead", panel.trailing.read())
        assertEquals(248.0 / 600, panel.share)
        assertEquals(10.0 / 31, panel.pace)
        assertEquals("Ride 600 km in December: 248 of 600 km · 3 days ahead · Only me", panel.spoken.read())
        assertNull(panel(december(248_000), isOwn = false).audience)
    }

    @Test
    fun aClubGoalShowsTheClubsTotalAgainstPace() {
        val panel = panel(clubGoal(3_920_000, ClubGoalStatus.IN_PROGRESS))
        assertEquals("10,000 km in December", panel.name.read())
        assertEquals("3,920 km", panel.figure.read())
        assertEquals("2 days ahead", panel.trailing.read())
        assertEquals(0.392, panel.share)
        assertEquals("10,000 km in December: 3,920 of 10,000 km · 2 days ahead", panel.spoken.read())
        assertNull(panel.audience)

        val met = panel(clubGoal(10_100_000, ClubGoalStatus.MET))
        assertTrue(met.met)
        assertEquals("of 10,000 km", met.trailing.read())
    }

    @Test
    fun eventsMarksAndAGoneClubGoalHaveNoPanel() {
        for (kind in listOf(GoalKind.EVENT, GoalKind.MARK, GoalKind.CLUB)) {
            assertNull(GoalPanels.of(goal(GoalRecord(kind, createdAt = CREATED), null), today, metric, true))
        }
    }

    @Test
    fun theGoalsOwnPageNamesThePeriodAndTheDaysLeft() {
        val week = checkNotNull(GoalPanels.ofPeriod(weeklyRun(22_000), today, metric))
        assertEquals("This week, 3 days left", week.name.read())
        assertEquals("18 km to go · On pace", week.trailing.read())
        assertEquals("Run 40 km a week: 22 of 40 km · On pace · This week, 3 days left", week.spoken.read())
        assertNull(week.audience)
        val span = checkNotNull(GoalPanels.ofPeriod(december(248_000), today, metric))
        assertEquals("December, 21 days left", span.name.read())
        val met = checkNotNull(GoalPanels.ofPeriod(weeklyRun(41_000, GoalOutcome.MET), today, metric))
        assertEquals("This week", met.name.read())
        val skipped = checkNotNull(GoalPanels.ofPeriod(weeklyRun(22_000, GoalOutcome.SKIPPED), today, metric))
        assertEquals("This week", skipped.name.read())
        assertFalse(skipped.offersUndo)
    }

    private fun goal(record: GoalRecord, current: GoalPeriodView?, state: String = GoalState.ACTIVE) =
        GoalView(
            uri = AtUri("at://did:plc:alice/app.activitytracker.goal.goal/${record.hashCode()}"),
            cid = Cid("c"),
            record = record,
            state = state,
            visibility = Visibility.SELF,
            current = current,
        )

    private fun period(outcome: String, value: Int, target: Int, start: String = "2026-12-07", end: String = "2026-12-13") =
        GoalPeriodView(start = start, end = end, target = target, value = value, outcome = outcome)

    private fun weekly(kind: String, target: Int) =
        GoalRecord(
            kind = kind,
            createdAt = CREATED,
            sports = listOf(Sport.RUN),
            every = GoalEvery.WEEK,
            start = "2026-11-02",
            targets = listOf(GoalTarget(from = "2026-11-02", value = target)),
        )

    private fun weeklyRun(value: Int, outcome: String = GoalOutcome.IN_PROGRESS) =
        goal(weekly(GoalKind.VOLUME, 40_000).copy(measure = GoalMeasure.DISTANCE), period(outcome, value, 40_000))

    private fun december(value: Int) =
        goal(
            GoalRecord(
                kind = GoalKind.VOLUME,
                createdAt = CREATED,
                sports = listOf(Sport.RIDE),
                measure = GoalMeasure.DISTANCE,
                start = "2026-12-01",
                end = "2026-12-31",
                targets = listOf(GoalTarget(from = "2026-12-01", value = 600_000)),
            ),
            period(GoalOutcome.IN_PROGRESS, value, 600_000, "2026-12-01", "2026-12-31"),
        )

    private fun clubGoal(total: Int, status: String): GoalView =
        goal(GoalRecord(GoalKind.CLUB, createdAt = CREATED, name = "10,000 km in December"), null).copy(clubGoal = club(total, status))

    private fun club(total: Int, status: String): ClubGoalView =
        ClubGoalView(
            uri = AtUri("at://did:plc:lonepeak/app.activitytracker.club.goal/3kc"),
            cid = Cid("c"),
            club =
                ClubViewBasic(
                    did = Did("did:plc:lonepeak"),
                    handle = Handle("lonepeak.clubs.example.com"),
                    displayName = "Lone Peak Riders",
                    kind = ClubKind.CLUB,
                    joinPolicy = JoinPolicy.APPROVAL,
                    visibility = ClubVisibility.PUBLIC,
                    sports = listOf("ride"),
                    memberCount = 37,
                    access = ClubAccess.FULL,
                ),
            record =
                ClubGoalRecord(
                    "10,000 km in December",
                    measure = ClubGoalMeasure.DISTANCE,
                    target = 10_000_000,
                    start = "2026-12-01",
                    end = "2026-12-31",
                    createdAt = CREATED,
                    sport = ClubStatSport.RIDE,
                ),
            status = status,
            period = period(GoalOutcome.IN_PROGRESS, total, 10_000_000, "2026-12-01", "2026-12-31"),
        )

    private companion object {
        val CREATED = Instant.parse("2026-11-01T00:00:00Z")
    }
}
