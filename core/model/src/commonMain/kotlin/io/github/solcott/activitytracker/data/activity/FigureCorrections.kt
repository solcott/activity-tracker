package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TypedFigure

/**
 * Which figures of a recorded activity its athlete can fill in or correct (feed/figure-corrections), each by its [TypedFigure] token. The
 * edit form asks before it offers one, and the queued change asks again as it's sent, so a figure a device recorded is never lost.
 */
object FigureCorrections {
    /** Every figure an athlete can type, in the order forms show them. */
    val ALL: List<String> =
        listOf(
            TypedFigure.DISTANCE,
            TypedFigure.ELEVATION_GAIN,
            TypedFigure.AVG_TEMPERATURE,
            TypedFigure.AVG_HEART_RATE,
            TypedFigure.MAX_HEART_RATE,
            TypedFigure.AVG_POWER,
            TypedFigure.CALORIES,
        )

    /**
     * The figures of [record], a recording with every detail laid over it, that can be typed: those already typed, and those neither it nor
     * its [streams] hold. Distance can be typed though recorded, but only where nothing else says how far it went: no track ([hasTrack], or
     * a route line), no pool lengths and one leg at most. None for a dive or a combined activity, whose members are corrected instead.
     */
    fun offered(record: ActivityRecord, hasTrack: Boolean, streams: ActivityStreamData?): Set<String> {
        if (record.combined != null || record.dive != null || record.sport == Sport.DIVE) return emptySet()
        return ALL.filterTo(mutableSetOf()) { figure ->
            when {
                record.isTyped(figure) -> true
                figure == TypedFigure.DISTANCE -> !measuresDistance(record, hasTrack, streams)
                else -> record.recorded(figure) == null && !charts(streams, figure)
            }
        }
    }

    private fun measuresDistance(record: ActivityRecord, hasTrack: Boolean, streams: ActivityStreamData?): Boolean {
        val lengths = !streams?.lengths.isNullOrEmpty() || (record.lengthCount ?: 0) > 0
        return hasTrack || record.polyline != null || lengths || streams?.legs.orEmpty().size > 1
    }

    /** Whether [streams] chart what [figure] sums up. */
    private fun charts(streams: ActivityStreamData?, figure: String): Boolean {
        val chart =
            when (figure) {
                TypedFigure.ELEVATION_GAIN -> streams?.altitude
                TypedFigure.AVG_TEMPERATURE -> streams?.temperature
                TypedFigure.AVG_HEART_RATE,
                TypedFigure.MAX_HEART_RATE -> streams?.heartRate
                TypedFigure.AVG_POWER -> streams?.power
                else -> null
            }
        return chart.orEmpty().any { it != null }
    }
}

/** Whether the athlete typed [figure] (a [TypedFigure] token) into this recording. */
fun ActivityRecord.isTyped(figure: String): Boolean = figure in typedFigures.orEmpty()

/** Whether [figure] was typed where the device recorded none, rather than over what it did. */
fun ActivityRecord.isAdded(figure: String): Boolean = isTyped(figure) && !(figure == TypedFigure.DISTANCE && recordedDistance != null)

/** This record's [figure] (a [TypedFigure] token) in its own unit; null when it has none. */
fun ActivityRecord.figure(figure: String): Long? =
    when (figure) {
        TypedFigure.DISTANCE -> distance
        TypedFigure.ELEVATION_GAIN -> elevationGain
        TypedFigure.AVG_TEMPERATURE -> avgTemperature
        TypedFigure.AVG_HEART_RATE -> avgHeartRate?.toLong()
        TypedFigure.MAX_HEART_RATE -> maxHeartRate?.toLong()
        TypedFigure.AVG_POWER -> avgPower?.toLong()
        TypedFigure.CALORIES -> calories?.toLong()
        TypedFigure.LENGTHS -> lengthCount?.toLong()
        else -> null
    }

/**
 * What the device recorded for [figure], whatever the athlete typed since; null when it recorded none. A 0 is none, as treadmills and
 * trainers write one for what they don't measure, except for a temperature.
 */
fun ActivityRecord.recorded(figure: String): Long? {
    // Corrected lengths keep the recorded distance too, with no mark of its own (feed/length-editor).
    val kept = recordedDistance.takeIf { figure == TypedFigure.DISTANCE }
    val value = if (isTyped(figure)) kept else kept ?: figure(figure)
    return value?.takeIf { it != 0L || figure == TypedFigure.AVG_TEMPERATURE }
}
