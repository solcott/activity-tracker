package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.app.record.ActivityTypeChoices
import io.github.solcott.activitytracker.app.record.NewDeviceChoices
import io.github.solcott.activitytracker.data.gear.PastImportsMatcher
import io.github.solcott.activitytracker.location.SensorDevice
import io.github.solcott.activitytracker.location.SensorKind
import io.github.solcott.activitytracker.sensors.BluetoothState
import io.github.solcott.activitytracker.sensors.FoundSensor
import io.github.solcott.activitytracker.sensors.PairedSensors
import io.github.solcott.activitytracker.sensors.SensorHub
import io.github.solcott.activitytracker.sensors.SensorLink
import io.github.solcott.activitytracker.sensors.SensorSession
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf

// Record's producers over SessionTestFixture's repositories, here beside record's presenters until record has its own modules.

/** The type picker's producer, as Metro injects it into the record, manual entry and import presenters. */
val SessionTestFixture.Repos.typeChoices: ActivityTypeChoices
    get() = ActivityTypeChoices(recentTypes)

/** The import's new-device prompt, as Metro injects it into the import presenter. */
val SessionTestFixture.Repos.newDeviceChoices: NewDeviceChoices
    get() =
        NewDeviceChoices(
            gear,
            gearCollections,
            gearDefaults,
            PastImportsMatcher(devices, places, gear, feed, manager),
            Clock.System,
        )

/** No sensor paired: Record's tests that aren't about heart rate. */
val NoSensors: SensorSession by lazy { SensorSession(TestSensorHub(), TestPairedSensors()) }

/** A phone's Bluetooth whose sensors answer as [links] says for each connection. */
class TestSensorHub(private val links: (SensorDevice) -> Flow<SensorLink> = { emptyFlow() }) : SensorHub {
    override val isSupported = true

    override fun state(): Flow<BluetoothState> = flowOf(BluetoothState.Available)

    override fun scan(kind: SensorKind): Flow<FoundSensor> = emptyFlow()

    override fun connect(device: SensorDevice): Flow<SensorLink> = links(device)
}

/** The sensors paired on the phone. */
class TestPairedSensors(initial: List<SensorDevice> = emptyList()) : PairedSensors {
    override val paired = MutableStateFlow(initial)

    override suspend fun pair(device: SensorDevice) {
        paired.value = paired.value.filterNot { it.kind == device.kind } + device
    }

    override suspend fun forget(kind: SensorKind) {
        paired.value = paired.value.filterNot { it.kind == kind }
    }
}
