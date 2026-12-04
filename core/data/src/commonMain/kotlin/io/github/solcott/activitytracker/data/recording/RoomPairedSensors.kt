package io.github.solcott.activitytracker.data.recording

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.PairedSensorEntity
import io.github.solcott.activitytracker.location.SensorDevice
import io.github.solcott.activitytracker.location.SensorKind
import io.github.solcott.activitytracker.sensors.PairedSensors
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** [PairedSensors] in Room (`paired_sensor`), one row per kind and no account column: a strap is paired to the phone, not the account. */
@ContributesBinding(AppScope::class)
@Inject
class RoomPairedSensors(private val db: AppDatabase, private val clock: Clock) : PairedSensors {
    override val paired: Flow<List<SensorDevice>> =
        db.pairedSensors().observe().map { rows ->
            rows.mapNotNull { row ->
                val kind = SensorKind.entries.firstOrNull { it.name == row.kind } ?: return@mapNotNull null
                SensorDevice(
                    kind,
                    row.identifier,
                    row.name,
                    row.manufacturer,
                    row.model,
                    row.serialNumber,
                    row.firmware,
                    row.batteryPercent,
                )
            }
        }

    override suspend fun pair(device: SensorDevice) {
        val existing = db.pairedSensors().get(device.kind.name)
        // The same sensor connecting again keeps when it was paired; a different one is newly paired.
        val pairedAt = existing?.takeIf { it.identifier == device.identifier }?.pairedAt ?: clock.now().toEpochMilliseconds()
        db.pairedSensors()
            .put(
                PairedSensorEntity(
                    kind = device.kind.name,
                    identifier = device.identifier,
                    name = device.name,
                    manufacturer = device.manufacturer,
                    model = device.model,
                    serialNumber = device.serialNumber,
                    firmware = device.firmware,
                    batteryPercent = device.batteryPercent,
                    pairedAt = pairedAt,
                ),
            )
    }

    override suspend fun forget(kind: SensorKind) = db.pairedSensors().delete(kind.name)
}
