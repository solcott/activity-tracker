package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** Club search, as the Clubs tab's Discover view and the search page draw it (clubs/club-search). */
@OptIn(ExperimentalTestApi::class)
class ClubDiscoverUiTest {
    private fun show(content: @Composable () -> Unit, checks: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { AppPreview { content() } }
        checks()
    }

    @Test
    fun nearMeHeadsTheResultsNearYouAndEachSaysHowFarAndHowToJoin() {
        val events = mutableListOf<ClubDiscoverEvent>()
        val state = ClubDiscoverSamples.variants.getValue("nearMe").copy(eventSink = { events += it })
        show({ ClubDiscoverUi(state) }) {
            onNodeWithText("Near me").assertExists()
            onNodeWithText("Near you (3)").assertExists()
            onNodeWithContentDescription("Sandy Trail Runners, Run\u00A0· 3.2\u00A0km\u00A0· 54 members\u00A0· Ask to join").assertExists()
            onNodeWithContentDescription("Millcreek Nordic", substring = true).assertExists()
            onNodeWithContentDescription("Invite only", substring = true).assertExists()
            onNodeWithText("Ride").performClick()
            onNodeWithContentDescription("Alta Skinners", substring = true).performClick()
            onNodeWithText("Create club").performScrollTo().performClick()
        }
        assertEquals(
            listOf(ClubDiscoverEvent.SportChosen("ride"), ClubDiscoverEvent.Open("did:plc:alta"), ClubDiscoverEvent.Create),
            events,
        )
    }

    @Test
    fun aQueryHeadsTheResultsClubsWithNoDistance() =
        show({ ClubDiscoverUi(ClubDiscoverSamples.all.getValue("loaded")) }) {
            onNodeWithText("Clubs (4)").assertExists()
            onNodeWithContentDescription("Lone Peak Riders, Ride, Run\u00A0· 37 members\u00A0· Ask to join").assertExists()
        }

    @Test
    fun nothingSearchedSaysWhatItSearchesAndCreateHidesForASessionToSignInAgain() =
        show({ ClubDiscoverUi(ClubDiscoverSamples.variants.getValue("blank").copy(canCreate = false)) }) {
            onNodeWithText("Search public clubs by name", substring = true).assertExists()
            onNodeWithText("Create club").assertDoesNotExist()
        }
}
