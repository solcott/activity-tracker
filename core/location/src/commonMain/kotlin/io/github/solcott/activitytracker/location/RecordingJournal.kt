package io.github.solcott.activitytracker.location

import kotlin.time.Instant

/**
 * Where a recording is saved as it happens (record/gps-recording), so a killed app, a refused publish or a sign-out never loses it: its
 * start, then every [RecordingEvent] in order, for the account that started it. A recording stays until it's [delete]d, once its activity
 * is queued or the athlete discards it.
 */
interface RecordingJournal {
    /** Starts a recording for [did] at [startedAt] and returns its id. */
    suspend fun begin(did: String, startedAt: Instant): Long

    /** Saves [event] after the recording's earlier ones. Returns only once it's saved. */
    suspend fun append(id: Long, event: RecordingEvent)

    /** [did]'s unfinished recording with its events in order, or null when it has none. */
    suspend fun unfinished(did: String): JournaledRecording?

    /** Deletes the recording, its events and its photos. */
    suspend fun delete(id: Long)

    /** Keeps [photo] with the recording [id] and returns the photo's own id. */
    suspend fun addPhoto(id: Long, photo: RecordingPhoto): Long

    suspend fun removePhoto(photoId: Long)

    /** Keeps [device] as a sensor of the recording [id], replacing what was kept for it (its battery, say) when it connects again. */
    suspend fun useSensor(id: Long, device: SensorDevice)

    /** Keeps [sport] as the sport the recording [id] is of, replacing the one kept before, so a recovered recording keeps it. */
    suspend fun useSport(id: Long, sport: RecordedSport)

    /** Saves nothing: for recorders with no account, and tests that don't look. */
    object None : RecordingJournal {
        override suspend fun begin(did: String, startedAt: Instant): Long = 0

        override suspend fun append(id: Long, event: RecordingEvent) = Unit

        override suspend fun unfinished(did: String): JournaledRecording? = null

        override suspend fun delete(id: Long) = Unit

        override suspend fun addPhoto(id: Long, photo: RecordingPhoto): Long = 0

        override suspend fun removePhoto(photoId: Long) = Unit

        override suspend fun useSensor(id: Long, device: SensorDevice) = Unit

        override suspend fun useSport(id: Long, sport: RecordedSport) = Unit
    }
}

/**
 * A photo taken while recording (record/record-screen-layout): [bytes] already compressed, so it carries no metadata, and where the last
 * fix put it ([latitude], [longitude]), which only the device's map shows. [id] is the journal's, 0 until it's kept.
 */
@Suppress("LongParameterList") // What a kept photo is: its bytes, its size and where it was taken.
class RecordingPhoto(
    val takenAt: Instant,
    val bytes: ByteArray,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val id: Long = 0,
) {
    fun withId(id: Long) = RecordingPhoto(takenAt, bytes, mimeType, width, height, latitude, longitude, id)
}

/** A recording as [RecordingJournal] saved it. */
data class JournaledRecording(
    val id: Long,
    val did: String,
    val startedAt: Instant,
    val events: List<RecordingEvent>,
    val photos: List<RecordingPhoto> = emptyList(),
    /** The sensors used, in the order they first connected. */
    val sensors: List<SensorDevice> = emptyList(),
    /** The sport it was last kept as, or null when none was (a recording saved before sports were kept). */
    val sport: RecordedSport? = null,
) {
    /** The accepted samples, in order. */
    val samples: List<LocationSample>
        get() = events.filterIsInstance<RecordingEvent.Sample>().map { it.sample }

    /** The readings kept, in order. */
    val readings: List<SensorReading>
        get() = events.filterIsInstance<RecordingEvent.Reading>().map { it.reading }
}

/** A [RecordingJournal] in memory, for tests: a new recorder over the same journal is the app started again after it was killed. */
class InMemoryRecordingJournal : RecordingJournal {
    private val recordings = mutableMapOf<Long, JournaledRecording>()
    private var nextId = 1L

    /** Fails every save while set, as a full disk would. */
    var failing = false

    override suspend fun begin(did: String, startedAt: Instant): Long {
        check(!failing) { "disk full" }
        val id = nextId++
        recordings[id] = JournaledRecording(id, did, startedAt, emptyList())
        return id
    }

    override suspend fun append(id: Long, event: RecordingEvent) {
        check(!failing) { "disk full" }
        recordings[id]?.let { recordings[id] = it.copy(events = it.events + event) }
    }

    override suspend fun unfinished(did: String): JournaledRecording? = recordings.values.filter { it.did == did }.maxByOrNull { it.id }

    override suspend fun delete(id: Long) {
        recordings.remove(id)
    }

    private var nextPhotoId = 1L

    override suspend fun addPhoto(id: Long, photo: RecordingPhoto): Long {
        check(!failing) { "disk full" }
        val kept = photo.withId(nextPhotoId++)
        recordings[id]?.let { recordings[id] = it.copy(photos = it.photos + kept) }
        return kept.id
    }

    override suspend fun removePhoto(photoId: Long) {
        for ((id, recording) in recordings.entries.toList()) {
            recordings[id] = recording.copy(photos = recording.photos.filter { it.id != photoId })
        }
    }

    override suspend fun useSensor(id: Long, device: SensorDevice) {
        check(!failing) { "disk full" }
        recordings[id]?.let { recording ->
            val others = recording.sensors.map { if (it.sameSensor(device)) device else it }
            recordings[id] = recording.copy(sensors = if (recording.sensors.any { it.sameSensor(device) }) others else others + device)
        }
    }

    override suspend fun useSport(id: Long, sport: RecordedSport) {
        check(!failing) { "disk full" }
        recordings[id]?.let { recordings[id] = it.copy(sport = sport) }
    }

    /** Every recording still saved. */
    val saved: List<JournaledRecording>
        get() = recordings.values.toList()
}

/**
 * The sport a recording is of: the lexicon's sport and sub-sport tokens, which only mean something together. Kept with the recording so a
 * recovered one comes back as the sport it was recorded as (record/gps-recording).
 */
data class RecordedSport(val sport: String, val subSport: String? = null)
