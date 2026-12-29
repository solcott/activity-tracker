package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.data.activity.figure
import io.github.solcott.activitytracker.data.activity.isAdded
import io.github.solcott.activitytracker.data.activity.isTyped
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.TypedFigure
import kotlinx.collections.immutable.persistentListOf

/** What an activity's page says of the figures its athlete typed into a recording (feed/figure-corrections). */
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
     * "Distance edited, recorded as 8.2 km. Calories added by hand.", of the figures [record], as served to the viewer, holds; null when
     * none was typed. On a combined activity a typed distance is just "edited": its members hold what was recorded.
     */
    fun line(record: ActivityRecord, units: UnitSystem): AppText? {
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
        return AppText.sentences(listOfNotNull(edited, AppText.prose(names)?.let { AppText.named("typed_added", it) }))
    }
}
