package io.github.solcott.activitytracker.app.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A sport's zones (adopt-save-bar): Save in the bar at the bottom naming what changed, or which field to fix while one holds it back, Back
 * asking before dropping it, and Remove asking before going back to the defaults.
 */
@OptIn(ExperimentalTestApi::class)
class SportZonesUiTest {
    @Test
    fun theSaveBarNamesTheChangesAndSaves() = runComposeUiTest {
        val events = mutableListOf<SportZonesEvent>()
        setContent { AppPreview { SportZonesUi(SportZonesSamples.all.getValue("loaded").copy(eventSink = { events += it })) } }
        onNodeWithText("2 changes").assertExists()
        onNodeWithText("Threshold pace, Threshold heart rate").assertExists()
        onNode(hasText("Save") and hasClickAction()).assertIsEnabled().performClick()
        assertEquals(listOf<SportZonesEvent>(SportZonesEvent.Save), events)
    }

    @Test
    fun backWithChangesAsksFirst() = runComposeUiTest {
        val events = mutableListOf<SportZonesEvent>()
        setContent {
            AppPreview { SportZonesUi(SportZonesSamples.variants.getValue("confirmDiscard").copy(eventSink = { events += it })) }
        }
        onNodeWithText("Discard your changes?").assertExists()
        onNode(hasText("Discard") and hasClickAction()).performClick()
        assertEquals(listOf<SportZonesEvent>(SportZonesEvent.Discard), events)
    }

    @Test
    fun anInvalidPaceSaysWhatItTakesAndTheBarWhichFieldToFix() = runComposeUiTest {
        setContent { AppPreview { SportZonesUi(SportZonesSamples.all.getValue(SampleKind.INVALID)) } }
        onNodeWithText("Enter minutes and seconds, like 4:30").assertExists()
        onNodeWithText("Fix Threshold pace to save").assertExists()
        onNode(hasText("Save") and hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun removeAsksFirstSayingWhatItLeaves() = runComposeUiTest {
        val events = mutableListOf<SportZonesEvent>()
        setContent {
            AppPreview { SportZonesUi(SportZonesSamples.variants.getValue("confirmRemove").copy(eventSink = { events += it })) }
        }
        onNodeWithText("Remove Run zones?").assertExists()
        onNodeWithText("Run activities will use your default zones again.").assertExists()
        onNode(hasText("Remove") and hasClickAction()).performClick()
        assertEquals(listOf<SportZonesEvent>(SportZonesEvent.ConfirmRemove(yes = true)), events)
    }
}
