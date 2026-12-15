package io.github.solcott.activitytracker.app.detail

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Race card on the athlete's own activity (segments/race-boards, design 3B). */
@OptIn(ExperimentalTestApi::class)
class RaceCardsUiTest {
    private fun page(key: String, events: MutableList<ActivityDetailEvent>): ActivityDetailState {
        val page = ActivityDetailRaceSamples.variants.getValue(key).content.data!!
        return ActivityDetailState(ContentStates.loaded(page.copy(eventSink = { events += it })), eventSink = {})
    }

    // From the activity: "Corner Canyon Classic · Finished in 1:58:30" with the switch off.
    @Test
    fun theCardNamesTheRaceAndTimeAndItsSwitchChooses() = runComposeUiTest {
        val events = mutableListOf<ActivityDetailEvent>()
        val state = page("raceOff", events)
        val race = state.content.data!!.shownRaces.single()
        setContent { AppPreview { ActivityDetailUi(state) } }
        onAllNodes(hasScrollAction()).onFirst().performScrollToKey(RACES_KEY)
        onNodeWithText("Finished in 1:58:30", useUnmergedTree = true).assertExists()
        onNodeWithText("Show me on this race's results").assertIsOff().performClick()
        assertEquals(ActivityDetailEvent.ShowOnResults(race.event, shown = true), events.last())
        onNodeWithText("Corner Canyon Classic").performClick()
        assertEquals(ActivityDetailEvent.OpenRace(race.event), events.last())
    }

    @Test
    fun aSessionThatCantChooseIsAskedToSignInAgain() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(page("raceSignIn", mutableListOf())) } }
        onAllNodes(hasScrollAction()).onFirst().performScrollToKey(RACES_KEY)
        onNodeWithText("Show me on this race's results").assertIsNotEnabled()
    }

    // Another viewer: no Race card, whatever the page holds.
    @Test
    fun anotherViewerSeesNoRaceCard() = runComposeUiTest {
        val own = ActivityDetailRaceSamples.variants.getValue("raceOff").content.data!!
        val others = own.copy(isOwn = false, viewerDid = Fixed.BOB)
        setContent { AppPreview { ActivityDetailUi(ActivityDetailState(ContentStates.loaded(others), eventSink = {})) } }
        onNodeWithText("Show me on this race's results").assertDoesNotExist()
        onNodeWithText("Finished in 1:58:30", useUnmergedTree = true).assertDoesNotExist()
    }
}
