package io.github.solcott.activitytracker.app.record

import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.test.CircuitReceiveTurbine
import com.slack.circuit.test.presenterTestOf
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DiveText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.activity.CommonTank
import io.github.solcott.activitytracker.data.activity.corrected
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveGas
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveRecorded
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.CombinedActivity
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.WaterType
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest

/** The Dive strip and tank sheet of a recorded dive (feed/dive-editor), one test per scenario. */
@Suppress("TooManyFunctions") // One per scenario.
class RecordedDiveEditorTest {
    private data class Form(val editor: RecordedDiveEditor) : CircuitUiState {
        val dive: DiveField
            get() = assertNotNull(editor.field)

        val sheet: TankSheet
            get() = assertNotNull(dive.sheet)
    }

    private val air = ActivityDiveGas(21, helium = 0)
    private val ean32 = ActivityDiveGas(32, helium = 0)
    private val at = Instant.parse("2026-12-26T00:41:23Z")

    /** A dive computer with no transmitter. */
    private val plain = ActivityDive(maxDepth = 3_020, avgDepth = 1_450, diveNumber = 14, gases = listOf(air))
    private val transmitter =
        plain.copy(
            tanks = listOf(ActivityDiveTank(startPressure = 200_000, endPressure = 60_000, volume = 11_100, gas = air)),
            rmv = 12_345,
        )

    private lateinit var scheduler: TestCoroutineScheduler
    private var last: Form? = null

    private fun record(dive: ActivityDive?, subSport: String? = null) =
        ActivityRecord(sport = Sport.DIVE, subSport = subSport, startedAt = at, elapsedTime = 2_880, dive = dive, createdAt = at)

    private fun form(
        dive: ActivityDive?,
        units: UnitSystem = UnitSystem.Metric,
        subSport: String? = null,
        data: ActivityStreamData? = null,
        block: suspend CircuitReceiveTurbine<Form>.() -> Unit,
    ) = runTest {
        scheduler = testScheduler
        last = null
        val stored = StoredRecordedDive.of(record(dive, subSport), data)
        presenterTestOf({ Form(rememberRecordedDiveEditor("dive", stored, units)) }) {
            block()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun CircuitReceiveTurbine<Form>.settled(): Form {
        scheduler.runCurrent()
        val next = runCatching { expectMostRecentItem() }.getOrNull() ?: last
        last = next
        return checkNotNull(next)
    }

    private fun CircuitReceiveTurbine<Form>.after(vararg events: DiveEvent): Form {
        events.forEach { settled().dive.eventSink(it) }
        return settled()
    }

    private fun CircuitReceiveTurbine<Form>.write(text: String, field: Form.() -> EntryFigureField): Form {
        settled().field().text.setTextAndPlaceCursorAtEnd(text)
        return settled()
    }

    private fun CircuitReceiveTurbine<Form>.write(figure: DiveFigure, text: String) = write(text) { dive.field(figure) }

    /** [this] dive with what the form would save laid over it. */
    private fun ActivityDive.saving(form: Form): ActivityDive? {
        val stored = assertNotNull(StoredRecordedDive.of(record(this), null))
        return corrected(assertNotNull(form.editor.change), stored.offered, stored.seconds).dive
    }

    @Test
    fun onlyWhatCanChangeIsOffered() =
        form(transmitter.copy(minTemperature = 260, waterType = WaterType.SALT)) {
            val dive = settled().dive
            assertEquals(listOf(DiveFigure.Visibility, DiveFigure.DiveNumber), DiveFigure.entries.filter(dive::offers))
            assertFalse(dive.groupsMore || dive.offersWater)
            assertEquals("14", dive.diveNumber.text.text.toString())
            assertFalse(settled().editor.changed)
            assertNull(settled().editor.change)
            assertNull(dive.airUse, "the computer's own is on the page")
        }

    /** Temperature recorded, in the summary or only in the chart. */
    @Test
    fun aChartedTemperatureIsntOffered() {
        val chart = ActivityStreamData(time = listOf(0, 10), temperature = listOf(20, 21))
        form(plain, data = chart) { assertFalse(settled().dive.offers(DiveFigure.WaterTemp)) }
        form(plain) {
            assertTrue(settled().dive.offers(DiveFigure.WaterTemp))
            assertTrue(settled().dive.offersWater)
        }
    }

    @Test
    fun aVisibilityAndATankFillInADiveWithNeither() {
        val bare = ActivityDive(maxDepth = 3_020, avgDepth = 1_450)
        form(bare) {
            write(DiveFigure.Visibility, "25")
            after(DiveEvent.AddTank, DiveEvent.SizePicked(CommonTank.AL80.name))
            write("200") { sheet.start }
            write("60") { sheet.end }
            val filled = after(DiveEvent.Confirm)
            assertEquals(listOf(true), filled.dive.tanks.map { it.canRemove })
            assertNotNull(filled.dive.airUse)
            val saved = assertNotNull(bare.saving(filled))
            assertEquals(2_500, saved.visibility)
            assertEquals(CommonTank.AL80.milliliters, saved.tanks?.single()?.volume)
            assertEquals(listOf(3_020L, 1_450L), listOf(saved.maxDepth, saved.avgDepth))
        }
    }

    @Test
    fun aNumberSaysWhatWasRecordedUntilRestored() =
        form(plain) {
            val typed = write(DiveFigure.DiveNumber, "212")
            assertEquals(AppText.named("dive_computer_said", AppText.written("14")), DiveTexts.recorded(typed.dive, DiveFigure.DiveNumber))
            assertTrue(typed.editor.changed)
            val restored = after(DiveEvent.RestoreFigure(DiveFigure.DiveNumber))
            assertEquals("14", restored.dive.diveNumber.text.text.toString())
            assertNull(DiveTexts.recorded(restored.dive, DiveFigure.DiveNumber))
            assertFalse(restored.editor.changed)
        }

    /** Corrected twice: the first recorded number is the one kept, and typing it is restoring it. */
    @Test
    fun aNumberCorrectedBeforeStillSaysTheFirst() {
        val once = plain.copy(diveNumber = 212, typedFigures = listOf("diveNumber"), recorded = ActivityDiveRecorded(diveNumber = 14))
        form(once) {
            assertFalse(settled().editor.changed)
            assertEquals(14, settled().dive.recording?.diveNumber)
            assertEquals(14, once.saving(write(DiveFigure.DiveNumber, "213"))?.recorded?.diveNumber)
            assertEquals(plain, once.saving(write(DiveFigure.DiveNumber, "14")))
            assertEquals(plain, once.saving(after(DiveEvent.RestoreFigure(DiveFigure.DiveNumber))))
        }
    }

    @Test
    fun imperialReadsWhatWasRecordedInFeet() {
        val seen = plain.copy(visibility = 1_200)
        form(seen, units = UnitSystem.Imperial) {
            assertFalse(settled().editor.changed, "rounding isn't a change")
            val typed = write(DiveFigure.Visibility, "82")
            assertEquals(
                AppText.named("dive_computer_said", StatText.depth(12.0, UnitSystem.Imperial)),
                DiveTexts.recorded(typed.dive, DiveFigure.Visibility),
            )
            assertEquals(1_200, seen.saving(typed)?.recorded?.visibility)
            assertFalse(after(DiveEvent.RestoreFigure(DiveFigure.Visibility)).editor.changed)
        }
    }

    @Test
    fun whatCantBeSavedHoldsSaveAndIsNamed() =
        form(plain) {
            val wrong = write(DiveFigure.Visibility, "151")
            assertEquals(AppText.named("entry_check", AppText.named("dive_name_visibility")), wrong.dive.blocked)
            assertTrue(wrong.editor.changed)
            assertNull(wrong.editor.change)
            assertNull(write(DiveFigure.Visibility, "").dive.blocked)
        }

    /** A computer that writes a visibility it doesn't have as 0 said nothing. */
    @Test
    fun aRecordedNothingIsAnEmptyField() =
        form(plain.copy(visibility = 0)) {
            assertEquals("", settled().dive.visibility.text.text.toString())
            assertNull(DiveTexts.recorded(write(DiveFigure.Visibility, "25").dive, DiveFigure.Visibility))
        }

    /** No transmitter: Air opens on the sheet, and entering a tank gives it one. */
    @Test
    fun aGasWithNoTankIsGivenOne() =
        form(plain) {
            val row = settled().dive.tanks.single()
            assertTrue(row.isGasAlone)
            assertFalse(row.canRemove)
            val open = after(DiveEvent.OpenTank(0))
            assertEquals(TankGas.Air, open.sheet.gases.single { it.selected }.gas)
            assertFalse(open.sheet.offersRemove)
            assertTrue(after(DiveEvent.GasPicked(TankGas.EAN32), DiveEvent.Confirm).dive.tanks.single().isGasAlone)
            after(DiveEvent.OpenTank(0), DiveEvent.RestoreGas)
            after(DiveEvent.SizePicked(CommonTank.AL80.name))
            write("200") { sheet.start }
            write("60") { sheet.end }
            val filled = after(DiveEvent.Confirm)
            assertEquals(1, filled.dive.tanks.size)
            assertFalse(filled.dive.tanks.single().isGasAlone)
            assertEquals(listOf(air), plain.saving(filled)?.gases)
            assertEquals(CommonTank.AL80.milliliters, plain.saving(filled)?.tanks?.single()?.volume)
        }

    @Test
    fun aTransmittersPressuresStay() =
        form(transmitter) {
            val sheet = after(DiveEvent.OpenTank(0)).sheet
            assertEquals(listOf(false, false, false), listOf(sheet.typesStart, sheet.typesEnd, sheet.offersRemove))
            assertNull(DiveTexts.recordedGas(sheet))
            assertNull(DiveTexts.recordedSize(sheet))
            val picked = after(DiveEvent.GasPicked(TankGas.EAN32), DiveEvent.SizePicked(CommonTank.TwelveLiters.name)).sheet
            assertEquals(AppText.named("dive_computer_gas", DiveText.gasName(21, 0)), DiveTexts.recordedGas(picked))
            assertEquals(AppText.named("dive_computer_said", DiveTexts.liters(11_100)), DiveTexts.recordedSize(picked))
            val saved = assertNotNull(transmitter.saving(after(DiveEvent.Confirm)))
            assertEquals(listOf(ean32), saved.gases)
            assertEquals(listOf<Long?>(12_000, 200_000, 60_000), saved.tanks?.single()?.run { listOf(volume, startPressure, endPressure) })
            assertEquals(12_345, saved.recorded?.rmv)

            // Put back in the sheet, it is as recorded.
            after(DiveEvent.OpenTank(0), DiveEvent.RestoreGas, DiveEvent.RestoreSize)
            assertFalse(after(DiveEvent.Confirm).editor.changed)
        }

    @Test
    fun onlyAPressureNotRecordedIsTyped() {
        val tank = ActivityDiveTank(startPressure = 200_000, volume = 11_100, gas = air)
        form(plain.copy(tanks = listOf(tank))) {
            val sheet = after(DiveEvent.OpenTank(0)).sheet
            assertEquals(listOf(false, true), listOf(sheet.typesStart, sheet.typesEnd))
            val above = write("210") { this.sheet.end }.sheet
            assertEquals(DiveTexts.endAboveStart, above.end.problem)
            assertFalse(above.canConfirm)
            assertTrue(write("60") { this.sheet.end }.sheet.canConfirm)
        }
    }

    @Test
    fun aCanceledSheetChangesNothing() =
        form(transmitter) {
            after(DiveEvent.OpenTank(0), DiveEvent.GasPicked(TankGas.EAN32))
            assertFalse(after(DiveEvent.Cancel).editor.changed)
        }

    /** Pony bottle: after the recorded tank, and the only one that can be removed. */
    @Test
    fun onlyAnAddedTankIsRemoved() =
        form(transmitter) {
            val both = after(DiveEvent.AddTank, DiveEvent.SizePicked(CommonTank.AL40.name), DiveEvent.Confirm)
            assertEquals(listOf(false, true), both.dive.tanks.map { it.canRemove })
            assertEquals(12_345, transmitter.saving(both)?.rmv, "the computer's own stays")
            assertEquals(2, after(DiveEvent.RemoveTank(0)).dive.tanks.size)
            assertTrue(after(DiveEvent.OpenTank(1)).sheet.offersRemove)
            val removed = after(DiveEvent.Remove)
            assertEquals(1, removed.dive.tanks.size)
            assertFalse(removed.editor.changed)
        }

    @Test
    fun aFreediveHasNoTanks() =
        form(ActivityDive(maxDepth = 1_800), subSport = SubSport.APNEA) {
            assertFalse(settled().dive.offersTanks)
            assertTrue(settled().dive.offers(DiveFigure.DiveNumber))
        }

    @Test
    fun aCombinedDiveHasNone() {
        assertNull(StoredRecordedDive.of(record(plain).copy(combined = CombinedActivity(members = emptyList())), null))
        assertNull(StoredRecordedDive.of(record(null).copy(sport = Sport.RUN), null))
        assertNotNull(StoredRecordedDive.of(record(null), null), "a dive with no summary has one")
    }
}
