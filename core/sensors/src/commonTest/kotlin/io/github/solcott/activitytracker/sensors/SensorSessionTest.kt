package io.github.solcott.activitytracker.sensors

import io.github.solcott.activitytracker.location.ReadingChannel
import io.github.solcott.activitytracker.location.SensorDevice
import io.github.solcott.activitytracker.location.SensorKind
import io.github.solcott.activitytracker.location.SensorReading
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/** Sensors connect only for recording, and a lost one is tried again until it's back (record/sensors). */
@OptIn(ExperimentalCoroutinesApi::class)
class SensorSessionTest {
    private val strap = SensorDevice(SensorKind.HeartRate, "AA:BB", "Polar H10")
    private val start = Instant.parse("2026-12-04T15:00:00Z")

    /** A strap in range while [inRange]; each connection reports [described], then whatever [readings] says until [drops]. */
    private class FakeHub(private val described: SensorDevice) : SensorHub {
        var inRange = true
        var connects = 0
        val readings = MutableSharedFlow<SensorReading>()
        val drops = MutableSharedFlow<Unit>()

        override val isSupported = true

        override fun state(): Flow<BluetoothState> = flowOf(BluetoothState.Available)

        override fun scan(kind: SensorKind): Flow<FoundSensor> = emptyFlow()

        override fun connect(device: SensorDevice): Flow<SensorLink> = channelFlow {
            connects++
            send(SensorLink.Connecting)
            if (!inRange) {
                send(SensorLink.Lost)
                return@channelFlow
            }
            send(SensorLink.Connected(described))
            val reading = launch { readings.collect { send(SensorLink.Reading(it)) } }
            drops.first()
            reading.cancel()
            send(SensorLink.Lost)
        }
    }

    private class FakePaired(initial: List<SensorDevice>) : PairedSensors {
        override val paired = MutableStateFlow(initial)

        override suspend fun pair(device: SensorDevice) {
            paired.value = paired.value.filterNot { it.kind == device.kind } + device
        }

        override suspend fun forget(kind: SensorKind) {
            paired.value = paired.value.filterNot { it.kind == kind }
        }
    }

    private val described = strap.copy(manufacturer = "Polar", model = "H10", serialNumber = "A1B2C3D4", batteryPercent = 80)

    private fun TestScope.session(hub: SensorHub, paired: PairedSensors = FakePaired(listOf(strap))) =
        SensorSession(hub, paired, StandardTestDispatcher(testScheduler))

    private fun bpm(value: Int) = SensorReading(start, ReadingChannel.HeartRate, value)

    @Test
    fun nothingConnectsUnlessHeld() = runTest {
        val hub = FakeHub(described)
        val session = session(hub)
        runCurrent()
        assertEquals(0, hub.connects)
        assertIs<SensorStatus.Idle>(session.status.value[SensorKind.HeartRate])
    }

    @Test
    fun recordOnScreenConnectsAndLeavingReleases() = runTest {
        val hub = FakeHub(described)
        val paired = FakePaired(listOf(strap))
        val session = session(hub, paired)
        val record = launch { session.hold() }
        runCurrent()
        assertEquals(SensorStatus.Connected(described), session.status.value[SensorKind.HeartRate])
        assertEquals(listOf(described), paired.paired.value, "its device information is kept")

        hub.readings.emit(bpm(142))
        runCurrent()
        assertEquals(142, (session.status.value[SensorKind.HeartRate] as SensorStatus.Connected).latest)

        record.cancel()
        runCurrent()
        assertIs<SensorStatus.Idle>(session.status.value[SensorKind.HeartRate])
        assertEquals(1, hub.connects)
    }

    @Test
    fun releasingDisconnectsTheStrap() = runTest {
        val hub = FakeHub(described)
        val session = session(hub)
        val record = launch { session.hold() }
        runCurrent()
        assertEquals(1, hub.readings.subscriptionCount.value, "connected and reading")

        record.cancel()
        runCurrent()
        assertEquals(0, hub.readings.subscriptionCount.value, "the connection ended with the session")
        hub.readings.emit(bpm(150))
        runCurrent()
        assertIs<SensorStatus.Idle>(session.status.value[SensorKind.HeartRate], "a late reading doesn't bring it back")
    }

    @Test
    fun theRecorderReadingHoldsTheSession() = runTest {
        val hub = FakeHub(described)
        val session = session(hub)
        val heard = mutableListOf<Int>()
        val recorder = launch { session.readings.collect { heard += it.value } }
        runCurrent()
        hub.readings.emit(bpm(120))
        runCurrent()
        assertEquals(listOf(120), heard)
        recorder.cancel()
    }

    @Test
    fun aLostStrapIsTriedAgainUntilItsBack() = runTest {
        val hub = FakeHub(described)
        val session = session(hub)
        val record = launch { session.hold() }
        runCurrent()

        hub.inRange = false
        hub.drops.emit(Unit)
        runCurrent()
        assertIs<SensorStatus.Lost>(session.status.value[SensorKind.HeartRate])
        advanceTimeBy(30.seconds)
        assertIs<SensorStatus.Lost>(session.status.value[SensorKind.HeartRate], "a retry while lost stays lost")
        val tries = hub.connects
        assertEquals(true, tries in 5..8, "tried again at 0, 2, 4, 8, then every 10 s: $tries")

        hub.inRange = true
        advanceTimeBy(SensorSession.RETRY_MAX + 1.seconds)
        assertIs<SensorStatus.Connected>(session.status.value[SensorKind.HeartRate])
        record.cancel()
    }

    @Test
    fun forgettingDisconnects() = runTest {
        val hub = FakeHub(described)
        val session = session(hub)
        val record = launch { session.hold() }
        runCurrent()
        session.forget(SensorKind.HeartRate)
        runCurrent()
        assertNull(session.status.value[SensorKind.HeartRate])
        record.cancel()
    }

    @Test
    fun anOldReadingCountsAsNone() {
        val connected = SensorStatus.Connected(strap, latest = 150, at = start)
        assertEquals(150, connected.current(start + 5.seconds))
        assertNull(connected.current(start + 6.seconds))
    }

    @Test
    fun retriesBackOffToTenSeconds() =
        assertEquals(
            listOf(Duration.ZERO, 2.seconds, 4.seconds, 8.seconds, 10.seconds, 10.seconds),
            (0..5).map(SensorSession::retryDelay),
        )
}
