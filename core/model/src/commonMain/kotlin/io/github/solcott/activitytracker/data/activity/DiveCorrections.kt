@file:Suppress("TooManyFunctions") // One per question the form, the move, the page and the exporters ask of a corrected dive.

package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveGas
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.GasSwitch
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TypedDiveFigure
import io.github.solcott.activitytracker.lexicon.app.TypedTankFigure

/**
 * Which figures of a recorded dive its athlete can fill in or correct (feed/dive-editor), and what is recorded under those they did. The
 * edit form asks before it offers one, and the queued change asks again as it's sent, so nothing a dive computer measured is ever lost.
 */
object DiveCorrections {
    /**
     * The [TypedDiveFigure]s of [record], a recording, that can be typed. Visibility and the dive number always can, since no computer
     * measures the one and the other is its own count; the water's temperature and type only where the computer recorded none ([streams]
     * may chart the temperature). None on a combined activity, whose members are corrected instead, nor on anything but a dive.
     */
    fun offered(record: ActivityRecord, streams: ActivityStreamData?): Set<String> {
        if (!isRecordedDive(record)) return emptySet()
        val computer = record.dive?.asRecorded()
        val temperature = computer?.minTemperature ?: record.avgTemperature
        val charted = streams?.temperature.orEmpty().any { it != null }
        return setOfNotNull(
            TypedDiveFigure.VISIBILITY,
            TypedDiveFigure.DIVE_NUMBER,
            TypedDiveFigure.MIN_TEMPERATURE.takeIf { temperature == null && !charted },
            TypedDiveFigure.WATER_TYPE.takeIf { computer?.waterType == null },
        )
    }

    /** Whether [record], a recording, is a dive whose own form corrects it. */
    fun isRecordedDive(record: ActivityRecord): Boolean = record.combined == null && (record.dive != null || record.sport == Sport.DIVE)

    /**
     * The tanks of [dive] as its form lists them: those its computer recorded, a row for each recorded gas none of them holds, whether or
     * not it was given a tank, then those its athlete added.
     */
    fun rows(dive: ActivityDive?): List<DiveTankRow> {
        if (dive == null) return emptyList()
        val computer = dive.asRecorded()
        val recorded = computer.tanks.orEmpty()
        val (typed, own) = dive.tanks.orEmpty().partition { it.isTyped(TypedTankFigure.TANK) }
        val gases = computer.gases.orEmpty().distinctBy(ActivityDiveGas::mix)
        // A dive on one gas was on it from every tank, though a transmitter doesn't say which gas its tank holds.
        val only = gases.singleOrNull()?.takeIf { recorded.none { tank -> tank.gas != null } }
        val held = own.zip(recorded) { now, tank -> DiveTankRow(now, tank, tank.gas ?: only) }
        val known = held.mapNotNullTo(mutableSetOf()) { (it.gas ?: it.tank?.gas)?.mix }
        val given = typed.filter { it.recorded?.gas != null }.associateBy { it.recorded?.gas?.mix }
        val rows = gases.mapNotNull { gas ->
            given[gas.mix].let { tank -> DiveTankRow(tank, null, gas).takeIf { tank != null || gas.mix !in known } }
        }
        val placed = rows.mapNotNull { it.tank }
        return held + rows + typed.filter { tank -> placed.none { it === tank } }.map { DiveTankRow(it, null, null) }
    }

    /** The recorded gases of [dive] its athlete corrected, each with what it was corrected to, in the tanks' order. */
    fun correctedGases(dive: ActivityDive?): List<GasCorrection> =
        rows(dive)
            .mapNotNull { row -> row.tank?.gas?.let { now -> row.gas?.takeIf { it.mix != now.mix }?.let { GasCorrection(it, now) } } }
            .distinctBy { it.from.mix to it.to.mix }

    /**
     * What a switch to [gas], as the computer recorded it, was a switch to (feed/dive-data): the corrected gas when every tank of that gas
     * was corrected to the same mix, else [gas], since nothing says which tank was meant.
     */
    fun switchedTo(gas: ActivityDiveGas, dive: ActivityDive?): ActivityDiveGas {
        val now = rows(dive).filter { it.gas?.mix == gas.mix }.map { it.tank?.gas ?: gas }
        return now.firstOrNull()?.takeIf { first -> now.all { it.mix == first.mix } } ?: gas
    }

    /** The recorded [switches] of [dive], each to the gas it was a switch to ([switchedTo]). */
    fun switched(switches: List<GasSwitch>, dive: ActivityDive?): List<GasSwitch> =
        if (correctedGases(dive).isEmpty()) switches
        else
            switches.map { switch ->
                val gas = switchedTo(ActivityDiveGas(oxygen = switch.oxygen, helium = switch.helium), dive)
                switch.copy(oxygen = gas.oxygen, helium = gas.helium)
            }

    /** The gases of a dive whose computer recorded [recorded] and whose tanks are now [rows]; null for none. */
    fun gases(recorded: ActivityDive, rows: List<DiveTankRow>): List<ActivityDiveGas>? {
        val listed = recorded.gases ?: recorded.tanks.orEmpty().mapNotNull { it.gas }
        val replaced = listed.flatMap { gas ->
            rows.filter { it.gas?.mix == gas.mix && it.tank != null }.map { it.tank?.gas ?: gas }.ifEmpty { listOf(gas) }
        }
        val added = rows.filter { it.gas == null }.mapNotNull { it.tank?.gas }
        val now = (replaced + added).distinctBy { it.mix }.take(ActivityDive.MAX_GASES)
        return if (now.map { it.mix } == listed.map { it.mix }.distinct()) recorded.gases else now.ifEmpty { null }
    }
}

/**
 * A row of a recorded dive's tanks (feed/dive-editor): the [tank] as it is now, null for a gas with nothing entered yet; what the computer
 * [recorded] of it, null when it recorded no tank; and the recorded [gas] it holds, null when that isn't known. One with neither is a tank
 * the athlete added.
 */
data class DiveTankRow(val tank: ActivityDiveTank?, val recorded: ActivityDiveTank?, val gas: ActivityDiveGas?) {
    /** The athlete added it, so they can take it off again. */
    val isAdded: Boolean
        get() = recorded == null && gas == null

    /** The size the computer recorded; null for none, which some write as 0. */
    val recordedVolume: Long?
        get() = recorded?.volume?.takeIf { it > 0 }
}

/** Whether its athlete typed anything into this recorded dive or its tanks. */
val ActivityDive.isEdited: Boolean
    get() = !typedFigures.isNullOrEmpty() || tanks.orEmpty().any { !it.typedFigures.isNullOrEmpty() }

/** A recorded gas and the one its athlete says it was. */
data class GasCorrection(val from: ActivityDiveGas, val to: ActivityDiveGas)

/** What tells one gas from another, in whole percents. */
data class GasPercents(val oxygen: Int, val helium: Int)

val ActivityDiveGas.mix: GasPercents
    get() = GasPercents(oxygen, helium)

/** Whether the athlete typed [figure] (a [TypedDiveFigure] token) into this recorded dive. */
fun ActivityDive.isTyped(figure: String): Boolean = figure in typedFigures.orEmpty()

/** Whether the athlete typed [figure] (a [TypedTankFigure] token) into this tank, or added it all ([TypedTankFigure.TANK]). */
fun ActivityDiveTank.isTyped(figure: String): Boolean = figure in typedFigures.orEmpty()

/** This dive as its computer recorded it: without what its athlete typed, and with what that replaced. */
fun ActivityDive.asRecorded(): ActivityDive {
    fun <T> before(figure: String, now: T?, kept: T?): T? = if (isTyped(figure)) kept else now
    return copy(
        minTemperature = before(TypedDiveFigure.MIN_TEMPERATURE, minTemperature, null),
        waterType = before(TypedDiveFigure.WATER_TYPE, waterType, null),
        visibility = before(TypedDiveFigure.VISIBILITY, visibility, recorded?.visibility),
        diveNumber = before(TypedDiveFigure.DIVE_NUMBER, diveNumber, recorded?.diveNumber),
        gases = before(TypedDiveFigure.GASES, gases, recorded?.gases),
        rmv = before(TypedDiveFigure.RMV, rmv, recorded?.rmv),
        tanks = tanks?.filterNot { it.isTyped(TypedTankFigure.TANK) }?.map { it.asRecorded() }?.ifEmpty { null },
        recorded = null,
        typedFigures = null,
    )
}

private fun ActivityDiveTank.asRecorded(): ActivityDiveTank {
    fun <T> before(figure: String, now: T?, kept: T?): T? = if (isTyped(figure)) kept else now
    return copy(
        volume = before(TypedTankFigure.VOLUME, volume, recorded?.volume),
        volumeUsed = recorded?.volumeUsed ?: volumeUsed,
        gas = before(TypedTankFigure.GAS, gas, recorded?.gas),
        startPressure = before(TypedTankFigure.START_PRESSURE, startPressure, null),
        endPressure = before(TypedTankFigure.END_PRESSURE, endPressure, null),
        recorded = null,
        typedFigures = null,
    )
}
