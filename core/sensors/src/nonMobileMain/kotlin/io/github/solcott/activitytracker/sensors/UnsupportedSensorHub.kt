package io.github.solcott.activitytracker.sensors

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.location.SensorDevice
import io.github.solcott.activitytracker.location.SensorKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf

/** Desktop and web don't record, so they read no sensors; [isSupported] hides Settings' Sensors page. */
@ContributesBinding(AppScope::class)
@Inject
class UnsupportedSensorHub : SensorHub {
    override val isSupported: Boolean = false

    override fun state(): Flow<BluetoothState> = flowOf(BluetoothState.Off)

    override fun scan(kind: SensorKind): Flow<FoundSensor> = emptyFlow()

    override fun connect(device: SensorDevice): Flow<SensorLink> = flowOf(SensorLink.Lost)
}
