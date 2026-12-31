package io.github.solcott.activitytracker.appview

import kotlin.time.Instant

// Jetstream counts time in microseconds since the epoch, as its cursor and each event do.

internal const val US_PER_SECOND = 1_000_000L
internal const val NANOS_PER_US = 1_000

/** The instant [us] microseconds after the epoch. */
internal fun instantOfUs(us: Long) = Instant.fromEpochSeconds(us / US_PER_SECOND, (us % US_PER_SECOND) * NANOS_PER_US)
