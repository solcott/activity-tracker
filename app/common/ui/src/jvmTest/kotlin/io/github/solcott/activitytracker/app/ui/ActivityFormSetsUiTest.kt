package io.github.solcott.activitytracker.app.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.record.ExercisePicker
import io.github.solcott.activitytracker.app.record.SetSheet
import io.github.solcott.activitytracker.app.record.SetsEvent
import io.github.solcott.activitytracker.app.record.SetsField
import io.github.solcott.activitytracker.app.record.SetsSamples
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Sets strip, its sheet and the exercise list (feed/set-editor), from the samples. */
@OptIn(ExperimentalTestApi::class)
class ActivityFormSetsUiTest {
    private val events = mutableListOf<SetsEvent>()

    private fun ComposeUiTest.strip(field: SetsField, enabled: Boolean = true) = setContent {
        AppPreview {
            AppGroup(top = 0.dp, inset = 0.dp) {
                ActivityFormSetsStrip(field.copy(eventSink = { events += it }), isOpen = true, enabled = enabled, onToggle = {})
            }
        }
    }

    private fun ComposeUiTest.sheet(sheet: SetSheet, wide: Boolean = false) = setContent {
        AppPreview { SetSheetContent(sheet, wide, { events += it }) }
    }

    private fun ComposeUiTest.picker(picker: ExercisePicker) = setContent {
        AppPreview { ExercisePickerContent(picker, wide = true, { events += it }) }
    }

    @Test
    fun theStripListsARowPerExerciseAndOpensIt() = runComposeUiTest {
        strip(SetsSamples.three)
        onNodeWithText("8 sets", substring = true).assertExists()
        onNodeWithText("Bench press").performClick()
        onNodeWithTag(ActivityFormSetsTags.ADD_EXERCISE).performClick()
        assertEquals(listOf(SetsEvent.OpenExercise(1), SetsEvent.AddExercise), events)
    }

    @Test
    fun setsThatCouldntLoadDontOpen() = runComposeUiTest {
        strip(SetsSamples.unreadable)
        onNodeWithText("Couldn’t load the sets", substring = true).assertExists()
        onNodeWithTag(ActivityFormSetsTags.ADD_EXERCISE).assertDoesNotExist()
        onNodeWithTag(ActivityFormSetsTags.STRIP).assert(hasClickAction().not())
    }

    @Test
    fun aFullWorkoutSaysSoInPlaceOfAddExercise() = runComposeUiTest {
        strip(SetsSamples.three.copy(full = true))
        onNodeWithTag(ActivityFormSetsTags.ADD_EXERCISE).assertDoesNotExist()
        onNodeWithText("up to 500 sets", substring = true).assertExists()
    }

    @Test
    fun whileSavingNothingOpens() = runComposeUiTest {
        strip(SetsSamples.three, enabled = false)
        onNodeWithTag(ActivityFormSetsTags.ADD_EXERCISE).assertIsNotEnabled()
    }

    @Test
    fun theSheetAddsCopiesAndRemovesSets() = runComposeUiTest {
        sheet(SetsSamples.sheet)
        onNodeWithText("Copies set 3").assertExists()
        onNodeWithTag(ActivityFormSetsTags.ADD_SET).performClick()
        onNodeWithContentDescription("Remove set 2").performClick()
        onNodeWithText("Time").performClick()
        onNodeWithTag(ActivityFormSetsTags.CHANGE).performClick()
        onNodeWithTag(ActivityFormSetsTags.REMOVE).performScrollTo().performClick()
        onNodeWithText("Done").performClick()
        onNodeWithText("Cancel").performClick()
        assertEquals(
            listOf(
                SetsEvent.AddSet,
                SetsEvent.RemoveSet(2),
                SetsEvent.TimedChanged(true),
                SetsEvent.ChangeExercise,
                SetsEvent.RemoveExercise,
                SetsEvent.Confirm,
                SetsEvent.Cancel,
            ),
            events,
        )
    }

    @Test
    fun eachFieldSaysItsSetWhatItHoldsAndItsUnit() = runComposeUiTest {
        sheet(SetsSamples.sheet)
        onNodeWithContentDescription("Set 1, reps").assertTextContains("10")
        onNodeWithContentDescription("Set 2, weight in kilograms").assertTextContains("90")
    }

    @Test
    fun aSheetInPoundsSaysPounds() = runComposeUiTest {
        sheet(SetsSamples.sheet.copy(units = UnitSystem.Imperial))
        onNodeWithContentDescription("Set 2, weight in pounds").assertExists()
        onNodeWithContentDescription("Set 2, weight in kilograms").assertDoesNotExist()
    }

    /** feed/set-editor, Typing with a keyboard: reps, weight, the next set's reps; the remove buttons come after the last field. */
    @Test
    fun tabGoesAlongTheFieldsThenTheRemoveButtons() = runComposeUiTest {
        sheet(SetsSamples.sheet, wide = true)
        onNodeWithContentDescription("Set 1, reps").requestFocus()
        val stops =
            listOf(
                "Set 1, reps",
                "Set 1, weight in kilograms",
                "Set 2, reps",
                "Set 2, weight in kilograms",
                "Set 3, reps",
                "Set 3, weight in kilograms",
                "Remove set 1",
                "Remove set 2",
                "Remove set 3",
            )
        stops.zipWithNext { from, to ->
            onNodeWithContentDescription(from).assertIsFocused().performKeyInput { pressKey(Key.Tab) }
            onNodeWithContentDescription(to).assertIsFocused()
        }
        stops.reversed().zipWithNext { from, to ->
            onNodeWithContentDescription(from).performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }
            onNodeWithContentDescription(to).assertIsFocused()
        }
    }

    @Test
    fun aNewExerciseStartsInItsRepsAndAddsOnceTheyreTyped() = runComposeUiTest {
        sheet(SetsSamples.sheetNew)
        onNodeWithContentDescription("Set 1, reps").assertIsFocused()
        onNodeWithText("Add").assertIsNotEnabled()
        onNodeWithTag(ActivityFormSetsTags.PROBLEM).assertTextContains("Every set needs its reps.")
        onNodeWithTag(ActivityFormSetsTags.REMOVE).assertDoesNotExist()
    }

    @Test
    fun aRecordedTimeIsShownAndHasNoField() = runComposeUiTest {
        sheet(SetsSamples.sheetRecorded.copy(timed = true))
        onNodeWithContentDescription("Set 1, recorded time 0:41").assertTextContains("0:41")
        onNodeWithContentDescription("Set 1, time").assertDoesNotExist()
        onNodeWithText("Done").assertIsEnabled()
    }

    @Test
    fun aRecordedTimeShowsUnderItsSetOnAPhoneAndInAColumnOnAWideSheet() = runComposeUiTest {
        sheet(SetsSamples.sheetRecorded)
        onNodeWithContentDescription("Set 1, recorded time 0:41").assertTextContains("Recorded · 0:41")
    }

    @Test
    fun aWeightPastTheLimitIsNamedWithItsSet() = runComposeUiTest {
        sheet(SetsSamples.sheetWrong)
        onNodeWithText("Set 2: a weight goes up to", substring = true).assertExists()
        onNodeWithText("Done").assertIsNotEnabled()
    }

    @Test
    fun theListShowsRecentExercisesThenAllAndPicksOne() = runComposeUiTest {
        picker(SetsSamples.picker)
        onNodeWithText("Recent").assertExists()
        onNodeWithText("All exercises").assertExists()
        onNode(hasText("Deadlift") and hasClickAction()).performClick()
        onNodeWithText("Cancel").performClick()
        assertEquals(listOf(SetsEvent.Pick("deadlift", "barbell_deadlift"), SetsEvent.ClosePicker), events)
    }

    @Test
    fun aSearchShowsWhatItFoundOrSaysNone() = runComposeUiTest {
        picker(SetsSamples.pickerResults)
        onNodeWithText("All exercises").assertDoesNotExist()
        onNode(hasText("Squat") and hasText("Category")).assertExists()
    }

    @Test
    fun aSearchThatFindsNothingSaysSo() = runComposeUiTest {
        picker(SetsSamples.pickerNoResults)
        onNodeWithText("No exercises found.", substring = true).assertExists()
    }
}
