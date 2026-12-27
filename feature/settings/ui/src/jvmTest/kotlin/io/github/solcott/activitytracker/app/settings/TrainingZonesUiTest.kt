package io.github.solcott.activitytracker.app.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** Training zones folds each set to a strip that opens in place to its zones and Edit, one at a time. */
@OptIn(ExperimentalTestApi::class)
class TrainingZonesUiTest {
    @Test
    fun aSetOpensToItsZonesAndEdit() = runComposeUiTest {
        val events = mutableListOf<TrainingZonesEvent>()
        setContent { AppPreview { TrainingZonesUi(TrainingZonesSamples.variants.getValue("sports").copy(eventSink = { events += it })) } }

        assertEquals(0, onAllNodesWithText("Edit").fetchSemanticsNodes().size)
        onNodeWithText("Default zones").performClick()
        onNodeWithText("Heart rate zones").assertExists()
        onNodeWithText("Edit").performScrollTo().performClick()
        assertEquals(listOf<TrainingZonesEvent>(TrainingZonesEvent.EditDefaults), events)
    }

    @Test
    fun openingAnotherSetClosesTheFirst() = runComposeUiTest {
        setContent { AppPreview { TrainingZonesUi(TrainingZonesSamples.variants.getValue("sports")) } }

        onNodeWithText("Default zones").performClick()
        onNodeWithText("Swim zones").performClick()
        assertEquals(1, onAllNodesWithText("Edit").fetchSemanticsNodes().size)
    }

    /** data/outbox: a change here or in an editor still waiting to upload says so above the zones. */
    @Test
    fun aChangeWaitingToUploadSaysSo() = runComposeUiTest {
        setContent { AppPreview { TrainingZonesUi(TrainingZonesSamples.variants.getValue("saveWaiting")) } }
        onNodeWithText("Your last change here is waiting to upload", substring = true).assertExists()
    }
}
