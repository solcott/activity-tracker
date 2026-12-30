package io.github.solcott.activitytracker.app.ui

import io.github.solcott.activitytracker.app.record.DiveField
import io.github.solcott.activitytracker.app.record.DiveFigure
import io.github.solcott.activitytracker.app.record.DiveSamples
import io.github.solcott.activitytracker.app.record.DiveTexts
import io.github.solcott.activitytracker.app.record.EntryFields
import io.github.solcott.activitytracker.app.record.EntryFigureField
import io.github.solcott.activitytracker.app.record.TankGas
import io.github.solcott.activitytracker.app.record.TankSheet
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.activity.CommonTank
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.WaterType
import kotlin.test.Test
import kotlin.test.assertTrue

/** Every string the Dive strip and a tank's sheet choose exists (feed/dive-editor; dev/shared-display-text). */
class DiveTextNamesTest {
    @Test
    fun everyTextNamesAString() {
        val fields =
            with(DiveSamples) {
                listOf(none, twoTanks, more, imperial, wrong, allWrong, freediving, sparseTanks) +
                    listOf(recorded, recordedCorrected, recordedGaps)
            }
        val sheets =
            with(DiveSamples) {
                listOf(sheet, sheetNew, sheetStoredSize, sheetOtherMix, sheetImperial, sheetWrong) +
                    listOf(sheetRecorded, sheetRecordedOther, sheetRecordedStart)
            }
        val texts =
            fields.flatMap(::fieldTexts) +
                sheets.flatMap(::sheetTexts) +
                DiveFigure.entries.flatMap(::figureTexts) +
                UnitSystem.entries.flatMap(::pressureTexts) +
                TankGas.entries.map(DiveTexts::gas) +
                CommonTank.entries.map(DiveTexts::tank) +
                listOf(null, WaterType.SALT, WaterType.FRESH, WaterType.EN13319, WaterType.CUSTOM).map(DiveTexts::water) +
                with(DiveTexts) {
                    listOf(title, more, less, water, tanks, addTank, removeTank, gas, size, pressure, oxygen, helium, oxygenSpoken) +
                        listOf(heliumSpoken, liters, litersSpoken, cubicFeet, cubicFeetSpoken, ratedPressure, ratedPressureSpoken) +
                        listOf(averageBelowMax, bottomTimeTooLong, endAboveStart, wrongOxygen, wrongHelium, tooMuchGas, wrongLiters) +
                        listOf(wrongCubicFeet, wrongRatedPressure, wrongRatedSize, startBelowEnd, restoreGas, restoreSize)
                }
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources || it in Res.allPluralStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    /** A figure's labels, its limits and, marked wrong alone, what the save bar calls it. */
    private fun figureTexts(figure: DiveFigure): List<AppText> {
        val wrong = EntryFigureField(problem = DiveTexts.wrong(figure, UnitSystem.Metric))
        val dive =
            when (figure) {
                DiveFigure.MaxDepth -> DiveField(maxDepth = wrong)
                DiveFigure.AvgDepth -> DiveField(avgDepth = wrong)
                DiveFigure.WaterTemp -> DiveField(waterTemp = wrong)
                DiveFigure.Visibility -> DiveField(visibility = wrong)
                DiveFigure.BottomTime -> DiveField(bottomTime = wrong)
                DiveFigure.DiveNumber -> DiveField(diveNumber = wrong)
            }
        return listOfNotNull(EntryFields(dive = dive).blocked) +
            UnitSystem.entries.flatMap {
                listOf(
                    DiveTexts.label(figure, it),
                    DiveTexts.spokenLabel(figure, it),
                    DiveTexts.wrong(figure, it),
                    DiveTexts.restoreSpoken(figure),
                )
            }
    }

    private fun pressureTexts(units: UnitSystem): List<AppText> =
        with(DiveTexts) {
            listOf(startLabel(units), endLabel(units), startSpoken(units), endSpoken(units), wrongStart(units), wrongEnd(units))
        }

    private fun fieldTexts(field: DiveField): List<AppText> =
        listOfNotNull(DiveTexts.summary(field), DiveTexts.airUse(field), DiveTexts.kept(field), field.blocked) +
            DiveFigure.entries.flatMap { listOfNotNull(DiveTexts.recorded(field, it), DiveTexts.spokenLabel(it, field)) } +
            field.waters.map { it.name } +
            field.tanks.flatMap { row -> listOf(row.title, row.removeLabel) + UnitSystem.entries.mapNotNull(row::summary) }

    private fun sheetTexts(sheet: TankSheet): List<AppText> =
        listOf(sheet.title, sheet.confirmLabel) +
            listOfNotNull(DiveTexts.recordedGas(sheet), DiveTexts.recordedSize(sheet), DiveTexts.recordedPressures(sheet)) +
            sheet.gases.map { it.name } +
            sheet.sizes.map { it.name }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOfNotNull(text.name.takeIf { text.fallback == null }) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
