package io.github.solcott.activitytracker.app.sensors

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.serialization.CircuitSerializable
import com.slack.circuit.subcircuit.SubCircuitOuterEvent
import com.slack.circuit.subcircuit.SubCircuitUiState
import com.slack.circuit.subcircuit.SubScreen
import io.github.solcott.activitytracker.app.settings.SettingsPage
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.location.SensorKind
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Settings → Sensors (record/sensors): the phone's paired Bluetooth sensors, one per kind, each with its state and Forget, and a scan for
 * sensors of that kind nearby. Phones only; desktop and web have no such page.
 */
@CircuitSerializable(SessionScope::class) data object SensorsScreen : SettingsPage

/** The same content as [SensorsScreen], as the sheet Record's status pill opens; Done closes it ([SensorsOuterEvent.Closed]). */
@Immutable data object SensorsSheet : SubScreen<SensorsOuterEvent>

@Immutable
sealed interface SensorsOuterEvent : SubCircuitOuterEvent {
    /** The athlete closed the sheet. */
    data object Closed : SensorsOuterEvent
}

/** A paired sensor's connection as Sensors shows it. */
enum class SensorConnection {
    /** Paired, and connecting only while Record is open or recording (record/sensors, Sensors connect only for recording). */
    Idle,
    Connecting,
    Connected,
    /** It stopped answering; the app keeps trying. */
    Lost,
}

/** The paired sensor of a kind: its advertised [name], its [connection], its current [rate] while connected, and its battery. */
@Immutable
data class PairedSensorRow(val name: String?, val connection: SensorConnection, val rate: Int? = null, val batteryPercent: Int? = null)

/** A sensor a scan heard, by the platform's [identifier] (what pairing it sends back) and its advertised [name]. */
@Immutable data class FoundSensorRow(val identifier: String, val name: String?)

/** Where a kind's scan stands. */
enum class SensorScan {
    Idle,
    /** Looking, for at most `SensorsTimes.SCAN` (record/sensors, A scan pairs one sensor per kind). */
    Looking,
    /** The scan stopped with nothing chosen; Look again starts another. */
    Ended,
}

/** One kind of sensor: its paired one (null for none), and its scan with what it heard, nearest first. */
@Immutable
data class SensorGroup(
    val kind: SensorKind,
    val paired: PairedSensorRow?,
    val scan: SensorScan = SensorScan.Idle,
    val found: ImmutableList<FoundSensorRow> = persistentListOf(),
)

/** Why sensors can't be used now, said with a way to the system's settings. */
enum class BluetoothNotice {
    Off,
    NotAllowed,
}

@Immutable
data class SensorsState(
    /** Every kind the app reads, in order; only heart rate so far. */
    val groups: ImmutableList<SensorGroup>,
    /** Bluetooth is off or refused: the page says so above the groups. */
    val notice: BluetoothNotice? = null,
    /**
     * The app hasn't asked for Bluetooth yet: before sending [SensorsEvent.Look] the UI asks where its platform asks from the UI (Android's
     * permission prompt); iOS asks by itself when the scan starts.
     */
    val asksAccess: Boolean = false,
    /** Drawn as Record's sheet, with Done, rather than as Settings' page, with Back. */
    val sheet: Boolean = false,
    val eventSink: (SensorsEvent) -> Unit,
) : CircuitUiState, SubCircuitUiState {
    /** Whether a scan can start: Bluetooth on and not refused. */
    val canLook: Boolean
        get() = notice == null
}

sealed interface SensorsEvent {
    /** Looks for sensors of [kind] nearby (Look again too), stopping any other scan. */
    data class Look(val kind: SensorKind) : SensorsEvent

    /** Pairs the found sensor [identifier] as the [kind]'s sensor, replacing any other, and stops the scan. */
    data class Choose(val kind: SensorKind, val identifier: String) : SensorsEvent

    /** Forgets the [kind]'s sensor, which disconnects it. */
    data class Forget(val kind: SensorKind) : SensorsEvent

    /** Back on the page, Done on the sheet. */
    data object Close : SensorsEvent
}
