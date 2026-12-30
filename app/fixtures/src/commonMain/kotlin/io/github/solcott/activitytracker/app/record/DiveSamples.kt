package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.activity.CommonTank
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveGas
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import io.github.solcott.activitytracker.lexicon.app.WaterType
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** The Dive strip and a tank's sheet (feed/dive-editor). */
object DiveSamples {
    private fun figure(text: String, problem: AppText? = null) = EntryFigureField(textFieldStateOf(text), problem)

    private fun waters(picked: String?) =
        listOf(null, WaterType.SALT, WaterType.FRESH).map { WaterChoice(it, it == picked) }.toImmutableList()

    private fun tank(oxygen: Int, milliliters: Long?, start: Long?, end: Long?) =
        ActivityDiveTank(gas = ActivityDiveGas(oxygen, helium = 0), volume = milliliters, startPressure = start, endPressure = end)

    /** Nothing typed: the strip reads None. */
    val none: DiveField
        get() = DiveField(waters = waters(null))

    /** A dive from a paper logbook, its two tanks giving its air use. */
    val twoTanks: DiveField
        get() =
            none.copy(
                maxDepth = figure("30.2"),
                avgDepth = figure("14.5"),
                waterTemp = figure("26"),
                visibility = figure("25"),
                maxDepthCentimeters = 3_020,
                waterTempTenths = 260,
                tanks =
                    persistentListOf(
                        TankRow(tank(21, CommonTank.AL80.milliliters, 200_000, 60_000), 1),
                        TankRow(tank(50, CommonTank.AL40.milliliters, 190_000, 120_000), 2),
                    ),
                airUse = 16_600,
            )

    /** [twoTanks] with More dive figures open. */
    val more: DiveField
        get() = twoTanks.copy(bottomTime = figure("41"), diveNumber = figure("212"), waters = waters(WaterType.SALT), moreOpen = true)

    /** [more] in feet, °F and psi. */
    val imperial: DiveField
        get() =
            more.copy(
                units = UnitSystem.Imperial,
                maxDepth = figure("99.1"),
                avgDepth = figure("47.6"),
                waterTemp = figure("78.8"),
                visibility = figure("82"),
            )

    /** An average below the max, water too hot and a bottom time longer than the dive. */
    val wrong: DiveField
        get() =
            more.copy(
                maxDepth = figure("18"),
                avgDepth = figure("21", DiveTexts.averageBelowMax),
                waterTemp = figure("78", DiveTexts.wrong(DiveFigure.WaterTemp, UnitSystem.Metric)),
                bottomTime = figure("60", DiveTexts.bottomTimeTooLong),
                maxDepthCentimeters = 1_800,
                waterTempTenths = null,
                airUse = null,
            )

    /** Every figure past its limit. */
    val allWrong: DiveField
        get() {
            fun past(figure: DiveFigure) = figure("9999999", DiveTexts.wrong(figure, UnitSystem.Metric))
            return more.copy(
                maxDepth = past(DiveFigure.MaxDepth),
                avgDepth = past(DiveFigure.AvgDepth),
                waterTemp = past(DiveFigure.WaterTemp),
                visibility = past(DiveFigure.Visibility),
                bottomTime = past(DiveFigure.BottomTime),
                diveNumber = past(DiveFigure.DiveNumber),
                maxDepthCentimeters = null,
                waterTempTenths = null,
                airUse = null,
            )
        }

    /** A pool apnea: depth, water and visibility alone. */
    val freediving: DiveField
        get() = none.copy(maxDepth = figure("4"), maxDepthCentimeters = 400, moreOpen = true, offersTanks = false, offersBottomTime = false)

    /** Tanks that say little: a gas alone, a size no common tank has with one pressure, and nothing at all. */
    val sparseTanks: DiveField
        get() =
            none.copy(
                tanks =
                    persistentListOf(
                        TankRow(tank(32, null, null, null), 1),
                        TankRow(ActivityDiveTank(volume = 11_600, startPressure = 200_000), 2),
                        TankRow(ActivityDiveTank(endPressure = 50_000), 3),
                        TankRow(ActivityDiveTank(), 4),
                    ),
            )

    private fun gases(picked: TankGas) = TankGas.entries.map { TankGasChoice(it, it == picked) }.toImmutableList()

    private fun sizes(picked: String, stored: Long? = null) = buildList {
        add(TankSizeChoice(TankSizeChoice.UNKNOWN, picked == TankSizeChoice.UNKNOWN))
        CommonTank.entries.forEach { add(TankSizeChoice(it.name, picked == it.name, common = it)) }
        if (stored != null) add(TankSizeChoice(TankSizeChoice.STORED, picked == TankSizeChoice.STORED, milliliters = stored))
        add(TankSizeChoice(TankSizeChoice.OTHER, picked == TankSizeChoice.OTHER))
    }
        .toImmutableList()

    /** An AL80 of air from 200 to 60 bar. */
    val sheet: TankSheet
        get() = TankSheet(gases(TankGas.Air), sizes(CommonTank.AL80.name), start = figure("200"), end = figure("60"))

    /** A tank being added: air, and no size. */
    val sheetNew: TankSheet
        get() = TankSheet(gases(TankGas.Air), sizes(TankSizeChoice.UNKNOWN), isNew = true)

    /** A tank stored with a size no common tank has. */
    val sheetStoredSize: TankSheet
        get() = sheet.copy(sizes = sizes(TankSizeChoice.STORED, stored = 11_600))

    /** A trimix typed in percents, in a tank whose liters are typed. */
    val sheetOtherMix: TankSheet
        get() =
            sheet.copy(
                gases = gases(TankGas.Other),
                sizes = sizes(TankSizeChoice.OTHER),
                oxygen = figure("18"),
                helium = figure("45"),
                liters = figure("8.5"),
            )

    /** Imperial: a size typed as the gas it takes at its rated pressure. */
    val sheetImperial: TankSheet
        get() =
            sheet.copy(
                sizes = sizes(TankSizeChoice.OTHER),
                cubicFeet = figure("80"),
                ratedPressure = figure("3000"),
                start = figure("2900"),
                end = figure("870"),
                units = UnitSystem.Imperial,
            )

    /** Too much gas in the mix, a size too small and pressures the wrong way round. */
    val sheetWrong: TankSheet
        get() =
            sheetOtherMix.copy(
                oxygen = figure("60"),
                helium = figure("50", DiveTexts.tooMuchGas),
                liters = figure("0.2", DiveTexts.wrongLiters),
                start = figure("60"),
                end = figure("200", DiveTexts.endAboveStart),
                canConfirm = false,
            )
}
