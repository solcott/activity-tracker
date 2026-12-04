package io.github.solcott.activitytracker.app

import com.slack.circuit.subcircuit.test.test
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.sensors.BluetoothNotice
import io.github.solcott.activitytracker.app.sensors.FoundSensorRow
import io.github.solcott.activitytracker.app.sensors.SensorConnection
import io.github.solcott.activitytracker.app.sensors.SensorScan
import io.github.solcott.activitytracker.app.sensors.SensorsEvent
import io.github.solcott.activitytracker.app.sensors.SensorsOuterEvent
import io.github.solcott.activitytracker.app.sensors.SensorsPresenter
import io.github.solcott.activitytracker.app.sensors.SensorsScreen
import io.github.solcott.activitytracker.app.sensors.SensorsSheetPresenter
import io.github.solcott.activitytracker.app.sensors.SensorsState
import io.github.solcott.activitytracker.location.SensorDevice
import io.github.solcott.activitytracker.location.SensorKind
import io.github.solcott.activitytracker.sensors.BluetoothState
import io.github.solcott.activitytracker.sensors.FoundSensor
import io.github.solcott.activitytracker.sensors.PairedSensors
import io.github.solcott.activitytracker.sensors.SensorHub
import io.github.solcott.activitytracker.sensors.SensorLink
import io.github.solcott.activitytracker.sensors.SensorSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/** Pairing from Settings or Record, the 30 s scan, Forget and the Bluetooth notices (record/sensors). */
class SensorsPresenterTest {
    private val polar = FoundSensor(SensorKind.HeartRate, "AA:BB", "Polar H10 A1B2C3", rssi = -60)
    private val garmin = FoundSensor(SensorKind.HeartRate, "CC:DD", "HRM-Pro", rssi = -48)
    private val clock =
        object : Clock {
            override fun now(): Instant = Instant.parse("2026-12-04T15:00:00Z")
        }

    /** A phone whose scans hear [heard], then keep looking; Bluetooth is [bluetooth]. */
    private class FakeHub(var heard: List<FoundSensor> = emptyList()) : SensorHub {
        val bluetooth = MutableStateFlow(BluetoothState.Available)
        var asked = 0
        var scans = 0

        override val isSupported = true

        override fun state(): Flow<BluetoothState> = bluetooth

        override fun accessAsked() {
            asked++
        }

        override fun scan(kind: SensorKind): Flow<FoundSensor> = flow {
            scans++
            heard.forEach { emit(it) }
            awaitCancellation()
        }

        override fun connect(device: SensorDevice): Flow<SensorLink> = emptyFlow()
    }

    private class FakePaired(initial: List<SensorDevice> = emptyList()) : PairedSensors {
        override val paired = MutableStateFlow(initial)

        override suspend fun pair(device: SensorDevice) {
            paired.value = paired.value.filterNot { it.kind == device.kind } + device
        }

        override suspend fun forget(kind: SensorKind) {
            paired.value = paired.value.filterNot { it.kind == kind }
        }
    }

    private fun TestScope.session(hub: SensorHub, paired: PairedSensors) = SensorSession(hub, paired, StandardTestDispatcher(testScheduler))

    private suspend fun com.slack.circuit.test.CircuitReceiveTurbine<SensorsState>.awaitUntil(
        predicate: (SensorsState) -> Boolean,
    ): SensorsState {
        var state = awaitItem()
        while (!predicate(state)) state = awaitItem()
        return state
    }

    @Test
    fun aScanListsNearestFirstAndChoosingPairsInPlaceOfTheOldStrap() = runTest {
        val hub = FakeHub(listOf(polar, garmin))
        val paired = FakePaired(listOf(SensorDevice(SensorKind.HeartRate, "EE:FF", "Wahoo TICKR")))
        val session = session(hub, paired)
        presenterTestOf({ SensorsPresenter(FakeNavigator(SensorsScreen), hub, session, clock) }) {
            var state = awaitUntil { it.groups.single().paired != null }
            assertEquals("Wahoo TICKR", state.groups.single().paired?.name)
            assertEquals(SensorConnection.Idle, state.groups.single().paired?.connection, "Settings doesn't hold the session")
            state.eventSink(SensorsEvent.Look(SensorKind.HeartRate))
            state = awaitUntil { it.groups.single().found.size == 2 }
            assertEquals(SensorScan.Looking, state.groups.single().scan)
            assertEquals(listOf("CC:DD", "AA:BB"), state.groups.single().found.map(FoundSensorRow::identifier), "nearest first")
            state.eventSink(SensorsEvent.Choose(SensorKind.HeartRate, "AA:BB"))
            state = awaitUntil { it.groups.single().paired?.name == "Polar H10 A1B2C3" }
            assertEquals(SensorScan.Idle, state.groups.single().scan)
            assertEquals(listOf("AA:BB"), paired.paired.value.map { it.identifier }, "the Wahoo is no longer paired")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aScanThatHearsNothingStopsAfter30SecondsAndLooksAgain() = runTest {
        val hub = FakeHub()
        presenterTestOf({ SensorsPresenter(FakeNavigator(SensorsScreen), hub, session(hub, FakePaired()), clock) }) {
            var state = awaitItem()
            state.eventSink(SensorsEvent.Look(SensorKind.HeartRate))
            state = awaitUntil { it.groups.single().scan == SensorScan.Ended }
            assertTrue(state.groups.single().found.isEmpty())
            state.eventSink(SensorsEvent.Look(SensorKind.HeartRate))
            awaitUntil { it.groups.single().scan == SensorScan.Looking }
            assertEquals(2, hub.scans)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun forgetUnpairs() = runTest {
        val hub = FakeHub()
        val paired = FakePaired(listOf(SensorDevice(SensorKind.HeartRate, "AA:BB", "Polar H10")))
        presenterTestOf({ SensorsPresenter(FakeNavigator(SensorsScreen), hub, session(hub, paired), clock) }) {
            val state = awaitUntil { it.groups.single().paired != null }
            state.eventSink(SensorsEvent.Forget(SensorKind.HeartRate))
            awaitUntil { it.groups.single().paired == null }
            assertTrue(paired.paired.value.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun bluetoothOffOrRefusedSaysSoAndNotAskedAsksOnTheFirstLook() = runTest {
        val hub = FakeHub()
        presenterTestOf({ SensorsPresenter(FakeNavigator(SensorsScreen), hub, session(hub, FakePaired()), clock) }) {
            var state = awaitItem()
            assertNull(state.notice)
            hub.bluetooth.value = BluetoothState.Off
            state = awaitUntil { it.notice == BluetoothNotice.Off }
            hub.bluetooth.value = BluetoothState.NotAllowed
            state = awaitUntil { it.notice == BluetoothNotice.NotAllowed }
            hub.bluetooth.value = BluetoothState.NotAsked
            state = awaitUntil { it.asksAccess }
            assertNull(state.notice, "nothing is said before the first ask")
            state.eventSink(SensorsEvent.Look(SensorKind.HeartRate))
            awaitUntil { it.groups.single().scan == SensorScan.Looking }
            assertEquals(1, hub.asked)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theSheetsDoneClosesIt() = runTest {
        val hub = FakeHub()
        SensorsSheetPresenter(hub, session(hub, FakePaired()), clock).test {
            val state = awaitItem()
            assertTrue(state.sheet)
            state.eventSink(SensorsEvent.Close)
            assertEquals(SensorsOuterEvent.Closed, outerEvents.awaitEvent())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun thePagesBackPops() = runTest {
        val hub = FakeHub()
        val navigator = FakeNavigator(SensorsScreen)
        presenterTestOf({ SensorsPresenter(navigator, hub, session(hub, FakePaired()), clock) }) {
            awaitItem().eventSink(SensorsEvent.Close)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
