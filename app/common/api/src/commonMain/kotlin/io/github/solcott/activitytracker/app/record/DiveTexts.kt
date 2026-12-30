package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DiveText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.activity.CommonTank
import io.github.solcott.activitytracker.data.units.DiveConversions
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitFactors.CM_PER_M
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.formatDecimal
import io.github.solcott.activitytracker.data.units.formatWhole
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import kotlin.math.floor

/** What the Dive strip and a tank's sheet say (feed/dive-editor), for the shared and the native forms. */
@Suppress("TooManyFunctions") // One per line and field, so both UIs say each the same.
object DiveTexts {
    /** The strip's title, which the save bar names a change by too. */
    val title: AppText = AppText.named("dive_strip")
    val more: AppText = AppText.named("dive_more")
    val less: AppText = AppText.named("dive_less")
    val water: AppText = AppText.named("dive_water")
    val tanks: AppText = AppText.named("dive_tanks")
    val addTank: AppText = AppText.named("dive_add_tank")
    val removeTank: AppText = AppText.named("dive_remove_tank")
    val gas: AppText = AppText.named("dive_gas")
    val size: AppText = AppText.named("dive_size")
    val pressure: AppText = AppText.named("dive_pressure")
    val oxygen: AppText = AppText.named("dive_oxygen")
    val helium: AppText = AppText.named("dive_helium")
    val oxygenSpoken: AppText = AppText.named("dive_spoken_oxygen")
    val heliumSpoken: AppText = AppText.named("dive_spoken_helium")
    val liters: AppText = AppText.named("dive_liters")
    val litersSpoken: AppText = AppText.named("dive_spoken_liters")
    val cubicFeet: AppText = AppText.named("dive_cubic_feet")
    val cubicFeetSpoken: AppText = AppText.named("dive_spoken_cubic_feet")
    val ratedPressure: AppText = AppText.named("dive_rated_psi")
    val ratedPressureSpoken: AppText = AppText.named("dive_spoken_rated_psi")

    /** The closed strip: "30.2 m · 26° · 2 tanks", what it has of them, or "None". */
    fun summary(field: DiveField): AppText =
        AppText.dotted(
            listOfNotNull(
                field.maxDepthCentimeters?.let { StatText.depth(it.toDouble() / CM_PER_M, field.units) },
                field.waterTempTenths?.let {
                    val degrees = UnitConversions.toTemperatureUnit(it, field.units)
                    AppText.named("dive_summary_temperature", AppText.written(formatDecimal(degrees, 1, trimZeros = true)))
                },
                AppText.countOrNull("dive_summary_tanks", field.tanks.size),
            ),
        ) ?: AppText.named("dive_none")

    /** A figure's label with its unit: "Max depth (m)". */
    fun label(figure: DiveFigure, units: UnitSystem): AppText {
        val imperial = units == UnitSystem.Imperial
        return AppText.named(
            when (figure) {
                DiveFigure.MaxDepth -> if (imperial) "dive_max_depth_ft" else "dive_max_depth_m"
                DiveFigure.AvgDepth -> if (imperial) "dive_avg_depth_ft" else "dive_avg_depth_m"
                DiveFigure.WaterTemp -> if (imperial) "dive_water_temp_f" else "dive_water_temp_c"
                DiveFigure.Visibility -> if (imperial) "dive_visibility_ft" else "dive_visibility_m"
                DiveFigure.BottomTime -> "dive_bottom_time"
                DiveFigure.DiveNumber -> "page_dive_number"
            },
        )
    }

    /** What a screen reader calls it, the unit in full: "Max depth in meters". */
    fun spokenLabel(figure: DiveFigure, units: UnitSystem): AppText {
        val imperial = units == UnitSystem.Imperial
        return AppText.named(
            when (figure) {
                DiveFigure.MaxDepth -> if (imperial) "dive_spoken_max_depth_ft" else "dive_spoken_max_depth_m"
                DiveFigure.AvgDepth -> if (imperial) "dive_spoken_avg_depth_ft" else "dive_spoken_avg_depth_m"
                DiveFigure.WaterTemp -> if (imperial) "dive_spoken_water_temp_f" else "dive_spoken_water_temp_c"
                DiveFigure.Visibility -> if (imperial) "dive_spoken_visibility_ft" else "dive_spoken_visibility_m"
                DiveFigure.BottomTime -> "dive_spoken_bottom_time"
                DiveFigure.DiveNumber -> "page_dive_number"
            },
        )
    }

    /** [spokenLabel] in [field], with what the dive computer recorded once another is typed: "Dive number, recorded as 14". */
    fun spokenLabel(figure: DiveFigure, field: DiveField): AppText {
        val label = spokenLabel(figure, field.units)
        return said(field, figure)?.let { AppText.named("entry_spoken_recorded", label, it) } ?: label
    }

    /** Under the tanks: "Air use about 16.6 L/min, worked out from your tanks, average depth and time"; null while it can't be. */
    fun airUse(field: DiveField): AppText? =
        field.airUse?.let { AppText.named("dive_air_use", DiveText.gasRate(it / ML_PER_L, field.units)) }

    /** Why a figure can't be saved as typed, with what it takes. */
    fun wrong(figure: DiveFigure, units: UnitSystem): AppText =
        when (figure) {
            DiveFigure.MaxDepth,
            DiveFigure.AvgDepth -> AppText.named("dive_wrong_depth", length(DiveField.MAX_DEPTH, units))
            DiveFigure.WaterTemp ->
                AppText.named(
                    "entry_wrong_temperature",
                    StatText.wholeTemperature(DiveField.MIN_WATER_TEMP, units),
                    StatText.wholeTemperature(DiveField.MAX_WATER_TEMP, units),
                )
            DiveFigure.Visibility -> AppText.named("dive_wrong_visibility", length(DiveField.MAX_VISIBILITY, units))
            DiveFigure.BottomTime -> AppText.named("dive_wrong_bottom_time")
            DiveFigure.DiveNumber -> AppText.named("dive_wrong_number", AppText.whole(1), AppText.whole(DiveField.MAX_DIVE_NUMBER))
        }

    /** Under a typed figure, what the dive computer recorded: "Dive computer said 14"; null while that stands. */
    fun recorded(field: DiveField, figure: DiveFigure): AppText? = said(field, figure)?.let { AppText.named("dive_computer_said", it) }

    private fun said(field: DiveField, figure: DiveFigure): AppText? =
        when (figure) {
            DiveFigure.DiveNumber -> field.recording?.diveNumber?.let { AppText.written(it.toString()) }
            DiveFigure.Visibility -> field.recording?.visibility?.let { StatText.depth(it.toDouble() / CM_PER_M, field.units) }
            else -> null
        }

    /** What a screen reader calls the button beside it. */
    fun restoreSpoken(figure: DiveFigure): AppText =
        AppText.named(if (figure == DiveFigure.DiveNumber) "dive_restore_number" else "dive_restore_visibility")

    /** Under the gases: "Dive computer was set to Air", or that it didn't say; null while the recorded one is picked. */
    fun recordedGas(sheet: TankSheet): AppText? {
        val gas = sheet.recording?.gas
        return when {
            gas != null -> AppText.named("dive_computer_gas", DiveText.gasName(gas.oxygen, gas.helium))
            sheet.recording?.gasUnsaid == true -> AppText.named("dive_computer_gas_unsaid")
            else -> null
        }
    }

    /** Under the sizes: "Dive computer said 11.1 L"; null while the recorded one is picked. */
    fun recordedSize(sheet: TankSheet): AppText? = sheet.recording?.volume?.let { AppText.named("dive_computer_said", liters(it)) }

    /** The pressures a transmitter recorded, in their fields' place: "200 → 60 bar, recorded by your transmitter"; null for none. */
    fun recordedPressures(sheet: TankSheet): AppText? {
        val recording = sheet.recording ?: return null
        return pressures(ActivityDiveTank(startPressure = recording.start, endPressure = recording.end), sheet.units)?.let {
            AppText.named("dive_pressures_transmitter", it)
        }
    }

    val startBelowEnd: AppText = AppText.named("dive_wrong_start_below")
    val restoreGas: AppText = AppText.named("dive_restore_gas")
    val restoreSize: AppText = AppText.named("dive_restore_size")

    /**
     * At a recorded dive's foot, what its computer recorded that stays: the time always, and what else it recorded; null on a typed one.
     */
    fun kept(field: DiveField): AppText? {
        val recording = field.recording ?: return null
        val names =
            listOfNotNull(
                "dive_kept_depth".takeIf { recording.keepsDepth },
                "dive_kept_time",
                "dive_name_water_temp".takeIf { !recording.offersWaterTemp },
                "dive_name_water".takeIf { !recording.offersWater },
            )
        return AppText.prose(names.map { AppText.named(it) })?.let {
            AppText.named(if (names.size == 1) "dive_kept_one" else "dive_kept", it)
        }
    }

    val averageBelowMax: AppText = AppText.named("dive_wrong_average")
    val bottomTimeTooLong: AppText = AppText.named("dive_wrong_bottom_time_long")

    /** What "Check the …" calls each figure of [field] that can't be saved as typed. */
    internal fun problems(field: DiveField): List<String> =
        DiveFigure.entries.filter { field.offers(it) && field.field(it).problem != null }.map(::name)

    /** What "Check the …" calls a figure. */
    internal fun name(figure: DiveFigure): String =
        when (figure) {
            DiveFigure.MaxDepth -> "dive_name_max_depth"
            DiveFigure.AvgDepth -> "dive_name_avg_depth"
            DiveFigure.WaterTemp -> "dive_name_water_temp"
            DiveFigure.Visibility -> "dive_name_visibility"
            DiveFigure.BottomTime -> "dive_name_bottom_time"
            DiveFigure.DiveNumber -> "dive_name_number"
        }

    /** "Salt", "Fresh", a stored kind's own name, or "Not set". */
    fun water(token: String?): AppText =
        if (token == null) AppText.named("dive_water_unknown") else DiveText.water(token) ?: AppText.written(token)

    fun gas(gas: TankGas): AppText =
        when (gas) {
            TankGas.Air -> DiveText.gasName(AIR, 0)
            TankGas.EAN32 -> DiveText.gasName(EAN32, 0)
            TankGas.EAN36 -> DiveText.gasName(EAN36, 0)
            TankGas.Other -> AppText.named("dive_gas_other")
        }

    /** A common tank's name: "AL80", or "12 L" for one known by its volume. */
    fun tank(tank: CommonTank): AppText =
        when (tank) {
            CommonTank.AL80 -> AppText.named("dive_tank_al80")
            CommonTank.AL63 -> AppText.named("dive_tank_al63")
            CommonTank.AL40 -> AppText.named("dive_tank_al40")
            CommonTank.HP100 -> AppText.named("dive_tank_hp100")
            CommonTank.TenLiters,
            CommonTank.TwelveLiters,
            CommonTank.FifteenLiters -> liters(tank.milliliters)
        }

    /** Whether [tank]'s name says the gas it takes, so its water volume shows beside it. */
    internal fun isNamedByGas(tank: CommonTank): Boolean =
        tank == CommonTank.AL80 || tank == CommonTank.AL63 || tank == CommonTank.AL40 || tank == CommonTank.HP100

    /** A tank's water volume: "11.1 L", in liters in either unit system. */
    fun liters(milliliters: Long): AppText =
        AppText.named("unit_volume_l", AppText.written(formatDecimal(milliliters / ML_PER_L, 1, trimZeros = true)))

    internal fun tankTitle(tank: ActivityDiveTank, number: Int): AppText {
        val size = tank.volume?.let { CommonTank.of(it)?.let(::tank) ?: liters(it) }
        val gas = tank.gas?.let { DiveText.gasName(it.oxygen, it.helium) }
        return AppText.dotted(listOfNotNull(size, gas)) ?: AppText.named("dive_tank_number", AppText.whole(number))
    }

    /** "200 → 60 bar", "From 200 bar" or "To 60 bar"; null with neither. */
    internal fun pressures(tank: ActivityDiveTank, units: UnitSystem): AppText? {
        val start = tank.startPressure?.let { it / MBAR_PER_BAR }
        val end = tank.endPressure?.let { it / MBAR_PER_BAR }
        return when {
            start != null && end != null ->
                AppText.named(
                    "stat_pressure_range",
                    AppText.written(formatWhole(kotlin.math.round(DiveConversions.toPressureUnit(start, units)).toLong())),
                    DiveText.pressure(end, units),
                )
            start != null -> AppText.named("dive_pressure_from", DiveText.pressure(start, units))
            end != null -> AppText.named("dive_pressure_to", DiveText.pressure(end, units))
            else -> null
        }
    }

    fun startLabel(units: UnitSystem): AppText = AppText.named(if (units == UnitSystem.Imperial) "dive_start_psi" else "dive_start_bar")

    fun endLabel(units: UnitSystem): AppText = AppText.named(if (units == UnitSystem.Imperial) "dive_end_psi" else "dive_end_bar")

    fun startSpoken(units: UnitSystem): AppText =
        AppText.named(if (units == UnitSystem.Imperial) "dive_spoken_start_psi" else "dive_spoken_start_bar")

    fun endSpoken(units: UnitSystem): AppText =
        AppText.named(if (units == UnitSystem.Imperial) "dive_spoken_end_psi" else "dive_spoken_end_bar")

    fun wrongStart(units: UnitSystem): AppText = AppText.named("dive_wrong_start", maxPressure(units))

    fun wrongEnd(units: UnitSystem): AppText = AppText.named("dive_wrong_end", maxPressure(units))

    val endAboveStart: AppText = AppText.named("dive_wrong_end_above")
    val wrongOxygen: AppText = AppText.named("dive_wrong_oxygen")
    val wrongHelium: AppText = AppText.named("dive_wrong_helium")
    val tooMuchGas: AppText = AppText.named("dive_wrong_mix")
    val wrongLiters: AppText = AppText.named("dive_wrong_liters", AppText.written(formatDecimal(0.5, 1)), AppText.whole(50))
    val wrongCubicFeet: AppText = AppText.named("dive_wrong_cubic_feet")
    val wrongRatedPressure: AppText = AppText.named("dive_wrong_rated")

    /** The two together give a tank no diver carries. */
    val wrongRatedSize: AppText = AppText.named("dive_wrong_rated_size", AppText.written(formatDecimal(0.5, 1)), AppText.whole(50))

    /** Rounded down, so the number shown is always taken. */
    private fun maxPressure(units: UnitSystem): AppText {
        val most = floor(DiveConversions.toPressureUnit(TankSheet.MAX_PRESSURE / MBAR_PER_BAR, units) + ROUNDING)
        return AppText.named(
            if (units == UnitSystem.Metric) "unit_pressure_bar" else "unit_pressure_psi",
            AppText.written(formatWhole(most.toLong())),
        )
    }

    private fun length(centimeters: Long, units: UnitSystem): AppText {
        val most = floor(UnitConversions.toElevationUnit(centimeters.toDouble() / CM_PER_M, units) + ROUNDING)
        return AppText.named(
            if (units == UnitSystem.Metric) "unit_elevation_m" else "unit_elevation_ft",
            AppText.written(formatWhole(most.toLong())),
        )
    }

    private const val AIR = 21
    private const val EAN32 = 32
    private const val EAN36 = 36
    private const val ML_PER_L = 1000.0
    private const val MBAR_PER_BAR = 1000.0
    private const val ROUNDING = 1e-6
}
