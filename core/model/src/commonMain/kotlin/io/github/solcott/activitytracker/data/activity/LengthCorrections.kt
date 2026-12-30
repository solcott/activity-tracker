package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitFactors.CM_PER_M
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.Length
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TypedFigure
import io.github.solcott.activitytracker.lexicon.app.TypedFigureMarks
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.serialization.Serializable

/** A swim's [lengths], rests included, in a pool of [pool] centimeters; null when nothing says how long it was. */
data class SwimLengths(val lengths: List<Length>, val pool: Int?) {
    /** How many were swum. */
    val count: Int
        get() = lengths.count { it.isSwum }

    /** Meters: [count] times the pool; null without one. */
    val distance: Long?
        get() = pool?.let { (count.toDouble() * it / CM_PER_M).roundToLong() }
}

/**
 * What a swim's record says of itself as its device recorded it, whatever its athlete corrected since. A correction is worked out from
 * these, never from an earlier one, so many corrections add up no rounding and undoing them is exact.
 */
@Serializable data class RecordedSwim(val pool: Int?, val distance: Long?, val movingTime: Long?, val cycles: Int?)

/** A swim with its lengths corrected: its [record] and its [data]. */
class CorrectedLengths(val record: ActivityRecord, val data: ActivityStreamData)

/**
 * Corrects the lengths and pool of a recorded swim (feed/length-editor), and works out again all that follows from them. What the device
 * recorded is kept beside them while they differ: its lengths in `recordedLengths` of the streams, its pool and distance in
 * `recordedPoolLength` and `recordedDistance` of the record. A recorded value of 0 there says the device recorded none.
 */
@Suppress("TooManyFunctions") // One per question asked of a correction, and one per part of the record it works out again.
object LengthCorrections {
    /**
     * Whether [record], with its [data], is one whose lengths its athlete can correct: a swim recorded with lengths, whole in itself (a
     * combined activity's members are corrected instead) and all swum (a triathlon's distance is more than its lengths).
     */
    fun offered(record: ActivityRecord, data: ActivityStreamData?): Boolean =
        record.combined == null && record.sport == Sport.SWIM && data?.legs.orEmpty().size <= 1 && data?.lengths.orEmpty().any { it.isSwum }

    /**
     * Whether the lengths [data] holds were corrected: [record] says so, or, for one whose lengths are stored narrower than it, only what
     * is kept beside them does.
     */
    fun corrected(record: ActivityRecord, data: ActivityStreamData?): Boolean =
        record.hasCorrectedLengths || (data?.lengths != null && (data.recordedLengths != null || record.recordedPoolLength != null))

    /** The lengths and pool [record] and [data] show. */
    fun shown(record: ActivityRecord, data: ActivityStreamData) = SwimLengths(data.lengths.orEmpty(), record.poolLength)

    /** The lengths and pool the device recorded. */
    fun recorded(record: ActivityRecord, data: ActivityStreamData) =
        SwimLengths(recordedLengths(data), recordedOr(record.recordedPoolLength, record.poolLength))

    fun recordedLengths(data: ActivityStreamData): List<Length> = data.recordedLengths ?: data.lengths.orEmpty()

    /** What [record] said as recorded, worked out from it and the [data] it goes with. */
    fun recordedSwim(record: ActivityRecord, data: ActivityStreamData): RecordedSwim {
        val lengths = data.lengths.orEmpty()
        val recorded = recordedLengths(data)
        return RecordedSwim(
            pool = recordedOr(record.recordedPoolLength, record.poolLength),
            distance = recordedOr(record.recordedDistance, record.distance),
            movingTime = record.movingTime?.let { it + removedSeconds(lengths, recorded) },
            cycles = record.cycles?.let { it + removedStrokes(lengths, recorded) },
        )
    }

    /** The distance [corrected] comes to: number times pool once either changed, else as the device measured it. */
    fun distance(corrected: SwimLengths, recorded: SwimLengths, recordedDistance: Long?): Long? {
        val same = corrected.count == recorded.count && corrected.pool == recorded.pool
        return if (same) recordedDistance
        else corrected.distance ?: recordedDistance?.let { it * corrected.count / maxOf(recorded.count, 1) }
    }

    /** Whether [corrected]'s charts, laps and speeds differ from those [record] and [data] have now. */
    fun moves(record: ActivityRecord, data: ActivityStreamData, corrected: SwimLengths): Boolean {
        val distance = distance(corrected, recorded(record, data), recordedSwim(record, data).distance)
        return !corrected.lengths.sameTimes(data.lengths.orEmpty()) || corrected.pool != record.poolLength || distance != record.distance
    }

    /**
     * [record] and [data] with [corrected]'s lengths and pool, all that follows from them worked out again from what the device [recorded].
     * Laps and charts follow the lengths wherever these moved; a new stroke alone leaves them. Its start, total time, heart rate and
     * calories are as they were. An attempt that finishes another's passes what that one found: what was [recorded], and whether anything
     * [moved].
     */
    fun apply(
        record: ActivityRecord,
        data: ActivityStreamData,
        corrected: SwimLengths,
        recorded: RecordedSwim = recordedSwim(record, data),
        moved: Boolean = moves(record, data, corrected),
    ): CorrectedLengths {
        val before = SwimLengths(recordedLengths(data), recorded.pool)
        val distance = distance(corrected, before, recorded.distance)
        val swum =
            data.copy(lengths = corrected.lengths, recordedLengths = before.lengths.takeIf { it != corrected.lengths }).let {
                if (moved && distance != null) LengthCharts(corrected.lengths, distance).over(it, data.lengths.orEmpty()) else it
            }
        val moving = recorded.movingTime?.let { (it - removedSeconds(corrected.lengths, before.lengths)).coerceAtLeast(0) }
        val cycles = recorded.cycles?.let { (it - removedStrokes(corrected.lengths, before.lengths)).coerceAtLeast(0) }
        val summary =
            record.copy(
                poolLength = corrected.pool,
                recordedPoolLength = (recorded.pool ?: 0).takeIf { recorded.pool != corrected.pool },
                distance = distance,
                recordedDistance = (recorded.distance ?: 0).takeIf { recorded.distance != distance },
                movingTime = moving,
                cycles = cycles,
                lengthTimes = CardPreviewData.lengthTimes(swum),
                lengthRests = CardPreviewData.lengthRests(swum),
                lengthCount = CardPreviewData.lengthCount(swum),
                typedFigures = record.typedFigures.marking(before != corrected),
            )
        return CorrectedLengths(if (moved) summary.speeds(swum) else summary, swum)
    }

    /**
     * A trimmed [record] with what it says was recorded worked out from the recorded lengths its [data] still holds, or with nothing said
     * once what is left was never corrected (feed/activity-trim). [wasCorrected] is asked of the swim before the trim, which may have cut
     * off all that said so.
     */
    fun trimmed(record: ActivityRecord, data: ActivityStreamData, wasCorrected: Boolean): ActivityRecord {
        if (!wasCorrected) return record
        val shown = shown(record, data)
        val recorded = recorded(record, data)
        val still = shown != recorded
        val changed = shown.count != recorded.count || shown.pool != recorded.pool
        return record.copy(
            typedFigures = record.typedFigures.marking(still),
            // With no pool recorded, the lengths say nothing of how far it was: what the device measured stays, cut by its share.
            recordedDistance = if (changed) (recorded.distance ?: record.recordedDistance)?.takeIf { it != record.distance } else null,
        )
    }

    /** [record] with its lengths, and all that follows from them, as [other] has them. */
    fun withLengthsOf(record: ActivityRecord, other: ActivityRecord): ActivityRecord =
        record.copy(
            poolLength = other.poolLength,
            recordedPoolLength = other.recordedPoolLength,
            distance = other.distance,
            recordedDistance = other.recordedDistance,
            movingTime = other.movingTime,
            cycles = other.cycles,
            avgStrokeDistance = other.avgStrokeDistance,
            avgSpeed = other.avgSpeed,
            maxSpeed = other.maxSpeed,
            lengthTimes = other.lengthTimes,
            lengthRests = other.lengthRests,
            lengthCount = other.lengthCount,
            lapSpeeds = other.lapSpeeds,
            bestEfforts = other.bestEfforts,
            typedFigures = record.typedFigures.marking(other.hasCorrectedLengths),
        )

    /** This record's speeds, distance per stroke and bests, of its new lengths, distance and [data]. */
    private fun ActivityRecord.speeds(data: ActivityStreamData): ActivityRecord {
        val meters = distance
        val strokes = cycles ?: data.lengths.orEmpty().strokes()
        return copy(
            avgSpeed = UnitConversions.averageSpeed(meters?.toDouble(), movingTime ?: elapsedTime),
            maxSpeed = meters?.let { LengthCharts(data.lengths.orEmpty(), it).fastest()?.toLong() },
            avgStrokeDistance =
                if (meters == null || strokes <= 0) avgStrokeDistance else (meters.toDouble() * CM_PER_M / strokes).roundToInt(),
            lapSpeeds = CardPreviewData.lapSpeeds(data),
            bestEfforts = if (data.distance != null) BestEfforts.of(data) else bestEfforts,
        )
    }

    /** A list that says the lengths were [corrected], or no longer does. */
    private fun List<String>?.marking(corrected: Boolean): List<String>? {
        val others = orEmpty() - TypedFigure.LENGTHS
        return TypedFigureMarks.ordered(if (corrected) others + TypedFigure.LENGTHS else others).ifEmpty { null }
    }

    /** What was recorded: what is [kept] of it, 0 for none, or what's [shown] while nothing is. */
    private fun recordedOr(kept: Int?, shown: Int?): Int? = if (kept == null) shown else kept.takeIf { it > 0 }

    private fun recordedOr(kept: Long?, shown: Long?): Long? = if (kept == null) shown else kept.takeIf { it > 0 }

    /** How much of what was [recorded] as swum is a rest in [lengths]. */
    private fun removedSeconds(lengths: List<Length>, recorded: List<Length>): Int = lengths.restSeconds() - recorded.restSeconds()

    private fun List<Length>.restSeconds(): Int = filterNot { it.isSwum }.sumOf { it.elapsed }

    private fun removedStrokes(lengths: List<Length>, recorded: List<Length>): Int = recorded.strokes() - lengths.strokes()

    private fun List<Length>.strokes(): Int = filter { it.isSwum }.sumOf { it.strokes ?: 0 }

    private fun List<Length>.sameTimes(other: List<Length>): Boolean =
        size == other.size &&
            indices.all { i ->
                this[i].start == other[i].start && this[i].elapsed == other[i].elapsed && this[i].isSwum == other[i].isSwum
            }
}

/** Whether the athlete corrected this swim's lengths or pool (feed/length-editor). */
val ActivityRecord.hasCorrectedLengths: Boolean
    get() = isTyped(TypedFigure.LENGTHS)
