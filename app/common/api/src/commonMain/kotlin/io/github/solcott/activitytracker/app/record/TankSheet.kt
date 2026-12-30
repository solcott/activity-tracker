package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.activity.CommonTank
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** The gases a tank's sheet offers: the common ones, or a mix typed in percents. */
enum class TankGas {
    Air,
    EAN32,
    EAN36,
    Other,
}

/** One gas to pick in a tank's sheet. */
@Immutable
data class TankGasChoice(val gas: TankGas, val selected: Boolean) {
    val name: AppText
        get() = DiveTexts.gas(gas)

    val pick: DiveEvent
        get() = DiveEvent.GasPicked(gas)
}

/**
 * One size to pick in a tank's sheet: a [common] tank, the stored one that is none of those ([milliliters]), Other, whose size is typed, or
 * none known.
 */
@Immutable
data class TankSizeChoice(val id: String, val selected: Boolean, val common: CommonTank? = null, val milliliters: Long? = null) {
    /** "AL80 · 11.1 L", "12 L", "Other" or "Not set": a tank named by the gas it takes says its water volume too. */
    val name: AppText
        get() =
            when {
                common != null && DiveTexts.isNamedByGas(common) ->
                    AppText.dotted(DiveTexts.tank(common), DiveTexts.liters(common.milliliters))
                common != null -> DiveTexts.tank(common)
                milliliters != null -> DiveTexts.liters(milliliters)
                id == OTHER -> AppText.named("dive_size_other")
                else -> AppText.named("dive_size_unknown")
            }

    val pick: DiveEvent
        get() = DiveEvent.SizePicked(id)

    companion object {
        const val UNKNOWN: String = "unknown"
        const val STORED: String = "stored"
        const val OTHER: String = "other"
    }
}

/**
 * One tank's sheet (feed/dive-editor): its gas, its size and its pressures, as typed in [units]. Nothing reaches the strip until Done,
 * which waits ([canConfirm]) while a field can't be read or a choice that needs typing has none.
 */
@Immutable
data class TankSheet(
    val gases: ImmutableList<TankGasChoice> = persistentListOf(),
    val sizes: ImmutableList<TankSizeChoice> = persistentListOf(),
    /** The mix's percents, shown while Other mix is picked. */
    val oxygen: EntryFigureField = EntryFigureField(),
    val helium: EntryFigureField = EntryFigureField(),
    /** A size typed in liters, in metric, shown while Other is picked. */
    val liters: EntryFigureField = EntryFigureField(),
    /** A size typed in imperial: the cubic feet it takes at its rated pressure. */
    val cubicFeet: EntryFigureField = EntryFigureField(),
    val ratedPressure: EntryFigureField = EntryFigureField(),
    val start: EntryFigureField = EntryFigureField(),
    val end: EntryFigureField = EntryFigureField(),
    val units: UnitSystem = UnitSystem.Metric,
    /** The tank isn't on the dive yet: the sheet confirms with Add, and has no Remove tank. */
    val isNew: Boolean = false,
    val canConfirm: Boolean = true,
) {
    val title: AppText
        get() = AppText.named("dive_tank")

    val confirmLabel: AppText
        get() = AppText.named(if (isNew) "ticks_sheet_add" else "action_done")

    /** The mix is typed, so its fields show. */
    val typesGas: Boolean
        get() = gases.any { it.gas == TankGas.Other && it.selected }

    /** The size is typed, so its fields show: liters, or cubic feet and the rated pressure. */
    val typesSize: Boolean
        get() = sizes.any { it.id == TankSizeChoice.OTHER && it.selected }

    val typesCubicFeet: Boolean
        get() = typesSize && units == UnitSystem.Imperial

    companion object {
        /** Half a liter to 50, in milliliters. */
        const val MIN_MILLILITERS: Long = 500
        const val MAX_MILLILITERS: Long = 50_000

        /** 400 bar, in millibar. */
        const val MAX_PRESSURE: Long = 400_000
    }
}
