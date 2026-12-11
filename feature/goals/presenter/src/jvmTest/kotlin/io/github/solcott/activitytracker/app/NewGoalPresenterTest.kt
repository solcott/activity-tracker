package io.github.solcott.activitytracker.app

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import app.cash.turbine.ReceiveTurbine
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.goals.NewGoalEvent
import io.github.solcott.activitytracker.app.goals.NewGoalPresenter
import io.github.solcott.activitytracker.app.goals.NewGoalScreen
import io.github.solcott.activitytracker.app.goals.NewGoalState
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.uistate.hasLoaded
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.test.runTest

/**
 * The new goal form (goals/goals-page): it adds the goal at Only me, once, compares it with the athlete's history and asks before dropping.
 */
class NewGoalPresenterTest {
    private val fixture = SessionTestFixture()

    private suspend fun test(
        screen: NewGoalScreen = NewGoalScreen(),
        navigator: FakeNavigator = FakeNavigator(screen),
        block: suspend ReceiveTurbine<NewGoalState>.(SessionTestFixture.Repos) -> Unit,
    ) {
        val repos = fixture.repos()
        presenterTestOf({ NewGoalPresenter(screen, navigator, repos.goals, repos.units, Clock.System) }, block = { block(repos) })
    }

    @Test
    fun addingAGoalSavesItAtOnlyMe() = runTest {
        val navigator = FakeNavigator(NewGoalScreen())
        test(navigator = navigator) { repos ->
            val form = awaitUntil { it.content.hasLoaded }
            assertEquals(Visibility.SELF, form.visibility)
            form.eventSink(NewGoalEvent.SportToggled(Sport.RUN))
            form.target.setTextAndPlaceCursorAtEnd("40")
            val ready = awaitUntil { it.draft != null }
            assertEquals("goal_name_volume_every", (ready.changesTitle as AppText.Named).name, "the save bar names the goal")
            ready.eventSink(NewGoalEvent.Save)
            navigator.awaitPop()
            val goal = repos.goals.goals(fixture.did.value).single()
            assertEquals(Visibility.SELF, goal.visibility)
            assertEquals(GoalEvery.WEEK, goal.record.every)
            assertEquals(40_000, goal.record.targets?.single()?.value)
            assertNull(goal.record.sayWhenMet, "Say when it's met is off unless switched on")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun sayWhenMetSwitchedOnIsSaved() = runTest {
        val navigator = FakeNavigator(NewGoalScreen())
        test(navigator = navigator) { repos ->
            val form = awaitUntil { it.content.hasLoaded }
            assertFalse(form.sayWhenMet)
            form.target.setTextAndPlaceCursorAtEnd("40")
            form.eventSink(NewGoalEvent.SayWhenMetChanged(on = true))
            awaitUntil { it.sayWhenMet && it.draft != null }.eventSink(NewGoalEvent.Save)
            navigator.awaitPop()
            assertEquals(true, repos.goals.goals(fixture.did.value).single().record.sayWhenMet)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aDoubleTappedAddGoalSavesOnce() = runTest {
        val navigator = FakeNavigator(NewGoalScreen())
        test(navigator = navigator) { repos ->
            val form = awaitUntil { it.content.hasLoaded }
            form.target.setTextAndPlaceCursorAtEnd("40")
            val ready = awaitUntil { it.draft != null }
            ready.eventSink(NewGoalEvent.Save)
            ready.eventSink(NewGoalEvent.Save)
            navigator.awaitPop()
            testScheduler.advanceUntilIdle()
            navigator.expectNoEvents()
            assertEquals(1, repos.goals.goals(fixture.did.value).size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun addingWithAFieldMissingSaysSoAndStays() = runTest {
        val navigator = FakeNavigator(NewGoalScreen())
        test(navigator = navigator) { repos ->
            awaitUntil { it.content.hasLoaded }.eventSink(NewGoalEvent.Save)
            assertTrue(awaitUntil { it.incomplete }.incomplete)
            navigator.expectNoEvents()
            assertTrue(repos.goals.goals(fixture.did.value).isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theTargetIsComparedWithTheLastPeriods() = runTest {
        fixture.goalHistoryPreview = listOf(31_000, 44_000, 38_000, 41_000)
        test { _ ->
            awaitUntil { it.content.hasLoaded }.target.setTextAndPlaceCursorAtEnd("40")
            val compared = awaitUntil { it.historyLine != null }
            assertEquals(listOf(31_000, 44_000, 38_000, 41_000), compared.history)
            compared.eventSink(NewGoalEvent.KindChosen(GoalKind.EVENT))
            assertTrue(awaitUntil { it.kind == GoalKind.EVENT }.history.isEmpty(), "an event compares nothing")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun cancellingAfterTypingAsksFirst() = runTest {
        val navigator = FakeNavigator(NewGoalScreen())
        test(navigator = navigator) { _ ->
            val form = awaitUntil { it.content.hasLoaded }
            assertFalse(form.edited)
            form.target.setTextAndPlaceCursorAtEnd("40")
            awaitUntil { it.edited }.eventSink(NewGoalEvent.Back)
            assertNotNull(awaitUntil { it.confirmDiscard })
            navigator.expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
