package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * A duplicate beside what it repeats, or a recording beside the activity it's added to (feed/duplicate-compare): a page of the import,
 * opened by [ImportActivityEvent.OpenCompare] and closed by [ImportActivityEvent.CloseCompare]. What it says is [DuplicateCompareTexts]'.
 */
@Immutable
data class DuplicateCompare(
    /** The [ImportRow.index] it compares, or 0 for a single file. */
    val index: Int,
    /** The type the file saves as, which picks speed or pace and a dive's channels. */
    val type: ActivityType,
    /** The file's side; null while its file is read again. */
    val file: CompareSide?,
    /** What the file repeats, or the activity it's added to; null while it loads, and when it couldn't ([error]). */
    val other: CompareSide?,
    /** Where the other side is, before it loads: in the log, or earlier in the batch. */
    val otherWhere: CompareWhere,
    /** The other side's title, for "Couldn't load Morning Ride" and the Combine line; null for one with none. */
    val otherTitle: String?,
    /** What an untitled other side is called: an earlier row's default title; null for an untitled logged activity. */
    val otherDefaultTitle: DefaultTitle? = null,
    /** Why a side couldn't be read; [ImportActivityEvent.RetryCompare] reads it again. Choosing still works. */
    val error: UiError? = null,
    /** The duplicate, with its reason, choice and what it offers; null when adding a recording, which has no choice to make. */
    val duplicate: DuplicateInfo? = null,
    /**
     * The share of the file's route, in whole percent rounded down, that lies within the segment corridor of the other's; null until both
     * have loaded, and when either has no route.
     */
    val overlapPercent: Int? = null,
) {
    /** The other side is still loading. */
    val loading: Boolean
        get() = error == null && (other == null || file == null)

    /** Opened from Add a recording: there's no choice bar. */
    val addsRecording: Boolean
        get() = duplicate == null

    /** Neither side has a route, so the first card shows their times as two lanes. */
    val noRoute: Boolean
        get() = file != null && other != null && file.polyline == null && other.polyline == null
}

/** Where one side of a comparison is. */
enum class CompareWhere {
    /** In the athlete's log, or on its way there. */
    Log,
    /** An earlier activity of this batch. */
    Batch,
    /** The file being imported. */
    File,
}

/** One recording of a comparison, in SI units: where it is, what recorded it, its route, its span, its figures and its channels. */
@Immutable
data class CompareSide(
    val where: CompareWhere,
    /** The device that recorded it, as its file or record names it. */
    val device: String?,
    /** For an earlier row of the batch, the file it was read from. */
    val fileName: String? = null,
    /** Its route, an encoded polyline (precision 5); null without one. */
    val polyline: String? = null,
    val polylineGaps: ImmutableList<Int>? = null,
    val start: ImportStart,
    val elapsedSeconds: Long,
    val distanceMeters: Double? = null,
    val movingSeconds: Long? = null,
    val climbMeters: Double? = null,
    val avgHeartRate: Int? = null,
    /** The data channels it holds, as [CompareChannel] tokens. */
    val channels: ImmutableList<String> = persistentListOf(),
)

/** The data channels a comparison lists, as tokens, in the order it lists them. */
object CompareChannel {
    const val HEART_RATE = "heartRate"
    const val POWER = "power"
    const val CADENCE = "cadence"
    const val ALTITUDE = "altitude"
    const val TEMPERATURE = "temperature"
    const val DEPTH = "depth"
    const val WATER_TEMPERATURE = "waterTemperature"

    /** Every channel, in the order the grid lists them. */
    val all: ImmutableList<String> = persistentListOf(HEART_RATE, POWER, CADENCE, ALTITUDE, TEMPERATURE, DEPTH, WATER_TEMPERATURE)
}
