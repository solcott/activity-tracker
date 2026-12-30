package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** A figure of a typed dive that is a number (feed/dive-editor): the common four, then those under More dive figures. */
enum class DiveFigure {
    MaxDepth,
    AvgDepth,
    WaterTemp,
    Visibility,
    BottomTime,
    DiveNumber,
}

/**
 * The activity forms' Dive strip (feed/dive-editor), for a dive typed by hand: its figures, its tanks ([tanks], a row each) and the one
 * tank whose sheet is open ([sheet]), all in the form's [units]. Everything goes to [eventSink], which the strip's holder fills.
 */
@Immutable
data class DiveField(
    val maxDepth: EntryFigureField = EntryFigureField(),
    val avgDepth: EntryFigureField = EntryFigureField(),
    val waterTemp: EntryFigureField = EntryFigureField(),
    val visibility: EntryFigureField = EntryFigureField(),
    val bottomTime: EntryFigureField = EntryFigureField(),
    val diveNumber: EntryFigureField = EntryFigureField(),
    /** What the water may be: not known, salt or fresh, and a stored kind the form doesn't offer otherwise. */
    val waters: ImmutableList<WaterChoice> = persistentListOf(),
    val tanks: ImmutableList<TankRow> = persistentListOf(),
    /** The strip lists tanks: not for freediving, unless the dive holds some. */
    val offersTanks: Boolean = true,
    /** The strip has a bottom time: not for freediving, unless the dive holds one. */
    val offersBottomTime: Boolean = true,
    /** The max depth and water temperature as typed, in the record's units, for the closed strip; null for none. */
    val maxDepthCentimeters: Long? = null,
    val waterTempTenths: Long? = null,
    /** Milliliters breathed per minute at the surface, once it can be worked out. */
    val airUse: Long? = null,
    /** More dive figures is open. */
    val moreOpen: Boolean = false,
    /** One tank's sheet; null while none is open. */
    val sheet: TankSheet? = null,
    val units: UnitSystem = UnitSystem.Metric,
    val eventSink: (DiveEvent) -> Unit = {},
) {
    /** Another tank may be added. */
    val canAddTank: Boolean
        get() = tanks.size < ActivityDive.MAX_TANKS

    fun field(figure: DiveFigure): EntryFigureField =
        when (figure) {
            DiveFigure.MaxDepth -> maxDepth
            DiveFigure.AvgDepth -> avgDepth
            DiveFigure.WaterTemp -> waterTemp
            DiveFigure.Visibility -> visibility
            DiveFigure.BottomTime -> bottomTime
            DiveFigure.DiveNumber -> diveNumber
        }

    /** Whether the strip has [figure]'s field: a list of enums can't reach Swift. */
    fun offers(figure: DiveFigure): Boolean = figure != DiveFigure.BottomTime || offersBottomTime

    companion object {
        /** 400 m, in centimeters. */
        const val MAX_DEPTH: Long = 40_000

        /** 150 m, in centimeters. */
        const val MAX_VISIBILITY: Long = 15_000

        /** Tenths of a degree Celsius. */
        const val MIN_WATER_TEMP: Long = -50
        const val MAX_WATER_TEMP: Long = 450
        const val MAX_DIVE_NUMBER: Long = 100_000

        /** Whether a dive of [type] is made on one breath, so with no tank and no bottom time. */
        fun isFreedive(type: ActivityType): Boolean = type.sport == Sport.DIVE && type.subSport in FREEDIVES

        private val FREEDIVES = setOf(SubSport.APNEA, SubSport.APNEA_HUNT, SubSport.POOL_APNEA)
    }
}

/** A kind of water to pick, by its lexicon token; null for not known. */
@Immutable
data class WaterChoice(val token: String?, val selected: Boolean) {
    val name: AppText
        get() = DiveTexts.water(token)

    /** What choosing it sends. */
    val pick: DiveEvent
        get() = DiveEvent.WaterPicked(token)
}

/** A tank's row in the open strip, the [number]th from 1. */
@Immutable
data class TankRow(val tank: ActivityDiveTank, val number: Int) {
    /** "AL80 · Air", "EAN32" for one with no size, or "Tank 2" for one that says neither. */
    val title: AppText
        get() = DiveTexts.tankTitle(tank, number)

    /** "200 → 60 bar"; null with neither pressure. */
    fun pressures(units: UnitSystem): AppText? = DiveTexts.pressures(tank, units)

    /** What a screen reader calls taking it off the dive: "Remove tank 2". */
    val removeLabel: AppText
        get() = AppText.named("dive_remove_tank_number", AppText.whole(number))
}

sealed interface DiveEvent {
    data class MoreChanged(val open: Boolean) : DiveEvent

    data class WaterPicked(val token: String?) : DiveEvent

    /** Opens the sheet of a tank not on the dive yet. */
    data object AddTank : DiveEvent

    data class OpenTank(val index: Int) : DiveEvent

    /** Takes a tank off the dive from its row, without its sheet. */
    data class RemoveTank(val index: Int) : DiveEvent

    data class GasPicked(val gas: TankGas) : DiveEvent

    /** Picks a size by its [TankSizeChoice.id]. */
    data class SizePicked(val id: String) : DiveEvent

    /** Keeps what the sheet holds. */
    data object Confirm : DiveEvent

    /** Closes the sheet, and the tank is as it was. */
    data object Cancel : DiveEvent

    /** Takes the sheet's tank off the dive. */
    data object Remove : DiveEvent
}
