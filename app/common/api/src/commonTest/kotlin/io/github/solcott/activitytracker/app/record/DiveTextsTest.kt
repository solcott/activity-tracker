package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DiveText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveGas
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.collections.immutable.persistentListOf

/** What the Dive strip and a tank's sheet say (feed/dive-editor). */
class DiveTextsTest {
    private val air = ActivityDiveGas(21, helium = 0)
    private val al80 = ActivityDiveTank(gas = air, volume = 11_100, startPressure = 200_000, endPressure = 60_000)

    private fun written(value: String) = AppText.written(value)

    @Test
    fun theClosedStripReadsWhatItHas() {
        assertEquals(AppText.named("dive_none"), DiveTexts.summary(DiveField()))
        val typed =
            DiveField(
                maxDepthCentimeters = 3_020,
                waterTempTenths = 260,
                tanks = persistentListOf(TankRow(al80, 1), TankRow(al80, 2)),
            )
        val tanks = AppText.count("dive_summary_tanks", 2)
        assertEquals(
            AppText.dotted(StatText.depth(30.2, UnitSystem.Metric), AppText.named("dive_summary_temperature", written("26")), tanks),
            DiveTexts.summary(typed),
        )
        assertEquals(
            AppText.dotted(StatText.depth(30.2, UnitSystem.Imperial), AppText.named("dive_summary_temperature", written("78.8")), tanks),
            DiveTexts.summary(typed.copy(units = UnitSystem.Imperial)),
        )
    }

    @Test
    fun aTankReadsItsSizeGasAndPressures() {
        val row = TankRow(al80, 1)
        assertEquals(AppText.dotted(AppText.named("dive_tank_al80"), DiveText.gasName(21, 0)), row.title)
        assertEquals(
            AppText.named("stat_pressure_range", written("200"), DiveText.pressure(60.0, UnitSystem.Metric)),
            row.summary(UnitSystem.Metric),
        )
        assertEquals(
            AppText.named("stat_pressure_range", written("2,901"), DiveText.pressure(60.0, UnitSystem.Imperial)),
            row.summary(UnitSystem.Imperial),
        )
        assertEquals(DiveText.gasName(32, 0), TankRow(ActivityDiveTank(gas = ActivityDiveGas(32, helium = 0)), 1).title)
        val stored = TankRow(ActivityDiveTank(volume = 11_600, startPressure = 200_000), 2)
        assertEquals(AppText.named("unit_volume_l", written("11.6")), stored.title)
        assertEquals(AppText.named("dive_pressure_from", DiveText.pressure(200.0, UnitSystem.Metric)), stored.summary(UnitSystem.Metric))
        val nothing = TankRow(ActivityDiveTank(), 2)
        assertEquals(AppText.named("dive_tank_number", AppText.whole(2)), nothing.title)
        assertNull(nothing.summary(UnitSystem.Metric))
    }

    @Test
    fun aLimitNamesANumberTheFieldTakes() {
        val depth = { units: UnitSystem -> DiveTexts.wrong(DiveFigure.MaxDepth, units) }
        assertEquals(AppText.named("dive_wrong_depth", AppText.named("unit_elevation_m", written("400"))), depth(UnitSystem.Metric))
        assertEquals(AppText.named("dive_wrong_depth", AppText.named("unit_elevation_ft", written("1,312"))), depth(UnitSystem.Imperial))
        assertEquals(
            AppText.named("dive_wrong_start", AppText.named("unit_pressure_bar", written("400"))),
            DiveTexts.wrongStart(UnitSystem.Metric),
        )
        assertEquals(
            AppText.named("dive_wrong_start", AppText.named("unit_pressure_psi", written("5,801"))),
            DiveTexts.wrongStart(UnitSystem.Imperial),
        )
    }

    @Test
    fun theSaveBarNamesADiveFigure() {
        val wrong = EntryFigureField(problem = DiveTexts.averageBelowMax)
        val fields = EntryFields(durationSeconds = 60, dive = DiveField(avgDepth = wrong))
        assertEquals(AppText.named("entry_check", AppText.named("dive_name_avg_depth")), fields.blocked)
        assertNull(fields.copy(dive = DiveField()).blocked)
    }

    private fun recorded(waterTemp: Boolean = false, water: Boolean = false, depth: Boolean = true) =
        DiveField(recording = RecordedDiveFields(offersWaterTemp = waterTemp, offersWater = water, keepsDepth = depth))

    @Test
    fun aRecordedDiveNamesOnlyWhatWasRecorded() {
        fun kept(vararg names: String) = AppText.named("dive_kept", AppText.prose(names.map { AppText.named(it) })!!)
        assertEquals(
            kept("dive_kept_depth", "dive_kept_time", "dive_name_water_temp", "dive_name_water"),
            DiveTexts.kept(recorded()),
        )
        assertEquals(kept("dive_kept_depth", "dive_kept_time"), DiveTexts.kept(recorded(waterTemp = true, water = true)))
        assertEquals(
            AppText.named("dive_kept_one", AppText.named("dive_kept_time")),
            DiveTexts.kept(recorded(waterTemp = true, water = true, depth = false)),
        )
        assertNull(DiveTexts.kept(DiveField()))
    }

    @Test
    fun whatTheComputerSaidIsInTheFormsUnits() {
        val field = DiveField(recording = RecordedDiveFields(false, offersWater = false, diveNumber = 1_014, visibility = 1_200))
        assertEquals(AppText.named("dive_computer_said", written("1014")), DiveTexts.recorded(field, DiveFigure.DiveNumber))
        for (units in UnitSystem.entries) {
            assertEquals(
                AppText.named("dive_computer_said", StatText.depth(12.0, units)),
                DiveTexts.recorded(field.copy(units = units), DiveFigure.Visibility),
            )
        }
        assertNull(DiveTexts.recorded(recorded(), DiveFigure.DiveNumber))
        val number = DiveTexts.spokenLabel(DiveFigure.DiveNumber, UnitSystem.Metric)
        assertEquals(AppText.named("entry_spoken_recorded", number, written("1014")), DiveTexts.spokenLabel(DiveFigure.DiveNumber, field))
        assertEquals(number, DiveTexts.spokenLabel(DiveFigure.DiveNumber, recorded()))
        val sheet = TankSheet(recording = RecordedTankFields(gas = ActivityDiveGas(21, helium = 0), volume = 11_600))
        assertEquals(AppText.named("dive_computer_gas", DiveText.gasName(21, 0)), DiveTexts.recordedGas(sheet))
        assertEquals(AppText.named("dive_computer_said", AppText.named("unit_volume_l", written("11.6"))), DiveTexts.recordedSize(sheet))
        val unsaid = TankSheet(recording = RecordedTankFields(gasUnsaid = true))
        assertEquals(AppText.named("dive_computer_gas_unsaid"), DiveTexts.recordedGas(unsaid))
        assertNull(DiveTexts.recordedPressures(unsaid))
    }

    @Test
    fun recordedPressuresSaySo() {
        val both = TankRow(al80, 1, canRemove = false, pressuresRecorded = true)
        val pressures = AppText.named("stat_pressure_range", written("200"), DiveText.pressure(60.0, UnitSystem.Metric))
        assertEquals(AppText.named("dive_pressures_recorded", pressures), both.summary(UnitSystem.Metric))
        assertEquals(AppText.named("dive_gas_alone"), both.copy(isGasAlone = true).summary(UnitSystem.Metric))
        val sheet = TankSheet(recording = RecordedTankFields(200_000, 60_000))
        assertEquals(AppText.named("dive_pressures_transmitter", pressures), DiveTexts.recordedPressures(sheet))
        assertEquals(listOf(false, false), listOf(sheet.typesStart, sheet.typesEnd))
        val start = TankSheet(recording = RecordedTankFields(start = 200_000))
        assertEquals(listOf(false, true), listOf(start.typesStart, start.typesEnd))
    }
}
