package io.github.solcott.activitytracker.app.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.data.segments.GroupChoice
import kotlin.test.Test
import kotlin.test.assertEquals

/** Settings' Segments & groups page: segment matching (segments/segment-track) and grouping (feed/group-activities). */
@OptIn(ExperimentalTestApi::class)
class SegmentsAndGroupsUiTest {
    @Test
    fun theLeaderboardChoiceShowsUnderMatchingWhileItsOn() = runComposeUiTest {
        val events = mutableListOf<SegmentsAndGroupsEvent>()
        setContent { AppPreview { SegmentsAndGroupsUi(SegmentsAndGroupsSamples.default.copy(eventSink = { events += it })) } }
        onNodeWithText("Show me on segment leaderboards").performClick()
        assertEquals(SegmentsAndGroupsEvent.LeaderboardsChanged(false), events.last())
    }

    @Test
    fun noLeaderboardChoiceWhileMatchingIsOff() = runComposeUiTest {
        setContent { AppPreview { SegmentsAndGroupsUi(SegmentsAndGroupsSamples.default.copy(segmentMatching = false)) } }
        onNodeWithText("Show me on segment leaderboards").assertDoesNotExist()
    }

    @Test
    fun pickingAGroupChoiceSendsIt() = runComposeUiTest {
        val events = mutableListOf<SegmentsAndGroupsEvent>()
        setContent { AppPreview { SegmentsAndGroupsUi(SegmentsAndGroupsSamples.default.copy(eventSink = { events += it })) } }
        onNodeWithText("Links your activities with others'", substring = true).performScrollTo().assertExists()
        onNodeWithText("Group activities").performScrollTo().performClick()
        onNodeWithText("With anyone who also chose to be grouped").performScrollTo().performClick()
        assertEquals(SegmentsAndGroupsEvent.GroupActivitiesChanged(GroupChoice.ANYONE), events.last())
    }

    @Test
    fun anOldSignInIsToldToSignInAgain() = runComposeUiTest {
        setContent { AppPreview { SegmentsAndGroupsUi(SegmentsAndGroupsSamples.default.copy(canUseGroups = false)) } }
        onNodeWithText("Sign in again to use group activities.").performScrollTo().assertExists()
        onNodeWithText("Group activities").performScrollTo().performClick()
        onNodeWithText("With anyone who also chose to be grouped").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun theSegmentsCardsOneMoreOpensEachSwitchsRest() = runComposeUiTest {
        setContent { AppPreview { SegmentsAndGroupsUi(SegmentsAndGroupsSamples.default) } }
        onNodeWithText("Turning this off deletes those copies.", substring = true).assertDoesNotExist()
        // One More for the Segments card and one for grouping's card (ui/card-pages).
        onAllNodesWithText("More").assertCountEquals(2)
        onAllNodesWithText("More")[0].performClick()
        onNodeWithText("Turning this off deletes those copies.", substring = true).assertExists()
        onNodeWithText("Never your birth date or weight", substring = true).assertExists()
    }

    @Test
    fun aGroupingChoiceNeverMadeSummarisesOff() = runComposeUiTest {
        setContent { AppPreview { SegmentsAndGroupsUi(SegmentsAndGroupsSamples.default.copy(groupActivities = GroupChoice.NEVER_ASKED)) } }
        onNodeWithText("Off").performScrollTo().assertExists()
    }

    @Test
    fun savingASwitchSaysSoInPlaceOfItsLine() = runComposeUiTest {
        setContent { AppPreview { SegmentsAndGroupsUi(SegmentsAndGroupsSamples.default.copy(savingBracketBoards = true)) } }
        onNodeWithText("Saving…").assertExists()
    }

    /** data/outbox: a change still waiting to upload says so at the top of the page. */
    @Test
    fun aChangeWaitingToUploadSaysSo() = runComposeUiTest {
        setContent { AppPreview { SegmentsAndGroupsUi(SegmentsAndGroupsSamples.all.getValue("saveWaiting")) } }
        onNodeWithText("Your last change here is waiting to upload", substring = true).assertExists()
    }
}
