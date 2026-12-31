package io.github.solcott.activitytracker.app

import app.cash.turbine.ReceiveTurbine
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.goals.GoalCardKind
import io.github.solcott.activitytracker.app.goals.GoalDetailScreen
import io.github.solcott.activitytracker.app.goals.GoalPausesScreen
import io.github.solcott.activitytracker.app.goals.GoalTexts
import io.github.solcott.activitytracker.app.goals.GoalsEvent
import io.github.solcott.activitytracker.app.goals.GoalsPresenter
import io.github.solcott.activitytracker.app.goals.GoalsScreen
import io.github.solcott.activitytracker.app.goals.GoalsState
import io.github.solcott.activitytracker.app.goals.NewGoalScreen
import io.github.solcott.activitytracker.app.goals.isSkipped
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubGoalStatus
import io.github.solcott.activitytracker.lexicon.app.ClubGoalViewerState
import io.github.solcott.activitytracker.lexicon.app.GetGoal
import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.uistate.hasLoaded
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** The Goals page (goals/goals-page): its cards, whose page it is, and a skip laid over it at once. */
class GoalsPresenterTest {
    private val fixture = SessionTestFixture()

    private suspend fun test(
        screen: GoalsScreen,
        navigator: FakeNavigator = FakeNavigator(screen),
        block: suspend ReceiveTurbine<GoalsState>.() -> Unit,
    ) {
        val repos = fixture.repos()
        presenterTestOf({ GoalsPresenter(screen, navigator, repos.goals, repos.units, repos.clubPrefs, repos.clubGoals) }, block = block)
    }

    @Test
    fun theAthletesOwnPageLeadsWithThisWeekThenACardPerKind() = runTest {
        fixture.servedGoals += listOf(TestGoals.weekly(), TestGoals.monthly())
        test(GoalsScreen(fixture.did.value)) {
            val state = awaitUntil { it.content.hasLoaded }
            val page = state.content.data!!
            assertTrue(state.isOwn)
            assertTrue(state.offersNew)
            assertEquals(listOf(TestGoals.weekly().uri), page.week?.goals?.map { it.uri })
            assertEquals(listOf(GoalCardKind.Volume), page.cards.map { it.kind })
            assertTrue(state.offersPauseSeveral(page))
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Only This week's chart reads a goal; a longer goal is its panel, charted on its own page. */
    @Test
    fun noLongerGoalsRunningTotalIsRead() = runTest {
        val weekly = TestGoals.weekly()
        fixture.servedGoals += listOf(weekly, TestGoals.monthly())
        // A period to show, so the test can wait for the chart's own read.
        fixture.goalHistories[weekly.uri.value] = GetGoal.Output(weekly, periods = listOf(weekly.current!!))
        test(GoalsScreen(fixture.did.value)) {
            awaitUntil { it.content.data?.week?.recent?.isNotEmpty() == true }
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(setOf(TestGoals.weekly().uri.value), fixture.goalReads.toSet())
    }

    @Test
    fun anotherAthletesPageOffersNoChanges() = runTest {
        fixture.servedGoals += TestGoals.weekly(owner = "did:plc:bob")
        test(GoalsScreen("did:plc:bob")) {
            val state = awaitUntil { it.content.hasLoaded }
            assertFalse(state.isOwn)
            assertFalse(state.offersNew)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun withNoGoalsThePageIsEmptyAndOffersEachKind() = runTest {
        val navigator = FakeNavigator(GoalsScreen(fixture.did.value))
        test(GoalsScreen(fixture.did.value), navigator) {
            val state = awaitUntil { it.content.hasLoaded }
            assertTrue(state.content.data!!.isEmpty)
            state.eventSink(GoalsEvent.New(GoalKind.SESSIONS))
            assertEquals(NewGoalScreen(kind = GoalKind.SESSIONS), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anEmptyPageOffersTheClubsGoalsAndJoiningPutsOneInTheClubCard() = runTest {
        fixture.inAClub = true
        fixture.servedClubGoals += TestClubGoals.goal()
        test(GoalsScreen(fixture.did.value)) {
            val state = awaitUntil { it.content.data?.fromClubs?.isNotEmpty() == true }
            val offered = state.content.data!!.fromClubs.single()
            assertEquals(AtUri.of(Did("did:plc:lonepeak"), Nsid.CLUB_GOAL, "3kclubdec"), offered.uri)
            state.eventSink(GoalsEvent.JoinClubGoal(offered.uri.value))
            val joined = awaitUntil { s -> s.content.data?.cards?.any { it.kind == GoalCardKind.Club } == true }
            assertEquals("10,000 km in December", joined.content.data!!.cards.single().goals.single().record.name)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aClubGoalAlreadyJoinedIsNotOffered() = runTest {
        fixture.inAClub = true
        fixture.servedClubGoals +=
            TestClubGoals.goal().let { it.copy(viewer = ClubGoalViewerState(listed = true, joinedGoal = TestGoals.weekly().uri)) }
        fixture.servedClubGoals += TestClubGoals.goal(rkey = "3kover", status = ClubGoalStatus.MET)
        test(GoalsScreen(fixture.did.value)) {
            val state = awaitUntil { it.content.hasLoaded }
            testScheduler.runCurrent()
            assertTrue(state.content.data!!.isEmpty)
            // The clubs' goals are read after the page: no state that follows offers one.
            val later = cancelAndConsumeRemainingEvents().filterIsInstance<app.cash.turbine.Event.Item<GoalsState>>().map { it.value }
            assertTrue((listOf(state) + later).all { it.content.data?.fromClubs.isNullOrEmpty() })
        }
    }

    /** goals/club-goals: while the athlete left every club's stats, the page knows, so List me isn't offered beside a club goal's note. */
    @Test
    fun theAthletesOwnPageKnowsTheyLeftEveryClubsStats() = runTest {
        fixture.clubPrefs = """{"${'$'}type":"${Nsid.ACTOR_CLUB_PREFS}","updatedAt":"2026-12-03T12:00:00Z","statsHidden":true}"""
        fixture.servedGoals += TestGoals.weekly()
        test(GoalsScreen(fixture.did.value)) {
            awaitUntil { it.content.hasLoaded && it.statsHiddenEverywhere }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun skippingThisWeekShowsAtOnceAndUndoBringsItBack() = runTest {
        fixture.servedGoals += TestGoals.weekly()
        test(GoalsScreen(fixture.did.value)) {
            val state = awaitUntil { it.content.hasLoaded }
            state.eventSink(GoalsEvent.Skip(TestGoals.weekly().uri.value))
            val skipped = awaitUntil { it.content.data?.week?.goals?.single()?.isSkipped == true }
            assertEquals(
                GoalTexts.skipped(GoalEvery.WEEK),
                skipped.weekSentence(skipped.content.data!!.week!!),
                "a skipped goal is left out of the sentence, which says it's skipped",
            )
            skipped.eventSink(GoalsEvent.Skip(TestGoals.weekly().uri.value, undo = true))
            awaitUntil { it.content.data?.week?.goals?.single()?.isSkipped == false }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aGoalOpensItsPageAndTheMenuOpensPauseGoals() = runTest {
        fixture.servedGoals += TestGoals.weekly()
        val navigator = FakeNavigator(GoalsScreen(fixture.did.value))
        test(GoalsScreen(fixture.did.value), navigator) {
            val state = awaitUntil { it.content.hasLoaded }
            state.eventSink(GoalsEvent.Open(TestGoals.weekly().uri.value))
            assertEquals(GoalDetailScreen(TestGoals.weekly().uri.value), navigator.awaitNextScreen())
            state.eventSink(GoalsEvent.PauseSeveral)
            assertEquals(GoalPausesScreen, navigator.awaitNextScreen())
            // The run that met a goal opens itself, not the goal (goals/goal-met-marks).
            state.eventSink(GoalsEvent.OpenActivity("at://did:plc:alice/app.activitytracker.feed.activity/3krun"))
            assertEquals(ActivityDetailScreen("at://did:plc:alice/app.activitytracker.feed.activity/3krun"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
