package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.test.CircuitReceiveTurbine
import com.slack.circuit.test.presenterTestOf
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.WorkoutSet
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest

/** The set editor's rules (feed/set-editor), one test per scenario, over the strip's own state. */
class SetsEditorTest {
    private data class Strip(val field: SetsField?, val sets: List<WorkoutSet>, val change: List<WorkoutSet>?, val lists: Boolean) :
        CircuitUiState {
        val open: SetsField
            get() = assertNotNull(this.field)

        val sheet: SetSheet
            get() = assertNotNull(open.sheet)

        fun send(event: SetsEvent) = open.eventSink(event)
    }

    private val squat = WorkoutSet(category = "squat", exercise = "barbell_back_squat", reps = 10, weight = 80_000)
    private val row = WorkoutSet(category = "row", reps = 8, weight = 40_000)
    private val recorded =
        listOf(
            WorkoutSet(0, elapsed = 40, category = "squat", reps = 10, weight = 60_000),
            WorkoutSet(40, elapsed = 710, rest = true),
            WorkoutSet(750, elapsed = 41, category = "squat", reps = 9),
            WorkoutSet(791, elapsed = 60, rest = true),
            WorkoutSet(851, elapsed = 30, category = "deadlift", reps = 5, weight = 100_000),
        )

    private var sport by mutableStateOf(Sport.STRENGTH)

    private suspend fun edit(
        stored: List<WorkoutSet>? = emptyList(),
        units: UnitSystem = UnitSystem.Metric,
        holds: Boolean = false,
        recent: ImmutableList<ExerciseChoice> = persistentListOf(),
        block: suspend CircuitReceiveTurbine<Strip>.() -> Unit,
    ) =
        presenterTestOf({
            val editor = rememberSetsEditor("activity", sport, stored?.toImmutableList(), units, holds) { recent }
            Strip(editor.field, editor.sets, editor.change, editor.listsSets)
        }) {
            last = null
            block()
            cancelAndIgnoreRemainingEvents()
        }

    private fun TextFieldState.type(text: String) = setTextAndPlaceCursorAtEnd(text)

    /** The strip once everything sent to it has settled: all of it runs on the test's own scheduler. */
    private fun CircuitReceiveTurbine<Strip>.settled(): Strip {
        scheduler.runCurrent()
        val next = runCatching { expectMostRecentItem() }.getOrNull() ?: last
        last = next
        return checkNotNull(next)
    }

    private var last: Strip? = null

    private fun CircuitReceiveTurbine<Strip>.after(event: SetsEvent): Strip {
        settled().send(event)
        return settled()
    }

    private fun CircuitReceiveTurbine<Strip>.openRow(index: Int = 0): Strip = after(SetsEvent.OpenExercise(index))

    private fun CircuitReceiveTurbine<Strip>.pick(category: String, exercise: String?): Strip {
        after(SetsEvent.AddExercise)
        return after(SetsEvent.Pick(category, exercise))
    }

    private fun CircuitReceiveTurbine<Strip>.done(): Strip {
        assertTrue(settled().sheet.canConfirm, "Done waits: ${last?.sheet}")
        return after(SetsEvent.Confirm).also { assertNull(it.open.sheet) }
    }

    private lateinit var scheduler: TestCoroutineScheduler

    private fun test(body: suspend () -> Unit) = runTest {
        scheduler = testScheduler
        body()
    }

    @Test
    fun theStripShowsForSportsWithSetsAndForAnyActivityThatHasSome() = test {
        edit { assertEquals(0, settled().open.setCount) }
        sport = Sport.RIDE
        edit { assertNull(settled().field) }
        edit(recorded) { assertEquals(3, settled().open.setCount) }
    }

    @Test
    fun setsTypedBeforeASportChangeStay() = test {
        edit {
            pick("squat", null).sheet.sets.single().reps.type("5")
            done()
            sport = Sport.YOGA
            val yoga = settled()
            assertEquals(1, yoga.open.setCount)
            assertTrue(yoga.lists)
        }
    }

    @Test
    fun aCircuitIsARowPerExerciseInTheOrderFirstDone() = test {
        edit(List(3) { listOf(squat, row) }.flatten()) {
            val rows = settled().open.rows
            assertEquals(listOf("squat" to 3, "row" to 3), rows.map { it.category to it.sets.size })
        }
    }

    @Test
    fun fixingARepCountChangesThatSetAlone() = test {
        edit(recorded) {
            val sheet = openRow().sheet
            assertEquals(listOf("10", "9"), sheet.sets.map { it.reps.text.toString() })
            sheet.sets[1].reps.type("10")
            val fixed = done()
            assertEquals(recorded.toMutableList().also { it[2] = it[2].copy(reps = 10) }, fixed.change)
            assertEquals(listOf(10, 10), fixed.open.rows[0].sets.map { it.reps })
        }
    }

    @Test
    fun cancelKeepsNothing() = test {
        edit(recorded) {
            val strip = openRow()
            strip.sheet.sets[0].weight.type("90")
            strip.send(SetsEvent.Cancel)
            val closed = settled()
            assertNull(closed.change)
            assertEquals("60", openRow().sheet.sets[0].weight.text.toString(), "it opens as stored")
        }
    }

    @Test
    fun doneWithNothingChangedIsNoChange() = test {
        edit(recorded) {
            openRow().send(SetsEvent.Confirm)
            assertNull(settled().change)
        }
    }

    @Test
    fun addSetCopiesTheLastOne() = test {
        edit {
            val strip = pick("squat", "barbell_back_squat")
            assertTrue(strip.sheet.isNew)
            assertFalse(strip.sheet.canConfirm, "an empty set lacks its reps")
            strip.sheet.sets.single().reps.type("10")
            strip.sheet.sets.single().weight.type("80")
            strip.send(SetsEvent.AddSet)
            strip.send(SetsEvent.AddSet)
            assertEquals(List(3) { squat }, done().change)
        }
    }

    @Test
    fun aSetAddedToACircuitGoesAfterTheExercisesLast() = test {
        edit(listOf(row, squat, row)) {
            val strip = openRow(1)
            strip.send(SetsEvent.AddSet)
            assertEquals(listOf(row, squat, squat, row), done().change)
        }
    }

    @Test
    fun aCopyOfARecordedSetHasNoRecordedTime() = test {
        edit(recorded) {
            openRow().send(SetsEvent.AddSet)
            val added = done().change!!
            assertEquals(WorkoutSet(category = "squat", reps = 9), added[3])
            assertEquals(recorded, added.filterIndexed { i, _ -> i != 3 })
        }
    }

    @Test
    fun removeExerciseLeavesTheOthersAsTheyWere() = test {
        edit(listOf(squat, row, squat, row)) {
            openRow(1).send(SetsEvent.RemoveExercise)
            val left = settled()
            assertEquals(listOf(squat, squat), left.change)
            assertEquals(listOf("squat"), left.open.rows.map { it.category })
        }
    }

    @Test
    fun removingTheLastSetThenDoneRemovesTheExerciseAndTheRestsGoWithTheLast() = test {
        edit(recorded) {
            val strip = openRow()
            strip.sheet.sets.forEach { strip.send(SetsEvent.RemoveSet(it.id)) }
            val deadlift = done()
            assertEquals(listOf(recorded[1], recorded[3], recorded[4]), deadlift.change, "the rests stay while a set is left")
            openRow().send(SetsEvent.RemoveExercise)
            val none = settled()
            assertEquals(emptyList(), none.change)
            assertFalse(none.lists)
        }
    }

    @Test
    fun anActivityHoldsFiveHundredSetsRestsIncluded() = test {
        val rest = WorkoutSet(0, elapsed = 10, rest = true)
        edit(List(498) { rest } + squat) {
            val strip = openRow()
            assertFalse(strip.open.full)
            strip.send(SetsEvent.AddSet)
            val last = settled()
            assertFalse(last.sheet.canAdd)
            last.send(SetsEvent.AddSet)
            assertEquals(2, last.sheet.sets.size)
            val full = done()
            assertTrue(full.open.full)
            full.send(SetsEvent.AddExercise)
            assertNull(settled().field?.picker)
        }
    }

    @Test
    fun theListStartsWithRecentExercisesAndSearchFindsCategories() = test {
        val recent = persistentListOf(ExerciseChoice("squat", "barbell_back_squat"), ExerciseChoice("row", null))
        edit(recent = recent) {
            settled().send(SetsEvent.AddExercise)
            val picker = assertNotNull(settled().open.picker)
            assertEquals(recent, picker.recent)
            assertTrue(picker.all.size > 1_000)
            picker.query.type("calf")
            val found = assertNotNull(settled().open.picker).results
            assertEquals(ExerciseChoice("calf_raise", null), found.first(), "the category first")
            assertTrue(ExerciseChoice("calf_raise", "donkey_calf_raise") in found)
            picker.query.type("zzz")
            assertTrue(settled().open.picker!!.noResults)
        }
    }

    @Test
    fun searchReadsNamesAsPeopleTypeThem() {
        fun found(query: String) = ExerciseSearch.results(query)
        assertTrue(ExerciseChoice("squat", "barbell_back_squat") in found("back squats"))
        assertTrue(ExerciseChoice("shoulder_press", "overhead_barbell_press") in found("overhead press"))
        assertTrue(ExerciseChoice("push_up", null) in found("Push-ups"))
        assertTrue(ExerciseChoice("push_up", null) in found("pushup"))
        assertEquals(emptyList(), found("  "))
    }

    @Test
    fun aCategoryIsStoredWithNoExercise() = test {
        edit {
            pick("carry", null).sheet.sets.single().reps.type("1")
            assertEquals(listOf(WorkoutSet(category = "carry", reps = 1)), done().change)
        }
    }

    @Test
    fun anExerciseAlreadyInTheWorkoutOpensWithASetAdded() = test {
        edit(listOf(squat, squat, squat.copy(reps = 6), row)) {
            val sheet = pick("squat", "barbell_back_squat").sheet
            assertFalse(sheet.isNew)
            assertEquals(listOf("10", "10", "6", "6"), sheet.sets.map { it.reps.text.toString() })
        }
    }

    @Test
    fun aPlankIsATimeWithNoReps() = test {
        edit {
            val strip = pick("plank", "plank")
            strip.send(SetsEvent.TimedChanged(true))
            strip.sheet.sets.single().time.type("0:45")
            val typed = done()
            assertEquals(listOf(WorkoutSet(category = "plank", exercise = "plank", elapsed = 45)), typed.change)
            assertTrue(openRow().sheet.timed, "a hold opens on Time")
        }
    }

    @Test
    fun aTypedSetWithoutItsRepsHoldsDoneBack() = test {
        edit(listOf(squat)) {
            val strip = openRow()
            for (text in listOf("", "0", "10000", "ten")) {
                strip.sheet.sets.single().reps.type(text)
                assertFalse(settled().sheet.canConfirm, text)
            }
            strip.send(SetsEvent.Confirm)
            strip.sheet.sets.single().reps.type("9999")
            assertTrue(settled().sheet.canConfirm)
        }
    }

    @Test
    fun aRecordedSetWithoutRepsIsKept() = test {
        val watch = listOf(WorkoutSet(0, elapsed = 40, category = "squat"), WorkoutSet(90, elapsed = 30, category = "squat", reps = 8))
        edit(watch) {
            val strip = openRow()
            assertFalse(strip.sheet.timed)
            strip.sheet.sets[1].reps.type("9")
            assertEquals(listOf(watch[0], watch[1].copy(reps = 9)), done().change)
        }
    }

    @Test
    fun timeOnARecordedSetDropsItsRepsAndKeepsItsTime() = test {
        edit(recorded) {
            openRow().send(SetsEvent.TimedChanged(true))
            val timed = done().change!!
            assertEquals(recorded[0].copy(reps = null), timed[0])
            assertEquals(recorded[2].copy(reps = null), timed[2])
        }
    }

    @Test
    fun aHoldAmongRepsIsKeptUntilTheAthleteChoosesReps() = test {
        val hold = WorkoutSet(category = "push_up", elapsed = 30)
        edit(listOf(WorkoutSet(category = "push_up", reps = 20), hold)) {
            val strip = openRow()
            assertFalse(strip.sheet.timed)
            strip.sheet.sets[0].reps.type("25")
            assertEquals(hold, done().change!![1])
            val again = openRow()
            again.sheet.sets[1].reps.type("12")
            assertEquals(WorkoutSet(category = "push_up", reps = 12), done().change!![1], "reps, so no longer a hold")
        }
    }

    @Test
    fun aBlankWeightIsBodyweight() = test {
        edit {
            pick("push_up", null).sheet.sets.single().reps.type("20")
            assertEquals(listOf(WorkoutSet(category = "push_up", reps = 20)), done().change)
        }
    }

    @Test
    fun aWeightLeftAloneKeepsItsGramsInPounds() = test {
        edit(listOf(squat.copy(weight = 60_000)), UnitSystem.Imperial) {
            val strip = openRow()
            assertEquals("132.28", strip.sheet.sets.single().weight.text.toString())
            strip.sheet.sets.single().reps.type("12")
            strip.send(SetsEvent.AddSet)
            assertEquals(List(2) { squat.copy(weight = 60_000, reps = 12) }, done().change, "its copy too")
            openRow().sheet.sets[0].weight.type("135")
            assertEquals(61_235, done().change!![0].weight)
        }
    }

    @Test
    fun aWeightGoesUpToTwoTonnes() = test {
        edit(listOf(squat)) {
            val weight = openRow().sheet.sets.single().weight
            weight.type("2000.5")
            assertTrue(settled().sheet.sets.single().weightWrong)
            weight.type("22,5")
            assertEquals(22_500, done().change!!.single().weight)
        }
    }

    @Test
    fun addingAWeightToAWatchsSetKeepsItsTimesAndTheRests() = test {
        edit(recorded) {
            val strip = openRow()
            assertEquals(listOf(40, 41), strip.sheet.sets.map { it.recordedSeconds })
            strip.sheet.sets[1].weight.type("80")
            assertEquals(recorded.toMutableList().also { it[2] = it[2].copy(weight = 80_000) }, done().change)
        }
    }

    @Test
    fun changingTheExerciseMergesItIntoTheRowThatHasIt() = test {
        edit(recorded) {
            openRow().send(SetsEvent.ChangeExercise)
            val picking = settled()
            assertTrue(picking.open.picker!!.changing)
            picking.send(SetsEvent.Pick("deadlift", null))
            val changed = settled()
            assertEquals("deadlift", changed.sheet.category)
            val merged = done()
            assertEquals(recorded.map { if (it.rest == true) it else it.copy(category = "deadlift") }, merged.change)
            assertEquals(3, merged.open.rows.single().sets.size)
        }
    }

    @Test
    fun setsWithNoExerciseShareARowAndCanBeNamed() = test {
        val unnamed = listOf(WorkoutSet(0, elapsed = 30, reps = 8), WorkoutSet(60, elapsed = 30, reps = 6))
        edit(unnamed) {
            assertEquals(2, settled().open.rows.single().sets.size)
            openRow().send(SetsEvent.ChangeExercise)
            settled().send(SetsEvent.Pick("bench_press", "barbell_bench_press"))
            settled().send(SetsEvent.Confirm)
            val named = settled().change
            assertEquals(unnamed.map { it.copy(category = "bench_press", exercise = "barbell_bench_press") }, named)
        }
    }

    @Test
    fun closingTheListForAChangeGoesBackToTheSheet() = test {
        edit(recorded) {
            openRow().send(SetsEvent.ChangeExercise)
            settled().send(SetsEvent.ClosePicker)
            assertEquals("squat", settled().sheet.category)
        }
    }

    @Test
    fun setsThatCantBeReadCantBeOpened() = test {
        edit(stored = null) {
            val strip = settled()
            assertTrue(strip.open.unreadable)
            strip.send(SetsEvent.AddExercise)
            assertNull(settled().field?.picker)
            assertNull(strip.change)
        }
        sport = Sport.RIDE
        edit(stored = null) { assertNull(settled().field) }
        edit(stored = null, holds = true) { assertTrue(settled().open.unreadable) }
    }
}
