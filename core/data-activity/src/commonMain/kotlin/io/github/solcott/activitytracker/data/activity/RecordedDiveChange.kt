@file:Suppress("TooManyFunctions") // One per kind of figure a correction lays on a recorded dive.

package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveGas
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveRecorded
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTankRecorded
import io.github.solcott.activitytracker.lexicon.app.TypedDiveFigure
import io.github.solcott.activitytracker.lexicon.app.TypedTankFigure
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** A tank's gas as an edit leaves it, or null for the one recorded. */
@Serializable data class GasEdit(val value: ActivityDiveGas? = null)

/**
 * What an edit changed of one tank of a recorded dive, each figure null when it didn't: a value of null takes off what was typed, and
 * brings back what it replaced.
 */
@Serializable
data class TankEdit(
    val gas: GasEdit? = null,
    val volume: FigureEdit? = null,
    val startPressure: FigureEdit? = null,
    val endPressure: FigureEdit? = null,
) {
    fun then(later: TankEdit): TankEdit =
        TankEdit(
            gas = later.gas ?: gas,
            volume = later.volume ?: volume,
            startPressure = later.startPressure ?: startPressure,
            endPressure = later.endPressure ?: endPressure,
        )
}

/** Which of a recorded dive's tanks an edit is of: the recorded one at [tank], from 0, or the row of a recorded [gas] with no tank. */
@Serializable data class TankPlace(val tank: Int? = null, val gas: ActivityDiveGas? = null)

@Serializable data class PlacedTankEdit(val place: TankPlace, val edit: TankEdit)

/**
 * What an edit changed of a recorded dive's tanks (feed/dive-editor): [edits] of those recorded, and the whole list of those the athlete
 * [added] when it changed. The [tanks] and [gases] recorded are those it was made from: when a computer's are no longer these as the change
 * is sent, it's left out, since a place may be another tank now.
 */
@Serializable
data class RecordedTanksChange(
    val tanks: List<ActivityDiveTank>,
    val gases: List<ActivityDiveGas>,
    val edits: List<PlacedTankEdit> = emptyList(),
    val added: List<ActivityDiveTank>? = null,
) {
    val isEmpty: Boolean
        get() = edits.isEmpty() && added == null

    fun then(later: RecordedTanksChange): RecordedTanksChange {
        if (later.tanks != tanks || later.gases != gases) return later
        val places = (edits + later.edits).map { it.place }.distinct()
        return copy(edits = places.map { PlacedTankEdit(it, merged(it, later)) }, added = later.added ?: added)
    }

    /** This change with [edit] made to the tank at [place] after it. */
    fun with(place: TankPlace, edit: TankEdit): RecordedTanksChange = then(copy(edits = listOf(PlacedTankEdit(place, edit)), added = null))

    internal fun at(place: TankPlace): TankEdit? = edits.firstOrNull { it.place == place }?.edit

    private fun merged(place: TankPlace, later: RecordedTanksChange): TankEdit =
        listOfNotNull(at(place), later.at(place)).reduce(TankEdit::then)

    companion object {
        /** No change yet to the tanks of [dive]. */
        fun of(dive: ActivityDive?): RecordedTanksChange {
            val computer = dive?.asRecorded()
            return RecordedTanksChange(computer?.tanks.orEmpty(), computer?.gases.orEmpty())
        }
    }
}

/**
 * A recorded dive with an edit laid over it, and whether its tanks were left as they were ([tanksKept]) because others are recorded now.
 */
class CorrectedDive(val dive: ActivityDive?, val tanksKept: Boolean = false)

/**
 * This dive, as its computer recorded it and its athlete corrected it before, with [change] laid over it on a dive [seconds] long: only the
 * figures [offered] ([DiveCorrections]), so what the computer measured stays. A value typed over a recorded one keeps that in `recorded`;
 * typing the recorded one again, or clearing the typed one, brings it back.
 */
fun ActivityDive?.corrected(change: DiveChange, offered: Set<String>, seconds: Long): CorrectedDive {
    val stored = this ?: ActivityDive()
    val computer = stored.asRecorded()
    val tanksChange = change.recordedTanks
    val kept = tanksChange != null && RecordedTanksChange.of(stored).let { it.tanks != tanksChange.tanks || it.gases != tanksChange.gases }
    fun <T : Any> now(figure: String, edited: Boolean, typed: T?, value: T?): T? =
        if (edited && figure in offered) typed else value.takeIf { stored.isTyped(figure) }

    val figures =
        DiveFigures(
            visibility = now(TypedDiveFigure.VISIBILITY, change.visibility != null, change.visibility?.value, stored.visibility),
            diveNumber = now(TypedDiveFigure.DIVE_NUMBER, change.diveNumber != null, change.diveNumber?.value?.toInt(), stored.diveNumber),
            minTemperature =
                now(TypedDiveFigure.MIN_TEMPERATURE, change.minTemperature != null, change.minTemperature?.value, stored.minTemperature),
            waterType = now(TypedDiveFigure.WATER_TYPE, change.waterType != null, change.waterType?.value, stored.waterType),
        )
    val tanks = if (tanksChange == null || kept) stored.tanks else stored.tanksWith(tanksChange)
    val dive = figures.over(computer, stored).withTanks(tanks, computer, seconds)
    return CorrectedDive(dive.takeIf { it != ActivityDive() }, tanksKept = kept)
}

/** What is typed of a dive's own figures; null for one that isn't. */
private class DiveFigures(val visibility: Long?, val diveNumber: Int?, val minTemperature: Long?, val waterType: String?) {
    fun over(computer: ActivityDive, stored: ActivityDive): ActivityDive {
        val number = diveNumber?.takeIf { it != computer.diveNumber }
        val sight = visibility?.takeIf { it != computer.visibility }
        val marks =
            listOfNotNull(
                TypedDiveFigure.DIVE_NUMBER.takeIf { number != null },
                TypedDiveFigure.VISIBILITY.takeIf { sight != null },
                TypedDiveFigure.MIN_TEMPERATURE.takeIf { minTemperature != null },
                TypedDiveFigure.WATER_TYPE.takeIf { waterType != null },
            )
        // Names this version doesn't know are another's to keep.
        val unknown = stored.typedFigures.orEmpty().filter { it !in TypedDiveFigure.all }
        return computer.copy(
            diveNumber = number ?: computer.diveNumber,
            visibility = sight ?: computer.visibility,
            minTemperature = minTemperature ?: computer.minTemperature,
            waterType = waterType ?: computer.waterType,
            typedFigures = marks + unknown,
            recorded =
                ActivityDiveRecorded(
                    diveNumber = computer.diveNumber.takeIf { number != null },
                    visibility = computer.visibility.takeIf { sight != null },
                    // What this version doesn't know is another's to keep, here and on each tank.
                    unknownFields = stored.recorded?.unknownFields ?: JsonObject(emptyMap()),
                ),
        )
    }
}

/** This dive with [tanks], and the gases and air use they leave it, marked where those aren't the [computer]'s. */
private fun ActivityDive.withTanks(tanks: List<ActivityDiveTank>?, computer: ActivityDive, seconds: Long): ActivityDive {
    // Marked for now, so the rows below read the gases as recorded.
    val laid = copy(tanks = tanks, gases = computer.gases)
    val rows = DiveCorrections.rows(laid)
    val gases = DiveCorrections.gases(computer, rows)
    val rmv = airUse(computer, rows, seconds)
    val gasesTyped = gases != computer.gases
    val rmvTyped = rmv != computer.rmv
    val marks = typedFigures.orEmpty() + listOfNotNull(TypedDiveFigure.GASES.takeIf { gasesTyped }, TypedDiveFigure.RMV.takeIf { rmvTyped })
    val kept =
        (recorded ?: ActivityDiveRecorded()).copy(
            gases = computer.gases.takeIf { gasesTyped },
            rmv = computer.rmv.takeIf { rmvTyped },
        )
    return laid.copy(
        gases = gases,
        rmv = rmv,
        typedFigures = marks.sortedBy { TypedDiveFigure.all.indexOf(it) }.ifEmpty { null },
        recorded = kept.takeIf { it != ActivityDiveRecorded() },
    )
}

/**
 * The air use of a dive whose [computer] recorded its own and whose tanks are now [rows]: the computer's while none of its tanks' sizes was
 * corrected, since it measured the breathing. Else worked out as a typed dive's is, a gas with no tank counting as one that isn't complete;
 * null when it can't be, and on a closed circuit, where the tanks aren't what was breathed.
 */
private fun airUse(computer: ActivityDive, rows: List<DiveTankRow>, seconds: Long): Long? {
    val resized = rows.any { row -> row.recordedVolume != null && row.tank?.volume != row.recordedVolume }
    val typed = rows.any { it.tank?.typedFigures != null }
    return when {
        !typed || (computer.rmv != null && !resized) -> computer.rmv
        computer.closedCircuit == true -> null
        else -> DiveTanks.airUse(rows.map { it.tank ?: ActivityDiveTank() }, computer.avgDepth, seconds)
    }
}

/** This dive's tanks with [change] made to them: those recorded, those given to a recorded gas, then those added, at most the limit. */
private fun ActivityDive.tanksWith(change: RecordedTanksChange): List<ActivityDiveTank>? {
    val rows = DiveCorrections.rows(this)
    var tank = 0
    val recorded =
        rows.filter { it.recorded != null }.map { row -> change.at(TankPlace(tank = tank++))?.let(row::edited) ?: requireNotNull(row.tank) }
    val gases = change.gases.distinctBy { it.mix }
    val given = gases.mapNotNull { gas ->
        val row = rows.firstOrNull { it.recorded == null && it.gas?.mix == gas.mix } ?: DiveTankRow(null, null, gas)
        val edit = change.at(TankPlace(gas = gas))
        // Null once an edit leaves nothing typed: the gas is as recorded again.
        if (edit == null) row.tank else row.given(edit)
    }
    val added = change.added?.map { it.copy(recorded = null, typedFigures = listOf(TypedTankFigure.TANK)) }
    val all = recorded + given + (added ?: rows.filter { it.isAdded }.mapNotNull { it.tank })
    return all.take(ActivityDive.MAX_TANKS).ifEmpty { null }
}

/** This recorded tank with [edit] laid over it. */
private fun DiveTankRow.edited(edit: TankEdit): ActivityDiveTank {
    val now = requireNotNull(tank)
    val computer = requireNotNull(recorded)
    fun typed(figure: String, typed: FigureEdit?, stored: Long?, recorded: Long?): Long? =
        (if (typed != null) typed.value else stored.takeIf { now.isTyped(figure) })?.takeIf { it != recorded }
    val volume = typed(TypedTankFigure.VOLUME, edit.volume, now.volume, computer.volume)
    val mix = (if (edit.gas != null) edit.gas.value else now.gas.takeIf { now.isTyped(TypedTankFigure.GAS) })?.takeIf { it.mix != gas?.mix }
    val start = typed(TypedTankFigure.START_PRESSURE, edit.startPressure, now.startPressure, null).takeIf { computer.startPressure == null }
    val end = typed(TypedTankFigure.END_PRESSURE, edit.endPressure, now.endPressure, null).takeIf { computer.endPressure == null }
    val marks =
        listOfNotNull(
            TypedTankFigure.GAS.takeIf { mix != null },
            TypedTankFigure.VOLUME.takeIf { volume != null },
            TypedTankFigure.START_PRESSURE.takeIf { start != null },
            TypedTankFigure.END_PRESSURE.takeIf { end != null },
        ) + now.typedFigures.orEmpty().filter { it !in TypedTankFigure.all }
    // The gas used was measured with the size the computer was given.
    val used = computer.volumeUsed.takeIf { volume != null && recordedVolume != null }
    val kept =
        ActivityDiveTankRecorded(
            volume = computer.volume.takeIf { volume != null },
            volumeUsed = used,
            gas = computer.gas.takeIf { mix != null },
            unknownFields = now.recorded?.unknownFields ?: JsonObject(emptyMap()),
        )
    return computer.copy(
        gas = mix ?: computer.gas,
        volume = volume ?: computer.volume,
        volumeUsed = if (used == null) computer.volumeUsed else null,
        startPressure = start ?: computer.startPressure,
        endPressure = end ?: computer.endPressure,
        typedFigures = marks.ifEmpty { null },
        recorded = kept.takeIf { it != ActivityDiveTankRecorded() },
    )
}

/** The tank [edit] gives this row's recorded gas, or null once nothing is entered and the gas is the recorded one. */
private fun DiveTankRow.given(edit: TankEdit): ActivityDiveTank? {
    val recordedGas = requireNotNull(gas)
    val now = tank ?: ActivityDiveTank(gas = recordedGas)
    val next =
        now.copy(
            gas = if (edit.gas == null) now.gas else edit.gas.value ?: recordedGas,
            volume = edit.volume.over(now.volume),
            startPressure = edit.startPressure.over(now.startPressure),
            endPressure = edit.endPressure.over(now.endPressure),
            typedFigures = listOf(TypedTankFigure.TANK) + now.typedFigures.orEmpty().filter { it !in TypedTankFigure.all },
            recorded = (now.recorded ?: ActivityDiveTankRecorded()).copy(gas = recordedGas),
        )
    val entered = listOf(next.volume, next.startPressure, next.endPressure).any { it != null }
    return next.takeIf { entered || it.gas?.mix != recordedGas.mix }
}
