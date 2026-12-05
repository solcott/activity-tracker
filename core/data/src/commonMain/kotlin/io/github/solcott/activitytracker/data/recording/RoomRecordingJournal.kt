package io.github.solcott.activitytracker.data.recording

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.RecordingEntity
import io.github.solcott.activitytracker.data.db.RecordingEventEntity
import io.github.solcott.activitytracker.data.db.RecordingPhotoEntity
import io.github.solcott.activitytracker.data.db.RecordingSensorEntity
import io.github.solcott.activitytracker.location.JournaledRecording
import io.github.solcott.activitytracker.location.LocationSample
import io.github.solcott.activitytracker.location.ReadingChannel
import io.github.solcott.activitytracker.location.RecordedSport
import io.github.solcott.activitytracker.location.RecordingEvent
import io.github.solcott.activitytracker.location.RecordingJournal
import io.github.solcott.activitytracker.location.RecordingPhoto
import io.github.solcott.activitytracker.location.SensorDevice
import io.github.solcott.activitytracker.location.SensorKind
import io.github.solcott.activitytracker.location.SensorReading
import kotlin.time.Instant

/**
 * Saves recordings in Room (`recording`, `recording_event`), one row per event, keyed by the account that started each. Every platform
 * binds it; only phones record.
 */
@ContributesBinding(AppScope::class)
@Inject
class RoomRecordingJournal(private val db: AppDatabase) : RecordingJournal {
    override suspend fun begin(did: String, startedAt: Instant): Long =
        db.recordings().begin(RecordingEntity(did = did, startedAt = startedAt.toEpochMilliseconds()))

    override suspend fun append(id: Long, event: RecordingEvent) {
        val sample = (event as? RecordingEvent.Sample)?.sample
        db.recordings()
            .append(
                recordingId = id,
                kind =
                    when (event) {
                        is RecordingEvent.Sample -> RecordingEventEntity.KIND_SAMPLE
                        is RecordingEvent.Paused -> RecordingEventEntity.KIND_PAUSED
                        is RecordingEvent.Resumed -> RecordingEventEntity.KIND_RESUMED
                        is RecordingEvent.Lap -> RecordingEventEntity.KIND_LAP
                        is RecordingEvent.Reading -> RecordingEventEntity.KIND_READING
                    },
                at = event.at.toEpochMilliseconds(),
                latitude = sample?.latitude,
                longitude = sample?.longitude,
                altitude = sample?.altitude,
                speed = sample?.speed,
                accuracy = sample?.accuracy,
                channel = (event as? RecordingEvent.Reading)?.reading?.channel?.name,
                value = (event as? RecordingEvent.Reading)?.reading?.value,
            )
    }

    override suspend fun useSensor(id: Long, device: SensorDevice) =
        db.recordings()
            .useSensor(
                RecordingSensorEntity(
                    recordingId = id,
                    kind = device.kind.name,
                    identifier = device.identifier,
                    seq = 0,
                    name = device.name,
                    manufacturer = device.manufacturer,
                    model = device.model,
                    serialNumber = device.serialNumber,
                    firmware = device.firmware,
                    batteryPercent = device.batteryPercent,
                ),
            )

    override suspend fun useSport(id: Long, sport: RecordedSport) = db.recordings().useSport(id, sport.sport, sport.subSport)

    override suspend fun unfinished(did: String): JournaledRecording? {
        val recording = db.recordings().latest(did) ?: return null
        val events = db.recordings().events(recording.id).mapNotNull(::eventOf)
        val photos =
            db.recordings().photos(recording.id).map {
                RecordingPhoto(
                    Instant.fromEpochMilliseconds(it.takenAt),
                    it.bytes,
                    it.mimeType,
                    it.width,
                    it.height,
                    it.latitude,
                    it.longitude,
                    it.id,
                )
            }
        val sensors =
            db.recordings().sensors(recording.id).mapNotNull { row ->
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
        return JournaledRecording(
            recording.id,
            recording.did,
            Instant.fromEpochMilliseconds(recording.startedAt),
            events,
            photos,
            sensors,
            sport = recording.sport?.let { RecordedSport(it, recording.subSport) },
        )
    }

    override suspend fun delete(id: Long) = db.recordings().delete(id)

    override suspend fun addPhoto(id: Long, photo: RecordingPhoto): Long =
        db.recordings()
            .addPhoto(
                RecordingPhotoEntity(
                    recordingId = id,
                    takenAt = photo.takenAt.toEpochMilliseconds(),
                    bytes = photo.bytes,
                    mimeType = photo.mimeType,
                    width = photo.width,
                    height = photo.height,
                    latitude = photo.latitude,
                    longitude = photo.longitude,
                ),
            )

    override suspend fun removePhoto(photoId: Long) = db.recordings().removePhoto(photoId)

    /** The event a row holds; null for a kind this version doesn't know or a sample row without a position. */
    private fun eventOf(row: RecordingEventEntity): RecordingEvent? {
        val at = Instant.fromEpochMilliseconds(row.at)
        return when (row.kind) {
            RecordingEventEntity.KIND_SAMPLE ->
                if (row.latitude == null || row.longitude == null) null
                else RecordingEvent.Sample(LocationSample(row.latitude, row.longitude, row.altitude, row.speed, row.accuracy, at))
            RecordingEventEntity.KIND_PAUSED -> RecordingEvent.Paused(at)
            RecordingEventEntity.KIND_RESUMED -> RecordingEvent.Resumed(at)
            RecordingEventEntity.KIND_LAP -> RecordingEvent.Lap(at)
            RecordingEventEntity.KIND_READING -> {
                val channel = ReadingChannel.entries.firstOrNull { it.name == row.channel }
                if (channel == null || row.value == null) null else RecordingEvent.Reading(SensorReading(at, channel, row.value))
            }
            else -> null
        }
    }
}
