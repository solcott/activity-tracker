package io.github.solcott.activitytracker.app

import app.cash.turbine.ReceiveTurbine
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.goals.GoalDetailEvent
import io.github.solcott.activitytracker.app.goals.GoalDetailPresenter
import io.github.solcott.activitytracker.app.goals.GoalDetailScreen
import io.github.solcott.activitytracker.app.goals.GoalDetailState
import io.github.solcott.activitytracker.app.goals.GoalPauseChoice
import io.github.solcott.activitytracker.app.goals.NewGoalScreen
import io.github.solcott.activitytracker.app.goals.isSkipped
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetGoal
import io.github.solcott.activitytracker.lexicon.app.GoalHistorySummary
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.MarkSubject
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.uistate.hasLoaded
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** A goal's page (goals/goals-page): its history, and its owner's pause, skip, audience and end. */
class GoalDetailPresenterTest {
    private val fixture = SessionTestFixture()
    private val goal = TestGoals.weekly()
    private val screen = GoalDetailScreen(goal.uri.value)

    private suspend fun test(
        screen: GoalDetailScreen = this.screen,
        navigator: FakeNavigator = FakeNavigator(screen),
        block: suspend ReceiveTurbine<GoalDetailState>.(SessionTestFixture.Repos) -> Unit,
    ) {
        val repos = fixture.repos()
        presenterTestOf({ GoalDetailPresenter(screen, navigator, repos.goals, repos.units) }, block = { block(repos) })
    }

    @Test
    fun aRepeatingGoalShowsItsPeriodsOldestFirstWithTheirHeadline() = runTest {
        val newestFirst = listOf(goal.current!!, goal.current!!.copy(start = "2026-01-05", outcome = GoalOutcome.MET))
        fixture.goalHistories[goal.uri.value] =
            GetGoal.Output(
                goal,
                periods = newestFirst,
                summary = GoalHistorySummary(counted = 1, met = 1, skipped = 0, paused = 0, average = 40_000, best = 41_000),
            )
        fixture.servedGoals += goal
        test { _ ->
            val state = awaitUntil { it.content.hasLoaded }
            val history = state.content.data!!
            assertEquals(newestFirst.reversed(), history.periods)
            assertTrue(state.showsBars(history))
            assertTrue(state.offersChanges)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun skippingThisWeekFromThePauseListShowsAtOnce() = runTest {
        fixture.servedGoals += goal
        test { _ ->
            val state = awaitUntil { it.content.hasLoaded }
            state.eventSink(GoalDetailEvent.ChoosePause)
            awaitUntil { it.choosingPause }.eventSink(GoalDetailEvent.PauseChosen(GoalPauseChoice.Skip))
            val skipped = awaitUntil { it.content.data?.goal?.isSkipped == true && !it.choosingPause }
            assertEquals(GoalPauseChoice.Skip, skipped.pauseChoice(skipped.content.data!!))
            skipped.eventSink(GoalDetailEvent.PauseChosen(GoalPauseChoice.KeepCounting))
            awaitUntil { it.content.data?.goal?.isSkipped == false }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun pausingAndWideningAreLaidOverThePage() = runTest {
        fixture.servedGoals += goal
        test { _ ->
            awaitUntil { it.content.hasLoaded }.eventSink(GoalDetailEvent.PauseChosen(GoalPauseChoice.Pause))
            awaitUntil { it.content.data?.goal?.state == GoalState.PAUSED }
                .eventSink(GoalDetailEvent.VisibilityChosen(Visibility.FOLLOWERS))
            awaitUntil { it.content.data?.goal?.visibility == Visibility.FOLLOWERS }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun sayWhenMetSavesAtOnceAndShowsOnThePage() = runTest {
        fixture.servedGoals += goal
        test { _ ->
            val page = awaitUntil { it.content.hasLoaded }
            assertFalse(page.sayWhenMet(page.content.data!!))
            page.eventSink(GoalDetailEvent.SayWhenMetChanged(on = true))
            awaitUntil { it.content.data?.let(it::sayWhenMet) == true }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aMarksAttemptsAreChartedWithNoPauseOrSkip() = runTest {
        val mark = TestGoals.mark()
        fixture.servedGoals += mark
        test(screen = GoalDetailScreen(mark.uri.value)) { _ ->
            val page = awaitUntil { it.content.hasLoaded }
            val detail = page.content.data!!
            assertTrue(page.isMark(detail))
            assertFalse(page.offersPauseOrSkip(detail))
            assertTrue(page.offersSayWhenMet(detail))
            assertFalse(page.showsBar(detail))
            val chart = page.markChart(detail)!!
            assertEquals(3, chart.points.size)
            assertEquals(listOf(2), chart.dots.filter { it.filled }.map { it.index })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anFtpMarkOffersNoSwitch() = runTest {
        val ftp = TestGoals.mark(subject = MarkSubject.FTP, target = 230)
        fixture.servedGoals += ftp
        test(screen = GoalDetailScreen(ftp.uri.value)) { _ ->
            val page = awaitUntil { it.content.hasLoaded }
            assertFalse(page.offersSayWhenMet(page.content.data!!))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anotherViewerIsOfferedNoSwitch() = runTest {
        val bobs = goal.copy(uri = AtUri("at://did:plc:bob/${Nsid.GOAL_GOAL}/3kbob"))
        fixture.servedGoals += bobs
        test(screen = GoalDetailScreen(bobs.uri.value)) { _ ->
            assertFalse(awaitUntil { it.content.hasLoaded }.offersChanges, "the switch sits among the changes only the athlete is offered")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun endingAsksFirstThenLeaves() = runTest {
        fixture.servedGoals += goal
        val navigator = FakeNavigator(screen)
        test(navigator = navigator) { repos ->
            awaitUntil { it.content.hasLoaded }.eventSink(GoalDetailEvent.End)
            awaitUntil { it.confirmingEnd }.eventSink(GoalDetailEvent.ConfirmEnd)
            navigator.awaitPop()
            assertTrue(repos.goals.goals(fixture.did.value).none { it.uri == goal.uri }, "an ended goal leaves the list")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun changeTheGoalOpensItsForm() = runTest {
        fixture.servedGoals += goal
        val navigator = FakeNavigator(screen)
        test(navigator = navigator) { _ ->
            awaitUntil { it.content.hasLoaded }.eventSink(GoalDetailEvent.Edit)
            assertEquals(NewGoalScreen(uri = goal.uri.value), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun someoneElsesGoalOffersNoChanges() = runTest {
        val bobs = TestGoals.weekly(owner = "did:plc:bob")
        fixture.servedGoals += bobs
        test(GoalDetailScreen(bobs.uri.value)) { _ ->
            assertFalse(awaitUntil { it.content.hasLoaded }.offersChanges)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
