package io.github.solcott.activitytracker.app.segment

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** Trail photos full screen with the media gallery's caption (segments/trail-reports), from their sample. */
@OptIn(ExperimentalTestApi::class)
class TrailPhotosUiTest {
    @Test
    fun theCaptionNamesWhoAndLinksTheReportAndSegment() = runComposeUiTest {
        val events = mutableListOf<TrailPhotosEvent>()
        setContent { AppPreview { TrailPhotosUi(TrailReportSamples.photos.copy(eventSink = { events += it })) } }
        onNodeWithText("1 of 16").assertExists()
        onNodeWithTag(TRAIL_PHOTO_CAPTION_TAG).assertExists()
        onNodeWithText("Maya Chen").assertExists()
        onNodeWithText("Muddy, Downed tree").assertExists()
        onNodeWithText("A large fallen tree across a narrow dirt singletrack").assertExists()
        onNodeWithText("See report").performClick()
        onNodeWithText("See segment").performClick()
        assertEquals(listOf(TrailPhotosEvent.OpenReport, TrailPhotosEvent.OpenSegment), events.filterNot { it is TrailPhotosEvent.Show })
    }
}
