package io.github.solcott.activitytracker.location

import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

data class LocationSample(
    val latitude: Double,
    val longitude: Double,
    /** Meters above sea level, if known. */
    val altitude: Double?,
    /** Meters per second, if reported by the platform. */
    val speed: Double?,
    /** Horizontal accuracy in meters. */
    val accuracy: Double?,
    val time: Instant,
)

/** Platform GPS. Collecting [updates] starts location updates; cancelling stops them. */
interface LocationTracker {
    /** Whether this platform can record GPS activities at all. False on desktop and web, which only take manual entries. */
    val isSupported: Boolean
        get() = true

    /** Whether location permission is currently granted. Requesting it is the UI's job. */
    fun hasPermission(): Boolean

    /**
     * Whether the system says location was refused, so that asking again shows nothing and only its Settings can allow it. False where the
     * system doesn't tell refused from never asked (Android), which only the prompt's answer shows.
     */
    fun isPermissionRefused(): Boolean = false

    fun updates(): Flow<LocationSample>
}
