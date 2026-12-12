package io.github.solcott.activitytracker.app

import app.cash.turbine.ReceiveTurbine
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.goals.ClubGoalAction
import io.github.solcott.activitytracker.app.goals.ClubGoalEvent
import io.github.solcott.activitytracker.app.goals.ClubGoalPresenter
import io.github.solcott.activitytracker.app.goals.ClubGoalScreen
import io.github.solcott.activitytracker.app.goals.ClubGoalState
import io.github.solcott.activitytracker.app.goals.NewClubGoalScreen
import io.github.solcott.activitytracker.lexicon.app.ClubGoalViewerState
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.hasLoaded
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class ClubGoalPresenterTest {
    private val fixture = SessionTestFixture()

    private suspend fun test(
        screen: ClubGoalScreen,
        navigator: FakeNavigator = FakeNavigator(screen),
        block: suspend ReceiveTurbine<ClubGoalState>.(SessionTestFixture.Repos) -> Unit,
    ) {
        val repos = fixture.repos()
        presenterTestOf(
            { ClubGoalPresenter(screen, navigator, repos.clubGoals, repos.goals, repos.clubPrefs, repos.units) },
            block = { block(repos) },
        )
    }

    @Test
    fun aMemberWhoHasNotJoinedIsOfferedJoinAndJoiningQueuesTheirGoal() = runTest {
        fixture.inAClub = true
        val goal = TestClubGoals.goal()
        fixture.servedClubGoals += goal
        test(ClubGoalScreen(goal.uri.value)) { repos ->
            val state = awaitUntil { it.content.hasLoaded }
            val page = state.content.data!!
            val before = repos.goals.changes.value
            assertTrue(state.isMember(page))
            assertTrue(state.offersJoin(page))
            assertEquals(emptyList(), state.actions(page))
            state.eventSink(ClubGoalEvent.Join)
            repos.goals.changes.first { it > before }
            assertEquals(GoalKind.CLUB, repos.goals.goals(fixture.did.value).single().record.kind)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aNonMemberIsOfferedNothing() = runTest {
        val goal = TestClubGoals.goal().copy(viewer = null)
        fixture.servedClubGoals += goal
        test(ClubGoalScreen(goal.uri.value)) { _ ->
            val state = awaitUntil { it.content.hasLoaded }
            val page = state.content.data!!
            assertFalse(state.isMember(page))
            assertFalse(state.offersJoin(page))
            assertEquals(emptyList(), state.actions(page))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anOwnerChangesTheGoalAndIsAskedBeforeDeleting() = runTest {
        val goal = TestClubGoals.goal().copy(viewer = ClubGoalViewerState(listed = true, canManage = true))
        fixture.servedClubGoals += goal
        val navigator = FakeNavigator(ClubGoalScreen(goal.uri.value))
        test(ClubGoalScreen(goal.uri.value), navigator) { _ ->
            val state = awaitUntil { it.content.hasLoaded }
            assertEquals(listOf(ClubGoalAction.Change, ClubGoalAction.End, ClubGoalAction.Delete), state.actions(state.content.data!!))
            state.eventSink(ClubGoalEvent.Change)
            assertEquals(NewClubGoalScreen(goal.club.did.value, goal.uri.value), navigator.awaitNextScreen())
            state.eventSink(ClubGoalEvent.Delete)
            val asking = awaitUntil { it.confirmingDelete }
            asking.eventSink(ClubGoalEvent.ConfirmDelete(confirmed = false))
            awaitUntil { !it.confirmingDelete }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aGoalThatFailsToLoadSaysSo() = runTest {
        test(ClubGoalScreen("at://did:plc:lonepeak/app.activitytracker.club.goal/3kgone")) { _ ->
            val state = awaitUntil { it.content.status is LoadStatus.Failed }
            assertEquals(null, state.content.data)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
