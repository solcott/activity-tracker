package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.GoalEvent
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalPause
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.pausedOn
import io.github.solcott.activitytracker.lexicon.app.pausing
import io.github.solcott.activitytracker.lexicon.app.resuming
import io.github.solcott.activitytracker.lexicon.app.skipped
import io.github.solcott.activitytracker.lexicon.app.skipping
import io.github.solcott.activitytracker.lexicon.app.unskipping
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/** Skipping, pausing and resuming a goal (goals/goal-pauses). */
class GoalEditsTest {
    private val weekly = GoalRecord(kind = GoalKind.VOLUME, createdAt = Instant.parse("2026-11-01T12:00:00Z"))
    private val dec7 = LocalDate(2026, 12, 7)
    private val dec10 = LocalDate(2026, 12, 10)
    private val jan4 = LocalDate(2027, 1, 4)

    @Test
    fun skipAndUndo() {
        val skipped = weekly.skipping(dec7)
        assertTrue(skipped.skipped(dec7))
        assertSame(skipped, skipped.skipping(dec7))
        assertNull(skipped.unskipping(dec7).skips)
    }

    @Test
    fun pauseUntilADate() {
        val paused = weekly.pausing(dec10, jan4)
        assertEquals(listOf(GoalPause(from = "2026-12-10", until = "2027-01-04")), paused.pauses)
        assertTrue(paused.pausedOn(LocalDate(2027, 1, 3)))
        assertFalse(paused.pausedOn(jan4))
    }

    @Test
    fun aNewPauseEndsTheOneInEffect() {
        val paused = weekly.pausing(dec7).pausing(dec10, jan4)
        assertEquals(
            listOf(GoalPause(from = "2026-12-07", until = "2026-12-10"), GoalPause(from = "2026-12-10", until = "2027-01-04")),
            paused.pauses,
        )
    }

    @Test
    fun aPauseReplacesOnesStartingWithinIt() {
        val paused = weekly.pausing(LocalDate(2026, 12, 20), jan4).pausing(dec10)
        assertEquals(listOf(GoalPause(from = "2026-12-10")), paused.pauses)
    }

    @Test
    fun resumeEndsThePauseAndDropsLaterOnes() {
        val resumed = weekly.pausing(dec7, dec10).pausing(LocalDate(2026, 12, 12)).pausing(LocalDate(2026, 12, 20)).resuming(dec10)
        assertEquals(listOf(GoalPause(from = "2026-12-07", until = "2026-12-10")), resumed.pauses)
        assertNull(weekly.pausing(dec10).resuming(dec10).pauses)
    }

    @Test
    fun anEventNeverPauses() {
        val race = GoalRecord(kind = GoalKind.EVENT, event = GoalEvent(date = "2027-05-03"), createdAt = weekly.createdAt)
        assertSame(race, race.pausing(dec10))
    }
}
