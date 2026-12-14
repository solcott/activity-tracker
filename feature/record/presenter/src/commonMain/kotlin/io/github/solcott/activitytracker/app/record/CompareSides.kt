package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.solcott.activitytracker.activityfile.ImportedActivity
import io.github.solcott.activitytracker.activityfile.localZone
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.of
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.OwnActivity
import io.github.solcott.activitytracker.data.activity.SegmentedPolyline
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.PathOverlap
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.TrackMath
import kotlin.math.floor
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone

/**
 * What Compare compares, worked out from the import as it stands (feed/duplicate-compare): the duplicate's index, the type it saves as, its
 * reason and choice (none when adding a recording), where the other side is and what it's called, and how to read each side. [key] says
 * what the sides depend on: a new key reads them again, a new choice doesn't.
 */
@Suppress("LongParameterList") // What a side is and how to read it, each a parameter of its own.
internal class CompareTarget(
    val index: Int,
    val type: ActivityType,
    val duplicate: DuplicateInfo?,
    val otherWhere: CompareWhere,
    val otherTitle: String?,
    val otherDefaultTitle: DefaultTitle?,
    val key: Any,
    val readFile: suspend () -> FileSide,
    val readOther: suspend () -> CompareSide,
)

/**
 * The file's side, and its route as the other side's was stored, which the overlap measures: trimmed by the privacy zones and hidden ends
 * when the other is in the log (its stored polyline was cut by them), the file's own route when it's an earlier row of the batch. Null when
 * the zones can't be read, so no overlap is claimed.
 */
internal class FileSide(val side: CompareSide, val overlapLine: SegmentedPolyline?) {
    /** The file's side measured by its own route: the other is an earlier row of the batch, read from its file just the same. */
    constructor(side: CompareSide) : this(side, side.polyline?.let { SegmentedPolyline(it, side.polylineGaps) })
}

/** The two sides read for [target] (again on each [attempt]), as the page shows them; null when nothing is compared. */
@Composable
internal fun rememberDuplicateCompare(target: CompareTarget?, attempt: Int): DuplicateCompare? {
    var file by remember(target?.key, attempt) { mutableStateOf<FileSide?>(null) }
    var other by remember(target?.key, attempt) { mutableStateOf<CompareSide?>(null) }
    var error by remember(target?.key, attempt) { mutableStateOf<UiError?>(null) }
    LaunchedEffect(target?.key, attempt) {
        target ?: return@LaunchedEffect
        runSuspendCatching { file = target.readFile() }.onFailure { error = UiError.of(UiError.Kind.ReadActivityFile, it) }
        runSuspendCatching { other = target.readOther() }.onFailure { error = UiError.of(UiError.Kind.LoadActivity, it) }
    }
    target ?: return null
    val overlap = remember(file, other) { file?.let { f -> other?.let { o -> CompareOverlap.percent(f.overlapLine, o) } } }
    return DuplicateCompare(
        index = target.index,
        type = target.type,
        file = file?.side,
        other = other,
        otherWhere = target.otherWhere,
        otherTitle = target.otherTitle,
        otherDefaultTitle = target.otherDefaultTitle,
        error = error,
        duplicate = target.duplicate,
        overlapPercent = overlap,
    )
}

/** How much of one route lies along another (feed/duplicate-compare D4). */
internal object CompareOverlap {
    private const val PERCENT = 100

    /**
     * The share of the file's route ([fileLine], as [FileSide.overlapLine] gives it) within [SegmentGeometry.CORRIDOR_M] of [other]'s, by
     * `PathOverlap`'s stretch test, in whole percent rounded down, so only a true match reads 100; null when either has no route.
     */
    @Suppress("ReturnCount") // Null for a side with no route, or a route of no length.
    fun percent(fileLine: SegmentedPolyline?, other: CompareSide): Int? {
        val filePieces = pieces(fileLine?.polyline ?: return null, fileLine.gaps)
        val otherPieces = pieces(other.polyline ?: return null, other.polylineGaps)
        val length = filePieces.sumOf(SegmentGeometry::lengthMeters)
        if (length <= 0.0) return null
        val along = filePieces.sumOf { PathOverlap.overlapMeters(it, otherPieces) }
        return floor(along / length * PERCENT).toInt().coerceIn(0, PERCENT)
    }

    private fun pieces(polyline: String, gaps: List<Int>?): List<List<GeoPoint>> =
        SegmentedPolyline.pieces(TrackMath.decodePolylineOrNull(polyline).orEmpty(), gaps).filter { it.size >= 2 }
}

/** [activity], read from its file and placed in [zone], as one side of a comparison: the file's, or an earlier row of the batch. */
internal fun ImportedActivity.compareSide(where: CompareWhere, zone: TimeZone, fileName: String? = null): CompareSide {
    val line = ActivityDraft.polylineOf(samples)
    return CompareSide(
        where = where,
        device = device,
        fileName = fileName,
        polyline = line?.polyline,
        polylineGaps = line?.gaps?.toImmutableList(),
        start = importStart(startedAt, localZone(zone)),
        elapsedSeconds = elapsed.inWholeSeconds,
        distanceMeters = distanceMeters,
        movingSeconds = movingSeconds,
        climbMeters = elevationGainMeters,
        avgHeartRate = avgHeartRate,
        channels = channelsOf(streams, isDive = type.sport == Sport.DIVE, depth = dive?.profile?.isNotEmpty() == true).toImmutableList(),
    )
}

/**
 * The athlete's [activity] as the other side, on [zone]'s clock: its record, and its channels from [streams] once it's sent, or from what
 * its record sums up while it's still in the outbox.
 */
internal fun OwnActivity.compareSide(zone: TimeZone, streams: ActivityStreamData?): CompareSide {
    val record = record
    val isDive = record.sport == Sport.DIVE
    return CompareSide(
        where = CompareWhere.Log,
        device = record.device,
        polyline = record.polyline,
        polylineGaps = record.polylineGaps?.toImmutableList(),
        start = importStart(record.startedAt, zone),
        elapsedSeconds = record.elapsedTime,
        distanceMeters = record.distance?.toDouble(),
        movingSeconds = record.movingTime,
        climbMeters = record.elevationGain?.toDouble(),
        avgHeartRate = record.avgHeartRate,
        channels = (streams?.let { channelsOf(it, isDive, depth = false) } ?: summedUp(record, isDive)).toImmutableList(),
    )
}

/** The channels [streams] hold samples in, in [CompareChannel.all]'s order; a dive's temperature is the water's. */
private fun channelsOf(streams: ActivityStreamData?, isDive: Boolean, depth: Boolean): List<String> {
    fun has(values: List<Int?>?) = values?.any { it != null } == true
    val held = buildSet {
        if (has(streams?.heartRate)) add(CompareChannel.HEART_RATE)
        if (has(streams?.power)) add(CompareChannel.POWER)
        if (has(streams?.cadence)) add(CompareChannel.CADENCE)
        if (has(streams?.altitude)) add(CompareChannel.ALTITUDE)
        if (has(streams?.temperature)) add(if (isDive) CompareChannel.WATER_TEMPERATURE else CompareChannel.TEMPERATURE)
        if (depth || has(streams?.depth)) add(CompareChannel.DEPTH)
    }
    return CompareChannel.all.filter { it in held }
}

/** The channels a record's summary shows it had, for one whose streams aren't sent yet. */
private fun summedUp(record: ActivityRecord, isDive: Boolean): List<String> {
    val held = buildSet {
        if (record.avgHeartRate != null) add(CompareChannel.HEART_RATE)
        if (record.avgPower != null) add(CompareChannel.POWER)
        if (record.avgCadence != null) add(CompareChannel.CADENCE)
        if (record.elevationGain != null) add(CompareChannel.ALTITUDE)
        if (record.avgTemperature != null) add(if (isDive) CompareChannel.WATER_TEMPERATURE else CompareChannel.TEMPERATURE)
        if (record.dive != null) add(CompareChannel.DEPTH)
    }
    return CompareChannel.all.filter { it in held }
}
