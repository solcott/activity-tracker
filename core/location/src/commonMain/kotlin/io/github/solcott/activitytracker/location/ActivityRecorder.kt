package io.github.solcott.activitytracker.location

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * App-scoped so a recording survives navigation. Samples with poor accuracy are dropped; distance and moving time only accumulate while
 * recording, each segment measured from its own first sample ([RecordingState.apply]).
 *
 * Every change (a sample, a pause, a resume) runs one at a time, in the order it was asked for, under [mutex]: a pause tapped while a
 * sample is being applied waits for it, so nothing is counted twice or measured across a pause. Each is saved to [journal] before it's
 * applied, so what [state] shows is never ahead of what a recovery rebuilds; a save that fails isn't applied and sets
 * [RecordingState.saveFailed]. The samples are kept in an append-only list rather than in [state], which holds only totals. [foreground]
 * hears every status change, so a platform can keep the app alive while a recording is in progress.
 */
@SingleIn(AppScope::class)
@Inject
@Suppress("TooManyFunctions") // The recorder's commands, and the ordering and saving every one goes through.
class ActivityRecorder(
    private val tracker: LocationTracker,
    private val clock: Clock,
    private val journal: RecordingJournal = RecordingJournal.None,
    private val foreground: RecordingForeground = RecordingForeground.None,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val sensorFeed: SensorFeed = SensorFeed.None,
) {
    val state: StateFlow<RecordingState>
        field = MutableStateFlow(RecordingState())

    /**
     * The last position the tracker gave, accurate or not, while recording or [watch]ing: what [GpsSignal.of] reads. Null until there's
     * been one.
     */
    val lastFix: StateFlow<LocationSample?>
        field = MutableStateFlow<LocationSample?>(null)

    /** Every accepted position of the recording in progress, in order, for the live map; empty while idle. */
    val track: StateFlow<List<LocationSample>>
        field = MutableStateFlow(emptyList())

    /** The sensors that connected while recording, in the order they first did (record/sensors). */
    val sensors: StateFlow<List<SensorDevice>>
        field = MutableStateFlow(emptyList())

    /** The photos taken while recording, in order, kept with the recording until it's published or discarded. */
    val photos: StateFlow<List<RecordingPhoto>>
        field = MutableStateFlow(emptyList())

    /**
     * The sport the recording is kept as (record/gps-recording): what it started as or was changed to since, and a recovered recording's
     * the one it was recorded as; null while idle, and for a recovered recording saved before sports were kept.
     */
    val sport: StateFlow<RecordedSport?>
        field = MutableStateFlow(null)

    /** Recording outlives any screen, so it runs in the recorder's own scope, on one lane so commands start in the order they're made. */
    private val scope = CoroutineScope(SupervisorJob() + dispatcher.limitedParallelism(1))
    private val mutex = Mutex()

    /** Every accepted sample, in order. Only touched under [mutex]. */
    private val samples = mutableListOf<LocationSample>()

    /** Every reading kept while recording, in order. Only touched under [mutex]. */
    private val readings = mutableListOf<SensorReading>()
    private var collector: Job? = null

    /** The journal's id for the recording in progress; null when idle or not saved. */
    private var recordingId: Long? = null

    /**
     * Listens for positions until cancelled, only to show the signal ([lastFix]) before recording starts: nothing is recorded. The record
     * screen runs it while idle, so Start can wait for a fix. A fix from before it began (an earlier visit) is dropped, so the signal reads
     * Searching until a fresh one comes in.
     */
    suspend fun watch() {
        lastFix.value = null
        tracker.updates().collect { lastFix.value = it }
    }

    /** Ends the current lap and starts the next, while recording. */
    fun lap() {
        val now = clock.now()
        command { record(RecordingEvent.Lap(now)) }
    }

    /**
     * Keeps [photo] (already compressed) with the recording in progress, placed at the last fix; false while idle, when the journal
     * couldn't save it, or once the recording holds [maxPhotos].
     */
    suspend fun addPhoto(photo: RecordingPhoto, maxPhotos: Int): Boolean = mutex.withLock {
        if (state.value.status == RecordingState.Status.Idle || photos.value.size >= maxPhotos) return false
        val fix = state.value.last ?: lastFix.value
        val placed = RecordingPhoto(photo.takenAt, photo.bytes, photo.mimeType, photo.width, photo.height, fix?.latitude, fix?.longitude)
        val id = recordingId
        val kept =
            if (id == null) placed.withId(nextPhotoId++) else saving { journal.addPhoto(id, placed) }?.let(placed::withId) ?: return false
        photos.value += kept
        true
    }

    /** Drops a photo taken while recording (Undo, or removed on the Save step). */
    suspend fun removePhoto(photoId: Long) = mutex.withLock {
        if (recordingId != null) saving { journal.removePhoto(photoId) }
        photos.value = photos.value.filter { it.id != photoId }
    }

    /** Ids for photos of a recording with no journal (no account), counted here instead. */
    private var nextPhotoId = 1L

    /**
     * Starts recording [sport] for the account [did], unless a recording is already in progress, paused or recovered. The sport is kept
     * with it, so it comes back as that sport if the app is killed.
     */
    fun start(did: String? = null, sport: RecordedSport? = null) {
        val now = clock.now()
        command {
            if (state.value.status != RecordingState.Status.Idle) return@command
            clearRecording()
            val id = did?.let { saving { journal.begin(it, now) } }
            if (did != null && id == null) {
                setState(RecordingState(saveFailed = true))
                return@command
            }
            recordingId = id
            if (sport != null) keepSport(sport)
            setState(RecordingState.started(did, now))
            collect()
        }
    }

    /** Keeps [sport] as the recording's from now on, when there's a recording; a recovered one's too, once the athlete changes it. */
    fun useSport(sport: RecordedSport) {
        command {
            if (state.value.status != RecordingState.Status.Idle && this.sport.value != sport) keepSport(sport)
        }
    }

    /** Saves [sport] with the recording and shows it; a sport that couldn't be saved stays as it was. Only called under [mutex]. */
    private suspend fun keepSport(sport: RecordedSport) {
        val id = recordingId
        if (id != null && saving { journal.useSport(id, sport) } == null) return
        this.sport.value = sport
    }

    fun pause() {
        val now = clock.now()
        command { record(RecordingEvent.Paused(now)) }
    }

    /** Resumes a paused recording, or a recovered one: the time since it stopped counts as paused. */
    fun resume() {
        val now = clock.now()
        command {
            if (state.value.status != RecordingState.Status.Paused) return@command
            if (record(RecordingEvent.Resumed(now))) collect()
        }
    }

    /**
     * Pauses the recording, stops listening for positions, and returns what was recorded, or null when nothing is. It stays saved and
     * paused until [finished] (its activity is queued) or [discard], so a publish that's refused loses nothing.
     */
    suspend fun finish(): RecordingResult? = mutex.withLock {
        if (state.value.status == RecordingState.Status.Idle) return null
        stopCollecting()
        val now = clock.now()
        record(RecordingEvent.Paused(now))
        result(now)
    }

    /** What's recorded so far, without pausing or saving anything, or null while idle: for a trim offered before finishing. */
    suspend fun snapshot(): RecordingResult? = mutex.withLock {
        if (state.value.status == RecordingState.Status.Idle) null else result(clock.now())
    }

    /** Forgets the recording once its activity is queued for publishing. */
    suspend fun finished() = forget()

    /** Forgets the recording: nothing of it is left on the device. */
    suspend fun discard() = forget()

    /**
     * Offers back [did]'s unfinished recording, if it has one: rebuilt from the journal, paused at its last event,
     * [RecordingState.recovered] until it's resumed. Nothing listens for positions until then. A recording of [did]'s still in progress
     * (its session expired and it kept going) is left as it is, and so is one with no account. One of another account's stops first, kept
     * for that account as if it had signed out.
     */
    suspend fun recover(did: String) = mutex.withLock {
        val current = state.value
        if (current.status != RecordingState.Status.Idle) {
            if (current.did == null || current.did == did) return@withLock
            stopForSignOut()
        }
        val saved = saving { journal.unfinished(did) } ?: return@withLock
        clearRecording()
        samples += saved.samples
        readings += saved.readings
        track.value = samples.toList()
        photos.value = saved.photos
        sensors.value = saved.sensors
        sport.value = saved.sport
        recordingId = saved.id
        // It stopped at its last event; saving that pause keeps the gap out of its time however many more times it's recovered.
        if (saved.events.lastOrNull() !is RecordingEvent.Paused) {
            saving { journal.append(saved.id, RecordingEvent.Paused(saved.events.lastOrNull()?.at ?: saved.startedAt)) }
        }
        setState(RecordingState.replay(saved.did, saved.startedAt, saved.events))
    }

    /** Stops recording as its account signs out, keeping it saved to be offered back when that account signs in again. */
    suspend fun suspendForSignOut() = mutex.withLock { stopForSignOut() }

    /** [suspendForSignOut], under [mutex]. */
    private suspend fun stopForSignOut() {
        if (state.value.status == RecordingState.Status.Idle) return
        stopCollecting()
        record(RecordingEvent.Paused(clock.now()))
        clearRecording()
        recordingId = null
        setState(RecordingState())
    }

    /** Applies a sample from the tracker, unless it's too inaccurate. Exposed for tests. */
    internal suspend fun onSample(sample: LocationSample) = mutex.withLock {
        lastFix.value = sample
        if ((sample.accuracy ?: 0.0) > RecordingState.MAX_ACCURACY_M) return@withLock
        record(RecordingEvent.Sample(sample))
    }

    /** Keeps [reading] while recording; one while paused or idle changes nothing and isn't saved. */
    internal suspend fun onReading(reading: SensorReading) = mutex.withLock { record(RecordingEvent.Reading(reading)) }

    /** Keeps [device] as a sensor of the recording in progress, with what it reports now. */
    internal suspend fun onSensor(device: SensorDevice) = mutex.withLock {
        if (state.value.status == RecordingState.Status.Idle) return@withLock
        val id = recordingId
        if (id != null && saving { journal.useSensor(id, device) } == null) {
            setState(state.value.copy(saveFailed = true))
            return@withLock
        }
        val known = sensors.value
        sensors.value = if (known.any { it.sameSensor(device) }) known.map { if (it.sameSensor(device)) device else it } else known + device
    }

    private fun result(endedAt: kotlin.time.Instant) =
        RecordingResult(state.value, endedAt, samples.toList(), readings.toList(), sensors.value)

    /** Forgets the recording's samples, readings, photos and sensors. Only called under [mutex]. */
    private fun clearRecording() {
        samples.clear()
        readings.clear()
        track.value = emptyList()
        photos.value = emptyList()
        sensors.value = emptyList()
        sport.value = null
    }

    /**
     * Saves [event] and applies it, keeping the sample if it was accepted; false when it changes nothing or couldn't be saved. Only called
     * under [mutex].
     */
    private suspend fun record(event: RecordingEvent): Boolean {
        val before = state.value
        val after = before.apply(event)
        val saved = after != before && recordingId.let { id -> id == null || saving { journal.append(id, event) } != null }
        when {
            saved -> {
                when (event) {
                    is RecordingEvent.Sample -> {
                        samples += event.sample
                        track.value = samples.toList()
                    }
                    is RecordingEvent.Reading -> readings += event.reading
                    else -> Unit
                }
                setState(after.copy(saveFailed = false))
            }
            after != before -> setState(before.copy(saveFailed = true))
        }
        return saved
    }

    private suspend fun forget() = mutex.withLock {
        stopCollecting()
        recordingId?.let { id -> saving { journal.delete(id) } }
        recordingId = null
        clearRecording()
        lastFix.value = null
        setState(RecordingState())
    }

    private fun setState(next: RecordingState) {
        val previous = state.value.status
        state.value = next
        if (next.status != previous) foreground.statusChanged(next.status)
    }

    /** [block]'s result, or null when the journal failed, which [RecordingState.saveFailed] shows. Cancellation still propagates. */
    @Suppress("SwallowedException", "TooGenericExceptionCaught") // The failure is the state the athlete sees; the recording goes on.
    private suspend fun <T : Any> saving(block: suspend () -> T?): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }

    private fun collect() {
        if (collector?.isActive == true) return
        collector = scope.launch {
            launch { sensorFeed.connected.collect { onSensor(it) } }
            launch { sensorFeed.readings.collect { onReading(it) } }
            tracker.updates().collect { onSample(it) }
        }
    }

    private fun stopCollecting() {
        collector?.cancel()
        collector = null
    }

    private fun command(block: suspend () -> Unit) {
        scope.launch { mutex.withLock { block() } }
    }
}
