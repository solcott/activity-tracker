package io.github.solcott.activitytracker.location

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
