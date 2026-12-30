package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.record.EntryEvent
import io.github.solcott.activitytracker.app.record.EntryFields
import io.github.solcott.activitytracker.app.record.EntryFigure
import io.github.solcott.activitytracker.app.record.EntrySamples
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlinx.datetime.LocalDate

/** A manual entry's fields (record/manual-entry): Add activity's card, and Edit's When and Figures strips. */
@OptIn(ExperimentalTestApi::class)
class EntryFieldsUiTest {
    private val events = mutableListOf<EntryEvent>()

    private fun ComposeUiTest.card(fields: EntryFields, width: WindowWidth = WindowWidth.Compact) = setContent {
        AppPreview(platform = UiPlatform.Desktop, width = width, use24Hour = false) {
            EntryFigures(fields.copy(eventSink = { events += it }), enabled = true)
        }
    }

    private fun ComposeUiTest.strips(fields: EntryFields) = setContent {
        AppPreview(use24Hour = false) {
            AppGroup(top = 0.dp, inset = 0.dp) {
                Column {
                    EntryWhenStrip(fields, isOpen = false, enabled = true, onToggle = {})
                    EntryFiguresStrip(fields, isOpen = false, enabled = true, onToggle = {})
                }
            }
        }
    }

    /** Tab from the date on: each stop's tag, or what a picker's button says. */
    private fun ComposeUiTest.tabStops(count: Int): List<String> {
        onNodeWithTag(EntryTags.DATE).requestFocus()
        return List(count) {
            val focused = onNode(isFocused())
            val config = focused.fetchSemanticsNode().config
            val stop =
                config.getOrElse(SemanticsProperties.TestTag) {
                    config.getOrElse(SemanticsProperties.ContentDescription) { listOf("?") }.first()
                }
            focused.performKeyInput { pressKey(Key.Tab) }
            waitForIdle()
            stop
        }
    }

    private val inOrder =
        listOf(
            EntryTags.DATE,
            "Choose the date",
            EntryTags.START,
            "Choose the start time",
            EntryTags.HOURS,
            EntryTags.MINUTES,
            EntryTags.SECONDS,
            EntryTags.figure(EntryFigure.Distance),
            EntryTags.figure(EntryFigure.ElevationGain),
            EntryTags.figure(EntryFigure.Temperature),
            EntryTags.MORE,
            EntryTags.figure(EntryFigure.AvgHeartRate),
            EntryTags.figure(EntryFigure.MaxHeartRate),
            EntryTags.figure(EntryFigure.AvgPower),
            EntryTags.figure(EntryFigure.Calories),
        )

    @Test
    fun tabGoesThroughTheFieldsInReadingOrder() = runComposeUiTest {
        card(EntrySamples.more)
        assertEquals(inOrder, tabStops(inOrder.size))
    }

    @Test
    fun tabGoesThroughAWideCardInTheSameOrder() = runComposeUiTest {
        card(EntrySamples.more, WindowWidth.Expanded)
        assertEquals(inOrder, tabStops(inOrder.size))
    }

    /** Accessible names: each field is read with its unit in full, in the units chosen. */
    @Test
    fun eachFigureIsReadWithItsUnit() = runComposeUiTest {
        card(EntrySamples.more)
        val spoken =
            mapOf(
                EntryFigure.Distance to "Distance in kilometers",
                EntryFigure.ElevationGain to "Elevation gain in meters",
                EntryFigure.Temperature to "Temperature in degrees Celsius",
                EntryFigure.AvgHeartRate to "Average heart rate in beats per minute",
                EntryFigure.MaxHeartRate to "Max heart rate in beats per minute",
                EntryFigure.AvgPower to "Average power in watts",
                EntryFigure.Calories to "Calories in kilocalories",
            )
        val read = EntryFigure.entries.associateWith { nameOf(EntryTags.figure(it)) }
        assertEquals(spoken, read)
        assertEquals(
            listOf("Hours", "Minutes", "Seconds"),
            listOf(EntryTags.HOURS, EntryTags.MINUTES, EntryTags.SECONDS).map { nameOf(it) },
        )
    }

    @Test
    fun imperialFiguresAreReadInTheirOwnUnits() = runComposeUiTest {
        card(EntrySamples.imperial)
        assertEquals("Distance in miles", nameOf(EntryTags.figure(EntryFigure.Distance)))
        assertEquals("Elevation gain in feet", nameOf(EntryTags.figure(EntryFigure.ElevationGain)))
        onNodeWithText("Metric").performClick()
        assertEquals(listOf<EntryEvent>(EntryEvent.UnitsChanged(UnitSystem.Metric)), events)
    }

    private fun ComposeUiTest.nameOf(tag: String): String? =
        onNodeWithTag(tag).fetchSemanticsNode().config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }.firstOrNull()

    private fun reads(error: String) = SemanticsMatcher.expectValue(SemanticsProperties.Error, error)

    /** What's wrong is under its field and read out with it; the duration's is said by each of its three. */
    @Test
    fun whatIsWrongIsReadWithItsField() = runComposeUiTest {
        card(EntrySamples.allWrong)
        onNodeWithTag(EntryTags.START).assert(reads("That hasn’t happened yet"))
        for (tag in listOf(EntryTags.HOURS, EntryTags.MINUTES, EntryTags.SECONDS)) {
            onNodeWithTag(tag).assert(reads("Enter a duration up to 720 hours"))
        }
        onNodeWithText("Enter a duration up to 720 hours").assertExists()
        onNodeWithTag(EntryTags.figure(EntryFigure.MaxHeartRate)).assert(reads("Max can’t be below the average"))
        for (figure in EntryFigure.entries) {
            onNodeWithTag(EntryTags.figure(figure)).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
        }
    }

    @Test
    fun aDateIsPickedFromTheCalendar() = runComposeUiTest {
        card(EntrySamples.run)
        onNodeWithTag(EntryTags.DATE).assertTextContains("Yesterday")
        onNodeWithContentDescription("Choose the date").performClick()
        waitForIdle()
        onNodeWithText("Saturday, May 16, 2026").performClick()
        onNodeWithText("OK").performClick()
        assertEquals(listOf<EntryEvent>(EntryEvent.DatePicked(LocalDate(2026, 5, 16))), events)
        onNodeWithText("OK").assertDoesNotExist()
    }

    @Test
    fun aStartIsPickedFromTheClock() = runComposeUiTest {
        card(EntrySamples.run)
        onNodeWithTag(EntryTags.START).assertTextContains("7:10", substring = true)
        onNodeWithContentDescription("Choose the start time").performClick()
        waitForIdle()
        val typed = onAllNodes(hasSetTextAction())
        val count = typed.fetchSemanticsNodes().size
        typed[count - 2].performTextReplacement("6")
        waitForIdle()
        onAllNodes(hasSetTextAction())[count - 1].performTextReplacement("30")
        onNodeWithText("OK").performClick()
        assertEquals(listOf<EntryEvent>(EntryEvent.TimePicked(6, 30)), events)
    }

    @Test
    fun moreFiguresOpensTheRest() = runComposeUiTest {
        card(EntrySamples.run)
        onNodeWithTag(EntryTags.figure(EntryFigure.AvgHeartRate)).assertDoesNotExist()
        onNodeWithTag(EntryTags.MORE).performClick()
        assertEquals(listOf<EntryEvent>(EntryEvent.MoreChanged(true)), events)
    }

    /** Closed, the strips say when it was and what it came to; ones that couldn't be read say so and don't open. */
    @Test
    fun theStripsReadOnOneLine() = runComposeUiTest {
        strips(EntrySamples.run)
        onNodeWithTag(EntryTags.WHEN).assertTextContains("Yesterday", substring = true)
        onNodeWithTag(EntryTags.FIGURES).assertTextContains("52:30", substring = true)
        onNodeWithTag(EntryTags.FIGURES).requestFocus().assertIsFocused()
    }

    @Test
    fun stripsThatCouldNotBeReadDoNotOpen() = runComposeUiTest {
        strips(EntrySamples.unreadable)
        for (tag in listOf(EntryTags.WHEN, EntryTags.FIGURES)) {
            onNodeWithTag(tag).assert(SemanticsMatcher.keyNotDefined(androidx.compose.ui.semantics.SemanticsActions.OnClick))
        }
    }

    private fun ComposeUiTest.openStrip(fields: EntryFields, fontScale: Float = 1f, open: String = EntryTags.FIGURES) = setContent {
        AppPreview(platform = UiPlatform.Desktop, use24Hour = false) {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    EntryStrips(fields.copy(eventSink = { events += it }), open, enabled = true, toggle = {})
                }
            }
        }
    }

    /** feed/figure-corrections: a recording's strip has only what can change, and says why the rest isn't there. */
    @Test
    fun aRecordingOffersOnlyWhatCanChange() = runComposeUiTest {
        openStrip(EntrySamples.gaps)
        onNodeWithTag(EntryTags.WHEN).assertDoesNotExist()
        onNodeWithTag(EntryTags.HOURS).assertDoesNotExist()
        onNodeWithTag(EntryTags.figure(EntryFigure.Distance)).assertDoesNotExist()
        onNodeWithTag(EntryTags.figure(EntryFigure.AvgHeartRate)).assertExists()
        onNodeWithTag(EntryTags.RESTORE).assertDoesNotExist()
        onNodeWithText("Your device recorded the rest, so it stays as it is.").assertExists()
    }

    /** The distance is read with the recorded one, and Tab goes on to Restore, which Enter presses. */
    @Test
    fun aCorrectedDistanceIsRestoredByKeyboard() = runComposeUiTest {
        openStrip(EntrySamples.corrected)
        val distance = EntryTags.figure(EntryFigure.Distance)
        assertEquals("Distance in kilometers, recorded as 8.20 km", nameOf(distance))
        onNodeWithText("Your device recorded the duration and heart rate, so those stay as they are.").assertExists()
        onNodeWithTag(distance).requestFocus()
        onNodeWithTag(distance).performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        onNodeWithTag(EntryTags.RESTORE).assertIsFocused()
        assertEquals("Restore the recorded distance", nameOf(EntryTags.RESTORE))
        onNodeWithTag(EntryTags.RESTORE).performKeyInput { pressKey(Key.Enter) }
        assertEquals(listOf<EntryEvent>(EntryEvent.RestoreDistance), events)
    }

    /** At twice the size, what was recorded and Restore are both whole, neither over the other. */
    @Test
    fun largeTextKeepsRestoreClearOfWhatWasRecorded() = runComposeUiTest {
        openStrip(EntrySamples.corrected, fontScale = 2f)
        val recorded = onNodeWithText("Recorded 8.20 km").fetchSemanticsNode().boundsInRoot
        val restore = onNodeWithTag(EntryTags.RESTORE).fetchSemanticsNode().boundsInRoot
        assertFalse(recorded.overlaps(restore), "$recorded $restore")
    }

    @Test
    fun aRecordingThatCouldNotBeReadSaysSoOnce() = runComposeUiTest {
        openStrip(EntrySamples.unreadableRecording)
        onNodeWithText("Couldn’t load this, so it can’t be edited now. Saving keeps it.").assertExists()
        onNodeWithTag(EntryTags.WHEN).assertDoesNotExist()
    }

    private fun ComposeUiTest.openWhen(fields: EntryFields, fontScale: Float = 1f) = openStrip(fields, fontScale, EntryTags.WHEN)

    /** feed/time-correction: with every figure from the device there is only When, and nothing to restore yet. */
    @Test
    fun aRecordingsWhenStripOffersItsStartAndZone() = runComposeUiTest {
        openWhen(EntrySamples.recording)
        for (tag in listOf(EntryTags.DATE, EntryTags.START, EntryTags.ZONE, EntryTags.BY_AMOUNT)) onNodeWithTag(tag).assertExists()
        for (tag in listOf(EntryTags.FIGURES, EntryTags.RESTORE_START, EntryTags.ZONE_QUESTION)) onNodeWithTag(tag).assertDoesNotExist()
    }

    /** The start is read with the recorded one, and Restore is pressed by keyboard. */
    @Test
    fun aMovedStartIsRestoredByKeyboard() = runComposeUiTest {
        openWhen(EntrySamples.moved)
        assertEquals("Started, recorded as Sun, May 31 · 12:10 AM", nameOf(EntryTags.START))
        onNodeWithTag(EntryTags.START).assertTextContains("7:10", substring = true)
        onNodeWithTag(EntryTags.RESTORE_START).requestFocus()
        onNodeWithTag(EntryTags.RESTORE_START).performKeyInput { pressKey(Key.Enter) }
        assertEquals(listOf<EntryEvent>(EntryEvent.RestoreStart), events)
    }

    @Test
    fun anAmountIsADirectionHoursAndMinutes() = runComposeUiTest {
        openWhen(EntrySamples.movedByAmount)
        onNodeWithTag(EntryTags.DATE).assertDoesNotExist()
        onNodeWithTag(EntryTags.MOVE_HOURS).assertExists()
        onNodeWithTag(EntryTags.MOVE_MINUTES).assertExists()
        onNodeWithText("Earlier").performClick()
        onNodeWithTag(EntryTags.BY_AMOUNT).performClick()
        assertEquals(listOf<EntryEvent>(EntryEvent.LaterChanged(false), EntryEvent.ByAmountChanged(false)), events)
    }

    @Test
    fun aZoneThatChangesTheClockAsksWhichWasRight() = runComposeUiTest {
        openWhen(EntrySamples.zoneQuestion)
        onNodeWithText("Which was right?").assertExists()
        onNodeWithText("Same clock time", substring = true).performScrollTo().performClick()
        assertEquals(listOf<EntryEvent>(EntryEvent.KeepsClockChanged(true)), events)
    }

    /** At twice the size, what was recorded and Restore are both whole, neither over the other. */
    @Test
    fun largeTextKeepsRestoreClearOfTheRecordedStart() = runComposeUiTest {
        openWhen(EntrySamples.moved, fontScale = 2f)
        val recorded = onNodeWithText("Recorded Sun", substring = true).fetchSemanticsNode().boundsInRoot
        val restore = onNodeWithTag(EntryTags.RESTORE_START).fetchSemanticsNode().boundsInRoot
        assertFalse(recorded.overlaps(restore), "$recorded $restore")
    }

    /** The swap and the zone's answers work from the keyboard. */
    @Test
    fun theSwapAndTheQuestionArePressedByKeyboard() = runComposeUiTest {
        openWhen(EntrySamples.zoneQuestion)
        onNodeWithTag(EntryTags.BY_AMOUNT).requestFocus()
        onNodeWithTag(EntryTags.BY_AMOUNT).performKeyInput { pressKey(Key.Enter) }
        val answer = onNodeWithText("Same clock time", substring = true)
        answer.requestFocus()
        answer.performKeyInput { pressKey(Key.Enter) }
        assertEquals(listOf<EntryEvent>(EntryEvent.ByAmountChanged(true), EntryEvent.KeepsClockChanged(true)), events)
    }

    /** Its figures couldn't be read, but its start still opens. */
    @Test
    fun whenOpensThoughTheFiguresCouldNotBeRead() = runComposeUiTest {
        openWhen(EntrySamples.movableUnreadable)
        onNodeWithTag(EntryTags.RESTORE_START).assertExists()
    }
}
