package io.github.solcott.activitytracker.location

import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** What happens to a recording, in order: what [RecordingState.apply] folds and the journal keeps. */
sealed interface RecordingEvent {
    val at: Instant

    /** An accepted position. */
    data class Sample(val sample: LocationSample) : RecordingEvent {
        override val at: Instant
            get() = sample.time
    }

    data class Paused(override val at: Instant) : RecordingEvent

    /** A resume starts a new segment: nothing is measured across it. */
    data class Resumed(override val at: Instant) : RecordingEvent

    /** The athlete marked a lap: the current one ends and the next starts here. */
    data class Lap(override val at: Instant) : RecordingEvent

    /** A connected sensor's reading (record/sensors), kept only while recording. */
    data class Reading(val reading: SensorReading) : RecordingEvent {
        override val at: Instant
            get() = reading.at
    }
}

/**
 * Heart rate so far while recording: the [latest] reading and when it came, what the average and maximum are made of, for the whole
 * recording and the current lap, and the time spent at each rate ([millisByBpm]), from which any zones' times follow ([millisInZones]).
 * Folded from the recording's events, so a recovered recording has them all.
 */
data class HeartTotals(
    val latest: Int? = null,
    val latestAt: Instant? = null,
    val sum: Long = 0,
    val count: Int = 0,
    val max: Int? = null,
    val lapSum: Long = 0,
    val lapCount: Int = 0,
    /**
     * Milliseconds spent at each rate: a reading counts for the time until the next, at most [STALE], so a gap adds nothing, and never
     * across a pause.
     */
    val millisByBpm: Map<Int, Long> = emptyMap(),
    /** When the [latest] reading's time started counting; null before the first and after a pause, so the next reading starts afresh. */
    val countingFrom: Instant? = null,
) {
    val average: Int?
        get() = if (count > 0) ((sum + count / 2) / count).toInt() else null

    val lapAverage: Int?
        get() = if (lapCount > 0) ((lapSum + lapCount / 2) / lapCount).toInt() else null

    /** The latest reading if it came within [STALE] of [now], else null: an old reading counts as none (record/sensors). */
    fun current(now: Instant): Int? = latest?.takeIf { latestAt != null && now - latestAt <= STALE }

    /** The time in each zone, by zone, of zones starting at [lows] (ascending): a rate below them all counts in the first. */
    fun millisInZones(lows: List<Int>): List<Long> {
        val millis = LongArray(lows.size)
        if (lows.isEmpty()) return emptyList()
        millisByBpm.forEach { (bpm, ms) -> millis[zoneIndex(bpm, lows)] += ms }
        return millis.toList()
    }

    internal fun add(reading: SensorReading) =
        copy(
            millisByBpm = counted(reading.at),
            countingFrom = reading.at,
            latest = reading.value,
            latestAt = reading.at,
            sum = sum + reading.value,
            count = count + 1,
            max = maxOf(max ?: reading.value, reading.value),
            lapSum = lapSum + reading.value,
            lapCount = lapCount + 1,
        )

    internal fun newLap() = copy(lapSum = 0, lapCount = 0)

    /** Paused [at]: the latest reading counts until then, at most [STALE], and the time until the next reading isn't counted. */
    internal fun paused(at: Instant) = copy(millisByBpm = counted(at), countingFrom = null)

    /** [millisByBpm] with the time from [countingFrom] to [at], at most [STALE], added to the [latest] rate. */
    private fun counted(at: Instant): Map<Int, Long> {
        val from = countingFrom ?: return millisByBpm
        val bpm = latest ?: return millisByBpm
        if (at <= from) return millisByBpm
        val span = minOf(at - from, STALE).inWholeMilliseconds
        return millisByBpm + (bpm to (millisByBpm[bpm] ?: 0L) + span)
    }

    companion object {
        /** How old a reading may be and still count. */
        val STALE: Duration = 5.seconds

        /** The zone [bpm] falls in, of zones starting at [lows]: the last whose low it reaches, the first below them all. */
        fun zoneIndex(bpm: Int, lows: List<Int>): Int = lows.indexOfLast { bpm >= it }.coerceAtLeast(0)
    }
}

/** Where a lap after the first started: when, the recording's active time, distance and moving time at that moment. */
data class LapMark(val at: Instant, val active: Duration, val distanceMeters: Double, val movingMillis: Long)

/** One lap's totals: its [number] (from 1), when it started, how long it ran while not paused, how far and how long moving. */
data class LapTotals(val number: Int, val startedAt: Instant, val active: Duration, val distanceMeters: Double, val movingMillis: Long)

/**
 * Live recording state, folded from [RecordingEvent]s ([apply]) so a recording rebuilt from its journal is exactly what the athlete saw.
 * Totals count only what was recorded while not paused: each segment (from a start or a resume) is measured from its own first sample.
 */
data class RecordingState(
    val status: Status = Status.Idle,
    val startedAt: Instant? = null,
    /** Accumulated time while not paused, excluding the current running segment. */
    val activeBeforeSegment: Duration = Duration.ZERO,
    val segmentStartedAt: Instant? = null,
    val distanceMeters: Double = 0.0,
    /**
     * Time spent moving, in milliseconds, summed exactly: fixes are rarely a whole second apart, so whole seconds per step would lose most
     * of it.
     */
    val movingMillis: Long = 0,
    val elevationGainMeters: Double = 0.0,
    val maxSpeedMps: Double = 0.0,
    /** The current segment: 0 from the start, one more at each resume. */
    val segment: Int = 0,
    /** The current segment's last accepted sample; null at its start, so nothing is measured from before a pause. */
    val last: LocationSample? = null,
    /** The altitude climbs are measured from, moved only past [ELEVATION_HYSTERESIS_M] so GPS jitter doesn't add up. */
    val climbBase: Double? = null,
    val sampleCount: Int = 0,
    /** The account recording it; null while idle. */
    val did: String? = null,
    /** Rebuilt from the journal after the app stopped, not yet resumed: the athlete chooses to resume, save or discard it. */
    val recovered: Boolean = false,
    /** The last change couldn't be saved to the device (a full disk, say), so it wasn't applied either. */
    val saveFailed: Boolean = false,
    /** Where each lap after the first started, in order; empty while the recording is one lap. */
    val laps: List<LapMark> = emptyList(),
    /** Heart rate read while recording; empty without a sensor. */
    val heart: HeartTotals = HeartTotals(),
) {
    enum class Status {
        Idle,
        Recording,
        Paused,
    }

    /** [movingMillis] in whole seconds, rounded once. */
    val movingSeconds: Long
        get() = (movingMillis + MILLIS_PER_SECOND / 2) / MILLIS_PER_SECOND

    /** Whether this is [did]'s recording, recorded or paused, so signing in as [did] belongs on the record screen. */
    fun inProgressFor(did: String): Boolean = status != Status.Idle && this.did == did

    fun elapsed(now: Instant): Duration = activeBeforeSegment + (segmentStartedAt?.let { now - it } ?: Duration.ZERO)

    /**
     * Every lap's totals at [now], in order, the current one last: one lap spanning the recording until a lap is marked. Empty while idle.
     */
    fun lapTotals(now: Instant): List<LapTotals> {
        val begun = startedAt ?: return emptyList()
        val starts = listOf(LapMark(begun, Duration.ZERO, 0.0, 0)) + laps
        val end = LapMark(now, elapsed(now), distanceMeters, movingMillis)
        return starts.mapIndexed { index, start ->
            val next = starts.getOrNull(index + 1) ?: end
            LapTotals(
                number = index + 1,
                startedAt = start.at,
                active = next.active - start.active,
                distanceMeters = next.distanceMeters - start.distanceMeters,
                movingMillis = next.movingMillis - start.movingMillis,
            )
        }
    }

    /** This state after [event]. Pure, so the recorder and a replay of the journal agree. */
    fun apply(event: RecordingEvent): RecordingState =
        when (event) {
            is RecordingEvent.Sample -> if (status == Status.Recording) accept(event.sample) else this
            is RecordingEvent.Paused ->
                if (status != Status.Recording) this
                else
                    copy(
                        status = Status.Paused,
                        activeBeforeSegment = elapsed(event.at),
                        segmentStartedAt = null,
                        last = null,
                        heart = heart.paused(event.at),
                    )
            is RecordingEvent.Lap ->
                if (status != Status.Recording) this
                else copy(laps = laps + LapMark(event.at, elapsed(event.at), distanceMeters, movingMillis), heart = heart.newLap())
            is RecordingEvent.Reading -> if (status != Status.Recording) this else accept(event.reading)
            is RecordingEvent.Resumed ->
                if (status != Status.Paused) this
                else
                    copy(
                        status = Status.Recording,
                        segmentStartedAt = event.at,
                        segment = segment + 1,
                        last = null,
                        climbBase = null,
                        recovered = false,
                    )
        }

    private fun accept(reading: SensorReading): RecordingState =
        when (reading.channel) {
            ReadingChannel.HeartRate -> copy(heart = heart.add(reading))
        }

    private fun accept(sample: LocationSample): RecordingState {
        val previous = last
        val step = previous?.let { TrackMath.distanceMeters(it, sample) } ?: 0.0
        // A fix dated before the last (a clock adjustment) counts no time.
        val millis = previous?.let { (sample.time - it.time).inWholeMilliseconds }?.coerceAtLeast(0) ?: 0
        val speed = sample.speed ?: if (millis > 0) step * MILLIS_PER_SECOND / millis else 0.0
        val altitude = sample.altitude
        val base = climbBase
        val climb = if (altitude != null && base != null && altitude - base > ELEVATION_HYSTERESIS_M) altitude - base else 0.0
        val nextBase = if (altitude != null && (base == null || abs(altitude - base) > ELEVATION_HYSTERESIS_M)) altitude else base
        return copy(
            distanceMeters = distanceMeters + step,
            movingMillis = movingMillis + if (MovingTime.isMoving(speed)) millis else 0,
            elevationGainMeters = elevationGainMeters + climb,
            maxSpeedMps = maxOf(maxSpeedMps, speed),
            last = sample,
            climbBase = nextBase,
            sampleCount = sampleCount + 1,
        )
    }

    companion object {
        const val MAX_ACCURACY_M = 50.0
        private const val ELEVATION_HYSTERESIS_M = 3.0
        private const val MILLIS_PER_SECOND = 1000L

        /** A recording started at [startedAt] by [did]. */
        fun started(did: String?, startedAt: Instant) =
            RecordingState(status = Status.Recording, startedAt = startedAt, segmentStartedAt = startedAt, did = did)

        /**
         * A recording rebuilt from its [events]: paused at its last event if it was recording then, so the time since counts as paused once
         * it's resumed.
         */
        fun replay(did: String, startedAt: Instant, events: List<RecordingEvent>): RecordingState {
            val folded = events.fold(started(did, startedAt)) { state, event -> state.apply(event) }
            val end = events.lastOrNull()?.at ?: startedAt
            return folded.apply(RecordingEvent.Paused(end)).copy(recovered = true)
        }
    }
}

/**
 * A finished recording: its state, when it ended, every accepted sample in order, every reading kept while recording, and the sensors that
 * gave them, in the order they first connected.
 */
data class RecordingResult(
    val state: RecordingState,
    val endedAt: Instant,
    val samples: List<LocationSample> = emptyList(),
    val readings: List<SensorReading> = emptyList(),
    val sensors: List<SensorDevice> = emptyList(),
)
