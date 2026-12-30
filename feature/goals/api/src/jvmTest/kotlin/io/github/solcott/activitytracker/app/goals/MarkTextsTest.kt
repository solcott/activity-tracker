package io.github.solcott.activitytracker.app.goals

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.resolve
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.app.GoalAttempt
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMark
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.GoalTarget
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.MarkSubject
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/** What a mark goal says (goals/goal-marks, goals/goals-page), read in English as a UI resolves it. */
class MarkTextsTest {
    private val today = LocalDate(2026, 12, 10)

    private fun AppText?.read(): String? = this?.resolve(EnglishStrings)

    private fun record(subject: String, target: Int, distance: Int? = null, end: String? = "2027-01-31") =
        GoalRecord(
            kind = GoalKind.MARK,
            createdAt = Instant.parse("2026-11-01T00:00:00Z"),
            mark =
                GoalMark(
                    subject,
                    segment =
                        StrongRef(AtUri("at://did:plc:carol/app.activitytracker.feed.segment/3ks"), Cid("bafyseg")).takeIf {
                            subject == MarkSubject.SEGMENT_TIME
                        },
                    distance = distance,
                ),
            start = "2026-11-02",
            end = end,
            targets = listOf(GoalTarget(from = "2026-11-02", value = target)),
        )

    private fun goal(record: GoalRecord, best: Int, outcome: String = GoalOutcome.IN_PROGRESS, attempts: List<Int> = listOf(best)) =
        GoalView(
            uri = AtUri("at://did:plc:alice/app.activitytracker.goal.goal/3kmark"),
            cid = Cid("bafymark"),
            record = record,
            state = GoalState.ACTIVE,
            current =
                GoalPeriodView(
                    start = "2026-11-02",
                    end = "2027-01-31",
                    target = record.targets!!.last().value,
                    value = best,
                    outcome = outcome,
                    attempts = attempts.mapIndexed { i, v -> GoalAttempt(day = "2026-11-${10 + i}", value = v) },
                ),
        )

    @Test
    fun aTimeReadsItsBestAndWhatsLeft() {
        val ridge = goal(record(MarkSubject.SEGMENT_TIME, 240), best = 245)
        assertEquals("Best 4:05 · 5 s to go", MarkTexts.progress(ridge.record, ridge.current).read())
        assertEquals("Best 4:05 · 5 s to go · by Jan 31, 2027", MarkTexts.line(ridge).read())
        assertEquals("Segment time under 4:00", GoalTexts.name(ridge.record, UnitSystem.Metric).read())
        assertEquals("Segment time", GoalTexts.kicker(ridge.record).read())
        assertEquals("Best 4:05", MarkTexts.best(ridge.record, ridge.current).read())
        assertEquals("5 s to go", MarkTexts.toGo(ridge.record, ridge.current)?.read())
    }

    @Test
    fun anFtpReadsNowAndItsWatts() {
        val ftp = goal(record(MarkSubject.FTP, 260, end = null), best = 248)
        assertEquals("Now 248 W · 12 W to go", MarkTexts.line(ftp).read())
        assertEquals("FTP 260 W", GoalTexts.name(ftp.record, UnitSystem.Metric).read())
        assertEquals("Now 248 W", MarkTexts.best(ftp.record, ftp.current).read())
        assertEquals("12 W to go", MarkTexts.toGo(ftp.record, ftp.current)?.read())
        assertFalse(MarkTexts.canSayWhenMet(MarkSubject.FTP))
    }

    @Test
    fun aMetMarkReadsItsBestAlone() {
        val fiveK = goal(record(MarkSubject.DISTANCE_TIME, 1_300, distance = 5_000), best = 1_290, outcome = GoalOutcome.MET)
        assertEquals("Best 21:30", MarkTexts.progress(fiveK.record, fiveK.current).read())
        assertNull(MarkTexts.toGo(fiveK.record, fiveK.current))
        assertEquals("5 km under 21:40", GoalTexts.name(fiveK.record, UnitSystem.Metric).read())
        assertTrue(MarkTexts.canSayWhenMet(MarkSubject.DISTANCE_TIME))
    }

    @Test
    fun aMissedMarkStillSaysHowFarItWas() {
        val missed = goal(record(MarkSubject.SEGMENT_TIME, 240), best = 305, outcome = GoalOutcome.MISSED)
        assertEquals("Best 5:05 · 1:05 to go", MarkTexts.progress(missed.record, missed.current).read())
    }

    @Test
    fun noAttemptSaysSo() {
        val none = goal(record(MarkSubject.SEGMENT_TIME, 240), best = 0, attempts = emptyList())
        assertEquals("No attempt yet", MarkTexts.progress(none.record, none.current).read())
        assertEquals("–", MarkTexts.figure(none).read())
        assertNull(MarkTexts.attemptsHeadline(none.record, none.current))
        assertNull(GoalCharts.marks(none, today))
    }

    @Test
    fun oneAttemptDrawsNoLine() {
        val one = goal(record(MarkSubject.SEGMENT_TIME, 240), best = 210, outcome = GoalOutcome.MET, attempts = listOf(210))
        assertNull(GoalCharts.marks(one, today))
        assertEquals("1 attempt · best 3:30", MarkTexts.attemptsHeadline(one.record, one.current).read())
    }

    @Test
    fun anUnknownSubjectIsFromANewerVersion() {
        val newer = record("vo2max", 55)
        assertEquals(GoalTexts.newerVersion.read(), MarkTexts.subject("vo2max").read())
        assertEquals(GoalTexts.newerVersion.read(), GoalTexts.name(newer, UnitSystem.Metric).read())
    }

    @Test
    fun theChartDotsEachAttemptAndFillsTheOneThatMet() {
        val ridge =
            goal(record(MarkSubject.SEGMENT_TIME, 240), best = 238, outcome = GoalOutcome.MET, attempts = listOf(262, 251, 238, 245))
        val chart = GoalCharts.marks(ridge, today)!!
        assertEquals(4, chart.points.size)
        assertEquals(listOf(2), chart.dots.filter { it.filled }.map { it.index })
        assertEquals("4 attempts · best 3:58", MarkTexts.attemptsHeadline(ridge.record, ridge.current).read())
        assertEquals("4:00", chart.yTicks.single().label.read())
        assertTrue(chart.others.single().dashed)
        assertEquals("Your best: 4:12", MarkTexts.yourBest(MarkSubject.SEGMENT_TIME, 252).read())
    }
}
