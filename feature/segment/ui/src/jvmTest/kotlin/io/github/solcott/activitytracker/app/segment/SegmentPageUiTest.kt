package io.github.solcott.activitytracker.app.segment

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Segment page's layout (segments/segment-page): the sign with its trail and figures heading the sheet, then the boards row with the
 * Leaderboard and Mayor cards, the efforts, and Trail details in cards, in that order.
 */
@OptIn(ExperimentalTestApi::class)
class SegmentPageUiTest {
    @Test
    fun thePartsShowInOrder() = runComposeUiTest {
        setContent { TallPage { SegmentUi(SegmentSamples.openStreetMap) } }
        expandSheet()
        val heading = onNodeWithTag(TestTags.PLACE_SIGN).fetchSemanticsNode().boundsInRoot.top
        val leaderboard = onNodeWithText("Leaderboard").fetchSemanticsNode().boundsInRoot
        val mayor = onNodeWithText("Mayor · last 90 days").fetchSemanticsNode().boundsInRoot
        assertEquals(leaderboard.top, mayor.top, "the two cards side by side")
        assertTrue(leaderboard.left < mayor.left, "Leaderboard first")
        assertTrue(heading < leaderboard.top, "the sign before the boards")
        val efforts = onNodeWithText("Your efforts").fetchSemanticsNode().boundsInRoot.top
        assertTrue(onNodeWithText("Surface & width").fetchSemanticsNode().boundsInRoot.top >= efforts, "the efforts before Trail details")
    }

    @Test
    fun theLeaderboardCardShowsItsLeaderAndTheViewersPlace() = runComposeUiTest {
        val events = mutableListOf<SegmentEvent>()
        setContent { AppPreview { SegmentUi(SegmentSamples.openStreetMap.copy(eventSink = { events += it })) } }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("4:12"))
        onNodeWithText("You: 5:12 · #3").assertExists()
        onNode(hasText("Leaderboard") and hasClickAction(), useUnmergedTree = false).performClick()
        assertEquals(SegmentEvent.OpenLeaderboard, events.last())
    }

    @Test
    fun aFailedBoardReadLeavesTheLeaderboardCardAlone() = runComposeUiTest {
        val events = mutableListOf<SegmentEvent>()
        setContent { AppPreview { SegmentUi(SegmentSamples.boardsFailed.copy(eventSink = { events += it })) } }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Leaderboard"))
        onNodeWithText("Leaderboard").performClick()
        assertEquals(SegmentEvent.OpenLeaderboard, events.last())
        onNodeWithText("Mayor · last 90 days").assertDoesNotExist()
        onNodeWithText("No one is on this leaderboard yet").assertDoesNotExist()
    }

    @Test
    fun aLiftHasNoBoardsRow() = runComposeUiTest {
        setContent { AppPreview { SegmentUi(SegmentSamples.lift) } }
        onNodeWithText("Leaderboard").assertDoesNotExist()
        onNodeWithText("Mayor · last 90 days").assertDoesNotExist()
    }

    @Test
    fun theTrailLinkOpensItsPage() = runComposeUiTest {
        val events = mutableListOf<SegmentEvent>()
        setContent { AppPreview { SegmentUi(SegmentSamples.openStreetMap.copy(eventSink = { events += it })) } }
        onNodeWithText("Notch Road").performClick()
        assertEquals(SegmentEvent.OpenTrail(SegmentSamples.openStreetMap.trails.single().uri), events.last())
    }

    @Test
    fun aSegmentOnNoTrailHasNoOnLine() = runComposeUiTest {
        setContent { AppPreview { SegmentUi(SegmentSamples.loaded) } }
        onNodeWithText("on").assertDoesNotExist()
    }

    /**
     * segments/segment-page: a river segment's Rapids card follows the profile, its rapids in order, and leaves them out of Along the way.
     */
    @Test
    fun segmentThroughTheCanyon() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { SegmentUi(SegmentSamples.riverSegment) } }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Rapids · 2"))
        onNodeWithText("Rapids · 2").assertExists()
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Along the way · 1"))
        val funnel = onNode(hasText("Funnel Falls"), useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y
        val skull = onNode(hasText("Skull"), useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y
        val along = onNodeWithText("Along the way · 1").fetchSemanticsNode().positionInRoot.y
        assertTrue(funnel < skull && skull < along, "Funnel Falls, then Skull, then Along the way")
        onNode(hasTestTag(TestTags.AMENITY_ROW) and hasContentDescription("Class IV rapid, Skull, 1.9 miles in")).assertExists()
        // Its one-way paddle line carries the downstream chevrons on the map.
        onNodeWithTag(TestTags.DOWNSTREAM_CHEVRONS, useUnmergedTree = true).assertExists()
    }
}
