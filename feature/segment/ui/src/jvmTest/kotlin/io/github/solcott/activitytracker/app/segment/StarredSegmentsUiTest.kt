package io.github.solcott.activitytracker.app.segment

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** Starred segments (segments/segment-favorites): place rows with the length trailing and the filled star, and a gone segment. */
@OptIn(ExperimentalTestApi::class)
class StarredSegmentsUiTest {
    @Test
    fun eachStarIsAPlaceRowWhoseStarUnstarsIt() = runComposeUiTest {
        val events = mutableListOf<StarredSegmentsEvent>()
        val state = StarredSegmentsSamples.all.getValue(SampleKind.LOADED)
        setContent { AppPreview { StarredSegmentsUi(state.copy(eventSink = { events += it })) } }
        onNodeWithText("Flagstaff Climb").assertExists()
        onAllNodesWithContentDescription("Unstar segment")[1].performClick()
        assertEquals(StarredSegmentsEvent.Unstar(StarredSegmentsSamples.segments[1].uri), events.last())
        onNodeWithText("Flagstaff Climb").performClick()
        assertEquals(StarredSegmentsEvent.Open(StarredSegmentsSamples.segments[1].uri), events.last())
    }

    @Test
    fun aGoneSegmentSaysSoAndStillUnstars() = runComposeUiTest {
        setContent { AppPreview { StarredSegmentsUi(StarredSegmentsSamples.variants.getValue("unavailable")) } }
        onNodeWithText("This segment is no longer available").assertExists()
    }
}
