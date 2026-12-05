package io.github.solcott.activitytracker.app.record

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** Compare over the import (feed/duplicate-compare). */
@OptIn(ExperimentalTestApi::class)
class DuplicateCompareUiTest {
    private fun sample(name: String, events: MutableList<ImportActivityEvent>) =
        DuplicateCompareSamples.all.getValue(name).copy(eventSink = { events += it })

    @Test
    fun theCardsAnswerTheirQuestionsAndChoosingSendsTheChoice() = runComposeUiTest {
        val events = mutableListOf<ImportActivityEvent>()
        setContent { AppPreview { ImportActivityUi(sample(SampleKind.LOADED, events)) } }
        onNodeWithTag(DuplicateCompareTags.PAGE).assertExists()
        onNodeWithText("Same ground?").assertExists()
        onNodeWithText("87% of the route overlaps").assertExists()
        scrollTo("Which is longer?")
        onNodeWithText("Garmin Edge 840, by", substring = true, useUnmergedTree = true).assertExists()
        scrollTo("What does each add?")
        onNodeWithText("Garmin Edge 840 adds 2").assertExists()
        // Each channel row is read as one element.
        onNodeWithContentDescription("Power: Garmin Edge 840 only").assertExists()
        // Combine is chosen: what it keeps.
        scrollTo("Combine keeps both", substring = true)
        onNodeWithText("Ignore").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf<ImportActivityEvent>(ImportActivityEvent.DuplicateActionChanged(0, DuplicateAction.Ignore)), events)
    }

    @Test
    fun backClosesCompare() = runComposeUiTest {
        val events = mutableListOf<ImportActivityEvent>()
        setContent { AppPreview { ImportActivityUi(sample(SampleKind.LOADED, events)) } }
        onNodeWithContentDescription("Back").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf<ImportActivityEvent>(ImportActivityEvent.CloseCompare), events)
    }

    @Test
    fun aFailedLoadOffersRetryAndTheChoiceStillWorks() = runComposeUiTest {
        val events = mutableListOf<ImportActivityEvent>()
        setContent { AppPreview { ImportActivityUi(sample("failed", events)) } }
        // Each card says so.
        assertEquals(3, onAllNodesWithText("Couldn't load Lunch loop", useUnmergedTree = true).fetchSemanticsNodes().size)
        onNodeWithTag(DuplicateCompareTags.BAR).assertExists()
        events.clear()
        onAllNodesWithText("Retry").onFirst().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(ImportActivityEvent.RetryCompare, events.first())
    }

    @Test
    fun addingARecordingHasNoChoiceBar() = runComposeUiTest {
        setContent { AppPreview { ImportActivityUi(sample("addsRecording", mutableListOf())) } }
        onNodeWithText("Adding to Lunch loop", substring = true).assertExists()
        onNodeWithTag(DuplicateCompareTags.BAR).assertDoesNotExist()
    }

    @Test
    fun whileTheLoggedActivityUploadsCombineWaits() = runComposeUiTest {
        setContent { AppPreview { ImportActivityUi(sample("stillUploading", mutableListOf())) } }
        onNodeWithText("Combine can be chosen once Lunch loop has uploaded", substring = true).assertExists()
    }

    @Test
    fun withNoRouteTheTimesShowAsLanes() = runComposeUiTest {
        setContent { AppPreview { ImportActivityUi(sample("noRoute", mutableListOf())) } }
        onNodeWithText("Same time").assertExists()
        onNodeWithTag(DuplicateCompareTags.MAP).assertDoesNotExist()
    }

    @Test
    fun aWideBatchShowsCompareInItsSidePane() = runComposeUiTest {
        val events = mutableListOf<ImportActivityEvent>()
        setContent { AppPreview(width = WindowWidth.Expanded) { ImportActivityUi(sample("twiceInBatch", events)) } }
        onNodeWithTag(DuplicateCompareTags.PANE).assertExists()
        onNodeWithTag(DuplicateCompareTags.PAGE).assertDoesNotExist()
        onNodeWithText("5 activities to import").assertExists()
        onNodeWithContentDescription("Close").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf<ImportActivityEvent>(ImportActivityEvent.CloseCompare), events)
    }

    @Test
    fun theDuplicateNoticeOpensCompare() = runComposeUiTest {
        val events = mutableListOf<ImportActivityEvent>()
        val state = ImportActivitySamples.variants.getValue("duplicate").copy(eventSink = { events += it })
        setContent { AppPreview { ImportActivityUi(state) } }
        onNodeWithTag(DuplicateCompareTags.LINK).performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(ImportActivityEvent.OpenCompare(0)), events.filterIsInstance<ImportActivityEvent.OpenCompare>())
    }

    private fun androidx.compose.ui.test.ComposeUiTest.scrollTo(text: String, substring: Boolean = false) {
        onNode(hasScrollAction()).performScrollToNode(hasText(text, substring = substring))
    }
}
