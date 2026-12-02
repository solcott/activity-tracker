package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.filter
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Clubs tab and a club's page (clubs/club-page). */
@OptIn(ExperimentalTestApi::class)
class ClubUiTest {
    private fun show(content: @Composable () -> Unit, checks: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { AppPreview { content() } }
        checks()
    }

    @Test
    fun theTabListsClubsWithTheirRoleAndOpensOne() {
        val events = mutableListOf<ClubsHomeEvent>()
        val state = ClubsHomeSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })
        show({ ClubsHomeUi(state) }) {
            onNodeWithText("Your clubs").assertExists()
            onNodeWithText("Owner").assertExists()
            onNodeWithText("37 members").assertExists()
            onNodeWithText("Ride, Run · Draper, Utah").assertExists()
            onNodeWithText("Lone Peak Riders").performClick()
        }
        assertEquals(ClubsHomeEvent.Open("did:plc:lonepeak"), events.last())
    }

    @Test
    fun theTabLeadsWithInvitesAndOffersSearchNearbyAndCreate() {
        val events = mutableListOf<ClubsHomeEvent>()
        val state = ClubsHomeSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })
        show({ ClubsHomeUi(state) }) {
            onNodeWithText("1 invite").performClick()
            onNodeWithText("Search clubs by name").performClick()
            onNodeWithText("Near you").performScrollTo().assertExists()
            onNodeWithText("Create club").performScrollTo().performClick()
        }
        assertEquals(listOf(ClubsHomeEvent.OpenInvites, ClubsHomeEvent.Search, ClubsHomeEvent.Create), events)
    }

    @Test
    fun searchOffersSportsAndNearMeAndSaysHowFar() {
        val events = mutableListOf<ClubSearchEvent>()
        val state = ClubSearchSamples.variants.getValue("nearMe").copy(eventSink = { events += it })
        show({ ClubSearchUi(state) }) {
            onNodeWithText("Near me").assertExists()
            onNodeWithText("3.20 km").assertExists()
            onNodeWithText("Ride").performClick()
        }
        assertEquals(ClubSearchEvent.SportChosen("ride"), events.last())
    }

    @Test
    fun anInviteSaysItsMessageAndExpiryAndIsAnswered() {
        val events = mutableListOf<ClubInvitesEvent>()
        val state = ClubInvitesSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })
        show({ ClubInvitesUi(state) }) {
            onNodeWithText("Come ride with us on Saturday.").assertExists()
            onNodeWithText("Expires", substring = true).assertExists()
            onAllNodesWithText("Accept")[0].performClick()
        }
        assertEquals(ClubInvitesEvent.Accept(ClubInvitesSamples.all.getValue(SampleKind.LOADED).invites.first().uri), events.last())
    }

    @Test
    fun createSummarisesEachStripAndWaitsForWhatItNeeds() {
        show({ CreateClubUi(CreateClubSamples.filled) }) {
            onNodeWithText("Ride, Run").assertExists()
            onNodeWithText("Draper, Utah").assertExists()
            onNodeWithText("Public · Approve requests · Members only").assertExists()
            onAllNodesWithText("Create club").filter(hasClickAction()).onFirst().assertIsEnabled()
        }
        show({ CreateClubUi(CreateClubSamples.all.getValue("blank")) }) {
            onNodeWithText("Pick at least one").assertExists()
            onAllNodesWithText("Create club").filter(hasClickAction()).onFirst().assertIsNotEnabled()
        }
    }

    @Test
    fun aWrongHandleOpensItsStripAndSaysWhy() =
        show({ CreateClubUi(CreateClubSamples.all.getValue("badHandle")) }) {
            onNodeWithText("Use 3 to 30 lowercase letters", substring = true).assertExists()
        }

    @Test
    fun withNoClubsTheTabSaysWhatTheyAre() =
        show({ ClubsHomeUi(ClubsHomeSamples.all.getValue(SampleKind.EMPTY)) }) {
            onNodeWithText("You aren't in one yet", substring = true).assertExists()
        }

    @Test
    fun aClubPageShowsHowToJoinAboutAndRules() =
        show({ ClubUi(ClubSamples.all.getValue(SampleKind.LOADED)) }) {
            onNodeWithText("Approve requests").assertExists()
            onNodeWithText("Dawn rides", substring = true).assertExists()
            onNodeWithText("1. No drop").assertExists()
        }

    @Test
    fun aLimitedClubSaysItsMembersArentShared() =
        show({ ClubUi(ClubSamples.variants.getValue("limited")) }) {
            onNodeWithText("doesn't share its members", substring = true).assertExists()
        }
}
