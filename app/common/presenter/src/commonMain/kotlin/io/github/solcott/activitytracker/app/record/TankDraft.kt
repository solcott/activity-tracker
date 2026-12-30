package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.activity.CommonTank
import io.github.solcott.activitytracker.data.units.DiveConversions
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.formatDecimal
import io.github.solcott.activitytracker.data.units.parseDecimal
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveGas
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.math.roundToLong
import kotlinx.collections.immutable.toImmutableList

/**
 * One tank's sheet while it's open, over the [original] at [place] in the dive's tanks (null for one being added, which starts on air with
 * no size). What isn't changed keeps its exact stored value. Nothing reaches the strip until [applied].
 */
@Stable
internal class TankDraft(val place: Int?, private val original: ActivityDiveTank?, private val units: UnitSystem) {
    private val storedGas: TankGas? = if (original == null) TankGas.Air else original.gas?.let(::choiceOf)
    private val storedSize: String = original?.volume?.let { CommonTank.of(it)?.name ?: TankSizeChoice.STORED } ?: TankSizeChoice.UNKNOWN

    private var gas by mutableStateOf(storedGas)
    private var size by mutableStateOf(storedSize)

    private val mix = original?.gas?.takeIf { storedGas == TankGas.Other }
    private val oxygen: TextFieldState = textFieldStateOf(mix?.oxygen?.toString().orEmpty())
    private val helium: TextFieldState = textFieldStateOf(mix?.helium?.toString().orEmpty())
    private val liters: TextFieldState = textFieldStateOf("")
    private val cubicFeet: TextFieldState = textFieldStateOf("")
    private val rated: TextFieldState = textFieldStateOf("")
    private val startText = pressureText(original?.startPressure)
    private val endText = pressureText(original?.endPressure)
    private val start: TextFieldState = textFieldStateOf(startText)
    private val end: TextFieldState = textFieldStateOf(endText)

    fun pick(gas: TankGas) {
        this.gas = gas
    }

    /** Picks a size by its [TankSizeChoice.id]; one the sheet doesn't offer changes nothing. */
    fun pick(size: String) {
        if (sizes().any { it.id == size }) this.size = size
    }

    /** The tank as the sheet has it; null while a field can't be read or a choice still needs its number. */
    fun applied(): ActivityDiveTank? {
        val read = read()
        if (!read.complete) return null
        val tank = original ?: ActivityDiveTank()
        val typed =
            tank.copy(
                gas = if (gas == storedGas && original != null && gas != TankGas.Other) original.gas else read.gas,
                volume = read.volume,
                startPressure = read.start.value,
                endPressure = read.end.value,
            )
        // The gas a transmitter counted is of the tank as it was.
        val same = typed.volume == tank.volume && typed.startPressure == tank.startPressure && typed.endPressure == tank.endPressure
        return if (same) typed else typed.copy(volumeUsed = null)
    }

    /** What the sheet shows; reading it follows every field as it's typed in. */
    fun sheet(): TankSheet {
        val read = read()
        return TankSheet(
            gases = TankGas.entries.map { TankGasChoice(it, selected = it == gas) }.toImmutableList(),
            sizes = sizes().toImmutableList(),
            oxygen = EntryFigureField(oxygen, read.oxygen.problem),
            helium = EntryFigureField(helium, read.helium.problem),
            liters = EntryFigureField(liters, read.liters.problem),
            cubicFeet = EntryFigureField(cubicFeet, read.cubicFeet.problem),
            ratedPressure = EntryFigureField(rated, read.rated.problem),
            start = EntryFigureField(start, read.start.problem),
            end = EntryFigureField(end, read.end.problem),
            units = units,
            isNew = place == null,
            canConfirm = read.complete,
        )
    }

    private fun sizes(): List<TankSizeChoice> {
        // Not read inside the list being built, whose own size would answer.
        val picked = size
        return buildList {
            add(TankSizeChoice(TankSizeChoice.UNKNOWN, selected = picked == TankSizeChoice.UNKNOWN))
            CommonTank.entries.forEach { add(TankSizeChoice(it.name, selected = picked == it.name, common = it)) }
            if (storedSize == TankSizeChoice.STORED) {
                add(TankSizeChoice(TankSizeChoice.STORED, selected = picked == TankSizeChoice.STORED, milliliters = original?.volume))
            }
            add(TankSizeChoice(TankSizeChoice.OTHER, selected = picked == TankSizeChoice.OTHER))
        }
    }

    private fun read(): ReadTank {
        val oxygen = oxygen.read(null, "", 1L..PERCENT, DiveTexts.wrongOxygen, ::wholeOrNull)
        val helium = helium.read(null, "", 0L until PERCENT, DiveTexts.wrongHelium, ::wholeOrNull)
        val over = (oxygen.value ?: 0) + (helium.value ?: 0) > PERCENT
        val cubicFeet = cubicFeet.read(null, "", 1..MOST, DiveTexts.wrongCubicFeet, ::thousandths)
        val rated = rated.read(null, "", 1..MOST, DiveTexts.wrongRatedPressure, ::thousandths)
        val worked =
            if (cubicFeet.value == null || rated.value == null) null
            else (DiveConversions.waterVolume(cubicFeet.value / THOUSAND, rated.value / THOUSAND) * THOUSAND).roundToLong()
        val fits = worked == null || worked in SIZES
        val start = pressure(start, original?.startPressure, startText, 1..TankSheet.MAX_PRESSURE, DiveTexts.wrongStart(units))
        val end = pressure(end, original?.endPressure, endText, 0..TankSheet.MAX_PRESSURE, DiveTexts.wrongEnd(units))
        val above = end.passes(start)
        return ReadTank(
            oxygen,
            if (over) helium.copy(problem = DiveTexts.tooMuchGas) else helium,
            liters.read(null, "", SIZES, DiveTexts.wrongLiters, ::thousandths),
            cubicFeet,
            if (fits) rated else rated.copy(problem = DiveTexts.wrongRatedSize),
            worked,
            start,
            if (above) end.copy(problem = DiveTexts.endAboveStart) else end,
        )
    }

    private fun pressure(field: TextFieldState, saved: Long?, savedText: String, limits: LongRange, wrong: AppText): Typed =
        field.read(saved, savedText, limits, wrong) { text ->
            parseDecimal(text)?.takeIf { it >= 0 }?.let { (DiveConversions.fromPressureUnit(it, units) * THOUSAND).roundToLong() }
        }

    /** Whole bar or psi. */
    private fun pressureText(millibar: Long?): String =
        millibar?.let { formatDecimal(DiveConversions.toPressureUnit(it / THOUSAND, units), decimals = 0, grouping = null) }.orEmpty()

    /** The sheet's fields as read, and what the choices above them make of those. */
    @Suppress("LongParameterList") // One per field.
    private inner class ReadTank(
        val oxygen: Typed,
        val helium: Typed,
        val liters: Typed,
        val cubicFeet: Typed,
        val rated: Typed,
        private val worked: Long?,
        val start: Typed,
        val end: Typed,
    ) {
        val gas: ActivityDiveGas?
            get() =
                when (this@TankDraft.gas) {
                    TankGas.Air -> ActivityDiveGas(AIR, helium = 0)
                    TankGas.EAN32 -> ActivityDiveGas(EAN32, helium = 0)
                    TankGas.EAN36 -> ActivityDiveGas(EAN36, helium = 0)
                    TankGas.Other -> oxygen.value?.let { ActivityDiveGas(it.toInt(), helium = helium.value?.toInt() ?: 0) }
                    null -> null
                }

        val volume: Long?
            get() =
                when (size) {
                    TankSizeChoice.UNKNOWN -> null
                    TankSizeChoice.STORED -> original?.volume
                    TankSizeChoice.OTHER -> if (units == UnitSystem.Imperial) worked else liters.value
                    else -> CommonTank.valueOf(size).milliliters
                }

        val complete: Boolean
            get() {
                val typedGas = this@TankDraft.gas != TankGas.Other || (gas != null && oxygen.problem == null && helium.problem == null)
                val typedSize =
                    size != TankSizeChoice.OTHER || (volume != null && listOf(liters, cubicFeet, rated).none { it.problem != null })
                return typedGas && typedSize && start.problem == null && end.problem == null
            }
    }

    private companion object {
        const val PERCENT = 100L
        const val THOUSAND = 1000.0
        const val AIR = 21
        const val EAN32 = 32
        const val EAN36 = 36

        /** More than any cubic feet or psi worth reading, in thousandths. */
        const val MOST = 100_000_000L
        val SIZES = TankSheet.MIN_MILLILITERS..TankSheet.MAX_MILLILITERS

        fun thousandths(text: String): Long? =
            parseDecimal(text)?.takeIf { it in 0.0..MOST / THOUSAND }?.let { (it * THOUSAND).roundToLong() }

        fun choiceOf(gas: ActivityDiveGas): TankGas =
            when {
                gas.helium != 0 -> TankGas.Other
                gas.oxygen == AIR -> TankGas.Air
                gas.oxygen == EAN32 -> TankGas.EAN32
                gas.oxygen == EAN36 -> TankGas.EAN36
                else -> TankGas.Other
            }
    }
}
