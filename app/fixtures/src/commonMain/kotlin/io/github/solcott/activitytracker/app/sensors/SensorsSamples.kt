package io.github.solcott.activitytracker.app.sensors

import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.location.SensorKind
import kotlinx.collections.immutable.persistentListOf

/**
 * Sensors' states (record/sensors): a strap connected, none paired, a scan running and one that heard nothing, and Bluetooth off or
 * refused.
 */
object SensorsSamples {
    private val polar = PairedSensorRow("Polar H10 A1B2C3", SensorConnection.Connected, rate = 142, batteryPercent = 80)

    private fun state(group: SensorGroup, notice: BluetoothNotice? = null, sheet: Boolean = false) =
        SensorsState(groups = persistentListOf(group), notice = notice, sheet = sheet, eventSink = {})

    val connected: SensorsState
        get() = state(SensorGroup(SensorKind.HeartRate, polar))

    val none: SensorsState
        get() = state(SensorGroup(SensorKind.HeartRate, null))

    val looking: SensorsState
        get() =
            state(
                SensorGroup(
                    SensorKind.HeartRate,
                    PairedSensorRow("Polar H10 A1B2C3", SensorConnection.Idle, batteryPercent = 80),
                    SensorScan.Looking,
                    persistentListOf(FoundSensorRow("CC:DD", "HRM-Pro:123456"), FoundSensorRow("EE:FF", null)),
                ),
            )

    val nothingFound: SensorsState
        get() = state(SensorGroup(SensorKind.HeartRate, null, SensorScan.Ended))

    val lost: SensorsState
        get() = state(SensorGroup(SensorKind.HeartRate, polar.copy(connection = SensorConnection.Lost, rate = null)), sheet = true)

    val all: Map<String, SensorsState>
        get() =
            mapOf(
                SampleKind.LOADED to connected,
                "none" to none,
                "looking" to looking,
                "nothingFound" to nothingFound,
                "lost" to lost,
                "bluetoothOff" to state(SensorGroup(SensorKind.HeartRate, null), BluetoothNotice.Off),
                "notAllowed" to state(SensorGroup(SensorKind.HeartRate, null), BluetoothNotice.NotAllowed),
            )
}
