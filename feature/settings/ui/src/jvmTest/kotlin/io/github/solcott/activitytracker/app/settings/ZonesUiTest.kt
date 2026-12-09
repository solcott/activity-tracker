package io.github.solcott.activitytracker.app.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** The default zones (adopt-save-bar): Save in the bar at the bottom naming what changed, and Back asking before dropping it. */
@OptIn(ExperimentalTestApi::class)
class ZonesUiTest {
    @Test
    fun theSaveBarNamesTheChangeAndSaves() = runComposeUiTest {
        val events = mutableListOf<ZonesEvent>()
        setContent { AppPreview { ZonesUi(ZonesSamples.all.getValue("loaded").copy(eventSink = { events += it })) } }
        onNodeWithText("1 change").assertExists()
        onNodeWithText("Threshold heart rate").assertExists()
        onNode(hasText("Save") and hasClickAction()).assertIsEnabled().performClick()
        assertEquals(listOf<ZonesEvent>(ZonesEvent.Save), events)
    }

    @Test
    fun withNothingChangedSaveWaits() = runComposeUiTest {
        setContent { AppPreview { ZonesUi(ZonesSamples.variants.getValue("unchanged")) } }
        onNodeWithText("No changes").assertExists()
        onNode(hasText("Save") and hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun backWithAChangeAsksFirst() = runComposeUiTest {
        val events = mutableListOf<ZonesEvent>()
        setContent { AppPreview { ZonesUi(ZonesSamples.variants.getValue("confirmDiscard").copy(eventSink = { events += it })) } }
        onNodeWithText("Discard your changes?").assertExists()
        onNode(hasText("Discard") and hasClickAction()).performClick()
        assertEquals(listOf<ZonesEvent>(ZonesEvent.Discard), events)
    }

    @Test
    fun eachImportSwitchIsNamedByItsThreshold() = runComposeUiTest {
        setContent { AppPreview { ZonesUi(ZonesSamples.all.getValue("loaded")) } }
        listOf("Threshold heart rate", "Max heart rate", "Resting heart rate", "Threshold power").forEach {
            onNode(hasContentDescription("Update $it from imported activities")).assertExists()
        }
    }
}
