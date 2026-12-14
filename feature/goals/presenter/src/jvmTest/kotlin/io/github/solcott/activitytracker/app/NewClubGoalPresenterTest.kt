package io.github.solcott.activitytracker.app

import app.cash.turbine.ReceiveTurbine
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.goals.NewClubGoalEvent
import io.github.solcott.activitytracker.app.goals.NewClubGoalPresenter
import io.github.solcott.activitytracker.app.goals.NewClubGoalScreen
import io.github.solcott.activitytracker.app.goals.NewClubGoalState
import io.github.solcott.activitytracker.app.goals.NewClubGoalTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.goals.HeldClubGoalForm
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubGoalMeasure
import io.github.solcott.activitytracker.lexicon.app.ClubGoalStatus
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.ClubStatsTotal
import io.github.solcott.activitytracker.lexicon.app.GetClubSpanTotals
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.github.solcott.uistate.hasLoaded
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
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
            // Held until seen: the fake host serves no OAuth, so an ungated start fails at once and "signing in" can come and go between
            // two frames.
            val host = CompletableDeferred<Unit>().also { fixture.gate = it }
            asked.eventSink(NewClubGoalEvent.SignInAsClub)
            awaitUntil { it.signingIn }
            host.complete(Unit)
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
    fun theFormSaysWhatTheClubDidInTheTwoSpansBeforeAndFollowsTheMeasure() = runTest {
        val spans = spanTotals(recentKm = 8_240, earlierKm = 9_105)
        fixture.clubSpanTotals = spans
        test(NewClubGoalScreen(club)) {
            val state = awaitUntil { it.content.hasLoaded }
            assertNull(state.recentLine, "no line before there's a span")
            state.eventSink(NewClubGoalEvent.SportChosen(ClubStatSport.RIDE))
            state.eventSink(NewClubGoalEvent.StartChanged(LocalDate(2026, 12, 1)))
            state.eventSink(NewClubGoalEvent.EndChanged(LocalDate(2026, 12, 31)))
            val shown = awaitUntil { it.recentLine != null }
            assertEquals(spans, shown.recentSpans)
            assertEquals(NewClubGoalTexts.recentSpans(spans, ClubGoalMeasure.DISTANCE, ClubStatSport.RIDE, shown.units), shown.recentLine)
            assertEquals(listOf("${ClubStatSport.RIDE} 2026-12-01 2026-12-31"), fixture.clubSpanRequests.toList())

            // Another measure reads the same answer, asking nothing more.
            shown.eventSink(NewClubGoalEvent.MeasureChosen(ClubGoalMeasure.COUNT))
            val counted = awaitUntil { it.measure == ClubGoalMeasure.COUNT }
            assertEquals(NewClubGoalTexts.recentSpans(spans, ClubGoalMeasure.COUNT, ClubStatSport.RIDE, counted.units), counted.recentLine)
            assertEquals(1, fixture.clubSpanRequests.size)

            // A span that runs backwards hides it.
            counted.eventSink(NewClubGoalEvent.EndChanged(LocalDate(2026, 11, 30)))
            awaitUntil { it.end == LocalDate(2026, 11, 30) && it.recentLine == null }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedAnswerShowsNoLine() = runTest {
        fixture.clubSpanTotals = spanTotals(recentKm = 120, earlierKm = 98)
        test(NewClubGoalScreen(club)) {
            val state = awaitUntil { it.content.hasLoaded }
            state.eventSink(NewClubGoalEvent.StartChanged(LocalDate(2026, 12, 1)))
            state.eventSink(NewClubGoalEvent.EndChanged(LocalDate(2026, 12, 31)))
            val shown = awaitUntil { it.recentLine != null }
            assertEquals("- 2026-12-01 2026-12-31", fixture.clubSpanRequests.single(), "every club sport asks with no sport")
            // The AppView refuses the next span: the line goes rather than showing the old span's figures.
            fixture.clubSpanTotals = null
            shown.eventSink(NewClubGoalEvent.SportChosen(ClubStatSport.RUN))
            awaitUntil { it.sport == ClubStatSport.RUN && it.recentSpans == null && fixture.clubSpanRequests.size == 2 }
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun spanTotals(recentKm: Long, earlierKm: Long) =
        GetClubSpanTotals.Output(31, recent = totalOf(recentKm, count = 40), earlier = totalOf(earlierKm, count = 44))

    private fun totalOf(km: Long, count: Int) =
        ClubStatsTotal(km * 1000, movingTime = km * 120, elevationGain = km * 10, count = count, members = 12)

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
