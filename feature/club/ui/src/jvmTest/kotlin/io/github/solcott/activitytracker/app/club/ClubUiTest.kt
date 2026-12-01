package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
