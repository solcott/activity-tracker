package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.lexicon.app.CardSet
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** The Sets strip, its sheet and the exercise list (feed/set-editor). */
object SetsSamples {
    private fun row(category: String, exercise: String?, vararg sets: CardSet) =
        ExerciseSets(category, exercise, sets.map { it.copy(category = category, exercise = exercise) }.toImmutableList())

    private fun set(reps: Int?, grams: Int? = null) = CardSet(reps = reps, weight = grams)

    private fun entry(number: Int, reps: String = "", weight: String = "", time: String = "", recorded: Int? = null) =
        SetEntry(number, number, textFieldStateOf(reps), textFieldStateOf(time), textFieldStateOf(weight), recordedSeconds = recorded)

    /** A workout with no sets yet: the strip reads None and opens to Add exercise. */
    val none: SetsField
        get() = SetsField()

    /** Three exercises, the last with no weight. */
    val three: SetsField
        get() =
            SetsField(
                persistentListOf(
                    row("squat", "barbell_back_squat", set(10, 80_000), set(10, 90_000), set(10, 90_000)),
                    row("bench_press", "barbell_bench_press", set(8, 60_000), set(8, 60_000), set(6, 65_000)),
                    row("push_up", null, set(20), set(15)),
                ),
            )

    /** Three rounds of a squat and a row, a row per exercise all the same, then a plank held for a time. */
    val circuit: SetsField
        get() =
            SetsField(
                persistentListOf(
                    row("squat", "goblet_squat", set(12, 24_000), set(12, 24_000), set(12, 24_000)),
                    row("row", null, set(10, 40_000), set(10, 40_000), set(10, 40_000)),
                    row("plank", "plank", set(null)),
                ),
            )

    /** Names too long for a phone's line. */
    val longNames: SetsField
        get() =
            SetsField(
                persistentListOf(
                    row(
                        "shoulder_stability",
                        "bent_arm_lateral_raise_and_external_rotation",
                        set(12, 4_000),
                        set(12, 4_000),
                    ),
                    row("hip_stability", "standing_rear_leg_raise", set(15)),
                ),
            )

    val unreadable: SetsField
        get() = SetsField(unreadable = true)

    /** An exercise already in the workout, as typed. */
    val sheet: SetSheet
        get() = SetSheet("squat", "barbell_back_squat", persistentListOf(entry(1, "10", "80"), entry(2, "10", "90"), entry(3, "10", "90")))

    /** A new exercise, its one empty set waiting for its reps. */
    val sheetNew: SetSheet
        get() = SetSheet("squat", "barbell_back_squat", persistentListOf(entry(1)), isNew = true, canConfirm = false)

    /** Sets a watch recorded, each with its time, the last counted with no reps. */
    val sheetRecorded: SetSheet
        get() =
            SetSheet(
                "deadlift",
                "barbell_deadlift",
                persistentListOf(entry(1, "8", "100", recorded = 41), entry(2, "8", "100", recorded = 44), entry(3, recorded = 38)),
            )

    /** Held for a time, not counted. */
    val sheetTimed: SetSheet
        get() = SetSheet("plank", "plank", persistentListOf(entry(1, time = "0:45"), entry(2, time = "1:00")), timed = true)

    /** A set lacks its reps and another's weight is past what a set holds, so Done waits. */
    val sheetWrong: SetSheet
        get() =
            sheet.copy(
                sets = persistentListOf(entry(1, "10", "80"), entry(2, "10", "9000").copy(weightWrong = true), entry(3, weight = "90")),
                canConfirm = false,
            )

    private val all =
        persistentListOf(
            ExerciseChoice("bench_press", "barbell_bench_press"),
            ExerciseChoice("curl", "barbell_biceps_curl"),
            ExerciseChoice("deadlift", "barbell_deadlift"),
            ExerciseChoice("squat", "barbell_back_squat"),
            ExerciseChoice("squat", "goblet_squat"),
            ExerciseChoice("shoulder_stability", "bent_arm_lateral_raise_and_external_rotation"),
            ExerciseChoice("squat", null),
        )

    /** The exercise list: what the athlete did lately, then everything. */
    val picker: ExercisePicker
        get() =
            ExercisePicker(recent = persistentListOf(ExerciseChoice("squat", "barbell_back_squat"), ExerciseChoice("row", null)), all = all)

    val pickerResults: ExercisePicker
        get() =
            picker.copy(
                query = textFieldStateOf("squat"),
                searching = true,
                results = all.filter { it.category == "squat" }.sortedBy { it.exercise != null }.toImmutableList(),
            )

    val pickerNoResults: ExercisePicker
        get() = picker.copy(query = textFieldStateOf("zumba"), searching = true)
}
