package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.solcott.activitytracker.data.activity.DiveChange
import io.github.solcott.activitytracker.data.activity.DiveTanks
import io.github.solcott.activitytracker.data.activity.FigureEdit
import io.github.solcott.activitytracker.data.activity.TokenEdit
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitFactors.CM_PER_M
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.formatDecimal
import io.github.solcott.activitytracker.data.units.parseDecimal
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.WaterType
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import kotlin.math.roundToLong
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.builtins.ListSerializer

/** What the Dive strip keeps while its form is open: its choices outlive the process as the form's texts do, an open sheet doesn't. */
@Stable
internal class DiveChoices(
    /** The water picked, by its token; null for none. */
    val water: MutableState<String?>,
    /** The tanks as edited, as JSON so they can be saved; null while they're as stored. */
    val tanks: MutableState<String?>,
    val more: MutableState<Boolean>,
    val draft: MutableState<TankDraft?>,
)

/**
 * A typed dive's figures and tanks as a form edits them (feed/dive-editor), beside the rest of its entry in [EntryEditor], which seeds it
 * and switches its units. [texts] are its fields by [DiveFigure]; the water temperature's is the entry's own temperature field, so it's one
 * value. A figure the athlete didn't change keeps the exact value stored.
 */
@Stable
@Suppress("TooManyFunctions") // One per figure rule, over the same fields.
internal class DiveEditor(private val texts: List<TextFieldState>, choices: DiveChoices) {
    /** The dive as saved, its older average temperature as its water's; null for a new entry. */
    private var stored by mutableStateOf<StoredDive?>(null)
    private var water by choices.water
    private var editedTanks by choices.tanks
    private var moreOpen by choices.more
    private var draft by choices.draft

    // Shown on a freedive once it held one, so clearing the field doesn't take it away under the keyboard.
    private var heldBottomTime = false

    private val storedTanks: List<ActivityDiveTank>
        get() = stored?.dive?.tanks.orEmpty()

    private val tanks: List<ActivityDiveTank>
        get() = editedTanks?.let { AtJson.decodeFromString(TANKS, it) } ?: storedTanks

    /** Whether the strip shows for an entry of [type]: a dive, or one whose record holds dive figures. */
    fun offered(type: ActivityType): Boolean = type.sport == Sport.DIVE || stored?.hasFigures == true

    /** Takes [record] as what's saved, and with [fill] shows it in [units] in place of what was typed. */
    fun seed(record: ActivityRecord, fill: Boolean, units: UnitSystem) {
        stored = StoredDive(record.dive ?: ActivityDive(), record.dive?.minTemperature ?: record.avgTemperature)
        if (!fill) return
        // The water temperature's field is the entry's, which fills it.
        OWN.forEach { texts[it.ordinal].setTextAndPlaceCursorAtEnd(storedText(it, units)) }
        water = record.dive?.waterType
        editedTanks = null
        draft = null
        moreOpen = record.dive.let { it?.bottomTime != null || it?.diveNumber != null || it?.waterType != null }
    }

    /** Shows the stored figures in [to] units; what the athlete typed keeps its digits. */
    fun showIn(from: UnitSystem, to: UnitSystem) {
        OWN.filter { texts[it.ordinal].typed == storedText(it, from) }
            .forEach { texts[it.ordinal].setTextAndPlaceCursorAtEnd(storedText(it, to)) }
    }

    /** The strip for an entry of [type] lasting [duration]; null when it isn't offered. */
    fun field(type: ActivityType, duration: Typed, units: UnitSystem): DiveField? {
        if (!offered(type)) return null
        val figures = figures(duration, units)
        fun shown(figure: DiveFigure) = EntryFigureField(texts[figure.ordinal], figures.getValue(figure).problem)
        val freedive = DiveField.isFreedive(type)
        heldBottomTime =
            texts[DiveFigure.BottomTime.ordinal].typed.isNotEmpty() || stored?.dive?.bottomTime != null || (freedive && heldBottomTime)
        val now = tanks
        return DiveField(
            maxDepth = shown(DiveFigure.MaxDepth),
            avgDepth = shown(DiveFigure.AvgDepth),
            waterTemp = shown(DiveFigure.WaterTemp),
            visibility = shown(DiveFigure.Visibility),
            bottomTime = shown(DiveFigure.BottomTime),
            diveNumber = shown(DiveFigure.DiveNumber),
            waters =
                listOf(null, WaterType.SALT, WaterType.FRESH, stored?.dive?.waterType)
                    .distinct()
                    .map { WaterChoice(it, selected = it == water) }
                    .toImmutableList(),
            tanks = now.mapIndexed { index, tank -> TankRow(tank, index + 1) }.toImmutableList(),
            offersTanks = !freedive || now.isNotEmpty() || storedTanks.isNotEmpty(),
            offersBottomTime = !freedive || heldBottomTime,
            maxDepthCentimeters = figures.getValue(DiveFigure.MaxDepth).value,
            waterTempTenths = figures.getValue(DiveFigure.WaterTemp).value,
            airUse = airUse(figures.getValue(DiveFigure.AvgDepth), duration, now),
            moreOpen = moreOpen,
            sheet = draft?.sheet(),
            units = units,
        ) {
            onEvent(it, units)
        }
    }

    /** What a save changes of the dive, or, for a new entry, all it holds; null for nothing. */
    fun change(duration: Typed, units: UnitSystem): DiveChange? {
        val figures = figures(duration, units)
        fun edit(figure: DiveFigure) = figures.getValue(figure).let { typed -> FigureEdit(typed.value).takeIf { typed.changed } }
        return DiveChange(
                maxDepth = edit(DiveFigure.MaxDepth),
                avgDepth = edit(DiveFigure.AvgDepth),
                minTemperature = edit(DiveFigure.WaterTemp),
                visibility = edit(DiveFigure.Visibility),
                bottomTime = edit(DiveFigure.BottomTime),
                diveNumber = edit(DiveFigure.DiveNumber),
                waterType = TokenEdit(water).takeIf { water != stored?.dive?.waterType },
                tanks = tanks.takeIf { it != storedTanks },
            )
            .takeUnless { it.isEmpty }
    }

    /** Whether any figure was changed, to one that can be saved or not. */
    fun changed(duration: Typed, units: UnitSystem): Boolean = change(duration, units) != null

    private fun onEvent(event: DiveEvent, units: UnitSystem) {
        when (event) {
            is DiveEvent.MoreChanged -> moreOpen = event.open
            is DiveEvent.WaterPicked -> water = event.token
            DiveEvent.AddTank -> if (tanks.size < ActivityDive.MAX_TANKS) draft = TankDraft(null, null, units)
            is DiveEvent.OpenTank -> tanks.getOrNull(event.index)?.let { draft = TankDraft(event.index, it, units) }
            is DiveEvent.RemoveTank -> keep(tanks.filterIndexed { index, _ -> index != event.index })
            is DiveEvent.GasPicked,
            is DiveEvent.SizePicked,
            DiveEvent.RestoreGas,
            DiveEvent.RestoreSize -> draft?.onEvent(event)
            // Nothing was recorded under a typed dive's figures.
            is DiveEvent.RestoreFigure -> Unit
            DiveEvent.Confirm -> confirm()
            DiveEvent.Cancel -> draft = null
            DiveEvent.Remove -> {
                draft?.place?.let { place -> keep(tanks.filterIndexed { index, _ -> index != place }) }
                draft = null
            }
        }
    }

    private fun confirm() {
        val open = draft ?: return
        val tank = open.applied() ?: return
        val place = open.place
        keep(if (place == null) tanks + tank else tanks.mapIndexed { index, old -> if (index == place) tank else old })
        draft = null
    }

    private fun keep(next: List<ActivityDiveTank>) {
        editedTanks = if (next == storedTanks) null else AtJson.encodeToString(TANKS, next)
    }

    /** What the saved dive will hold: worked out again once a figure it comes from changed, else as stored while the form can show it. */
    private fun airUse(average: Typed, duration: Typed, tanks: List<ActivityDiveTank>): Long? {
        val worked = DiveTanks.airUse(tanks, average.value, duration.value) ?: return null
        val same = !average.changed && !duration.changed && editedTanks == null
        return stored?.dive?.rmv?.takeIf { same } ?: worked
    }

    private fun figures(duration: Typed, units: UnitSystem): Map<DiveFigure, Typed> {
        val typed = DiveFigure.entries.associateWith { read(it, units) }.toMutableMap()
        val max = typed.getValue(DiveFigure.MaxDepth)
        val average = typed.getValue(DiveFigure.AvgDepth)
        if (average.passes(max)) {
            typed[DiveFigure.AvgDepth] = average.copy(problem = DiveTexts.averageBelowMax)
        }
        val bottom = typed.getValue(DiveFigure.BottomTime)
        if (bottom.passes(duration)) {
            typed[DiveFigure.BottomTime] = bottom.copy(problem = DiveTexts.bottomTimeTooLong)
        }
        return typed
    }

    private fun read(figure: DiveFigure, units: UnitSystem): Typed =
        texts[figure.ordinal].read(stored?.value(figure), storedText(figure, units), figure.limits, DiveTexts.wrong(figure, units)) {
            parsed(figure, it, units)
        }

    private fun storedText(figure: DiveFigure, units: UnitSystem): String =
        stored?.value(figure)?.let { shownText(figure, it, units) }.orEmpty()

    private companion object {
        val OWN = DiveFigure.entries - DiveFigure.WaterTemp
        val TANKS = ListSerializer(ActivityDiveTank.serializer())
    }
}

/** A saved dive, with its water's [temperature] wherever it's stored. */
private data class StoredDive(val dive: ActivityDive, val temperature: Long?) {
    /** Whether it holds anything beside its site's name, which has a strip of its own. */
    val hasFigures: Boolean
        get() = dive.copy(site = null) != ActivityDive()

    fun value(figure: DiveFigure): Long? =
        when (figure) {
            DiveFigure.MaxDepth -> dive.maxDepth
            DiveFigure.AvgDepth -> dive.avgDepth
            DiveFigure.WaterTemp -> temperature
            DiveFigure.Visibility -> dive.visibility
            DiveFigure.BottomTime -> dive.bottomTime
            DiveFigure.DiveNumber -> dive.diveNumber?.toLong()
        }
}

internal val DiveFigure.limits: LongRange
    get() =
        when (this) {
            DiveFigure.MaxDepth,
            DiveFigure.AvgDepth -> 1..DiveField.MAX_DEPTH
            DiveFigure.WaterTemp -> DiveField.MIN_WATER_TEMP..DiveField.MAX_WATER_TEMP
            DiveFigure.Visibility -> 0..DiveField.MAX_VISIBILITY
            DiveFigure.BottomTime -> SECONDS_PER_MINUTE..EntryFields.MAX_SECONDS
            DiveFigure.DiveNumber -> 1..DiveField.MAX_DIVE_NUMBER
        }

internal fun shownText(figure: DiveFigure, value: Long, units: UnitSystem): String =
    when (figure) {
        DiveFigure.MaxDepth,
        DiveFigure.AvgDepth,
        DiveFigure.Visibility -> decimal(UnitConversions.toElevationUnit(value.toDouble() / CM_PER_M, units))
        DiveFigure.WaterTemp -> decimal(UnitConversions.toTemperatureUnit(value, units))
        DiveFigure.BottomTime -> (value.toDouble() / SECONDS_PER_MINUTE).roundToLong().toString()
        DiveFigure.DiveNumber -> value.toString()
    }

private fun decimal(value: Double) = formatDecimal(value, decimals = 1, trimZeros = true, grouping = null)

/** [text], typed in [units], in the record's unit; null when it isn't a number the figure can be. */
internal fun parsed(figure: DiveFigure, text: String, units: UnitSystem): Long? =
    when (figure) {
        DiveFigure.MaxDepth,
        DiveFigure.AvgDepth,
        DiveFigure.Visibility ->
            parseDecimal(text)?.takeIf { it >= 0 }?.let { (UnitConversions.fromElevationUnit(it, units) * CM_PER_M).roundToLong() }
        DiveFigure.WaterTemp -> parseDecimal(text)?.let { (UnitConversions.fromTemperatureUnit(it, units) * TENTHS).roundToLong() }
        DiveFigure.BottomTime -> wholeOrNull(text)?.times(SECONDS_PER_MINUTE)
        DiveFigure.DiveNumber -> wholeOrNull(text)
    }

private const val TENTHS = 10.0
