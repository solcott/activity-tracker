package io.github.solcott.activitytracker.activityfile

import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** What the [DecodedActivityMapper] tests build their decoded files from. */
open class DecodedActivityFixtures {
    protected val start = Instant.parse("2026-09-20T07:00:00Z")

    @Suppress("LongParameterList")
    protected fun summary(
        sport: String? = "running",
        subSport: String? = null,
        elapsed: Double? = 1800.0,
        timer: Double? = 1700.0,
        distance: Double? = 5000.0,
        ascent: Double? = 42.0,
        avgHr: Int? = 150,
        maxHr: Int? = 175,
        maxSpeed: Double? = 4.2,
        temperature: Double? = 12.0,
    ) =
        DecodedSummary(
            sport,
            subSport,
            start.toEpochMilliseconds(),
            elapsed,
            timer,
            distance,
            ascent,
            null,
            maxSpeed,
            avgHr,
            maxHr,
            null,
            null,
            temperature,
        )

    @Suppress("LongParameterList")
    protected fun record(
        sec: Long,
        lat: Double? = 47.6 + sec * 1e-4,
        lon: Double? = -122.3,
        alt: Double? = null,
        hr: Int? = null,
        distance: Double? = null,
    ) = DecodedSample((start + sec.seconds).toEpochMilliseconds(), lat, lon, alt, hr, null, null, null, distance, null)

    protected fun fileId(type: String? = "activity") = DecodedSource(type, "garmin", "fenix7", start.toEpochMilliseconds())

    protected fun at(sec: Long) = (start + sec.seconds).toEpochMilliseconds()
}
