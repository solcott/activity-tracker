package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.GoalDay
import io.github.solcott.activitytracker.lexicon.app.GoalEvent
import io.github.solcott.activitytracker.lexicon.app.GoalEventTry
import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMeasure
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPause
import io.github.solcott.activitytracker.lexicon.app.GoalProgress
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.GoalStep
import io.github.solcott.activitytracker.lexicon.app.GoalTarget
import io.github.solcott.activitytracker.lexicon.app.goalCrossing
import io.github.solcott.activitytracker.lexicon.app.goalPeriodStart
import io.github.solcott.activitytracker.lexicon.app.known
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

class GoalProgressTest {
    private val created = Instant.parse("2026-11-01T12:00:00Z")

    private fun weekly(
        target: Int = 40_000,
        targets: List<GoalTarget> = listOf(GoalTarget(from = "2026-11-02", value = target)),
        skips: List<String>? = null,
        pauses: List<GoalPause>? = null,
    ) =
        GoalRecord(
            kind = GoalKind.VOLUME,
            createdAt = created,
            sports = listOf("run"),
            measure = GoalMeasure.DISTANCE,
            every = GoalEvery.WEEK,
            start = "2026-11-02",
            targets = targets,
            pauses = pauses,
            skips = skips,
        )

    private fun day(text: String) = LocalDate.parse(text)

    private fun km(vararg pairs: Pair<String, Long>) = pairs.associate { (d, m) -> day(d) to GoalDay(m, 1) }

    @Test
    fun weeksStartOnMonday() {
        assertEquals(day("2026-12-07"), goalPeriodStart(GoalEvery.WEEK, day("2026-12-13")))
        assertEquals(day("2026-12-07"), goalPeriodStart(GoalEvery.WEEK, day("2026-12-07")))
        assertEquals(day("2026-12-01"), goalPeriodStart(GoalEvery.MONTH, day("2026-12-31")))
    }

    @Test
    fun twoRunsCountTowardTheWeek() {
        val progress = GoalProgress(weekly(), day("2026-12-10"), km("2026-12-07" to 12_000, "2026-12-09" to 10_000))
        val current = progress.current!!
        assertEquals(22_000, current.value)
        assertEquals(GoalOutcome.IN_PROGRESS, current.outcome)
        assertEquals(listOf("2026-12-07", "2026-12-09"), current.countedDays)
        assertEquals(GoalState.ACTIVE, progress.state)
    }

    @Test
    fun metEarlyStaysMetAndKeepsAdding() {
        val days = km("2026-12-07" to 20_000, "2026-12-11" to 20_000, "2026-12-12" to 8_000)
        val current = GoalProgress(weekly(), day("2026-12-12"), days).current!!
        assertEquals(GoalOutcome.MET, current.outcome)
        assertEquals(48_000, current.value)
    }

    @Test
    fun aRunCarriesThroughASkippedWeek() {
        val days =
            km("2026-11-09" to 40_000, "2026-11-16" to 40_000, "2026-11-23" to 40_000, "2026-11-30" to 22_000, "2026-12-07" to 41_000)
        val progress = GoalProgress(weekly(skips = listOf("2026-11-30")), day("2026-12-09"), days)
        assertEquals(GoalOutcome.SKIPPED, progress.past.first().outcome)
        assertEquals(22_000, progress.past.first().value)
        assertEquals(4, progress.run)
    }

    @Test
    fun aMissedWeekEndsTheRun() {
        val days = km("2026-11-23" to 40_000, "2026-11-30" to 10_000, "2026-12-07" to 40_000)
        assertEquals(1, GoalProgress(weekly(), day("2026-12-08"), days).run)
    }

    @Test
    fun aRaisedTargetAppliesFromItsWeek() {
        val targets = listOf(GoalTarget(from = "2026-11-02", value = 40_000), GoalTarget(from = "2026-12-07", value = 50_000))
        val progress = GoalProgress(weekly(targets = targets), day("2026-12-08"), emptyMap())
        assertEquals(50_000, progress.current!!.target)
        assertEquals(40_000, progress.past.first().target)
    }

    @Test
    fun aPauseStartingMidWeekCountsOnlyTheDaysBefore() {
        val pauses = listOf(GoalPause(from = "2026-12-10", until = "2027-01-04"))
        val days = km("2026-12-08" to 12_000, "2026-12-11" to 30_000)
        val progress = GoalProgress(weekly(pauses = pauses), day("2026-12-11"), days)
        assertEquals(12_000, progress.current!!.value)
        assertEquals(40_000, progress.current!!.target)
        assertEquals(GoalState.PAUSED, progress.state)
        assertEquals("2027-01-04", progress.pausedUntil)
    }

    @Test
    fun aWeekWhollyInAPauseIsPaused() {
        val pauses = listOf(GoalPause(from = "2026-11-23", until = "2026-12-07"))
        val progress = GoalProgress(weekly(pauses = pauses), day("2026-12-08"), km("2026-11-24" to 50_000))
        val byStart = progress.past.associateBy { it.start }
        assertEquals(GoalOutcome.PAUSED, byStart.getValue("2026-11-23").outcome)
        assertEquals(GoalOutcome.PAUSED, byStart.getValue("2026-11-30").outcome)
        assertEquals(GoalState.ACTIVE, progress.state)
    }

    @Test
    fun anEveningEndWestOfUtcEndsAtOnce() {
        // Ended at 5:18 PM in Denver on Dec 10: already Dec 11 in UTC, still Dec 10 for the athlete.
        val ended = weekly().copy(endedAt = Instant.parse("2026-12-11T00:18:00Z"))
        assertEquals(GoalState.ENDED, GoalProgress(ended, day("2026-12-10"), emptyMap()).state)
    }

    @Test
    fun aGoalWithNoStartMadeInTheEveningWestOfUtcCountsAtOnce() {
        // Another client's goal with no start, made at 5:18 PM in Denver on Dec 10: Dec 11 in UTC.
        val made = weekly().copy(start = null, createdAt = Instant.parse("2026-12-11T00:18:00Z"))
        assertEquals(GoalState.ACTIVE, GoalProgress(made, day("2026-12-10"), emptyMap()).state)
    }

    @Test
    fun aPauseWithNoEndStaysPaused() {
        val pauses = listOf(GoalPause(from = "2026-12-01"))
        val progress = GoalProgress(weekly(pauses = pauses), day("2027-03-01"), emptyMap())
        assertEquals(GoalState.PAUSED, progress.state)
        assertNull(progress.pausedUntil)
    }

    @Test
    fun aheadInDecember() {
        val goal =
            GoalRecord(
                kind = GoalKind.VOLUME,
                createdAt = created,
                sports = listOf("ride"),
                measure = GoalMeasure.DISTANCE,
                start = "2026-12-01",
                end = "2026-12-31",
                targets = listOf(GoalTarget(from = "2026-12-01", value = 600_000)),
            )
        val current = GoalProgress(goal, day("2026-12-10"), km("2026-12-05" to 248_000)).current!!
        assertEquals(248_000, current.value)
        assertEquals(322, current.elapsed)
    }

    @Test
    fun aLongSpanServesItsRunningTotal() {
        val goal =
            GoalRecord(
                kind = GoalKind.VOLUME,
                createdAt = created,
                measure = GoalMeasure.ELEVATION_GAIN,
                start = "2027-01-01",
                end = "2027-12-31",
                targets = listOf(GoalTarget(from = "2027-01-01", value = 100_000)),
            )
        val series = GoalProgress(goal, day("2027-01-03"), km("2027-01-01" to 500, "2027-01-03" to 700)).series!!
        assertEquals(listOf(500, 500, 1200), series.map { it.value })
    }

    @Test
    fun raceDay() {
        val goal =
            GoalRecord(
                kind = GoalKind.EVENT,
                createdAt = created,
                name = "Salt Lake Marathon",
                sports = listOf("run"),
                event = GoalEvent(date = "2027-05-03", distance = 42_195, time = 12_600),
            )
        val met = GoalProgress(goal, day("2027-05-03"), emptyMap(), listOf(GoalEventTry(42_300, 12_460))).current!!
        assertEquals(GoalOutcome.MET, met.outcome)
        assertEquals(12_460, met.eventTime)
        val slow = GoalProgress(goal, day("2027-05-04"), emptyMap(), listOf(GoalEventTry(42_300, 13_000))).current!!
        assertEquals(GoalOutcome.MISSED, slow.outcome)
    }

    @Test
    fun aRaceIsMetByItsFastestTryWhoseTimeItShows() {
        val event = GoalEvent(date = "2027-05-03", distance = 42_195, time = 12_600)
        val goal = GoalRecord(kind = GoalKind.EVENT, createdAt = created, event = event)
        val tries =
            listOf(
                GoalEventTry(42_300, 12_500, key = "at://first"),
                GoalEventTry(41_000, 11_000, key = "at://short"),
                GoalEventTry(42_200, 12_100, key = "at://fast"),
            )
        assertEquals(listOf(true, false, true), tries.map { it.meets(event) })
        val progress = GoalProgress(goal, day("2027-05-03"), emptyMap(), tries)
        assertEquals("at://fast", progress.eventMetBy?.key)
        assertEquals(12_100, progress.current?.eventTime)
        assertNull(GoalProgress(goal, day("2027-05-02"), emptyMap(), tries).eventMetBy, "a race isn't met before its day")
    }

    @Test
    fun aKindFromANewerVersionHasNoProgress() {
        val goal = GoalRecord(kind = "mark", createdAt = created)
        assertFalse(goal.known)
        assertNull(GoalProgress(goal, day("2026-12-10"), emptyMap()).current)
    }

    @Test
    fun historyPreviewTotalsTheLastWeeks() {
        val days = km("2026-11-30" to 36_000, "2026-11-24" to 41_000)
        assertEquals(listOf(41_000, 36_000), GoalProgress.history(GoalEvery.WEEK, day("2026-12-09"), 2, days))
    }

    @Test
    fun theRunThatCrossedTheLineCarriesTheMark() {
        val week = listOf(GoalStep("mon", 15_000), GoalStep("wed", 15_000), GoalStep("fri", 12_000))
        assertEquals("fri", goalCrossing(week, 40_000))
    }

    @Test
    fun anEarlierRunMovesTheMark() {
        val week = listOf(GoalStep("mon", 15_000), GoalStep("tue", 20_000), GoalStep("wed", 15_000), GoalStep("fri", 12_000))
        assertEquals("wed", goalCrossing(week, 40_000))
    }

    @Test
    fun aSessionsGoalIsMetByItsLastSession() {
        val week = listOf(GoalStep("a", 1), GoalStep("b", 1), GoalStep("c", 1), GoalStep("d", 1))
        assertEquals("c", goalCrossing(week, 3))
    }

    @Test
    fun aPeriodNeverMetMarksNothing() {
        assertNull(goalCrossing(listOf(GoalStep("mon", 15_000), GoalStep("wed", 12_000)), 40_000))
        assertNull(goalCrossing(emptyList(), 1))
    }

    @Test
    fun nothingAfterAGoalEndedCounts() {
        val span = weekly().copy(every = null, end = "2026-12-13", endedAt = Instant.parse("2026-12-09T18:00:00Z"))
        val current = GoalProgress(span, day("2026-12-10"), km("2026-12-08" to 30_000, "2026-12-10" to 12_000)).current!!
        assertEquals(30_000, current.value)
        assertEquals(GoalOutcome.MISSED, current.outcome)
        assertEquals(listOf("2026-12-08"), current.countedDays)
    }
}
