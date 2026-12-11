package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.goals.GoalPausesEvent
import io.github.solcott.activitytracker.app.goals.GoalPausesPresenter
import io.github.solcott.activitytracker.app.goals.GoalPausesScreen
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.uistate.hasLoaded
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

/** Pause goals (goals/goal-pauses): every goal that can pause starts ticked, and Pause pauses the ticked ones. */
class GoalPausesPresenterTest {
    private val fixture = SessionTestFixture()

    @Test
    fun pausingTheTickedGoalsLeavesTheOthersCounting() = runTest {
        val weekly = TestGoals.weekly()
        val monthly = TestGoals.monthly()
        fixture.servedGoals += listOf(weekly, monthly)
        val repos = fixture.repos()
        val navigator = FakeNavigator(GoalPausesScreen)
        presenterTestOf({ GoalPausesPresenter(navigator, repos.goals, repos.units) }) {
            val state = awaitUntil { it.content.hasLoaded && it.chosen.size == 2 }
            state.eventSink(GoalPausesEvent.Toggle(monthly.uri.value))
            val one = awaitUntil { it.chosen.size == 1 }
            assertEquals(listOf(weekly.uri.value), one.chosen)
            one.eventSink(GoalPausesEvent.Pause)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        val states = repos.goals.goals(fixture.did.value).associate { it.uri to it.state }
        assertEquals(GoalState.PAUSED, states[weekly.uri])
        assertEquals(GoalState.ACTIVE, states[monthly.uri])
    }
}
