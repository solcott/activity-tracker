package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.location.SensorDevice
import io.github.solcott.activitytracker.location.SensorKind
import io.github.solcott.activitytracker.sensors.BluetoothState
import io.github.solcott.activitytracker.sensors.FoundSensor
import io.github.solcott.activitytracker.sensors.PairedSensors
import io.github.solcott.activitytracker.sensors.SensorHub
import io.github.solcott.activitytracker.sensors.SensorLink
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf

/** A phone's Bluetooth for Settings' tests, which only ask whether sensors are read here ([isSupported]: false on desktop and web). */
class SettingsSensorHub(override val isSupported: Boolean) : SensorHub {
    override fun state(): Flow<BluetoothState> = flowOf(BluetoothState.Available)

    override fun scan(kind: SensorKind): Flow<FoundSensor> = emptyFlow()

    override fun connect(device: SensorDevice): Flow<SensorLink> = emptyFlow()
}

/** The sensors paired on the phone, as Settings' row reads them. */
class SettingsPairedSensors(initial: List<SensorDevice> = emptyList()) : PairedSensors {
    override val paired = MutableStateFlow(initial)

    override suspend fun pair(device: SensorDevice) {
        paired.value = paired.value.filterNot { it.kind == device.kind } + device
    }

    override suspend fun forget(kind: SensorKind) {
        paired.value = paired.value.filterNot { it.kind == kind }
    }
}
