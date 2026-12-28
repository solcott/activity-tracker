package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.activitylist.EffortPictures
import io.github.solcott.activitytracker.app.detail.StructureTableTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.CardSet
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * The activity forms' Sets strip (feed/set-editor), offered for a workout that takes sets ([offers]) and any activity that has some: a row
 * per exercise ([rows]), the exercise list while it's open ([picker]) and one exercise's sheet while it is ([sheet]). Weights are in
 * [units]. Everything goes to [eventSink], which the strip's holder fills.
 */
@Immutable
data class SetsField(
    /** One row per exercise, in the order first done. */
    val rows: ImmutableList<ExerciseSets> = persistentListOf(),
    /** The stored sets couldn't be read: the strip says so and can't open, and a save leaves them as they are. */
    val unreadable: Boolean = false,
    /** The activity holds [MAX_SETS], rests included, so no exercise can be added. */
    val full: Boolean = false,
    /** The exercise list: over the form for Add exercise, or over the [sheet] for Change exercise; null while it's closed. */
    val picker: ExercisePicker? = null,
    /** One exercise's sheet; null while none is open. */
    val sheet: SetSheet? = null,
    val units: UnitSystem = UnitSystem.Metric,
    val eventSink: (SetsEvent) -> Unit = {},
) {
    /** Every set of every row; rests aren't counted. */
    val setCount: Int
        get() = rows.sumOf { it.sets.size }

    val rowCount: Int
        get() = rows.size

    fun rowAt(index: Int): ExerciseSets = rows[index]

    companion object {
        /** The most sets an activity holds, rests included: as many as the AppView serves. */
        const val MAX_SETS: Int = 500

        /** The most reps a typed set has. */
        const val MAX_REPS: Int = 9_999

        /** The longest typed hold: 24 hours. */
        const val MAX_SECONDS: Long = 86_400

        /** The heaviest typed weight: 2,000 kg. */
        const val MAX_GRAMS: Long = 2_000_000

        /** Whether an activity of [sport] shows the strip before it has any set. */
        fun offers(sport: String): Boolean = sport == Sport.STRENGTH || sport == Sport.HIIT || sport == Sport.CARDIO
    }
}

/** An exercise's row in the open strip: its [sets], as the sets picture groups them, by [exercise] or else [category]. */
@Immutable
data class ExerciseSets(val category: String?, val exercise: String?, val sets: ImmutableList<CardSet>) {
    val name: AppText
        get() = SetsTexts.exercise(category, exercise)

    /** "3 × 10 · 90 kg", as the picture sums the exercise up. */
    fun summary(units: UnitSystem): AppText = EffortPictures.exerciseSummary(sets, units)
}

/**
 * The exercise list: the athlete's [recent] exercises, then every exercise ([all]), or, once [query] says something, the [results]. For
 * Change exercise ([changing]) it is over the exercise's sheet.
 */
@Immutable
data class ExercisePicker(
    val changing: Boolean = false,
    val query: TextFieldState = textFieldStateOf(""),
    /** The query has text, so the list is [results] rather than [recent] and [all]. */
    val searching: Boolean = false,
    val recent: ImmutableList<ExerciseChoice> = persistentListOf(),
    val all: ImmutableList<ExerciseChoice> = persistentListOf(),
    val results: ImmutableList<ExerciseChoice> = persistentListOf(),
) {
    val noResults: Boolean
        get() = searching && results.isEmpty()

    /** "Add exercise" or "Change exercise". */
    val title: AppText
        get() = if (changing) SetsTexts.changeExercise else SetsTexts.addExercise
}

/** An exercise to choose, or a whole [category] when [exercise] is null, both the FIT profile's tokens. */
@Immutable
data class ExerciseChoice(val category: String?, val exercise: String?) {
    /** Tells it from every other choice in the list. */
    val id: String
        get() = "${category.orEmpty()}/${exercise.orEmpty()}"

    val name: AppText
        get() = SetsTexts.exercise(category, exercise)

    /** Under the name: the exercise's category, or that this is a whole category. */
    val line: AppText
        get() = if (exercise == null) SetsTexts.category else SetsTexts.exercise(category, null)

    /** What choosing it sends. */
    val pick: SetsEvent
        get() = SetsEvent.Pick(category, exercise)
}

/** One exercise's sheet: its [sets], typed as reps or, when [timed], as times. */
@Immutable
data class SetSheet(
    val category: String?,
    val exercise: String?,
    val sets: ImmutableList<SetEntry>,
    val units: UnitSystem = UnitSystem.Metric,
    /** Each set is a time rather than reps. */
    val timed: Boolean = false,
    /** The exercise isn't in the workout yet: the sheet confirms with Add, and has no Remove exercise. */
    val isNew: Boolean = false,
    /** Another set may be added: the activity isn't at [SetsField.MAX_SETS]. */
    val canAdd: Boolean = true,
    /** Every set has what it needs. */
    val canConfirm: Boolean = true,
) {
    /** The header's title: the exercise's name. */
    val title: AppText
        get() = SetsTexts.exercise(category, exercise)

    val confirmLabel: AppText
        get() = AppText.named(if (isNew) "ticks_sheet_add" else "action_done")

    /** Whether any set's time was recorded, which a wide sheet gives a column of its own. */
    val hasRecordedTimes: Boolean
        get() = sets.any { it.recordedSeconds != null }

    /** Beside Add set, what the new one starts as: "Copies set 3"; null with no set to copy. */
    val copies: AppText?
        get() = sets.lastOrNull()?.let { AppText.named("sets_copies", AppText.whole(it.number)) }

    /** What is wrong with the first set that can't be saved as typed; null when nothing is. */
    val problem: AppText?
        get() = sets.firstNotNullOfOrNull { set ->
            val number = AppText.whole(set.number)
            when {
                !timed && set.repsWrong -> AppText.named("sets_wrong_reps", number)
                timed && set.timeWrong -> AppText.named("sets_wrong_time", number)
                set.weightWrong -> AppText.named("sets_wrong_weight", number, StatText.totalWeight(SetsField.MAX_GRAMS, units))
                else -> null
            }
        }

    /** What a set still lacks, while the sheet waits for it and nothing is wrong ([problem]). */
    val needs: AppText?
        get() =
            if (canConfirm || problem != null || sets.isEmpty()) null
            else AppText.named(if (timed) "sets_needs_time" else "sets_needs_reps")
}

/**
 * One set in the sheet, [number]ed from 1: its [reps] or [time], and its [weight] in the sheet's units, as typed. [id] stays with it while
 * others are added and removed.
 */
@Immutable
data class SetEntry(
    val id: Int,
    val number: Int,
    val reps: TextFieldState,
    val time: TextFieldState,
    val weight: TextFieldState,
    /** How long the recording says it took, which can't be edited; null for a typed set. */
    val recordedSeconds: Int? = null,
    val repsWrong: Boolean = false,
    val timeWrong: Boolean = false,
    val weightWrong: Boolean = false,
) {
    /** Its recorded time ("0:41"); null for a typed set. */
    val recordedTime: AppText?
        get() = recordedSeconds?.let { AppText.written(StatText.duration(it.toLong())) }

    /** Under a counted set, "Recorded · 0:41"; null for a typed set. */
    val recordedLine: AppText?
        get() = recordedTime?.let { AppText.dotted(SetsTexts.recorded, it) }

    val numberText: AppText
        get() = AppText.whole(number)

    /** What a screen reader calls each field: the set's number and what it holds, with its unit. */
    val repsLabel: AppText
        get() = AppText.named("sets_field_reps", numberText)

    val timeLabel: AppText
        get() = AppText.named("sets_field_time", numberText)

    fun weightLabel(units: UnitSystem): AppText =
        AppText.named(if (units == UnitSystem.Imperial) "sets_field_weight_lb" else "sets_field_weight_kg", numberText)

    /** "Set 2, recorded time 0:41"; null for a typed set. */
    val recordedLabel: AppText?
        get() = recordedTime?.let { AppText.named("sets_recorded_time", numberText, it) }

    val removeLabel: AppText
        get() = AppText.named("sets_remove_set", numberText)
}

sealed interface SetsEvent {
    /** Opens the exercise list to add one. */
    data object AddExercise : SetsEvent

    /** Opens the exercise list to change the open sheet's. */
    data object ChangeExercise : SetsEvent

    /** Closes the exercise list, back to the sheet for a change. */
    data object ClosePicker : SetsEvent

    /** Chooses an exercise, or a whole [category] with a null [exercise]. */
    data class Pick(val category: String?, val exercise: String?) : SetsEvent

    /** Opens the sheet of the row at [index]. */
    data class OpenExercise(val index: Int) : SetsEvent

    /** Adds a copy of the sheet's last set, or an empty one when it has none. */
    data object AddSet : SetsEvent

    /** Removes the sheet's set with this [id]. */
    data class RemoveSet(val id: Int) : SetsEvent

    /** Types the sheet's sets as times, or as reps. */
    data class TimedChanged(val timed: Boolean) : SetsEvent

    /** Removes every set of the sheet's exercise and closes the sheet. */
    data object RemoveExercise : SetsEvent

    /** Keeps the sheet's sets in the form and closes it. */
    data object Confirm : SetsEvent

    /** Closes the sheet and the exercise list, keeping nothing typed in them. */
    data object Cancel : SetsEvent
}

/** What the Sets strip, its sheet and the exercise list say (feed/set-editor), for the shared and the native forms. */
object SetsTexts {
    val title: AppText = AppText.named("sets_strip_title")
    val addExercise: AppText = AppText.named("sets_add_exercise")
    val changeExercise: AppText = AppText.named("sets_change_exercise")
    val removeExercise: AppText = AppText.named("sets_remove_exercise")
    val addSet: AppText = AppText.named("sets_add_set")
    val full: AppText = AppText.named("sets_full")
    val reps: AppText = AppText.named("sets_reps")
    val time: AppText = AppText.named("sets_time")
    val timeHint: AppText = AppText.named("sets_time_hint")
    val setNumber: AppText = AppText.named("set_number")
    val recorded: AppText = AppText.named("sets_recorded")
    val search: AppText = AppText.named("sets_search")
    val searchHint: AppText = AppText.named("sets_search_hint")
    val recent: AppText = AppText.named("search_recent")
    val allExercises: AppText = AppText.named("sets_all_exercises")
    val category: AppText = AppText.named("sets_category")
    val noResults: AppText = AppText.named("sets_no_results")

    /** The weight column's heading, with its unit. */
    fun weight(units: UnitSystem): AppText = AppText.named(if (units == UnitSystem.Imperial) "sets_weight_lb" else "sets_weight_kg")

    /** The closed strip's line: "8 sets · 4,900 kg", "None", or that the sets couldn't be loaded. */
    fun summary(field: SetsField): AppText =
        when {
            field.unreadable -> AppText.named("sets_strip_unreadable")
            field.setCount == 0 -> AppText.named("sets_strip_none")
            else -> total(field)
        }

    private fun total(field: SetsField): AppText {
        val sets = AppText.count("picture_sets", field.setCount)
        val grams = field.rows.sumOf { row -> row.sets.sumOf { (it.weight ?: 0).toLong() * (it.reps ?: 0) } }
        return if (grams > 0) AppText.dotted(sets, StatText.totalWeight(grams, field.units)) else sets
    }

    /** An exercise's name, else its category's; "Exercise" for sets recorded with neither. */
    fun exercise(category: String?, exercise: String?): AppText =
        if (category == null && exercise == null) AppText.named("set_exercise") else StructureTableTexts.exercise(exercise, category)
}
