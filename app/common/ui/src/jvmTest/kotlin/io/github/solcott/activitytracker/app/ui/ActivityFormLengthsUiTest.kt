package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.record.LengthsEvent
import io.github.solcott.activitytracker.app.record.LengthsField
import io.github.solcott.activitytracker.app.record.LengthsSamples
import io.github.solcott.activitytracker.app.record.LengthsSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.app.SwimStroke
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Lengths strip and its sheet (feed/length-editor), from the samples. */
@OptIn(ExperimentalTestApi::class)
class ActivityFormLengthsUiTest {
    private val events = mutableListOf<LengthsEvent>()
    private var shown by mutableStateOf(LengthsSamples.sheet)

    private fun ComposeUiTest.strip(field: LengthsField, enabled: Boolean = true, fontScale: Float = 1f) = setContent {
        AppPreview {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                AppGroup(top = 0.dp, inset = 0.dp) {
                    ActivityFormLengthsStrip(field.copy(eventSink = { events += it }), isOpen = true, enabled = enabled, onToggle = {})
                }
            }
        }
    }

    private fun ComposeUiTest.sheet(sheet: LengthsSheet, fontScale: Float = 1f) {
        shown = sheet
        setContent {
            AppPreview {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                    LengthsSheetContent(shown, wide = true, { events += it })
                }
            }
        }
    }

    @Test
    fun theStripPutsRightWhatLooksMiscounted() = runComposeUiTest {
        strip(LengthsSamples.toCheck)
        onNodeWithText("62 × 25 m · 2 to check").assertIsDisplayed()
        onNodeWithText("62 × 25 m = 1,550 m").assertExists()
        onNodeWithText("Length 14 · 1:02").assertExists()
        onNodeWithText("Twice its neighbors: a missed turn?").assertExists()
        onNodeWithContentDescription("Split length 14 in 2").performClick()
        onNodeWithContentDescription("Join lengths 40 and 41").performClick()
        onNodeWithTag(ActivityFormLengthsTags.ALL).performClick()
        assertEquals(listOf(LengthsEvent.Fix(13), LengthsEvent.Fix(40), LengthsEvent.OpenSheet), events)
    }

    @Test
    fun onlyThreeChecksAreListed() = runComposeUiTest {
        strip(LengthsSamples.many)
        onNodeWithText("62 × 25 m · 5 to check").assertExists()
        onAllNodesWithTag(ActivityFormLengthsTags.CHECK).assertCountEquals(3)
    }

    @Test
    fun correctedLengthsSayWhatWasRecorded() = runComposeUiTest {
        strip(LengthsSamples.corrected)
        onNodeWithText("Recorded 60 × 25 m").assertExists()
        onNodeWithContentDescription("Restore the recorded lengths and pool").performClick()
        assertEquals(listOf<LengthsEvent>(LengthsEvent.Restore), events)
    }

    @Test
    fun lengthsThatCouldntLoadDontOpen() = runComposeUiTest {
        strip(LengthsSamples.unreadable)
        onNodeWithText("Couldn’t load the lengths", substring = true).assertExists()
        onNodeWithTag(ActivityFormLengthsTags.STRIP).assert(hasClickAction().not())
        onNodeWithTag(ActivityFormLengthsTags.ALL).assertDoesNotExist()
    }

    @Test
    fun whileSavingNothingChanges() = runComposeUiTest {
        strip(LengthsSamples.toCheck, enabled = false)
        onNodeWithContentDescription("Split length 14 in 2").assertIsNotEnabled()
        onNodeWithTag(ActivityFormLengthsTags.ALL).assertIsNotEnabled()
    }

    @Test
    fun aLengthOpensToWhatCanBeDoneToIt() = runComposeUiTest {
        sheet(LengthsSamples.sheetOpened)
        onNodeWithText("Split in 2").performClick()
        onNodeWithText("Join with 15").performClick()
        onNodeWithText("Remove").performClick()
        onNodeWithText("Change stroke").performClick()
        onNodeWithText("Drill").performClick()
        onNodeWithTag(ActivityFormLengthsTags.row(11)).performClick()
        onNodeWithText("Done").performClick()
        onNodeWithText("Cancel").performClick()
        assertEquals(
            listOf(
                LengthsEvent.Split(13, 2),
                LengthsEvent.Join(13),
                LengthsEvent.Remove(13),
                LengthsEvent.StrokePicked(SwimStroke.DRILL),
                LengthsEvent.Toggle(11),
                LengthsEvent.Confirm,
                LengthsEvent.Cancel,
            ),
            events,
        )
    }

    /** One element a length, read as a sentence, with what can be done to it as its own actions; a rest is only read. */
    @Test
    fun aScreenReaderReadsALengthAndItsActions() = runComposeUiTest {
        sheet(LengthsSamples.sheetOpened)
        val length =
            onNodeWithContentDescription("Length 14, Freestyle, 1 minute 2 seconds, 37 strokes, Twice its neighbors", substring = true)
        val actions = length.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("Split in 2", "Split in 3", "Split in 4", "Join with 15", "Remove"), actions.map { it.label })
        assertTrue(actions.last().action())
        assertEquals(listOf<LengthsEvent>(LengthsEvent.Remove(13)), events)
        onNodeWithContentDescription("Rest, 45 seconds").assert(hasClickAction().not())
        assertEquals("Expanded", length.fetchSemanticsNode().config[SemanticsProperties.StateDescription])
    }

    @Test
    fun aRemovedLengthIsPutBack() = runComposeUiTest {
        sheet(LengthsSamples.sheetRemoved)
        onNodeWithTag(ActivityFormLengthsTags.LIST).performScrollToIndex(shown.rows.lastIndex)
        onNodeWithText("Put back").performClick()
        assertEquals(listOf<LengthsEvent>(LengthsEvent.PutBack(20)), events)
    }

    /** By keyboard alone: Space selects, the arrows move along past a rest, and with Shift they select all they pass. */
    @Test
    fun aRangeIsSelectedByKeyboard() = runComposeUiTest {
        sheet(LengthsSamples.sheetSelectingNone)
        onNodeWithTag(ActivityFormLengthsTags.row(13)).requestFocus()
        onNode(isFocused()).performKeyInput { pressKey(Key.Spacebar) }
        assertEquals(listOf<LengthsEvent>(LengthsEvent.Select(13)), events)
        shown = shown.copy(rows = LengthsSamples.sheetSelecting.rows)
        waitForIdle()
        onNodeWithTag(ActivityFormLengthsTags.row(14)).assertIsOn().requestFocus()
        onNode(isFocused()).performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.DirectionDown) } }
        assertEquals(LengthsEvent.Select(16, extend = true), events.last())
        onNodeWithTag(ActivityFormLengthsTags.row(16)).assertIsFocused()
        onNode(isFocused()).performKeyInput { pressKey(Key.DirectionUp) }
        onNodeWithTag(ActivityFormLengthsTags.row(14)).assertIsFocused()
        assertEquals(2, events.size, "moving alone selects nothing")
        onNode(isFocused()).performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Spacebar) } }
        assertEquals(LengthsEvent.Select(14, extend = true), events.last())
    }

    @Test
    fun severalAreGivenAStroke() = runComposeUiTest {
        sheet(LengthsSamples.sheetSelecting)
        onNodeWithText("3 selected").assertExists()
        onNodeWithTag(ActivityFormLengthsTags.CHANGE_STROKE).performClick()
        onNodeWithText("Backstroke").performClick()
        onNodeWithText("Stop selecting").performClick()
        assertEquals(listOf(LengthsEvent.StrokePicked(SwimStroke.BACKSTROKE), LengthsEvent.SelectSeveral(false)), events)
        shown = LengthsSamples.sheetSelectingNone
        waitForIdle()
        onNodeWithTag(ActivityFormLengthsTags.CHANGE_STROKE).assertIsNotEnabled()
    }

    /** 400 lengths: only those in view are laid out, and the last can be reached and opened. */
    @Test
    fun aLongSwimScrollsToItsEnd() = runComposeUiTest {
        sheet(LengthsSamples.sheetLong)
        onNodeWithTag(ActivityFormLengthsTags.row(399)).assertDoesNotExist()
        onNodeWithTag(ActivityFormLengthsTags.LIST).performScrollToIndex(399)
        onNodeWithTag(ActivityFormLengthsTags.row(0)).assertDoesNotExist()
        onNodeWithTag(ActivityFormLengthsTags.row(399)).assertIsDisplayed().performClick()
        assertEquals(listOf<LengthsEvent>(LengthsEvent.Toggle(399)), events)
    }

    /** At the largest text the button goes under the reason, and the sheet keeps its list in view. */
    @Test
    fun largeTextKeepsEverythingInReach() = runComposeUiTest {
        sheet(LengthsSamples.sheetSelecting, fontScale = 2f)
        onNodeWithTag(ActivityFormLengthsTags.row(11)).assertIsDisplayed()
        onNodeWithTag(ActivityFormLengthsTags.CHANGE_STROKE).assertIsDisplayed()
        onNodeWithTag(ActivityFormLengthsTags.SELECT_SEVERAL).assertIsDisplayed()
    }

    @Test
    fun largeTextPutsTheFixUnderItsReason() = runComposeUiTest {
        strip(LengthsSamples.toCheck, fontScale = 2f)
        val reason = onNodeWithText("Twice its neighbors: a missed turn?").fetchSemanticsNode().boundsInRoot
        val fix = onNodeWithContentDescription("Split length 14 in 2").fetchSemanticsNode().boundsInRoot
        assertTrue(fix.top >= reason.bottom - 1f, "$fix under $reason")
    }
}
