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
 * What a recorded dive's strip has of its own (feed/dive-editor): which of the water's figures its computer left out, so can be filled in,
 * whether it recorded a depth, and the dive number and visibility it recorded under those typed over them, each null while it stands.
 */
@Immutable
data class RecordedDiveFields(
    val offersWaterTemp: Boolean,
    val offersWater: Boolean,
    val keepsDepth: Boolean = true,
    val diveNumber: Long? = null,
    /** Centimeters. */
    val visibility: Long? = null,
)

/**
 * The activity forms' Dive strip (feed/dive-editor): a dive's figures, its tanks ([tanks], a row each) and the one tank whose sheet is open
 * ([sheet]), all in the form's [units]. A dive typed by hand has them all; one with a [recording] only what can be filled in or corrected.
 * Everything goes to [eventSink], which the strip's holder fills.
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
    /** Set for a recorded dive; null for a typed one. */
    val recording: RecordedDiveFields? = null,
    val eventSink: (DiveEvent) -> Unit = {},
) {
    /** The rest of its figures are under More dive figures: a recorded dive has too few to hide. */
    val groupsMore: Boolean
        get() = recording == null

    /** The strip has the kind of water. */
    val offersWater: Boolean
        get() = recording?.offersWater != false

    /** Why Save waits: "Check the visibility"; null when it doesn't. */
    val blocked: AppText?
        get() = EntryTexts.check(DiveTexts.problems(this))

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
    fun offers(figure: DiveFigure): Boolean =
        when {
            recording == null -> figure != DiveFigure.BottomTime || offersBottomTime
            figure == DiveFigure.WaterTemp -> recording.offersWaterTemp
            else -> figure == DiveFigure.Visibility || figure == DiveFigure.DiveNumber
        }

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

/**
 * A tank's row in the open strip, the [number]th from 1. Of a recorded dive's, only one the athlete added [canRemove]; one [isGasAlone] is
 * a gas the dive computer recorded with no tank, and one whose [pressuresRecorded] says so beside them.
 */
@Immutable
data class TankRow(
    val tank: ActivityDiveTank,
    val number: Int,
    val canRemove: Boolean = true,
    val isGasAlone: Boolean = false,
    val pressuresRecorded: Boolean = false,
) {
    /** "AL80 · Air", "EAN32" for one with no size, or "Tank 2" for one that says neither. */
    val title: AppText
        get() = DiveTexts.tankTitle(tank, number)

    /** "200 → 60 bar", "200 → 60 bar, recorded" or "Add its size and pressures"; null with neither pressure. */
    fun summary(units: UnitSystem): AppText? {
        val pressures = DiveTexts.pressures(tank, units)
        return when {
            isGasAlone -> AppText.named("dive_gas_alone")
            pressures != null && pressuresRecorded -> AppText.named("dive_pressures_recorded", pressures)
            else -> pressures
        }
    }

    /** What a screen reader calls taking it off the dive: "Remove tank 2". */
    val removeLabel: AppText
        get() = AppText.named("dive_remove_tank_number", AppText.whole(number))
}

sealed interface DiveEvent {
    data class MoreChanged(val open: Boolean) : DiveEvent

    data class WaterPicked(val token: String?) : DiveEvent

    /** Puts back the dive number or visibility a dive computer recorded. */
    data class RestoreFigure(val figure: DiveFigure) : DiveEvent

    /** Puts back the gas the dive computer was set to for the sheet's tank, or none when it didn't say. */
    data object RestoreGas : DiveEvent

    /** Puts back the size the dive computer was given for the sheet's tank. */
    data object RestoreSize : DiveEvent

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
