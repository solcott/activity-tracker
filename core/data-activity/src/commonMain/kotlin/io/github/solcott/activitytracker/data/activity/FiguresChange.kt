package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.Length
import kotlin.time.Instant
import kotlinx.serialization.Serializable

/** A figure as an edit leaves it: its new [value] in the record's own unit, or null for one the athlete cleared. */
@Serializable data class FigureEdit(val value: Long? = null)

/**
 * The figures of a manual entry an edit changed (record/manual-entry), or those typed into a recording (feed/figure-corrections), each null
 * when it didn't, so two devices' changes to different figures both last. A recording's start moves by [start] (feed/time-correction), a
 * manual entry's is [startedAt]. Units are the record's: seconds, meters, tenths of a degree, beats per minute, watts, kilocalories, and
 * centimeters for the pool.
 */
@Serializable
data class FiguresChange(
    val startedAt: Instant? = null,
    /** Never cleared: every activity has a duration. */
    val elapsedTime: Long? = null,
    val distance: FigureEdit? = null,
    val elevationGain: FigureEdit? = null,
    val avgTemperature: FigureEdit? = null,
    val avgHeartRate: FigureEdit? = null,
    val maxHeartRate: FigureEdit? = null,
    val avgPower: FigureEdit? = null,
    val calories: FigureEdit? = null,
    /** What changed of a typed dive's own figures; null when nothing did. */
    val dive: DiveChange? = null,
    /** A typed swim's pool and its number of lengths; the distance they come to is [distance], set beside them. */
    val poolLength: FigureEdit? = null,
    val lengthCount: FigureEdit? = null,
    /** A recording's corrected start or time zone; null when neither changed. */
    val start: StartCorrection? = null,
    /** A recorded swim's corrected lengths and pool (feed/length-editor); null when neither changed. */
    val lengths: LengthsChange? = null,
) {
    val isEmpty: Boolean
        get() = this == NONE

    /** This change followed by a [later] one, whose figures win. */
    @Suppress("CyclomaticComplexMethod") // One choice per figure.
    fun then(later: FiguresChange): FiguresChange =
        FiguresChange(
            startedAt = later.startedAt ?: startedAt,
            elapsedTime = later.elapsedTime ?: elapsedTime,
            distance = later.distance ?: distance,
            elevationGain = later.elevationGain ?: elevationGain,
            avgTemperature = later.avgTemperature ?: avgTemperature,
            avgHeartRate = later.avgHeartRate ?: avgHeartRate,
            maxHeartRate = later.maxHeartRate ?: maxHeartRate,
            avgPower = later.avgPower ?: avgPower,
            calories = later.calories ?: calories,
            dive = later.dive?.let { dive?.then(it) ?: it } ?: dive,
            poolLength = later.poolLength ?: poolLength,
            lengthCount = later.lengthCount ?: lengthCount,
            start = later.start ?: start,
            lengths = later.lengths ?: lengths,
        )

    private companion object {
        val NONE = FiguresChange()
    }
}

/**
 * A recorded swim's [lengths] and its [pool] in centimeters as an edit leaves them (feed/length-editor), and the [recorded] lengths it was
 * made from: when those are no longer what was recorded as the change is sent, a trim or another device's change came first, and the
 * lengths stay as they are.
 */
@Serializable data class LengthsChange(val lengths: List<Length>, val pool: Int?, val recorded: List<Length>)

/**
 * An entry as an edit of its figures leaves it, every detail laid over, for the athlete's own week until the change is sent. It stays in
 * the outbox on this device and is never written anywhere.
 */
@Serializable internal data class EditedEntry(val record: ActivityRecord, val combinedInto: AtUri? = null)

/**
 * This record, whole and exact, with [change]'s figures in place of its own, or as it is when [change] is null. A new duration is the
 * moving time too, and a change to either duration or distance works the speed out again; otherwise both stay as stored, since an invite's
 * copy brought its own.
 */
fun ActivityRecord.withFigures(change: FiguresChange?): ActivityRecord {
    if (change == null) return this
    val figures =
        copy(
            startedAt = change.startedAt ?: startedAt,
            elapsedTime = change.elapsedTime ?: elapsedTime,
            movingTime = change.elapsedTime ?: movingTime,
            distance = change.distance.over(distance),
            elevationGain = change.elevationGain.over(elevationGain),
            // A dive's water temperature is the one temperature it has.
            avgTemperature = if (change.dive?.minTemperature != null) null else change.avgTemperature.over(avgTemperature),
            avgHeartRate = change.avgHeartRate.over(avgHeartRate),
            maxHeartRate = change.maxHeartRate.over(maxHeartRate),
            avgPower = change.avgPower.over(avgPower),
            calories = change.calories.over(calories),
            dive = dive.with(change.dive, change.elapsedTime ?: elapsedTime, timeChanged = change.elapsedTime != null),
            poolLength = change.poolLength.over(poolLength),
            lengthCount = change.lengthCount.over(lengthCount),
            // A manual entry has no lengths to time, and times from another app would be of another swim now.
            lengthTimes = lengthTimes.takeIf { change.poolLength == null && change.lengthCount == null },
            lengthRests = lengthRests.takeIf { change.poolLength == null && change.lengthCount == null },
        )
    return if (change.elapsedTime == null && change.distance == null) figures
    else
        figures.copy(
            avgSpeed = UnitConversions.averageSpeed(figures.distance?.toDouble(), figures.movingTime ?: figures.elapsedTime),
            maxSpeed = maxSpeed.takeIf { figures.distance != null },
            bestEfforts = null,
        )
}

internal fun FigureEdit?.over(stored: Long?): Long? = if (this == null) stored else value

internal fun FigureEdit?.over(stored: Int?): Int? = if (this == null) stored else value?.toInt()
