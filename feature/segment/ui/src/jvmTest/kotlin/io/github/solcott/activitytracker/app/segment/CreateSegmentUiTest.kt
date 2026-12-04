package io.github.solcott.activitytracker.app.segment

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBarTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** The create-segment form as strips with a publish bar (segments/segment-creation), from its samples. */
@OptIn(ExperimentalTestApi::class)
class CreateSegmentUiTest {
    @Test
    fun theFiguresFollowTheStretchAndPublishSendsFromTheBar() = runComposeUiTest {
        val events = mutableListOf<CreateSegmentEvent>()
        setContent {
            AppPreview { CreateSegmentUi(CreateSegmentSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })) }
        }
        onNodeWithTag(CreateSegmentTags.FIGURES).assertExists()
        onNodeWithText("Length").assertExists()
        onNodeWithText("Starts in").assertExists()
        onNodeWithText("Name · Ride").assertExists()
        onNodeWithText("Publishes the segment").assertExists()
        onNodeWithTag(AppSaveBarTags.SAVE).assertIsEnabled().performClick()
        assertEquals(CreateSegmentEvent.Publish, events.single())
        onNodeWithTag(CreateSegmentTags.NAME).performClick()
        assertEquals(CreateSegmentEvent.ToggleStrip(CreateSegmentStrip.Name), events.last())
    }

    @Test
    fun aTooShortStretchSaysWhyInRedAndHoldsPublish() = runComposeUiTest {
        setContent { AppPreview { CreateSegmentUi(CreateSegmentSamples.all.getValue(SampleKind.INVALID)) } }
        onNodeWithTag(CreateSegmentTags.STRETCH_ERROR, useUnmergedTree = true).assertExists()
        onNodeWithTag(AppSaveBarTags.SAVE).assertIsNotEnabled()
    }

    @Test
    fun anUnnamedStretchSaysToNameIt() = runComposeUiTest {
        setContent { AppPreview { CreateSegmentUi(CreateSegmentSamples.variants.getValue("unnamed")) } }
        onNodeWithText("Name the segment to publish").assertExists()
        onNodeWithText("Not named yet").assertExists()
        onNodeWithTag(AppSaveBarTags.SAVE).assertIsNotEnabled()
    }

    @Test
    fun aDuplicateSitsAboveTheStripsAndOpens() = runComposeUiTest {
        val events = mutableListOf<CreateSegmentEvent>()
        setContent {
            AppPreview { CreateSegmentUi(CreateSegmentSamples.variants.getValue("duplicate").copy(eventSink = { events += it })) }
        }
        onNodeWithText("Ridge Trail climb", substring = true).performClick()
        assertIs<CreateSegmentEvent.OpenSegment>(events.single())
    }

    @Test
    fun anActivityThatCantGiveOneSaysWhyWithNoBar() = runComposeUiTest {
        setContent { AppPreview { CreateSegmentUi(CreateSegmentSamples.variants.getValue("noRoute")) } }
        onNodeWithText("no route", substring = true).assertExists()
        onNodeWithTag(AppSaveBarTags.BAR).assertDoesNotExist()
    }
}
