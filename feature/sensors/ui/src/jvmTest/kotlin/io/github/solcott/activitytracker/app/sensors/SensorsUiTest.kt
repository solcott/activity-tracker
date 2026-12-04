package io.github.solcott.activitytracker.app.sensors

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.location.SensorKind
import kotlin.test.Test
import kotlin.test.assertEquals

/** record/sensors: the paired strap with its state and Forget, the scan's rows, and the Bluetooth notices. */
@OptIn(ExperimentalTestApi::class)
class SensorsUiTest {
    @Test
    fun aConnectedStrapShowsItsRateAndBatteryAndForgets() = runComposeUiTest {
        val events = mutableListOf<SensorsEvent>()
        setContent { AppPreview { SensorsUi(SensorsSamples.connected.copy(eventSink = { events += it })) } }
        onNodeWithText("Polar H10 A1B2C3").assertExists()
        onNodeWithText("Connected · 142 bpm · Battery 80%").assertExists()
        onNodeWithText("Pair a different sensor").assertExists()
        onNodeWithText("Forget").performClick()
        assertEquals(SensorsEvent.Forget(SensorKind.HeartRate), events.last())
    }

    @Test
    fun aFoundSensorPairsOnATap() = runComposeUiTest {
        val events = mutableListOf<SensorsEvent>()
        setContent { AppPreview { SensorsUi(SensorsSamples.looking.copy(eventSink = { events += it })) } }
        onNodeWithText("Looking for heart rate sensors…").assertExists()
        onNodeWithText("Heart rate sensor").assertExists()
        onNodeWithText("HRM-Pro:123456").performClick()
        assertEquals(SensorsEvent.Choose(SensorKind.HeartRate, "CC:DD"), events.last())
    }

    @Test
    fun aScanThatHeardNothingLooksAgain() = runComposeUiTest {
        val events = mutableListOf<SensorsEvent>()
        setContent { AppPreview { SensorsUi(SensorsSamples.nothingFound.copy(eventSink = { events += it })) } }
        onNodeWithText("No heart rate sensors found", substring = true).assertExists()
        onNodeWithText("Look again").performClick()
        assertEquals(SensorsEvent.Look(SensorKind.HeartRate), events.last())
    }

    @Test
    fun refusedBluetoothSaysSoAndCantLook() = runComposeUiTest {
        setContent { AppPreview { SensorsUi(SensorsSamples.all.getValue("notAllowed")) } }
        onNodeWithText("Bluetooth isn't allowed").assertExists()
        onNodeWithText("Pair a sensor").assertIsNotEnabled()
    }

    @Test
    fun theSheetHasDone() = runComposeUiTest {
        val events = mutableListOf<SensorsEvent>()
        setContent { AppPreview { SensorsSheetUi(SensorsSamples.lost.copy(eventSink = { events += it })) } }
        onNodeWithText("Not answering · trying again").assertExists()
        onNodeWithText("Done").performClick()
        assertEquals(SensorsEvent.Close, events.last())
    }
}
