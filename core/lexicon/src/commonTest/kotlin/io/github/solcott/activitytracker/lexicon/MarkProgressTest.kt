package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMark
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalProgress
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.GoalTarget
import io.github.solcott.activitytracker.lexicon.app.MarkAttempt
import io.github.solcott.activitytracker.lexicon.app.MarkSubject
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.lexicon.app.markBest
import io.github.solcott.activitytracker.lexicon.app.markCanSayWhenMet
import io.github.solcott.activitytracker.lexicon.app.markReached
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/** goals/goal-marks: how a mark is met and measured. */
class MarkProgressTest {
    private val ridge = StrongRef(uri = AtUri("at://did:plc:carol/app.activitytracker.feed.segment/3ridge"), cid = Cid("bafyridge"))

    private fun mark(
        subject: String = MarkSubject.SEGMENT_TIME,
        targets: List<GoalTarget> = listOf(GoalTarget(from = "2026-12-01", value = 240)),
        end: String? = "2027-01-31",
        distance: Int? = null,
    ) =
        GoalRecord(
            kind = GoalKind.MARK,
            createdAt = Instant.parse("2026-12-01T12:00:00Z"),
            start = "2026-12-01",
            end = end,
            targets = targets,
            mark =
                GoalMark(
                    subject = subject,
                    segment = ridge.takeIf { subject == MarkSubject.SEGMENT_TIME },
                    distance = distance,
                ),
        )

    private fun day(text: String) = LocalDate.parse(text)

    private fun tries(vararg pairs: Pair<String, Long>) = pairs.map { (d, v) -> MarkAttempt(day(d), v, "at://ride/$d") }

    @Test
    fun beatenOnTheSecondTry() {
        val progress = GoalProgress(mark(), day("2026-12-10"), emptyMap(), attempts = tries("2026-12-03" to 245, "2026-12-09" to 238))
        val current = progress.current!!
        assertEquals(GoalOutcome.MET, current.outcome)
        assertEquals(238, current.value)
        assertEquals("at://ride/2026-12-09", progress.markMetBy?.key)
        assertEquals(listOf(245, 238), current.attempts!!.map { it.value })
    }

    @Test
    fun aMarksRulesReadOneWayEverywhere() {
        assertTrue(markReached(MarkSubject.SEGMENT_TIME, value = 240, target = 240))
        assertFalse(markReached(MarkSubject.DISTANCE_TIME, value = 241, target = 240))
        assertTrue(markReached(MarkSubject.FTP, value = 260, target = 250))
        assertFalse(markReached(MarkSubject.FTP, value = 249, target = 250))
        val ftp = listOf(MarkAttempt(day("2026-12-09"), 270), MarkAttempt(day("2026-12-03"), 280), MarkAttempt(day("2026-12-09"), 265))
        assertEquals(265, markBest(MarkSubject.FTP, ftp), "an FTP's best is its latest entry")
        assertEquals(238, markBest(MarkSubject.SEGMENT_TIME, tries("2026-12-03" to 245, "2026-12-09" to 238)))
        assertNull(markBest(MarkSubject.SEGMENT_TIME, emptyList()))
        assertTrue(markCanSayWhenMet(MarkSubject.SEGMENT_TIME))
        assertTrue(markCanSayWhenMet(MarkSubject.DISTANCE_TIME))
        assertFalse(markCanSayWhenMet(MarkSubject.FTP))
        assertFalse(markCanSayWhenMet(null))
    }

    @Test
    fun outOfTime() {
        val progress = GoalProgress(mark(), day("2027-02-01"), emptyMap(), attempts = tries("2026-12-03" to 242))
        assertEquals(GoalOutcome.MISSED, progress.current!!.outcome)
        assertEquals(GoalState.ENDED, progress.state)
    }

    @Test
    fun anEffortBeforeTheGoalDoesNotCount() {
        val progress = GoalProgress(mark(), day("2026-12-10"), emptyMap(), attempts = tries("2026-10-12" to 235))
        val current = progress.current!!
        assertEquals(GoalOutcome.IN_PROGRESS, current.outcome)
        assertEquals(0, current.value)
        assertTrue(current.attempts!!.isEmpty())
    }

    @Test
    fun loweringTheTargetJudgesTheWholeMark() {
        val raised = listOf(GoalTarget(from = "2026-12-01", value = 240), GoalTarget(from = "2026-12-12", value = 250))
        val progress = GoalProgress(mark(targets = raised), day("2026-12-12"), emptyMap(), attempts = tries("2026-12-03" to 245))
        assertEquals(GoalOutcome.MET, progress.current!!.outcome)
        assertEquals(250, progress.current!!.target)
    }

    @Test
    fun anFtpIsMetByAHigherEntryAndShowsTheLatest() {
        val ftp = mark(subject = MarkSubject.FTP, targets = listOf(GoalTarget(from = "2026-12-01", value = 260)), end = null)
        val climbing = GoalProgress(ftp, day("2026-12-10"), emptyMap(), attempts = tries("2026-12-02" to 248))
        assertEquals(GoalOutcome.IN_PROGRESS, climbing.current!!.outcome)
        assertEquals(248, climbing.current!!.value)
        val met =
            GoalProgress(
                ftp,
                day("2026-12-20"),
                emptyMap(),
                attempts = tries("2026-12-02" to 248, "2026-12-15" to 262, "2026-12-19" to 255),
            )
        assertEquals(GoalOutcome.MET, met.current!!.outcome)
        assertEquals(255, met.current!!.value)
    }

    @Test
    fun aDistanceTimeNeedsAStandardDistance() {
        assertTrue(mark(subject = MarkSubject.DISTANCE_TIME, distance = 5_000).known)
        assertFalse(mark(subject = MarkSubject.DISTANCE_TIME, distance = 3_000).known)
        assertFalse(mark(subject = MarkSubject.DISTANCE_TIME).known)
    }

    @Test
    fun anUnknownSubjectIsListedWithNoValue() {
        val unknown = mark(subject = "vo2max")
        assertFalse(unknown.known)
        assertNull(GoalProgress(unknown, day("2026-12-10"), emptyMap(), attempts = tries("2026-12-03" to 50)).current)
    }

    @Test
    fun noAttemptYet() {
        val current = GoalProgress(mark(), day("2026-12-10"), emptyMap()).current!!
        assertEquals(0, current.value)
        assertEquals(GoalOutcome.IN_PROGRESS, current.outcome)
    }
}
