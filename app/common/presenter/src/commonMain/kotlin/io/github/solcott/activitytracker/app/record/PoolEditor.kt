package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitFactors.CM_PER_M
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.formatDecimal
import io.github.solcott.activitytracker.data.units.parseDecimal
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import kotlin.math.roundToLong

/** What the Pool strip keeps while its form is open; its choices outlive the process as the form's texts do. */
@Stable
internal class PoolChoices(
    /** The pool picked, by its [PoolKind]'s name; null while it's only suggested, or none. */
    val picked: MutableState<String?>,
    /** Another pool's length is typed in yards. */
    val inYards: MutableState<Boolean>,
    /** The suggestion lengths were entered on, which another venue no longer changes. */
    val held: MutableState<PoolSuggestion?>,
) {
    companion object {
        /** Choices kept no longer than what holds them. */
        fun unsaved() = PoolChoices(mutableStateOf(null), mutableStateOf(false), mutableStateOf(null))
    }
}

/**
 * A typed swim's pool and lengths as a form edits them (record/manual-entry), beside the rest of its entry in [EntryEditor], which seeds it
 * and takes the distance they give. A pool the athlete didn't pick is a suggestion ([suggest]), saved only once there are lengths in it; a
 * figure they didn't change keeps the exact value stored.
 */
@Stable
@Suppress("TooManyFunctions") // One per rule, over the same fields.
internal class PoolEditor(private val lengths: TextFieldState, private val other: TextFieldState, choices: PoolChoices) {
    private var stored by mutableStateOf<ActivityRecord?>(null)
    private var picked by choices.picked
    private var inYards by choices.inYards
    private var held by choices.held
    private var suggested by mutableStateOf<PoolSuggestion?>(null)

    // The pool last put in the fields, which is that one, to the centimeter and whatever its limits, until it's typed over.
    private var shown by mutableStateOf<Int?>(null)

    /** Whether the strip shows for an entry of [type]: a pool swim, or one whose record holds a pool or lengths. */
    fun offered(type: ActivityType): Boolean = PoolField.isPoolSwim(type) || stored?.poolLength != null || (stored?.lengthCount ?: 0) > 0

    /** Takes [record] as what's saved, and with [fill] shows it in place of what was typed. */
    fun seed(record: ActivityRecord, fill: Boolean) {
        stored = record
        if (!fill) return
        show(record.poolLength)
        lengths.setTextAndPlaceCursorAtEnd(storedLengths)
    }

    /** Picks a pool of [centimeters], or none. */
    fun show(centimeters: Int?) {
        val kind = centimeters?.let(PoolKind::of)
        shown = centimeters
        picked = kind?.name
        held = null
        showOther(centimeters.takeIf { kind == PoolKind.Other })
    }

    /** What [suggest] follows: whether there are lengths, and whether the pool was chosen by typing over a suggested one. */
    val followed: Any
        get() = usesLengths to typedOver

    /**
     * Starts the strip from [next], until a pool is picked. The suggestion lengths are entered on stays as long as they do, so a distance
     * on screen never changes by itself.
     */
    fun suggest(next: PoolSuggestion?) {
        if (typedOver) picked = PoolKind.Other.name
        suggested = next
        held = if (picked != null || !usesLengths) null else held ?: next
        if (picked == null) showOther(suggestion?.centimeters?.takeIf { PoolKind.of(it) == PoolKind.Other })
    }

    /** The strip as it stands; [units] are the form's. */
    fun field(units: UnitSystem): PoolField {
        val pool = pool()
        val count = count()
        val kind = chosen ?: suggestion?.let { PoolKind.of(it.centimeters) }
        return PoolField(
            kind = kind,
            other = EntryFigureField(other, pool.problem),
            otherInYards = inYards,
            lengths = EntryFigureField(lengths, count.problem),
            pool = pool.value?.toInt()?.let { if (chosen == PoolKind.Other) PoolSize(it, inYards) else PoolSize.of(it) },
            count = count.value?.toInt(),
            suggested = suggestion,
            needsPool = needsPool(pool, count),
            canClear = chosen != null && lengths.typed.isEmpty(),
            units = units,
        ) {
            onEvent(it, units)
        }
    }

    /** The pool in centimeters, as it would be saved. */
    fun pool(): Typed {
        val saved = stored?.poolLength?.toLong()
        val kind = chosen
        val listed = kind?.centimeters
        return when {
            kind == null -> {
                val used = suggestion?.centimeters?.toLong().takeIf { usesLengths }
                Typed(used, changed = used != saved)
            }
            listed != null -> listed.toLong().let { Typed(it, changed = it != saved) }
            else -> {
                val here = shown?.takeIf { PoolSize.of(it).inYards == inYards }
                val hereText = here?.let { text(it, inYards) }
                // Nothing typed yet, or one stored in the other unit, is no text to compare with.
                if (hereText != null && other.typed == hereText) here.toLong().let { Typed(it, changed = it != saved) }
                else
                    other
                        .read(null, "", PoolField.MIN_POOL..PoolField.MAX_POOL, PoolTexts.wrongOther(inYards)) { parsed(it, inYards) }
                        .let { it.copy(changed = it.problem != null || it.value != saved) }
            }
        }
    }

    /** How many lengths were swum. */
    fun count(): Typed =
        lengths.read(
            stored?.lengthCount?.takeIf { it > 0 }?.toLong(),
            storedLengths,
            1..PoolField.MAX_LENGTHS,
            PoolTexts.wrongLengths,
            ::wholeOrNull,
        )

    /** Whether the pool or the lengths were changed, to something that can be saved or not. */
    val changed: Boolean
        get() = pool().changed || count().changed

    /** The meters the lengths come to in the pool; null without both. */
    fun distance(): Long? {
        val pool = pool().value ?: return null
        return count().value?.let { PoolSize(pool.toInt(), inYards = false).meters(it.toInt()) }
    }

    private fun needsPool(pool: Typed, count: Typed) =
        count.value != null && pool.value == null && pool.problem == null && (pool.changed || count.changed)

    /** The pool the athlete chose, by picking it or by typing over a suggested length; null while it's only suggested. */
    private val chosen: PoolKind?
        get() = picked?.let(PoolKind::valueOf) ?: PoolKind.Other.takeIf { typedOver }

    private val typedOver: Boolean
        get() {
            val shown = suggestion?.centimeters?.takeIf { PoolKind.of(it) == PoolKind.Other } ?: return false
            return other.typed != text(shown, PoolSize.of(shown).inYards) || inYards != PoolSize.of(shown).inYards
        }

    /** The pool the strip starts from; null once one was picked. */
    private val suggestion: PoolSuggestion?
        get() = if (picked != null) null else held ?: suggested

    /** There are lengths, and not just the ones a record was saved with and no pool, which stay as they are. */
    private val usesLengths: Boolean
        get() = lengths.typed.isNotEmpty() && (lengths.typed != storedLengths || stored?.poolLength != null)

    private val storedLengths: String
        get() = stored?.lengthCount?.takeIf { it > 0 }?.toString().orEmpty()

    private fun onEvent(event: PoolEvent, units: UnitSystem) {
        when (event) {
            is PoolEvent.PoolPicked -> {
                if (event.kind == PoolKind.Other && other.typed.isEmpty()) inYards = units == UnitSystem.Imperial
                picked = event.kind.name
            }
            is PoolEvent.OtherInYards -> {
                picked = PoolKind.Other.name
                inYards = event.yards
            }
            PoolEvent.ClearPool -> {
                picked = null
                held = null
                showOther(suggested?.centimeters?.takeIf { PoolKind.of(it) == PoolKind.Other })
            }
        }
    }

    private fun showOther(centimeters: Int?) {
        val yards = centimeters != null && PoolSize.of(centimeters).inYards
        if (centimeters != null) inYards = yards
        val text = centimeters?.let { text(it, yards) }.orEmpty()
        if (other.typed != text) other.setTextAndPlaceCursorAtEnd(text)
    }
}

private fun text(centimeters: Int, inYards: Boolean): String =
    formatDecimal(centimeters / centimetersPer(inYards), DECIMALS, trimZeros = true, grouping = null)

/** [text] in centimeters; null when it isn't a length of at most [DECIMALS] decimals. */
private fun parsed(text: String, inYards: Boolean): Long? {
    val decimals = text.indexOfFirst { it == '.' || it == ',' }.let { if (it < 0) 0 else text.length - it - 1 }
    return parseDecimal(text)?.takeIf { decimals <= DECIMALS }?.let { (it * centimetersPer(inYards)).roundToLong() }
}

private fun centimetersPer(inYards: Boolean): Double = if (inYards) UnitConversions.METERS_PER_YARD * CM_PER_M else CM_PER_M.toDouble()

private const val DECIMALS = 2
