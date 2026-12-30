@file:Suppress("TooManyFunctions") // One per kind of figure a correction lays on a recording.

package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.GetActivityStreams
import io.github.solcott.activitytracker.lexicon.app.TypedFigure
import io.github.solcott.activitytracker.lexicon.app.TypedFigureMarks
import kotlinx.serialization.Serializable

/**
 * A recording's charts as the edit of its figures read them (feed/figure-corrections): null [streams] when it has none. Its being given
 * with a [FiguresChange] is what says the change corrects a recording rather than edits a manual entry.
 */
class RecordingCharts(val streams: GetActivityStreams.Output?)

/**
 * A recording with an edit's figures typed into it: its [record], its [data], and how its distance was [rescaled], if it was, or its
 * lengths were corrected ([swim]).
 */
class CorrectedActivity
internal constructor(
    val record: ActivityRecord,
    val data: ActivityStreamData?,
    val rescaled: DistanceRescale?,
    internal val swim: SwimPlan? = null,
    /** The change held lengths made from others than those recorded now, so they were left out. */
    val lengthsKept: Boolean = false,
    /** The change held edits of a dive's tanks made from others than those recorded now, so they were left out. */
    val tanksKept: Boolean = false,
) {
    val changesCharts: Boolean
        get() = rescaled != null || swim != null
}

/**
 * What the first attempt at sending corrected lengths found, kept with the queued move before anything is written: what was [recorded] and
 * whether the charts [moved], which a record or charts written since would no longer tell.
 */
@Serializable internal data class SwimPlan(val recorded: RecordedSwim, val moved: Boolean)

/**
 * What the first attempt at sending a corrected distance found and worked out, kept with the queued move before anything is written: a
 * later attempt, after one cut short, can then tell the charts still as they were ([blobs], the streams' data by CID) from those already
 * rescaled, which are never scaled twice.
 */
@Serializable
internal data class RescalePlan(
    val from: Long,
    val to: Long,
    val recorded: Long,
    val blobs: Set<String>,
    val maxSpeed: Long? = null,
) {
    fun rescale() = DistanceRescale(from, to, recorded)
}

/**
 * This recording, whole and exact, and its [data] with [change]'s figures typed into it: only those [FigureCorrections] offers, so what a
 * device recorded stays, and never its duration. Its start moves as [change] says (feed/time-correction), a dive's too. A distance typed
 * over a recorded one keeps that in `recordedDistance` and rescales what comes from distance ([DistanceRescale]); typing the recorded one
 * again, or clearing the typed one, restores it. A dive takes what [DiveCorrections] offers of it. Corrected lengths are laid over the ones
 * recorded, and what follows from them is worked out again ([LengthCorrections]).
 */
fun ActivityRecord.corrected(change: FiguresChange, hasTrack: Boolean, data: ActivityStreamData?): CorrectedActivity =
    corrected(change, hasTrack, data, swim = null)

/** [corrected], finishing what an earlier attempt planned for its lengths ([swim]). */
internal fun ActivityRecord.corrected(
    change: FiguresChange,
    hasTrack: Boolean,
    data: ActivityStreamData?,
    swim: SwimPlan?,
): CorrectedActivity {
    val typed = withTyped(change, hasTrack, data)
    val swum = change.lengths?.let { typed.withLengths(it, swim) } ?: typed
    val dive = change.dive?.takeIf { DiveCorrections.isRecordedDive(this) } ?: return swum
    // Judged on the recording as it was, whose charts may hold a temperature.
    val dived = this.dive.corrected(dive, DiveCorrections.offered(this, data), elapsedTime)
    return CorrectedActivity(
        swum.record.copy(dive = dived.dive),
        swum.data,
        swum.rescaled,
        swum.swim,
        lengthsKept = swum.lengthsKept,
        tanksKept = dived.tanksKept,
    )
}

private fun CorrectedActivity.withLengths(change: LengthsChange, planned: SwimPlan?): CorrectedActivity {
    val matches = data != null && LengthCorrections.offered(record, data) && LengthCorrections.recordedLengths(data) == change.recorded
    if (data == null || !matches) return CorrectedActivity(record, data, rescaled, lengthsKept = true)
    val corrected = SwimLengths(change.lengths, change.pool)
    val plan = planned ?: SwimPlan(LengthCorrections.recordedSwim(record, data), moved = LengthCorrections.moves(record, data, corrected))
    val swum = LengthCorrections.apply(record, data, corrected, plan.recorded, plan.moved)
    return CorrectedActivity(swum.record, swum.data, rescaled, plan)
}

private fun ActivityRecord.withTyped(change: FiguresChange, hasTrack: Boolean, data: ActivityStreamData?): CorrectedActivity {
    val offered = FigureCorrections.offered(this, hasTrack, data)
    fun edit(figure: String, edit: FigureEdit?) = edit.takeIf { figure in offered }
    val filled =
        withStart(change.start)
            .copy(
                elevationGain = edit(TypedFigure.ELEVATION_GAIN, change.elevationGain).over(elevationGain),
                avgTemperature = edit(TypedFigure.AVG_TEMPERATURE, change.avgTemperature).over(avgTemperature),
                avgHeartRate = edit(TypedFigure.AVG_HEART_RATE, change.avgHeartRate).over(avgHeartRate),
                maxHeartRate = edit(TypedFigure.MAX_HEART_RATE, change.maxHeartRate).over(maxHeartRate),
                avgPower = edit(TypedFigure.AVG_POWER, change.avgPower).over(avgPower),
                calories = edit(TypedFigure.CALORIES, change.calories).over(calories),
            )
            .marked(
                mapOf(
                        TypedFigure.ELEVATION_GAIN to change.elevationGain,
                        TypedFigure.AVG_TEMPERATURE to change.avgTemperature,
                        TypedFigure.AVG_HEART_RATE to change.avgHeartRate,
                        TypedFigure.MAX_HEART_RATE to change.maxHeartRate,
                        TypedFigure.AVG_POWER to change.avgPower,
                        TypedFigure.CALORIES to change.calories,
                    )
                    .filterKeys { it in offered },
            )
    val distance = edit(TypedFigure.DISTANCE, change.distance) ?: return CorrectedActivity(filled, data, rescaled = null)
    return filled.withDistance(distance.value, data)
}

private fun ActivityRecord.withDistance(typed: Long?, data: ActivityStreamData?): CorrectedActivity {
    val base = recorded(TypedFigure.DISTANCE) ?: return CorrectedActivity(withAddedDistance(typed), data, rescaled = null)
    val to = typed?.takeIf { it > 0 } ?: base
    val from = distance?.takeIf { it > 0 } ?: base
    return if (from == to) {
        CorrectedActivity(copy(distance = to).withRecorded(base), data, rescaled = null)
    } else {
        val rescale = DistanceRescale(from, to, base)
        val scaled = data?.let(rescale::streams)
        CorrectedActivity(rescale.record(this).withRecorded(base).summarizing(scaled), scaled, rescale)
    }
}

/** This record, with no distance recorded to scale from, at the [typed] one: the total alone, and the pace it gives. */
private fun ActivityRecord.withAddedDistance(typed: Long?): ActivityRecord =
    copy(distance = typed, recordedDistance = null, avgSpeed = averageSpeed(typed)).marked(mapOf(TypedFigure.DISTANCE to FigureEdit(typed)))

/** This record at its new distance, marked as typed over the [base] recorded, or as recorded once it's that again. */
private fun ActivityRecord.withRecorded(base: Long): ActivityRecord {
    val typed = distance.takeIf { it != base }
    return copy(recordedDistance = base.takeIf { typed != null }).marked(mapOf(TypedFigure.DISTANCE to FigureEdit(typed)))
}

/** This record with what's worked out from distance, laps and time worked out again from [data], already rescaled. */
private fun ActivityRecord.summarizing(data: ActivityStreamData?): ActivityRecord =
    copy(
        avgSpeed = averageSpeed(distance),
        lapSpeeds = if (data?.laps != null) CardPreviewData.lapSpeeds(data) else lapSpeeds,
        bestEfforts = if (data?.distance != null) BestEfforts.of(data) else bestEfforts,
    )

private fun ActivityRecord.averageSpeed(meters: Long?): Long? = UnitConversions.averageSpeed(meters?.toDouble(), movingTime ?: elapsedTime)

/** This record with each of [edits]' figures marked as typed, or no longer marked where the edit cleared it. */
private fun ActivityRecord.marked(edits: Map<String, FigureEdit?>): ActivityRecord {
    val typed = edits.filterValues { it?.value != null }.keys
    val cleared = edits.filterValues { it != null && it.value == null }.keys
    val marks = typedFigures.orEmpty().toSet() - cleared + typed
    return copy(typedFigures = TypedFigureMarks.ordered(marks).ifEmpty { null })
}

/**
 * This recording as an attempt that was cut short left it, finished: [plan] is what the first attempt worked out, and [data] the charts
 * with those still unscaled rescaled by it. Null when its distance is no longer one the plan knows, which another device's change is.
 */
internal fun ActivityRecord.finishing(
    plan: RescalePlan,
    change: FiguresChange,
    hasTrack: Boolean,
    data: ActivityStreamData?,
): ActivityRecord? {
    if (distance != plan.from && distance != plan.to) return null
    val strokes = if (distance == plan.from) plan.rescale().record(this).avgStrokeDistance else avgStrokeDistance
    val base = plan.recorded
    return corrected(change.copy(distance = null), hasTrack, data)
        .record
        .copy(distance = plan.to, maxSpeed = plan.maxSpeed, avgStrokeDistance = strokes)
        .withRecorded(base)
        .summarizing(data)
}

/**
 * This record, about to be queued behind a correction of its recording, with the figures [change] typed as the correction left them on
 * [edited]: so sending it doesn't undo the correction. The start comes from [edited] whole, since this record may hold only the day of a
 * hidden one. A figure this record says a device recorded since stays.
 */
internal fun ActivityRecord.withCorrectionsOf(edited: ActivityRecord, change: FiguresChange): ActivityRecord {
    val offered = FigureCorrections.offered(this, hasTrack = false, streams = null)
    val typed = corrected(change.copy(distance = null, start = null, lengths = null, dive = null), hasTrack = false, data = null).record
    val swum = if (change.lengths == null) typed else LengthCorrections.withLengthsOf(typed, edited)
    // Its own site is this record's: a rewrite may be what changed it.
    val dived = if (change.dive == null) swum else swum.withDiveOf(edited)
    val filled =
        if (change.start == null) dived
        else dived.copy(startedAt = edited.startedAt, utcOffset = edited.utcOffset, recordedStart = edited.recordedStart)
    if (change.distance == null || TypedFigure.DISTANCE !in offered) return filled
    return filled
        .copy(
            distance = edited.distance,
            recordedDistance = edited.recordedDistance,
            avgSpeed = edited.avgSpeed,
            maxSpeed = edited.maxSpeed,
            avgStrokeDistance = edited.avgStrokeDistance,
            lapSpeeds = edited.lapSpeeds,
            bestEfforts = edited.bestEfforts,
        )
        .marked(mapOf(TypedFigure.DISTANCE to FigureEdit(edited.distance.takeIf { edited.isTyped(TypedFigure.DISTANCE) })))
}

/** This recording with the dive figures and tanks of [other], keeping its own dive site's name. */
internal fun ActivityRecord.withDiveOf(other: ActivityRecord): ActivityRecord = copy(dive = other.dive.withSite(dive?.site.orEmpty()))
