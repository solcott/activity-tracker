package io.github.solcott.activitytracker.app.sensors

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.subcircuit.SubCircuitInject
import com.slack.circuit.subcircuit.SubPresenter
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.location.SensorDevice
import io.github.solcott.activitytracker.location.SensorKind
import io.github.solcott.activitytracker.sensors.BluetoothState
import io.github.solcott.activitytracker.sensors.FoundSensor
import io.github.solcott.activitytracker.sensors.SensorHub
import io.github.solcott.activitytracker.sensors.SensorSession
import io.github.solcott.activitytracker.sensors.SensorStatus
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** Settings → Sensors: [sensorsState] as a page, which Back leaves. */
@CircuitInject(SensorsScreen::class, SessionScope::class)
@Composable
fun SensorsPresenter(navigator: Navigator, hub: SensorHub, session: SensorSession, clock: Clock): SensorsState =
    sensorsState(hub, session, clock, sheet = false, onClose = { navigator.pop() })

/** Record's Sensors sheet: [sensorsState] as a sheet, which Done closes. */
@SubCircuitInject(SensorsSheet::class, SessionScope::class)
@Inject
class SensorsSheetPresenter(private val hub: SensorHub, private val session: SensorSession, private val clock: Clock) :
    SubPresenter<SensorsOuterEvent, SensorsState> {
    @Composable
    override fun present(outerEventSink: (SensorsOuterEvent) -> Unit): SensorsState =
        sensorsState(hub, session, clock, sheet = true, onClose = { outerEventSink(SensorsOuterEvent.Closed) })
}

/** How long a scan looks before it stops and offers Look again (record/sensors, A scan pairs one sensor per kind). */
val SCAN_TIME: Duration = 30.seconds

/**
 * The paired sensors with their connections, from [session] (which connects only while Record or a recording holds it), and a scan of one
 * kind at a time through [hub], nearest first, for [SCAN_TIME]. Choosing a found sensor pairs it in place of its kind's.
 */
@Composable
internal fun sensorsState(hub: SensorHub, session: SensorSession, clock: Clock, sheet: Boolean, onClose: () -> Unit): SensorsState {
    val status by session.status.collectAsState()
    // Taken as available until Bluetooth says otherwise, so the notice doesn't flash before the first read.
    val bluetooth by remember(hub) { hub.state() }.collectAsState(BluetoothState.Available)
    var scanning by rememberRetained { mutableStateOf<SensorKind?>(null) }
    var ended by rememberRetained { mutableStateOf<SensorKind?>(null) }
    var scans by rememberRetained { mutableIntStateOf(0) }
    var found by rememberRetained { mutableStateOf(persistentMapOf<String, FoundSensor>()) }
    val flights = rememberSingleFlight()
    val now = rememberNow(clock, ticking = status.values.any { it is SensorStatus.Connected })

    // A scan restarts when Bluetooth comes back (turned on, or allowed at the prompt the scan raised), with a fresh 30 s.
    val usable = bluetooth == BluetoothState.Available || bluetooth == BluetoothState.NotAsked
    LaunchedEffect(scanning, scans, bluetooth) {
        val kind = scanning ?: return@LaunchedEffect
        if (!usable) return@LaunchedEffect
        found = persistentMapOf()
        val finished =
            withTimeoutOrNull(SCAN_TIME) {
                // A scan Bluetooth refuses (not allowed yet) ends here; the state's next change starts it again.
                runSuspendCatching { hub.scan(kind).collect { found = found.put(it.identifier, it) } }
            }
        if (finished == null) {
            scanning = null
            ended = kind
        }
    }

    val groups =
        SensorKind.entries.map { kind ->
            val paired = status[kind]
            SensorGroup(
                kind = kind,
                paired = paired?.row(now),
                scan =
                    when (kind) {
                        scanning -> SensorScan.Looking
                        ended -> SensorScan.Ended
                        else -> SensorScan.Idle
                    },
                found =
                    if (kind == scanning || kind == ended) {
                        found.values
                            .filter { it.kind == kind && it.identifier != paired?.device?.identifier }
                            .sortedByDescending { it.rssi }
                            .map { FoundSensorRow(it.identifier, it.name) }
                            .toImmutableList()
                    } else {
                        persistentListOf()
                    },
            )
        }

    return SensorsState(
        groups = groups.toImmutableList(),
        notice =
            when (bluetooth) {
                BluetoothState.Off -> BluetoothNotice.Off
                BluetoothState.NotAllowed -> BluetoothNotice.NotAllowed
                BluetoothState.Available,
                BluetoothState.NotAsked -> null
            },
        asksAccess = bluetooth == BluetoothState.NotAsked,
        sheet = sheet,
    ) { event ->
        when (event) {
            is SensorsEvent.Look -> {
                if (bluetooth == BluetoothState.NotAsked) hub.accessAsked()
                ended = null
                scanning = event.kind
                scans++
            }
            is SensorsEvent.Choose -> {
                val heard = found[event.identifier]
                scanning = null
                ended = null
                found = persistentMapOf()
                flights.launch(SensorsEvent.Choose::class) {
                    session.pair(SensorDevice(event.kind, event.identifier, heard?.name))
                }
            }
            is SensorsEvent.Forget -> flights.launch(event) { session.forget(event.kind) }
            SensorsEvent.Close -> onClose()
        }
    }
}

/** A paired sensor's row: its rate only while its latest reading is at most 5 s old at [now] (record/sensors). */
private fun SensorStatus.row(now: Instant): PairedSensorRow =
    when (this) {
        is SensorStatus.Idle -> PairedSensorRow(device.name, SensorConnection.Idle, batteryPercent = device.batteryPercent)
        is SensorStatus.Connecting -> PairedSensorRow(device.name, SensorConnection.Connecting, batteryPercent = device.batteryPercent)
        is SensorStatus.Lost -> PairedSensorRow(device.name, SensorConnection.Lost, batteryPercent = device.batteryPercent)
        is SensorStatus.Connected -> PairedSensorRow(device.name, SensorConnection.Connected, current(now), device.batteryPercent)
    }

/** The time now, read again each second while [ticking], so a reading that stops coming goes stale on screen. */
@Composable
private fun rememberNow(clock: Clock, ticking: Boolean): Instant {
    val now by
        produceState(clock.now(), ticking) {
            value = clock.now()
            while (ticking) {
                delay(1.seconds)
                value = clock.now()
            }
        }
    return now
}
