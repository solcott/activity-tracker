package io.github.solcott.activitytracker.app

import app.cash.turbine.ReceiveTurbine
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.goals.NewClubGoalEvent
import io.github.solcott.activitytracker.app.goals.NewClubGoalPresenter
import io.github.solcott.activitytracker.app.goals.NewClubGoalScreen
import io.github.solcott.activitytracker.app.goals.NewClubGoalState
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.goals.HeldClubGoalForm
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubGoalMeasure
import io.github.solcott.activitytracker.lexicon.app.ClubGoalStatus
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.github.solcott.uistate.hasLoaded
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class NewClubGoalPresenterTest {
    private val fixture = SessionTestFixture()
    private val club = "did:plc:lonepeak"

    private suspend fun test(
        screen: NewClubGoalScreen,
        navigator: FakeNavigator = FakeNavigator(screen),
        asClub: Boolean = true,
        before: suspend (SessionTestFixture.Repos) -> Unit = {},
        block: suspend ReceiveTurbine<NewClubGoalState>.() -> Unit,
    ) {
        val repos = fixture.repos()
        if (asClub) fixture.actAsClub()
        before(repos)
        presenterTestOf(
            { NewClubGoalPresenter(screen, navigator, repos.clubGoals, repos.clubs, repos.units, repos.clubSignIn) },
            block = block,
        )
    }

    @Test
    fun decembersDistanceIsWrittenAsTheClubInMeters() = runTest {
        val navigator = FakeNavigator(NewClubGoalScreen(club))
        test(NewClubGoalScreen(club), navigator) {
            val state = awaitUntil { it.content.hasLoaded }
            assertFalse(state.canSave && state.draft != null)
            state.name.setTextAndPlaceCursorAtEnd("10,000 km in December")
            state.target.setTextAndPlaceCursorAtEnd("10000")
            state.eventSink(NewClubGoalEvent.SportChosen(ClubStatSport.RIDE))
            state.eventSink(NewClubGoalEvent.StartChanged(LocalDate(2026, 12, 1)))
            state.eventSink(NewClubGoalEvent.EndChanged(LocalDate(2026, 12, 31)))
            val ready = awaitUntil { it.draft != null }
            assertEquals(ClubGoalMeasure.DISTANCE, ready.draft?.measure)
            assertEquals(10_000_000, ready.draft?.target)
            ready.eventSink(NewClubGoalEvent.Save)
            navigator.awaitPop()
            val write = fixture.clubSpaceWrites.single()
            assertEquals(Nsid.CLUB_GOAL, write.getValue("collection").jsonPrimitive.content)
            val record = write.getValue("record").jsonObject
            assertEquals("10000000", record.getValue("target").jsonPrimitive.content)
            assertEquals(ClubStatSport.RIDE, record.getValue("sport").jsonPrimitive.content)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun withNoSessionAsTheClubSavingOffersSignInAndWritesNothing() = runTest {
        val navigator = FakeNavigator(NewClubGoalScreen(club))
        test(NewClubGoalScreen(club), navigator, asClub = false) {
            val state = awaitUntil { it.content.hasLoaded }
            state.name.setTextAndPlaceCursorAtEnd("December miles")
            state.target.setTextAndPlaceCursorAtEnd("500")
            state.eventSink(NewClubGoalEvent.StartChanged(LocalDate(2026, 12, 1)))
            state.eventSink(NewClubGoalEvent.EndChanged(LocalDate(2026, 12, 31)))
            awaitUntil { it.draft != null }.eventSink(NewClubGoalEvent.Save)
            val asked = awaitUntil { it.needsClubSignIn }
            assertEquals(null, asked.error, "no session as the club is a sign-in to offer, not a failure")
            assertTrue(fixture.clubSpaceWrites.isEmpty())
            asked.eventSink(NewClubGoalEvent.SignInAsClub)
            awaitUntil { it.signingIn }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFormHeldForSigningInAsTheClubComesBackAsTyped() = runTest {
        val held =
            HeldClubGoalForm(
                Did(club),
                uri = null,
                name = "December miles",
                sport = ClubStatSport.RIDE,
                measure = ClubGoalMeasure.DISTANCE,
                target = "500",
                start = LocalDate(2026, 12, 1),
                end = LocalDate(2026, 12, 31),
            )
        test(NewClubGoalScreen(club), asClub = false, before = { it.clubGoals.holdForm(held) }) {
            val state = awaitUntil { it.name.text.toString() == "December miles" && it.needsClubSignIn }
            assertEquals("500", state.target.text.toString())
            assertEquals(ClubStatSport.RIDE, state.sport)
            assertEquals(LocalDate(2026, 12, 31), state.end)
            assertNotNull(state.draft)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aPublicClubsFormSaysAnyoneSignedInSeesTheGoal() = runTest {
        test(NewClubGoalScreen(club)) {
            val state = awaitUntil { it.content.hasLoaded && it.whoSees != null }
            assertEquals(AppText.named("club_goal_who_public"), state.whoSees)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anEndedGoalCannotBeChanged() = runTest {
        val goal = TestClubGoals.goal(status = ClubGoalStatus.MET)
        fixture.servedClubGoals += goal
        test(NewClubGoalScreen(club, goal.uri.value)) {
            val state = awaitUntil { it.content.hasLoaded && it.isEnded && it.draft != null }
            assertNotNull(state.draft)
            assertFalse(state.canSave)
            state.eventSink(NewClubGoalEvent.Save)
            testScheduler.runCurrent()
            assertTrue(fixture.clubSpaceWrites.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
