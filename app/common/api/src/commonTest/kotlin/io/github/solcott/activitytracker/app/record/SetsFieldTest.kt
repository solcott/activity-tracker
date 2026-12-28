package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.CardSet
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** What the Sets strip and its sheet say (feed/set-editor), in both units. */
class SetsFieldTest {
    private val squats =
        ExerciseSets(
            "squat",
            "barbell_back_squat",
            List(3) { CardSet("squat", exercise = "barbell_back_squat", reps = 10, weight = 100_000) }.toImmutableList(),
        )
    private val pushUps = ExerciseSets("push_up", null, persistentListOf(CardSet("push_up", reps = 20)))

    private fun entry(number: Int, repsWrong: Boolean = false, timeWrong: Boolean = false, weightWrong: Boolean = false) =
        SetEntry(
            number,
            number,
            textFieldStateOf("10"),
            textFieldStateOf(""),
            textFieldStateOf(""),
            repsWrong = repsWrong,
            timeWrong = timeWrong,
            weightWrong = weightWrong,
        )

    @Test
    fun theClosedStripCountsSetsAndTheirWeight() {
        val field = SetsField(persistentListOf(squats, pushUps))
        assertEquals(
            AppText.dotted(AppText.count("picture_sets", 4), StatText.totalWeight(3_000_000, UnitSystem.Metric)),
            SetsTexts.summary(field),
        )
        assertEquals(
            AppText.dotted(AppText.count("picture_sets", 4), StatText.totalWeight(3_000_000, UnitSystem.Imperial)),
            SetsTexts.summary(field.copy(units = UnitSystem.Imperial)),
        )
        assertEquals(AppText.count("picture_sets", 1), SetsTexts.summary(SetsField(persistentListOf(pushUps))), "bodyweight alone")
        assertEquals(AppText.named("sets_strip_none"), SetsTexts.summary(SetsField()))
        assertEquals(AppText.named("sets_strip_unreadable"), SetsTexts.summary(SetsField(unreadable = true)))
    }

    @Test
    fun aRowIsNamedByItsExerciseElseItsCategoryElseExercise() {
        assertEquals("exercise_barbell_back_squat", (squats.name as AppText.Named).name)
        assertEquals("exercise_push_up", (pushUps.name as AppText.Named).name)
        assertEquals(AppText.named("set_exercise"), ExerciseSets(null, null, persistentListOf()).name)
        assertEquals(SetsTexts.category, ExerciseChoice("carry", null).line)
        assertEquals("exercise_squat", (ExerciseChoice("squat", "barbell_back_squat").line as AppText.Named).name)
    }

    @Test
    fun theSheetSaysTheFirstThingWrongElseWhatIsMissing() {
        val fine = SetSheet("squat", null, persistentListOf(entry(1), entry(2)))
        assertNull(fine.problem)
        assertNull(fine.needs)
        assertEquals(AppText.named("sets_copies", AppText.whole(2)), fine.copies)
        val waiting = fine.copy(canConfirm = false)
        assertEquals(AppText.named("sets_needs_reps"), waiting.needs)
        assertEquals(AppText.named("sets_needs_time"), waiting.copy(timed = true).needs)

        val wrong = waiting.copy(sets = persistentListOf(entry(1), entry(2, weightWrong = true), entry(3, repsWrong = true)))
        val two = AppText.whole(2)
        assertEquals(AppText.named("sets_wrong_weight", two, StatText.totalWeight(2_000_000, UnitSystem.Metric)), wrong.problem)
        assertEquals(
            AppText.named("sets_wrong_weight", two, StatText.totalWeight(2_000_000, UnitSystem.Imperial)),
            wrong.copy(units = UnitSystem.Imperial).problem,
        )
        assertNull(wrong.needs)
        assertNull(fine.copy(sets = persistentListOf(entry(1, repsWrong = true)), timed = true).problem, "reps don't count on Time")
    }

    @Test
    fun aFieldIsReadWithItsSetsNumberAndUnit() {
        val two = AppText.whole(2)
        assertEquals(AppText.named("sets_field_weight_kg", two), entry(2).weightLabel(UnitSystem.Metric))
        assertEquals(AppText.named("sets_field_weight_lb", two), entry(2).weightLabel(UnitSystem.Imperial))
        assertNull(entry(2).recordedLabel)
        assertEquals(
            AppText.named("sets_recorded_time", two, AppText.written("0:41")),
            entry(2).copy(recordedSeconds = 41).recordedLabel,
        )
    }

    @Test
    fun strengthHiitAndCardioTakeSets() {
        assertTrue(listOf(Sport.STRENGTH, Sport.HIIT, Sport.CARDIO).all(SetsField::offers))
        assertFalse(SetsField.offers(Sport.RIDE))
    }
}
