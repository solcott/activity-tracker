package io.github.solcott.activitytracker.data.goals

import io.github.solcott.activitytracker.data.FakeAthletePds
import io.github.solcott.activitytracker.data.db.KeyValueEntity
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.GoalView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/** Which met goals this device has celebrated: once per goal per period, in one row that never outgrows the goals (goals/goals-page). */
class GoalCelebrationsTest {
    private val pds = FakeAthletePds()
    private lateinit var session: FakeAthletePds.Session

    private suspend fun celebrations(): GoalCelebrations {
        session = pds.session()
        return GoalCelebrations(session.db, session.clients)
    }

    private fun uri(rkey: String) = AtUri("at://${pds.did.value}/${Nsid.GOAL_GOAL}/$rkey")

    private fun goal(rkey: String, outcome: String, start: String = "2026-12-07", state: String = GoalState.ACTIVE) =
        GoalView(
            uri = uri(rkey),
            cid = Cid("bafygoal"),
            record = GoalRecord(kind = GoalKind.VOLUME, createdAt = Instant.parse("2026-11-01T12:00:00Z"), every = GoalEvery.WEEK),
            state = state,
            current = GoalPeriodView(start = start, end = "2026-12-31", target = 40_000, value = 41_000, outcome = outcome),
        )

    private suspend fun row(): String? = session.db.keyValue().get(GoalCelebrations.keyOf(pds.did))

    @Test
    fun whatIsMetOnTheFirstLoadCountsAsPlayed() = runTest {
        val celebrations = celebrations()
        val met = listOf(goal("run", GoalOutcome.MET))
        assertEquals(emptySet(), celebrations.due(met))
        assertEquals(emptySet(), celebrations.due(met))
    }

    @Test
    fun aGoalMetSinceIsDueUntilPlayedThenAgainNextPeriod() = runTest {
        val celebrations = celebrations()
        celebrations.due(listOf(goal("run", GoalOutcome.IN_PROGRESS)))

        val met = goal("run", GoalOutcome.MET)
        assertEquals(setOf(met.uri), celebrations.due(listOf(met)))
        assertEquals(setOf(met.uri), celebrations.due(listOf(met)), "not seen yet, so still due")
        celebrations.played(met)
        assertEquals(emptySet(), celebrations.due(listOf(met)))

        val next = goal("run", GoalOutcome.MET, start = "2026-12-14")
        assertEquals(setOf(next.uri), celebrations.due(listOf(next)))
        celebrations.played(next)
        assertEquals("""{"${met.uri.value}":"2026-12-14"}""", row(), "a period overwrites the last")
    }

    @Test
    fun meetingItAgainInTheSamePeriodStaysStill() = runTest {
        val celebrations = celebrations()
        celebrations.due(emptyList())
        val met = goal("run", GoalOutcome.MET)
        celebrations.played(met)
        celebrations.due(listOf(goal("run", GoalOutcome.IN_PROGRESS)))
        assertEquals(emptySet(), celebrations.due(listOf(met)))
    }

    @Test
    fun aGoalNoLongerServedIsForgottenAndAPausedOneIsKept() = runTest {
        val celebrations = celebrations()
        celebrations.due(listOf(goal("run", GoalOutcome.MET), goal("ride", GoalOutcome.MET)))
        celebrations.due(listOf(goal("run", GoalOutcome.PAUSED, state = GoalState.PAUSED)))
        assertEquals("""{"${uri("run").value}":"2026-12-07"}""", row())
        assertEquals(emptySet(), celebrations.due(listOf(goal("run", GoalOutcome.MET))), "resumed the same week")
    }

    @Test
    fun aRowThatCannotBeReadStartsOver() = runTest {
        val celebrations = celebrations()
        session.db.keyValue().put(KeyValueEntity(GoalCelebrations.keyOf(pds.did), "not json"))
        assertEquals(emptySet(), celebrations.due(listOf(goal("run", GoalOutcome.MET))))
    }

    @Test
    fun signingOutDropsTheRow() = runTest {
        celebrations().due(listOf(goal("run", GoalOutcome.MET)))
        GoalCelebrationsCleanup(session.db).signedOut(pds.did)
        assertNull(row())
    }
}
