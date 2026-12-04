package io.github.solcott.activitytracker.sensors

import io.github.solcott.activitytracker.location.SensorDevice
import io.github.solcott.activitytracker.location.SensorKind
import io.github.solcott.activitytracker.location.SensorReading
import kotlinx.coroutines.flow.Flow

/** A sensor a scan heard: the platform's [identifier], its advertised [name], and its signal strength in dBm (nearer is higher). */
data class FoundSensor(val kind: SensorKind, val identifier: String, val name: String?, val rssi: Int)

/** Whether Bluetooth can be used now (record/sensors, Bluetooth access is asked for when pairing). */
enum class BluetoothState {
    Available,
    /** Turned off on the phone. */
    Off,
    /** The app hasn't asked for Bluetooth yet: looking for sensors asks (record/sensors, Bluetooth access is asked for when pairing). */
    NotAsked,
    /** The athlete refused Bluetooth: only the system's settings can allow it now. */
    NotAllowed,
}

/** What one connection to a sensor says, in order: [Connecting], [Connected] with its device information, its [Reading]s, then [Lost]. */
sealed interface SensorLink {
    data object Connecting : SensorLink

    data class Connected(val device: SensorDevice) : SensorLink

    data class Reading(val reading: SensorReading) : SensorLink

    /** The sensor stopped answering, or couldn't be reached; the flow ends here, and the caller decides whether to try again. */
    data object Lost : SensorLink
}

/** Bluetooth's state and access on this platform, for [SensorHub.state]. */
interface BluetoothAccess {
    fun state(): BluetoothState

    /** The app has asked for Bluetooth (the UI's prompt answered), so a missing grant reads as refused from now on. */
    fun asked() {}
}

/** The phone's Bluetooth, for sensors (record/sensors). Kable on Android and iOS; unsupported on desktop and web. */
interface SensorHub {
    /** Whether this platform reads sensors at all. False on desktop and web, which don't record. */
    val isSupported: Boolean

    /** Bluetooth's state, as it changes. */
    fun state(): Flow<BluetoothState>

    /**
     * The UI asked the athlete for Bluetooth: [BluetoothState.NotAsked] reads as [BluetoothState.NotAllowed] from now on unless granted.
     */
    fun accessAsked() {}

    /** Sensors of [kind] advertising nearby, each as it's heard (a sensor may be heard again with a new signal strength). */
    fun scan(kind: SensorKind): Flow<FoundSensor>

    /** Connects to [device] by its identifier, without scanning, and follows the connection until it's lost or the flow is cancelled. */
    fun connect(device: SensorDevice): Flow<SensorLink>
}

/**
 * The sensors paired on this phone (record/sensors, Paired sensors are remembered on the device): one per kind, for every account here,
 * kept across sign-out until forgotten. Never synced.
 */
interface PairedSensors {
    /** Every paired sensor, as pairing and forgetting change them. */
    val paired: Flow<List<SensorDevice>>

    /** Pairs [device], replacing any sensor of its kind; also keeps newer device information for the same sensor. */
    suspend fun pair(device: SensorDevice)

    /** Forgets the sensor paired for [kind], if any. */
    suspend fun forget(kind: SensorKind)
}
