package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.TrackMath
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.collections.immutable.persistentListOf

/**
 * Compare over the import (feed/duplicate-compare): a duplicate beside what it repeats, or a recording beside the activity it's added to.
 * Each is the import's state with [ImportActivityState.compare] set, so the page draws over it.
 */
object DuplicateCompareSamples {
    /** A loop of about 6 km around a park, from [from] to [to] of the way round, nudged [northMeters] north. */
    private fun loop(from: Double = 0.0, to: Double = 1.0, northMeters: Double = 0.0): String {
        val steps = 48
        val points =
            (0..steps)
                .map { it.toDouble() / steps }
                .filter { it in from..to }
                .map { f ->
                    val angle = 2 * PI * f
                    GeoPoint(
                        lat = 47.6400 + 0.0085 * sin(angle) + northMeters / METERS_PER_DEGREE,
                        lng = -122.3000 + 0.0125 * cos(angle) + 0.002 * sin(3 * angle),
                    )
                }
        return TrackMath.encodePoints(points)
    }

    private val ride = ActivityType(Sport.RIDE)

    /** The Edge 840 file: the whole loop, with power and cadence the watch didn't record. */
    private val edge =
        CompareSide(
            where = CompareWhere.File,
            device = "Garmin Edge 840",
            polyline = loop(),
            start = startAt("2024-05-14 12:00"),
            elapsedSeconds = 3_480,
            distanceMeters = 43_100.0,
            movingSeconds = 3_300,
            climbMeters = 412.0,
            avgHeartRate = 141,
            channels = persistentListOf(CompareChannel.HEART_RATE, CompareChannel.POWER, CompareChannel.CADENCE, CompareChannel.ALTITUDE),
        )

    /** The watch's ride in the log: it stopped a little early, a few meters off the Edge's line. */
    private val watch =
        CompareSide(
            where = CompareWhere.Log,
            device = "Apple Watch Ultra",
            polyline = loop(to = 0.9, northMeters = 12.0),
            start = startAt("2024-05-14 12:01"),
            elapsedSeconds = 3_300,
            distanceMeters = 42_300.0,
            movingSeconds = 3_212,
            climbMeters = 398.0,
            avgHeartRate = 143,
            channels = persistentListOf(CompareChannel.HEART_RATE, CompareChannel.ALTITUDE),
        )

    private val duplicate = ImportActivitySamples.logged

    @Suppress("LongParameterList") // Each sample changes one or two of these.
    private fun compare(
        file: CompareSide? = edge,
        other: CompareSide? = watch,
        duplicate: DuplicateInfo? = this.duplicate,
        overlap: Int? = 87,
        index: Int = 0,
        error: UiError? = null,
        title: String? = "Lunch loop",
    ) =
        DuplicateCompare(
            index = index,
            type = ride,
            file = file,
            other = other,
            otherWhere = other?.where ?: CompareWhere.Log,
            otherTitle = title,
            otherDefaultTitle = if (title == null) DefaultTitle(PartOfDay.Evening, ride) else null,
            error = error,
            duplicate = duplicate,
            overlapPercent = overlap,
        )

    /** A single file over its read form, with [compare] open. */
    private fun single(compare: DuplicateCompare): ImportActivityState {
        val read = ImportActivitySamples.read
        return read.copy(preview = read.preview?.copy(duplicate = compare.duplicate), compare = compare)
    }

    /** The mixed batch with [compare] open on one of its rows. */
    private fun batch(compare: DuplicateCompare): ImportActivityState =
        ImportActivitySamples.batchState(ImportActivitySamples.mixed).copy(compare = compare)

    val all: Map<String, ImportActivityState>
        get() =
            mapOf(
                // The same ride on another device, Combine chosen: the Combine line shows.
                SampleKind.LOADED to single(compare()),
                // The same upload found again in another export: one route, nothing new.
                "exactCopy" to
                    batch(
                        compare(
                            other = edge.copy(where = CompareWhere.Batch, fileName = "ride.fit"),
                            duplicate =
                                duplicate.copy(existing = null, inBatchIndex = 1, exactCopy = true, action = DuplicateAction.Ignore),
                            overlap = 100,
                            index = 2,
                            title = null,
                        ),
                    ),
                // Recorded twice in the batch, on two devices.
                "twiceInBatch" to
                    batch(
                        compare(
                            other = watch.copy(where = CompareWhere.Batch, fileName = "watch.fit"),
                            duplicate = duplicate.copy(existing = null, inBatchIndex = 1, action = DuplicateAction.Combine),
                            index = 2,
                            title = null,
                        ),
                    ),
                // An hour apart on the clock: one device kept the wrong time zone.
                "zoneShifted" to
                    single(
                        compare(
                            other = watch.copy(start = startAt("2024-05-14 13:01")),
                            duplicate = duplicate.copy(hoursApart = -1, action = DuplicateAction.Ignore),
                        ),
                    ),
                // Indoors: no route on either side, so their times as two lanes.
                "noRoute" to
                    single(
                        compare(
                            file = edge.copy(polyline = null, distanceMeters = 30_200.0),
                            other = watch.copy(polyline = null, distanceMeters = null, movingSeconds = 3_000),
                            duplicate = duplicate.copy(action = DuplicateAction.ImportAnyway),
                            overlap = null,
                        ),
                    ),
                // The watch's ride hasn't finished uploading: Combine waits.
                "stillUploading" to
                    single(compare(duplicate = duplicate.copy(stillUploading = true, action = DuplicateAction.ImportAnyway))),
                "loading" to single(compare(other = null, overlap = null)),
                "failed" to single(compare(other = null, overlap = null, error = UiError(UiError.Kind.LoadActivity))),
                // Added to the watch's ride from its page: no choice to make.
                "addsRecording" to
                    ImportActivitySamples.read.copy(
                        addsRecording = true,
                        addingTo = ImportActivitySamples.lunchLoop,
                        compare = compare(duplicate = null),
                    ),
            )

    private const val METERS_PER_DEGREE = 111_320.0
}
