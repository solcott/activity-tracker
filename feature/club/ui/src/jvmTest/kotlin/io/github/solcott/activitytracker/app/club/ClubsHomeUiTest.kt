package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import com.slack.circuit.subcircuit.SubCircuitUiState
import com.slack.circuit.subcircuit.SubScreen
import com.slack.circuit.subcircuit.SubUi
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.preview.PreviewSubUis
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Clubs tab (clubs/club-page, redesign-clubs-home): its two views, the invite row and the club rows. */
@OptIn(ExperimentalTestApi::class)
class ClubsHomeUiTest {
    /** Discover drawn by its real UI, with Near me's results ranked. */
    private object Discover : PreviewSubUis {
        override fun ui(screen: SubScreen<*>): SubUi<*>? =
            (screen as? ClubDiscoverSubScreen)?.let { SubUi<ClubDiscoverState> { state, modifier -> ClubDiscoverUi(state, modifier) } }

        override fun defaultState(screen: SubScreen<*>): SubCircuitUiState? =
            (screen as? ClubDiscoverSubScreen)?.let { ClubDiscoverSamples.variants.getValue("nearMe") }
    }

    private fun show(content: @Composable () -> Unit, checks: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { AppPreview(subUis = Discover) { content() } }
        checks()
    }

    private val loaded = ClubsHomeSamples.all.getValue(SampleKind.LOADED)

    @Test
    fun yourClubsListsEachClubAsOneElementWithItsRoleThenRequestsMarkedPending() {
        val events = mutableListOf<ClubsHomeEvent>()
        show({ ClubsHomeUi(loaded.copy(eventSink = { events += it })) }) {
            onNodeWithText("Your clubs (4)").assertExists()
            onNodeWithContentDescription("Lone Peak Riders, Owner, Draper, Utah\u00A0· 37 members").performClick()
            onNodeWithContentDescription("Wasatch Nordic, Admin, Park City, Utah\u00A0· 1 member").assertExists()
            onNodeWithContentDescription("Cottonwood Climbers, Pending, Waiting for approval").performScrollTo().assertExists()
        }
        assertEquals(ClubsHomeEvent.Open("did:plc:lonepeak"), events.last())
    }

    @Test
    fun oneInviteLeadsInItsRowAndOpensTheInbox() {
        val events = mutableListOf<ClubsHomeEvent>()
        show({ ClubsHomeUi(loaded.copy(eventSink = { events += it })) }) {
            onNodeWithContentDescription("Invite from Sandy Trail Runners, View").performClick()
            // The row is not a selected choice, which would tell a screen reader it's chosen.
            onAllNodes(isSelected()).assertCountEquals(1)
        }
        assertEquals(ClubsHomeEvent.OpenInvites, events.last())
    }

    @Test
    fun comingUpShowsAboveYourClubsAndOpensAnEvent() {
        val events = mutableListOf<ClubsHomeEvent>()
        val state = ClubsHomeSamples.variants.getValue("comingUp")
        show({ ClubsHomeUi(state.copy(eventSink = { events += it })) }) {
            onNodeWithText("Coming up").assertExists()
            onNodeWithText(state.comingUp.first().event.name).performClick()
        }
        assertEquals(ClubsHomeEvent.OpenEvent(state.comingUp.first().event.uri.value), events.last())
    }

    @Test fun comingUpIsAbsentWithNothingComing() = show({ ClubsHomeUi(loaded) }) { onNodeWithText("Coming up").assertDoesNotExist() }

    @Test
    fun severalInvitesSayHowMany() =
        show({ ClubsHomeUi(ClubsHomeSamples.variants.getValue("threeInvites")) }) {
            onNodeWithContentDescription("3 club invites, View").assertExists()
        }

    @Test
    fun theBarSearchesAndCreatesAndTheControlSwitchesViews() {
        val events = mutableListOf<ClubsHomeEvent>()
        show({ ClubsHomeUi(loaded.copy(eventSink = { events += it })) }) {
            onNodeWithContentDescription("Search clubs").performClick()
            onNodeWithText("Discover").performClick()
            onNodeWithContentDescription("Create club").performClick()
        }
        assertEquals(
            listOf(ClubsHomeEvent.Search, ClubsHomeEvent.ViewChosen(ClubsView.Discover), ClubsHomeEvent.Create),
            events,
        )
    }

    @Test
    fun aNewAthleteSeesWhatClubsAreOnEitherView() {
        show({ ClubsHomeUi(ClubsHomeSamples.variants.getValue("newOnYours")) }) {
            onNodeWithText("You aren't in one yet", substring = true).assertExists()
            onNodeWithContentDescription("Create club").assertExists()
        }
        show({ ClubsHomeUi(ClubsHomeSamples.all.getValue(SampleKind.EMPTY)) }) {
            onNodeWithText("You aren't in one yet", substring = true).assertExists()
            onNodeWithText("Near you (3)").performScrollTo().assertExists()
        }
    }

    @Test
    fun discoverDrawsClubSearchInTheTab() =
        // A preview's sub-screen answers its own sample sink, so the outer events are the presenter test's to check.
        show({ ClubsHomeUi(ClubsHomeSamples.variants.getValue("discover")) }) {
            onNodeWithText("Near you (3)").performScrollTo().assertExists()
            onNodeWithContentDescription("Sandy Trail Runners", substring = true).performScrollTo().assertExists()
        }
}
