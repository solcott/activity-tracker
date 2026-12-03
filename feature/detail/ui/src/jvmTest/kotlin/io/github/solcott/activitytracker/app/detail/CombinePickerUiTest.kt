package io.github.solcott.activitytracker.app.detail

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** The combine picker (feed/combined-activities) from its samples: the overlap words and Combine. */
@OptIn(ExperimentalTestApi::class)
class CombinePickerUiTest {
    @Test
    fun eachCandidateSaysHowItOverlapsAndCombines() = runComposeUiTest {
        val events = mutableListOf<CombinePickerEvent>()
        val state = CombinePickerSamples.variants.getValue("lanes")
        setContent { AppPreview { CombinePickerUi(state.copy(eventSink = { events += it })) } }
        onNodeWithText("Overlaps", substring = true).assertExists()
        onNodeWithText("after this one ends", substring = true).assertExists()
        onAllNodesWithText("Combine").onFirst().performClick()
        assertEquals(listOf<CombinePickerEvent>(CombinePickerEvent.Pick(state.candidates.first().uri)), events)
    }
}
