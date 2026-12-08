package io.github.solcott.activitytracker.data.recording

import io.github.solcott.activitytracker.data.db.PairedSensorEntity
import io.github.solcott.activitytracker.data.db.RecordingSensorEntity
import io.github.solcott.activitytracker.data.db.SensorRow
import io.github.solcott.activitytracker.location.SensorDevice
import io.github.solcott.activitytracker.location.SensorKind

/** The sensor a row holds; null for a kind this version doesn't know. */
internal fun SensorRow.toDevice(): SensorDevice? {
    val kind = SensorKind.entries.firstOrNull { it.name == kind } ?: return null
    return SensorDevice(kind, identifier, name, manufacturer, model, serialNumber, firmware, batteryPercent)
}

/** This sensor as the one paired for its kind, paired at [pairedAt] (epoch millis). */
internal fun SensorDevice.toPairedRow(pairedAt: Long) =
    PairedSensorEntity(
        kind = kind.name,
        identifier = identifier,
        name = name,
        manufacturer = manufacturer,
        model = model,
        serialNumber = serialNumber,
        firmware = firmware,
        batteryPercent = batteryPercent,
        pairedAt = pairedAt,
    )

/** This sensor as one recording [recordingId] used; the DAO assigns its [RecordingSensorEntity.seq]. */
internal fun SensorDevice.toRecordingRow(recordingId: Long) =
    RecordingSensorEntity(
        recordingId = recordingId,
        kind = kind.name,
        identifier = identifier,
        seq = 0,
        name = name,
        manufacturer = manufacturer,
        model = model,
        serialNumber = serialNumber,
        firmware = firmware,
        batteryPercent = batteryPercent,
    )
