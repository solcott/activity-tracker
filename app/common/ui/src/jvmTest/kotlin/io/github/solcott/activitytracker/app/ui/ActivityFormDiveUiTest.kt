package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.record.DiveEvent
import io.github.solcott.activitytracker.app.record.DiveField
import io.github.solcott.activitytracker.app.record.DiveFigure
import io.github.solcott.activitytracker.app.record.DiveSamples
import io.github.solcott.activitytracker.app.record.TankGas
import io.github.solcott.activitytracker.app.record.TankRow
import io.github.solcott.activitytracker.app.record.TankSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.app.WaterType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.toImmutableList

/** The Dive strip and a tank's sheet (feed/dive-editor), from the samples. */
@OptIn(ExperimentalTestApi::class)
@Suppress("TooManyFunctions") // One per behaviour of the strip and its sheet.
class ActivityFormDiveUiTest {
    private val events = mutableListOf<DiveEvent>()
    private var shown by mutableStateOf(DiveSamples.none)

    /** The strip over [field], which follows what the keyboard does to its tanks as the editor would. */
    private fun ComposeUiTest.strip(field: DiveField, enabled: Boolean = true, fontScale: Float = 1f) {
        shown = field
        setContent {
            AppPreview {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                    AppGroup(top = 0.dp, inset = 0.dp) {
                        ActivityFormDiveStrip(shown.copy(eventSink = ::on), isOpen = true, enabled = enabled, onToggle = {})
                    }
                }
            }
        }
    }

    private fun on(event: DiveEvent) {
        events += event
        val tanks = shown.tanks
        shown =
            when (event) {
                DiveEvent.AddTank -> shown.copy(sheet = DiveSamples.sheetNew)
                is DiveEvent.OpenTank -> shown.copy(sheet = DiveSamples.sheet)
                DiveEvent.Confirm ->
                    if (shown.sheet?.isNew == true)
                        shown.copy(sheet = null, tanks = (tanks + TankRow(tanks[0].tank, tanks.size + 1)).toImmutableList())
                    else shown.copy(sheet = null)
                DiveEvent.Remove -> shown.copy(sheet = null, tanks = tanks.drop(1).toImmutableList())
                DiveEvent.Cancel -> shown.copy(sheet = null)
                else -> shown
            }
    }

    private fun ComposeUiTest.sheet(sheet: TankSheet) = setContent { AppPreview { TankSheetContent(sheet, { events += it }) } }

    private fun ComposeUiTest.focusedName(): String {
        val config = onNode(isFocused()).fetchSemanticsNode().config
        return config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()
            ?: config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text.orEmpty()
    }

    private fun ComposeUiTest.tab(times: Int): List<String> =
        List(times) {
            onNode(isFocused()).performKeyInput { pressKey(Key.Tab) }
            waitForIdle()
            focusedName()
        }

    @Test
    fun theStripListsATankPerRow() = runComposeUiTest {
        strip(DiveSamples.twoTanks)
        onNodeWithText("30.2 m · 26° · 2 tanks").assertExists()
        onNode(hasText("AL80 · Air") and hasText("200 → 60 bar")).assertExists()
        onNode(hasText("AL40 · EAN50") and hasText("190 → 120 bar")).assertExists()
        onNodeWithText("Air use about 16.6 L/min, worked out from your tanks, average depth and time").assertExists()
    }

    @Test
    fun anEmptyStripReadsNone() = runComposeUiTest {
        strip(DiveSamples.none)
        onNodeWithText("None").assertExists()
        onNodeWithText("Air use", substring = true).assertDoesNotExist()
        onNodeWithTag(ActivityFormDiveTags.figure(DiveFigure.BottomTime)).assertDoesNotExist()
        onNodeWithTag(ActivityFormDiveTags.MORE).performClick()
        assertEquals(listOf<DiveEvent>(DiveEvent.MoreChanged(true)), events)
    }

    @Test
    fun moreDiveFiguresHasTheRest() = runComposeUiTest {
        strip(DiveSamples.more)
        onNodeWithTag(ActivityFormDiveTags.figure(DiveFigure.DiveNumber)).assertTextContains("212")
        onNodeWithText("Fresh").performClick()
        assertEquals(listOf<DiveEvent>(DiveEvent.WaterPicked(WaterType.FRESH)), events)
    }

    @Test
    fun freedivingHasNoTanksOrBottomTime() = runComposeUiTest {
        strip(DiveSamples.freediving)
        onNodeWithTag(ActivityFormDiveTags.ADD_TANK).assertDoesNotExist()
        onNodeWithTag(ActivityFormDiveTags.figure(DiveFigure.BottomTime)).assertDoesNotExist()
        onNodeWithTag(ActivityFormDiveTags.figure(DiveFigure.DiveNumber)).assertExists()
    }

    @Test
    fun eachFigureIsReadWithItsUnitAndWhatIsWrong() = runComposeUiTest {
        strip(DiveSamples.wrong)
        onNodeWithContentDescription("Max depth in meters").assertTextContains("18")
        onNodeWithContentDescription("Average depth in meters")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "Average can’t be deeper than the max"))
        onNodeWithContentDescription("Bottom time in minutes")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "Bottom time can’t be longer than the dive"))
    }

    @Test
    fun eightTanksAreTheMost() = runComposeUiTest {
        val row = DiveSamples.twoTanks.tanks.first()
        strip(DiveSamples.twoTanks.copy(tanks = List(8) { row.copy(number = it + 1) }.toImmutableList()))
        onNodeWithTag(ActivityFormDiveTags.ADD_TANK).assertDoesNotExist()
    }

    @Test
    fun whileSavingNothingOpens() = runComposeUiTest {
        strip(DiveSamples.twoTanks, enabled = false)
        onNodeWithTag(ActivityFormDiveTags.ADD_TANK).assertIsNotEnabled()
        onAllNodesWithTag(ActivityFormDiveTags.TANK)[0].assertIsNotEnabled()
    }

    @Test
    fun tabGoesThroughTheStripInReadingOrder() = runComposeUiTest {
        strip(DiveSamples.more)
        onNodeWithTag(ActivityFormDiveTags.figure(DiveFigure.MaxDepth)).requestFocus()
        assertEquals(
            listOf(
                "Average depth in meters",
                "Water temperature in degrees Celsius",
                "Visibility in meters",
                "Fewer dive figures",
                "Bottom time in minutes",
                "Dive number",
                "Not set",
                "Salt",
                "Fresh",
                "AL80 · Air",
                "AL40 · EAN50",
                "Add tank",
            ),
            tab(12),
        )
    }

    @Test
    fun aTankIsAddedAndRemovedByKeyboard() = runComposeUiTest {
        strip(DiveSamples.twoTanks)
        onNodeWithTag(ActivityFormDiveTags.ADD_TANK).requestFocus().performKeyInput { pressKey(Key.Enter) }
        onNodeWithText("Add").requestFocus().performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(3, onAllNodesWithTag(ActivityFormDiveTags.TANK).fetchSemanticsNodes().size)
        onNodeWithTag(ActivityFormDiveTags.ADD_TANK).assertIsFocused()
        onAllNodesWithTag(ActivityFormDiveTags.TANK)[0].requestFocus().performKeyInput { pressKey(Key.Enter) }
        onNodeWithTag(ActivityFormDiveTags.REMOVE).performScrollTo().requestFocus().performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(2, onAllNodesWithTag(ActivityFormDiveTags.TANK).fetchSemanticsNodes().size)
        assertEquals(listOf(DiveEvent.AddTank, DiveEvent.Confirm, DiveEvent.OpenTank(0), DiveEvent.Remove), events)
    }

    @Test
    fun focusReturnsToTheTanksRowAfterDone() = runComposeUiTest {
        strip(DiveSamples.twoTanks)
        val row = onAllNodesWithTag(ActivityFormDiveTags.TANK)[1]
        row.requestFocus().performKeyInput { pressKey(Key.Enter) }
        onNodeWithText("Done").requestFocus().performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        onNodeWithTag(ActivityFormDiveTags.SHEET).assertDoesNotExist()
        row.assertIsFocused()
    }

    @Test
    fun theSheetSendsWhatIsPicked() = runComposeUiTest {
        sheet(DiveSamples.sheet)
        onNodeWithText("EAN32").performClick()
        onNodeWithText("12 L").performScrollTo().performClick()
        onNodeWithTag(ActivityFormDiveTags.REMOVE).performScrollTo().performClick()
        onNodeWithText("Cancel").performClick()
        onNodeWithText("Done").performClick()
        assertEquals(
            listOf(
                DiveEvent.GasPicked(TankGas.EAN32),
                DiveEvent.SizePicked("TwelveLiters"),
                DiveEvent.Remove,
                DiveEvent.Cancel,
                DiveEvent.Confirm,
            ),
            events,
        )
    }

    @Test
    fun aNewTankIsAddedAndHasNoRemove() = runComposeUiTest {
        sheet(DiveSamples.sheetNew)
        onNodeWithText("Add").assertExists()
        onNodeWithTag(ActivityFormDiveTags.REMOVE).assertDoesNotExist()
        onNodeWithContentDescription("Oxygen in percent").assertDoesNotExist()
    }

    @Test
    fun aSheetThatCantBeKeptSaysWhy() = runComposeUiTest {
        sheet(DiveSamples.sheetWrong)
        onNodeWithText("Done").assertIsNotEnabled()
        onNodeWithText("Oxygen and helium can’t be over 100% together").assertExists()
        onNodeWithText("End can’t be above the start").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun imperialTypesASizeInCubicFeet() = runComposeUiTest {
        sheet(DiveSamples.sheetImperial)
        onNodeWithContentDescription("Gas it takes in cubic feet").assertTextContains("80")
        onNodeWithContentDescription("Start pressure in pounds per square inch").assertTextContains("2900")
        onNode(hasContentDescription("Water volume in liters")).assertDoesNotExist()
    }

    @Test
    fun largeTextStacksTheFieldsInOneColumn() = runComposeUiTest {
        strip(DiveSamples.twoTanks, fontScale = 2f)
        val max = onNodeWithTag(ActivityFormDiveTags.figure(DiveFigure.MaxDepth)).getUnclippedBoundsInRoot()
        val average = onNodeWithTag(ActivityFormDiveTags.figure(DiveFigure.AvgDepth)).getUnclippedBoundsInRoot()
        assertEquals(max.left, average.left)
        assertTrue(average.top >= max.bottom)
    }

    /** Only what can change, with what the computer said, and what stays named at the foot. */
    @Test
    fun aRecordedDiveOffersOnlyWhatCanChange() = runComposeUiTest {
        strip(DiveSamples.recordedCorrected)
        listOf(DiveFigure.MaxDepth, DiveFigure.AvgDepth, DiveFigure.WaterTemp, DiveFigure.BottomTime).forEach {
            onNodeWithTag(ActivityFormDiveTags.figure(it)).assertDoesNotExist()
        }
        onNodeWithTag(ActivityFormDiveTags.MORE).assertDoesNotExist()
        onNodeWithText("Fresh").assertDoesNotExist()
        onNodeWithText("Dive computer said 14").assertExists()
        onNode(hasText("AL80 · EAN32") and hasText("200 → 60 bar, recorded")).assertExists()
        onNodeWithTag(ActivityFormDiveTags.KEPT)
            .assertTextContains(
                "Your dive computer recorded the depth, time, water temperature and water type, so those stay as they are.",
            )
    }

    @Test
    fun aRecordedNumberIsRestoredByKeyboard() = runComposeUiTest {
        strip(DiveSamples.recordedCorrected)
        onNodeWithTag(ActivityFormDiveTags.figure(DiveFigure.DiveNumber)).requestFocus()
        assertEquals(listOf("Restore the recorded dive number"), tab(1))
        onNode(isFocused()).performKeyInput { pressKey(Key.Enter) }
        assertEquals(listOf<DiveEvent>(DiveEvent.RestoreFigure(DiveFigure.DiveNumber)), events)
    }

    /** What was recorded comes under the field as another is typed, and the keyboard stays where it was. */
    @Test
    fun correctingAFigureKeepsItsFieldFocused() = runComposeUiTest {
        strip(DiveSamples.recorded)
        val number = onNodeWithTag(ActivityFormDiveTags.figure(DiveFigure.DiveNumber)).requestFocus()
        onNodeWithText("Dive computer said 14").assertDoesNotExist()
        shown = DiveSamples.recordedCorrected
        onNodeWithText("Dive computer said 14").assertExists()
        number.assertIsFocused().assert(hasContentDescription("Dive number, recorded as 14"))
        shown = DiveSamples.recorded
        number.assertIsFocused()
    }

    /** A mix and a size typed stay under their choices, over what the computer had. */
    @Test
    fun aRecordedTanksTypedMixComesBeforeWhatWasRecorded() = runComposeUiTest {
        sheet(DiveSamples.sheetRecordedOther)
        fun top(described: String) = onNode(hasContentDescription(described)).getUnclippedBoundsInRoot().top
        assertTrue(top("Oxygen in percent") < top("Restore the recorded gas"))
        assertTrue(top("Water volume in liters") < top("Restore the recorded size"))
    }

    @Test
    fun aGasWithNoTankSaysWhatToAdd() = runComposeUiTest {
        strip(DiveSamples.recorded)
        onNode(hasText("Air") and hasText("Add its size and pressures")).performClick()
        assertEquals(listOf<DiveEvent>(DiveEvent.OpenTank(0)), events)
    }

    /** What the transmitter recorded is read as text, the gas and size with what the computer had, each put back by keyboard. */
    @Test
    fun aRecordedTanksSheetSaysWhatStays() = runComposeUiTest {
        sheet(DiveSamples.sheetRecorded)
        onNodeWithText("Dive computer was set to Air").assertExists()
        onNodeWithTag(ActivityFormDiveTags.PRESSURES).assertTextContains("200 → 60 bar, recorded by your transmitter")
        onNode(hasContentDescription("Start pressure in bar")).assertDoesNotExist()
        onNode(hasContentDescription("End pressure in bar")).assertDoesNotExist()
        onNodeWithTag(ActivityFormDiveTags.REMOVE).assertDoesNotExist()
        onNodeWithContentDescription("Restore the recorded gas").performScrollTo().requestFocus().performKeyInput { pressKey(Key.Enter) }
        onNodeWithContentDescription("Restore the recorded size").performScrollTo().requestFocus().performKeyInput { pressKey(Key.Enter) }
        assertEquals(listOf(DiveEvent.RestoreGas, DiveEvent.RestoreSize), events)
    }

    @Test
    fun onlyThePressureNotRecordedIsAField() = runComposeUiTest {
        sheet(DiveSamples.sheetRecordedStart)
        onNode(hasContentDescription("Start pressure in bar")).assertDoesNotExist()
        onNode(hasContentDescription("End pressure in bar")).assertExists()
        onNodeWithText("Dive computer didn’t say which gas").assertExists()
        onNodeWithText("Done").assertIsNotEnabled()
    }

    @Test
    fun largeTextStacksARecordedDivesFields() = runComposeUiTest {
        strip(DiveSamples.recordedCorrected, fontScale = 2f)
        val sight = onNodeWithTag(ActivityFormDiveTags.figure(DiveFigure.Visibility)).getUnclippedBoundsInRoot()
        val number = onNodeWithTag(ActivityFormDiveTags.figure(DiveFigure.DiveNumber)).getUnclippedBoundsInRoot()
        val card = onNodeWithTag(ActivityFormDiveTags.KEPT).getUnclippedBoundsInRoot()
        assertEquals(sight.left, number.left)
        assertTrue(number.top >= sight.bottom)
        assertTrue(number.right >= card.right, "The field stops at ${number.right}, short of ${card.right}")
        onNodeWithTag(ActivityFormDiveTags.restore(DiveFigure.DiveNumber)).assertExists()
    }
}
