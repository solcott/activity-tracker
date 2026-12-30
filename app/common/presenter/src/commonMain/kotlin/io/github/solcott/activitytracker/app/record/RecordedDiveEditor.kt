package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.data.activity.DiveChange
import io.github.solcott.activitytracker.data.activity.DiveCorrections
import io.github.solcott.activitytracker.data.activity.DiveTankRow
import io.github.solcott.activitytracker.data.activity.FigureEdit
import io.github.solcott.activitytracker.data.activity.GasEdit
import io.github.solcott.activitytracker.data.activity.RecordedTanksChange
import io.github.solcott.activitytracker.data.activity.TankEdit
import io.github.solcott.activitytracker.data.activity.TankPlace
import io.github.solcott.activitytracker.data.activity.TokenEdit
import io.github.solcott.activitytracker.data.activity.asRecorded
import io.github.solcott.activitytracker.data.activity.corrected
import io.github.solcott.activitytracker.data.activity.isTyped
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.TypedDiveFigure
import io.github.solcott.activitytracker.lexicon.app.WaterType
import io.github.solcott.activitytracker.lexicon.app.activityType
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.toImmutableList

/**
 * A recorded dive as last saved (feed/dive-editor): its summary, with what its athlete typed earlier, how many [seconds] it lasted, the
 * figures it [offered] ([DiveCorrections]), and whether its computer recorded a depth.
 */
data class StoredRecordedDive(
    val dive: ActivityDive,
    val offered: Set<String>,
    val seconds: Long,
    val hasDepth: Boolean,
    val isFreedive: Boolean,
) {
    companion object {
        /** The dive [record], a recording with [data] as its charts, holds; null for one its athlete can't correct. */
        fun of(record: ActivityRecord, data: ActivityStreamData?): StoredRecordedDive? {
            if (!DiveCorrections.isRecordedDive(record)) return null
            val computer = record.dive?.asRecorded()
            val offered = DiveCorrections.offered(record, data)
            val hasDepth = computer?.maxDepth != null || computer?.avgDepth != null || data?.depth != null
            return StoredRecordedDive(
                record.dive ?: ActivityDive(),
                offered,
                record.elapsedTime,
                hasDepth,
                DiveField.isFreedive(record.activityType),
            )
        }
    }
}

/** Edit's Dive strip of a recorded dive as it stands: its [field] (null when it has none) and what a save takes from it. */
class RecordedDiveEditor
internal constructor(
    val field: DiveField?,
    /** Something differs from what's stored, that can be saved or not. */
    val changed: Boolean = false,
    /** What a save changes; null when nothing is [changed], or it can't be saved. */
    val change: DiveChange? = null,
)

/** What the athlete has typed over a recorded dive [stored] so, in [units]. What isn't changed keeps the exact value stored. */
@Stable
@Suppress("TooManyFunctions") // One per part of the strip.
internal class RecordedDiveEdits(private val stored: StoredRecordedDive, private val units: UnitSystem) {
    private val computer = stored.dive.asRecorded()
    private val texts: Map<DiveFigure, TextFieldState> = FIGURES.associateWith { textFieldStateOf(textOf(it, stored.dive)) }
    private var water by mutableStateOf(stored.dive.waterType)
    private var tanks by mutableStateOf(RecordedTanksChange.of(stored.dive))
    private var draft by mutableStateOf<OpenTank?>(null)

    fun editor(): RecordedDiveEditor {
        val read = FIGURES.associateWith(::read)
        val change = change(read)
        val now = dive(change)
        val field = field(read, now)
        val wrong = read.values.any { it.problem != null }
        val changed = wrong || now != stored.dive
        return RecordedDiveEditor(field, changed, change.takeIf { changed && !wrong })
    }

    /** The dive as a save would leave it. */
    private fun dive(change: DiveChange): ActivityDive =
        stored.dive.corrected(change, stored.offered, stored.seconds).dive ?: ActivityDive()

    private fun rows(): List<DiveTankRow> = DiveCorrections.rows(dive(DiveChange(recordedTanks = tanks)))

    private fun change(read: Map<DiveFigure, Typed>): DiveChange {
        fun edit(figure: DiveFigure) = read.getValue(figure).let { typed -> FigureEdit(typed.value).takeIf { typed.changed } }
        return DiveChange(
            minTemperature = edit(DiveFigure.WaterTemp),
            visibility = edit(DiveFigure.Visibility),
            diveNumber = edit(DiveFigure.DiveNumber),
            waterType = TokenEdit(water).takeIf { water != stored.dive.waterType },
            recordedTanks = tanks.takeUnless { it.isEmpty },
        )
    }

    private fun field(read: Map<DiveFigure, Typed>, now: ActivityDive): DiveField {
        fun shown(figure: DiveFigure) = EntryFigureField(texts.getValue(figure), read.getValue(figure).problem)
        val rows = DiveCorrections.rows(now)
        return DiveField(
            waterTemp = shown(DiveFigure.WaterTemp),
            visibility = shown(DiveFigure.Visibility),
            diveNumber = shown(DiveFigure.DiveNumber),
            waters =
                listOf(null, WaterType.SALT, WaterType.FRESH, stored.dive.waterType)
                    .distinct()
                    .map { WaterChoice(it, selected = it == water) }
                    .toImmutableList(),
            tanks = rows.mapIndexed { index, row -> row.shown(index + 1) }.toImmutableList(),
            offersTanks = !stored.isFreedive || rows.isNotEmpty(),
            offersBottomTime = false,
            maxDepthCentimeters = now.maxDepth,
            waterTempTenths = now.minTemperature,
            // Only one the app worked out: the computer's own is on the page.
            airUse = now.rmv?.takeIf { now.isTyped(TypedDiveFigure.RMV) },
            sheet = draft?.sheet?.sheet(),
            units = units,
            recording =
                RecordedDiveFields(
                    offersWaterTemp = TypedDiveFigure.MIN_TEMPERATURE in stored.offered,
                    offersWater = TypedDiveFigure.WATER_TYPE in stored.offered,
                    diveNumber = replaced(DiveFigure.DiveNumber, read),
                    visibility = replaced(DiveFigure.Visibility, read),
                    keepsDepth = stored.hasDepth,
                ),
        ) {
            onEvent(it)
        }
    }

    /** What the computer recorded of [figure] while the field says something else; null while it doesn't, or when it recorded none. */
    private fun replaced(figure: DiveFigure, read: Map<DiveFigure, Typed>): Long? =
        valueOf(figure, computer)?.takeIf { it != read.getValue(figure).value }

    private fun onEvent(event: DiveEvent) {
        when (event) {
            is DiveEvent.WaterPicked -> water = event.token
            is DiveEvent.RestoreFigure -> texts[event.figure]?.setTextAndPlaceCursorAtEnd(textOf(event.figure, computer))
            DiveEvent.AddTank -> if (rows().size < ActivityDive.MAX_TANKS) draft = OpenTank(null, TankDraft(null, null, units))
            is DiveEvent.OpenTank -> rows().getOrNull(event.index)?.let { draft = OpenTank(event.index, draftOf(event.index, it)) }
            is DiveEvent.RemoveTank -> remove(event.index)
            DiveEvent.Confirm -> confirm()
            DiveEvent.Cancel -> draft = null
            DiveEvent.Remove -> {
                draft?.index?.let(::remove)
                draft = null
            }
            else -> draft?.sheet?.onEvent(event)
        }
    }

    private fun draftOf(index: Int, row: DiveTankRow): TankDraft {
        // A gas with no tank yet, or a tank that doesn't say it holds the only one, opens on that gas.
        val tank = row.tank ?: ActivityDiveTank()
        val shown = if (tank.gas == null) tank.copy(gas = row.gas) else tank
        return TankDraft(index, shown, units, recorded = row.takeUnless { it.isAdded })
    }

    private fun confirm() {
        val open = draft ?: return
        val tank = open.sheet.applied() ?: return
        val rows = rows()
        val row = open.index?.let(rows::getOrNull)
        val place = row?.let { it.placeAt(open.index) }
        val added = rows.filter { it.isAdded }.mapNotNull { it.tank }
        tanks =
            when {
                row == null -> tanks.copy(added = added + tank)
                place != null -> tanks.with(place, editOf(row, tank))
                else -> {
                    val of = open.index - (rows.size - added.size)
                    tanks.copy(added = added.mapIndexed { index, old -> if (index == of) tank else old })
                }
            }
        draft = null
    }

    /** Takes the added tank at [index] of the list off the dive; one the computer recorded stays. */
    private fun remove(index: Int) {
        val rows = rows()
        if (rows.getOrNull(index)?.isAdded != true) return
        tanks = tanks.copy(added = rows.filterIndexed { at, row -> at != index && row.isAdded }.mapNotNull { it.tank })
    }

    private fun read(figure: DiveFigure): Typed {
        val text = texts.getValue(figure)
        val saved = valueOf(figure, stored.dive)
        val recorded = valueOf(figure, computer)
        // The computer's own value typed again is that value, whatever the text rounds off.
        if (recorded != null && text.typed != textOf(figure, stored.dive) && text.typed == textOf(figure, computer))
            return Typed(recorded, changed = true)
        return text.read(saved, textOf(figure, stored.dive), figure.limits, DiveTexts.wrong(figure, units)) { parsed(figure, it, units) }
    }

    private fun textOf(figure: DiveFigure, dive: ActivityDive): String =
        valueOf(figure, dive)?.let { shownText(figure, it, units) }.orEmpty()

    /** A tank's sheet, and the [index] in the list of the one it is of; null for a new one's. */
    private class OpenTank(val index: Int?, val sheet: TankDraft)

    private companion object {
        val FIGURES = listOf(DiveFigure.WaterTemp, DiveFigure.Visibility, DiveFigure.DiveNumber)
    }
}

/** [figure] of [dive]; some computers write a visibility or a dive number they don't have as 0. */
private fun valueOf(figure: DiveFigure, dive: ActivityDive): Long? =
    when (figure) {
        DiveFigure.WaterTemp -> dive.minTemperature
        DiveFigure.Visibility -> dive.visibility?.takeIf { it > 0 }
        DiveFigure.DiveNumber -> dive.diveNumber?.toLong()?.takeIf { it > 0 }
        else -> null
    }

/** Where an edit of this row, the [index]th of the list, goes; null for an added tank's. The recorded ones come first. */
private fun DiveTankRow.placeAt(index: Int): TankPlace? =
    when {
        recorded != null -> TankPlace(tank = index)
        gas != null -> TankPlace(gas = gas)
        else -> null
    }

/** What [tank], as its sheet has it, changes of [row]. */
private fun editOf(row: DiveTankRow, tank: ActivityDiveTank): TankEdit {
    val was = row.tank
    val gas = tank.gas
    val wasGas = was?.gas ?: row.gas
    val same = gas?.oxygen == wasGas?.oxygen && gas?.helium == wasGas?.helium
    fun edit(now: Long?, before: Long?) = FigureEdit(now).takeIf { now != before }
    return TankEdit(
        gas = GasEdit(gas).takeUnless { same },
        volume = edit(tank.volume, was?.volume),
        startPressure = edit(tank.startPressure, was?.startPressure),
        endPressure = edit(tank.endPressure, was?.endPressure),
    )
}

/** This row as the strip lists it, the [number]th from 1. */
private fun DiveTankRow.shown(number: Int): TankRow {
    val shown = tank ?: ActivityDiveTank()
    return TankRow(
        if (shown.gas == null) shown.copy(gas = gas) else shown,
        number,
        canRemove = isAdded,
        // With another mix picked too: it still has no size and no pressures.
        isGasAlone = gas != null && listOfNotNull(shown.volume, shown.startPressure, shown.endPressure).isEmpty(),
        pressuresRecorded = recorded?.startPressure != null && recorded?.endPressure != null,
    )
}

/**
 * The Dive strip of the recorded dive [key], [stored] so, or null when it has none to correct. Other figures stored under the same [key]
 * start it again.
 */
@Composable
fun rememberRecordedDiveEditor(key: Any?, stored: StoredRecordedDive?, units: UnitSystem): RecordedDiveEditor {
    if (stored == null) return RecordedDiveEditor(null)
    return rememberRetained(key, stored, units) { RecordedDiveEdits(stored, units) }.editor()
}
