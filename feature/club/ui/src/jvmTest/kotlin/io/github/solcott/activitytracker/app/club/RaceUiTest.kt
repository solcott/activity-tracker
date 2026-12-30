package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.OwnPlaceBarTag
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.app.RaceState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone

/** A race's page, its card in a list, its board and Edit event's Race card (clubs/race-events, segments/race-boards). */
@OptIn(ExperimentalTestApi::class)
class RaceUiTest {
    private fun show(content: @Composable () -> Unit, checks: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { AppPreview(use24Hour = false, timeZone = TimeZone.of("America/Denver")) { content() } }
        checks()
    }

    private fun ComposeUiTest.scrollTo(text: String) {
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText(text, substring = true))
    }

    @Test
    fun upcomingTheBandSaysWhenItStartsAndTheWindowAndResultsWaitForIt() {
        show({ ClubEventUi(RaceSamples.page.getValue("upcoming")) }) {
            onNodeWithText("Starts in 3 days").assertExists()
            // When the course is open, its day left to the event's date line right above.
            onNodeWithText("Course open 7:00 AM – 2:00 PM", substring = true).assertExists()
            onNodeWithText("Race").assertExists()
            scrollTo("Ghost Falls")
            onNodeWithText("Ghost Falls").assertExists()
            scrollTo("Results open when the race starts")
            onNodeWithText("Results open when the race starts").assertExists()
        }
    }

    @Test
    fun liveTheBandCountsDownAndSaysHowManyAreListed() {
        show({ ClubEventUi(RaceSamples.page.getValue("live")) }) {
            onNodeWithText("Live · 3 h 12 min left").assertExists()
            onNodeWithText("2 racers listed").assertExists()
        }
    }

    @Test
    fun afterTheRaceTheResultsCardShowsTheFirstThreeAndTheViewersTwelfthPlace() {
        val sent = mutableListOf<ClubEventEvent>()
        show({ ClubEventUi(RaceSamples.page.getValue("results").copy(eventSink = { sent += it })) }) {
            onAllNodesWithText("Results").onFirst().assertExists()
            scrollTo("All results")
            onNodeWithText("12").assertExists()
            onNodeWithText("You").assertExists()
            onNodeWithText("Bob", substring = true).assertExists()
            onNodeWithText("All results").performClick()
        }
        assertTrue(ClubEventEvent.OpenRaceBoard in sent)
    }

    @Test
    fun aMemberTurnsOnShowMeUnderTheBar() {
        val sent = mutableListOf<ClubEventEvent>()
        show({ ClubEventUi(RaceSamples.page.getValue("upcoming").copy(eventSink = { sent += it })) }) {
            onNode(isToggleable() and hasText("Show me on this race's results", substring = true), useUnmergedTree = false)
                .assertIsOff()
                .performClick()
        }
        assertEquals(listOf<ClubEventEvent>(ClubEventEvent.ShowOnResults(true)), sent.filterIsInstance<ClubEventEvent.ShowOnResults>())
        show({ ClubEventUi(RaceSamples.page.getValue("results")) }) {
            onNode(isToggleable() and hasText("Show me on this race's results", substring = true)).assertIsOn()
        }
    }

    @Test
    fun aCancelledRaceOrANonMemberIsOfferedNoSwitch() {
        show({ ClubEventUi(RaceSamples.page.getValue("cancelled")) }) {
            onAllNodesWithText("Cancelled").onFirst().assertExists()
            onNodeWithText("Show me on this race's results").assertDoesNotExist()
        }
        show({ ClubEventUi(RaceSamples.page.getValue("nonMember")) }) {
            onNodeWithTag(RaceBandTag).assertExists()
            onNodeWithText("Show me on this race's results").assertDoesNotExist()
        }
    }

    @Test
    fun aLiveRacesCardShowsRaceAndLive() {
        show({ ClubUi(ClubEventSamples.variants.getValue("race")) }) {
            onNodeWithText("Race").assertExists()
            onNodeWithText("Live").assertExists()
        }
        assertEquals(RaceState.LIVE, RaceSamples.liveCard.race?.state)
    }

    @Test
    fun aLiveRaceOnComingUpShowsRaceAndLive() {
        val home = ClubsHomeSamples.variants.getValue("comingUp")
        val first = home.comingUp.first()
        val state = home.copy(comingUp = (listOf(first.copy(event = RaceSamples.liveCard)) + home.comingUp.drop(1)).toImmutableList())
        show({ ClubsHomeUi(state) }) {
            onNodeWithText("Race").assertExists()
            onNodeWithText("Live").assertExists()
        }
    }

    @Test
    fun theBoardPinsTheViewersPlaceWithItsGapAndSaysWhoIsListed() {
        show({ RaceBoardUi(RaceSamples.board.getValue(SampleKind.LOADED)) }) {
            onNodeWithTag(OwnPlaceBarTag).assertExists()
            onNodeWithText("+16:12").assertExists()
            scrollTo("Only racers who chose")
            onNodeWithText("Only racers who chose to be shown are listed", substring = true).assertExists()
        }
    }

    @Test
    fun aRacerNotShownYetIsOfferedShowMe() {
        val sent = mutableListOf<RaceBoardEvent>()
        show({ RaceBoardUi(RaceSamples.boardVariants.getValue("notShown").copy(eventSink = { sent += it })) }) {
            onNodeWithText("You're not on the results").assertExists()
            onNodeWithText("You finished in 1:58:30. Only racers who choose to be shown are listed.").assertExists()
            onNodeWithText("Show me").performClick()
        }
        assertTrue(RaceBoardEvent.ShowMe in sent)
    }

    /** segments/race-boards: a racer whose start was changed is told why, with nothing to press. */
    @Test
    fun aRacerWhoMovedTheirRideIsToldItDoesNotCount() {
        show({ RaceBoardUi(RaceSamples.boardVariants.getValue("moved")) }) {
            onNodeWithText("Your finish isn't on the results").assertExists()
            onNodeWithText("Show me").assertDoesNotExist()
        }
    }

    @Test
    fun theBoardsChipsNameTheirChoices() {
        show({ RaceBoardUi(RaceSamples.boardVariants.getValue("filtered")) }) {
            onNodeWithText("Ride").assertExists()
            onNodeWithText("45", substring = true).assertExists()
        }
    }

    @Test
    fun editEventsRaceCardListsTheCourseAndTheWindow() {
        val sent = mutableListOf<ClubEventEditEvent>()
        show({ ClubEventEditUi(RaceSamples.edit.getValue("race").copy(eventSink = { sent += it })) }) {
            scrollTo("This is a race")
            onNode(isToggleable() and hasText("This is a race", substring = true)).assertIsOn()
            onNodeWithText("4 segments").assertExists()
            // Clear of the save bar, then opened.
            // A window on one day names it once.
            scrollTo("Sat, May 16 · 7:00 AM – 2:00 PM")
            onNode(hasText("4 segments") and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
            waitForIdle()
            // The form is one column, so the opened strip's rows exist off screen too.
            onNodeWithText("Canyon Hollow").assertExists()
        }
        show({ ClubEventEditUi(RaceSamples.edit.getValue("raceOff").copy(eventSink = { sent += it })) }) {
            scrollTo("This is a race")
            // Under the save bar on a phone: the switch's own action, not a tap at its place.
            onNode(isToggleable() and hasText("This is a race", substring = true)).performSemanticsAction(SemanticsActions.OnClick)
            onNodeWithText("4 segments").assertDoesNotExist()
        }
        assertTrue(ClubEventEditEvent.RaceChanged(true) in sent)
    }

    @Test
    fun aClubThatIsntARaceOrganizerIsNotOfferedThisIsARace() {
        show({ ClubEventEditUi(ClubEventSamples.edit.getValue(SampleKind.LOADED)) }) {
            onNodeWithText("This is a race").assertDoesNotExist()
        }
    }

    @Test
    fun theRaceCardsCourseClosuresRowShowsTheGrantsStateAndOpensTheSheet() {
        val sent = mutableListOf<ClubEventEditEvent>()
        show({ ClubEventEditUi(CourseGrantSamples.all.getValue("grantApproved").copy(eventSink = { sent += it })) }) {
            scrollTo("Course closures")
            onNodeWithText("Approved").assertExists()
            onNode(hasText("Course closures") and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        }
        assertTrue(ClubEventEditEvent.OpenCourseGrant in sent)
        show({ ClubEventEditUi(CourseGrantSamples.all.getValue("grantChanged")) }) {
            scrollTo("Course closures")
            onNodeWithText("Changed · waiting").assertExists()
        }
    }

    @Test
    fun theSheetNamesWhoTheCourseCrossesTheGrantWindowAndTheRequest() {
        val sent = mutableListOf<ClubEventEditEvent>()
        show({ ClubEventEditUi(CourseGrantSamples.all.getValue("grantWaiting").copy(eventSink = { sent += it })) }) {
            onNodeWithText("Draper City").assertExists()
            onNodeWithText("Draper Trail Alliance").assertExists()
            onNodeWithText("Sat, May 16 · 7:00 AM – 8:00 PM").assertExists()
            onNodeWithText("Withdraw").performSemanticsAction(SemanticsActions.OnClick)
        }
        assertTrue(ClubEventEditEvent.CourseGrantAsked(false) in sent)
    }

    @Test
    fun notVerifiedTheSheetSaysToVerifyFirstAndOffersNoAsk() {
        show({ ClubEventEditUi(CourseGrantSamples.all.getValue("grantNotVerified")) }) {
            onAllNodesWithText("Verify your organization first").onFirst().assertExists()
            onNodeWithText("Ask to close the course").assertDoesNotExist()
        }
    }

    @Test
    fun aBoardThatCouldntBeReadIsSaidUnderResultsWithRetry() {
        val sent = mutableListOf<ClubEventEvent>()
        val state =
            RaceSamples.page
                .getValue("results")
                .copy(
                    raceBoard = null,
                    raceBoardError = UiError(UiError.Kind.LoadRaceBoard),
                    eventSink = { sent += it },
                )
        show({ ClubEventUi(state) }) {
            scrollTo("Retry")
            onNodeWithText("Retry").performClick()
        }
        assertTrue(ClubEventEvent.Retry in sent)
    }
}
