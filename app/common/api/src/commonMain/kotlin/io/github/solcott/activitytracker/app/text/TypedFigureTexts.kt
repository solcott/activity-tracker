package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.data.activity.figure
import io.github.solcott.activitytracker.data.activity.isAdded
import io.github.solcott.activitytracker.data.activity.isTyped
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.TypedFigure
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * What an activity's page says its athlete edited of a recording: its time (feed/time-correction) and figures (feed/figure-corrections).
 */
object TypedFigureTexts {
    /** Each figure's name, first in the list and further on, in the order the forms show them. */
    private val NAMES =
        persistentListOf(
            Triple(TypedFigure.DISTANCE, "typed_first_distance", "entry_name_distance"),
            Triple(TypedFigure.ELEVATION_GAIN, "typed_first_elevation", "entry_name_elevation"),
            Triple(TypedFigure.AVG_TEMPERATURE, "typed_first_temperature", "entry_name_temperature"),
            Triple(TypedFigure.AVG_HEART_RATE, "typed_first_avg_heart_rate", "entry_name_avg_heart_rate"),
            Triple(TypedFigure.MAX_HEART_RATE, "typed_first_max_heart_rate", "entry_name_max_heart_rate"),
            Triple(TypedFigure.AVG_POWER, "typed_first_power", "entry_name_power"),
            Triple(TypedFigure.CALORIES, "typed_first_calories", "entry_name_calories"),
        )

    /**
     * "Time edited, recorded at 12:10 AM. Distance edited, recorded as 8.2 km. Calories added by hand.", of what [record], as served to the
     * viewer, holds; null when nothing was. On a combined activity each is just "edited": its members hold what was recorded. A start
     * recorded without an offset is read in the viewer's [zone], as the page's own is.
     */
    fun line(record: ActivityRecord, units: UnitSystem, zone: TimeZone): AppText? {
        val recorded = record.recordedDistance
        val edited =
            when {
                !record.isTyped(TypedFigure.DISTANCE) || record.distance == null -> null
                record.combined != null -> AppText.named("typed_distance_edited")
                recorded != null -> AppText.named("typed_distance_recorded", StatText.distance(recorded.toDouble(), units))
                else -> null
            }
        val added = NAMES.filter { (figure) ->
            record.isAdded(figure) && record.figure(figure) != null && !(figure == TypedFigure.DISTANCE && edited != null)
        }
        val names = added.mapIndexed { index, (_, first, next) -> AppText.named(if (index == 0) first else next) }
        return AppText.sentences(listOfNotNull(time(record, zone), edited, AppText.prose(names)?.let { AppText.named("typed_added", it) }))
    }

    /** When it was recorded, with its day when that is another one, or that only its time zone was edited; null while it's as recorded. */
    private fun time(record: ActivityRecord, zone: TimeZone): AppText? {
        val recorded = record.recordedStart ?: return null
        return when (val at = recorded.at) {
            null -> AppText.named("typed_time_edited")
            record.startedAt -> AppText.named("typed_zone_edited")
            else -> recordedAt(at, recorded.utcOffset, record, zone)
        }
    }

    private fun recordedAt(at: Instant, offset: Int?, record: ActivityRecord, zone: TimeZone): AppText {
        val day = at.dayAt(offset, zone)
        val time = AppText.Time(at.epochSeconds, offset)
        return if (day == record.startedAt.dayAt(record.utcOffset, zone)) AppText.named("typed_time_recorded_at", time)
        else AppText.named("typed_time_recorded_on", AppText.named("page_start_value", DateText.of(day), time))
    }

    private fun Instant.dayAt(offset: Int?, zone: TimeZone): LocalDate =
        toLocalDateTime(offset?.let { UtcOffset(seconds = it * SECONDS_PER_MINUTE).asTimeZone() } ?: zone).date
}
