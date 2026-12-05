package io.github.solcott.activitytracker.location

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * A kind of Bluetooth sensor (record/sensors). Only [HeartRate] is read so far; others (power, speed and cadence, an external GPS,
 * electronic shifting) join as kinds with their own service, parser and [ReadingChannel]s.
 */
enum class SensorKind {
    HeartRate,
}

/** What a reading measures, named as the activity's stream channel it fills. */
enum class ReadingChannel {
    /** Beats per minute. */
    HeartRate,
}

/** One integer reading from a sensor, on [channel], taken at [at]. */
data class SensorReading(val at: Instant, val channel: ReadingChannel, val value: Int)

/** How old a sensor's latest reading may be and still count as current (record/sensors). */
object SensorReadings {
    /** How old a reading may be and still count. */
    val STALE: Duration = 5.seconds

    /** [latest], taken [at], if it's at most [stale] old at [now], else null: an old reading counts as none. */
    fun freshOrNull(latest: Int?, at: Instant?, now: Instant, stale: Duration = STALE): Int? = latest?.takeIf {
        at != null && now - at <= stale
    }
}

/**
 * A sensor as it describes itself: its [kind], the platform's [identifier] (an Android MAC address, an iOS peripheral UUID; meaningful only
 * on this phone), its advertised [name], and what its Device Information and Battery services report.
 */
data class SensorDevice(
    val kind: SensorKind,
    val identifier: String,
    val name: String?,
    val manufacturer: String? = null,
    val model: String? = null,
    val serialNumber: String? = null,
    val firmware: String? = null,
    val batteryPercent: Int? = null,
) {
    /** Whether [other] is this same sensor, perhaps with newer information. */
    fun sameSensor(other: SensorDevice): Boolean = kind == other.kind && identifier == other.identifier
}

/**
 * The connected sensors, as the recorder hears them (record/gps-recording): every [readings] value, and each sensor when it connects, with
 * its device information ([connected]). Collected only while recording.
 */
interface SensorFeed {
    val readings: Flow<SensorReading>

    val connected: Flow<SensorDevice>

    /** No sensors: desktop and web, and recorders in tests that don't use them. */
    object None : SensorFeed {
        override val readings: Flow<SensorReading> = emptyFlow()
        override val connected: Flow<SensorDevice> = emptyFlow()
    }
}
