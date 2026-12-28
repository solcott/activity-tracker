package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.WeightConversions
import io.github.solcott.activitytracker.data.units.formatClock
import io.github.solcott.activitytracker.data.units.formatDecimal
import io.github.solcott.activitytracker.data.units.parseClock
import io.github.solcott.activitytracker.data.units.parseDecimal
import io.github.solcott.activitytracker.lexicon.app.WorkoutSet
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.toImmutableList

/** What a set is grouped by, as the sets picture groups it: its exercise, else its category; null for neither. */
internal val WorkoutSet.exerciseKey: String?
    get() = exercise ?: category

internal val WorkoutSet.active: Boolean
    get() = rest != true

/**
 * One exercise's sheet while it's open, over [all] the activity's sets as they were then, rests included: the exercise's own sets at
 * [places] in it (none for a new exercise), as the athlete has them now. Nothing reaches the form until [applied].
 */
@Stable
internal class SetDraft(
    private val all: List<WorkoutSet>,
    private val places: List<Int>,
    category: String?,
    exercise: String?,
    private val units: UnitSystem,
) {
    private var nextId = 0
    private val sets = mutableStateListOf<DraftSet>()

    var category by mutableStateOf(category)
        private set

    var exercise by mutableStateOf(exercise)
        private set

    val isNew: Boolean = places.isEmpty()

    var timed by mutableStateOf(false)
        private set

    // Once the athlete chose between Reps and Time, every typed set must have what they chose.
    private var chosen by mutableStateOf(false)

    init {
        places.forEach { place -> sets += DraftSet(nextId++, all[place], place, all[place].category, all[place].exercise, units) }
        timed = sets.isNotEmpty() && sets.all { it.original.isHold }
    }

    private val canAdd: Boolean
        get() = all.size - places.size + sets.size < SetsField.MAX_SETS

    private val canConfirm: Boolean
        get() = sets.all { it.ready(timed, chosen) } && !(isNew && sets.isEmpty())

    /** A copy of the last set, with no place in the recording; an empty set when there's none to copy. */
    fun add() {
        if (!canAdd) return
        sets += sets.lastOrNull()?.copy(nextId++, timed) ?: DraftSet(nextId++, WorkoutSet(), place = null, category, exercise, units)
    }

    fun remove(id: Int) {
        sets.removeAll { it.id == id }
    }

    fun choose(timed: Boolean) {
        if (timed == this.timed) return
        this.timed = timed
        chosen = true
    }

    /** Gives every set in the sheet this exercise. */
    fun change(category: String?, exercise: String?) {
        this.category = category
        this.exercise = exercise
        sets.forEach {
            it.category = category
            it.exercise = exercise
        }
    }

    /**
     * All the activity's sets with this sheet's in them: each where it was, those added right after the exercise's last (at the end for an
     * exercise not in the workout), and the rests gone with the last active set. Null while a set lacks what it needs.
     */
    fun applied(): List<WorkoutSet>? {
        if (!canConfirm) return null
        val kept = sets.filter { it.place != null }.associate { it.place to it.toSet(timed) }
        val added = sets.filter { it.place == null }.map { it.toSet(timed) }
        val key = exercise ?: category
        val last = places.lastOrNull() ?: all.indexOfLast { it.active && it.exerciseKey == key }
        val result = buildList {
            all.forEachIndexed { place, set ->
                if (place in places) kept[place]?.let(::add) else add(set)
                if (place == last) addAll(added)
            }
            if (last < 0) addAll(added)
        }
        return result.withoutLoneRests()
    }

    /** All the activity's sets without this exercise's. */
    fun removed(): List<WorkoutSet> = all.filterIndexed { place, _ -> place !in places }.withoutLoneRests()

    /** What the sheet shows; reading it follows every field as it's typed in. */
    fun sheet(): SetSheet =
        SetSheet(
            category,
            exercise,
            sets.mapIndexed { i, set -> set.entry(number = i + 1) }.toImmutableList(),
            units,
            timed = timed,
            isNew = isNew,
            canAdd = canAdd,
            canConfirm = canConfirm,
        )
}

/** Rests are nothing without a set to rest from. */
private fun List<WorkoutSet>.withoutLoneRests(): List<WorkoutSet> = takeIf { all -> all.any { it.active } }.orEmpty()

/** A time and no reps, as a plank has, or a set whose recording counted none. */
private val WorkoutSet.isHold: Boolean
    get() = elapsed != null && reps == null

/**
 * One set in the sheet: the [original] it started as, at [place] in the activity's sets (null for an added one), with its fields as text. A
 * field the athlete hasn't changed keeps its stored value, whatever its text rounds it to.
 */
@Stable
@Suppress("LongParameterList") // What the set was and is now.
internal class DraftSet(
    val id: Int,
    val original: WorkoutSet,
    val place: Int?,
    category: String?,
    exercise: String?,
    private val units: UnitSystem,
    // What the weight's text stands for, exactly: a copy of an edited set starts at that set's typed weight.
    private val grams: Int? = original.weight,
) {
    var category by mutableStateOf(category)
    var exercise by mutableStateOf(exercise)

    private val repsText = original.reps?.toString().orEmpty()
    private val timeText = original.elapsed?.let { formatClock(it.toLong()) }.orEmpty()
    private val weightText = grams?.let { weightText(it, units) }.orEmpty()

    private val reps: TextFieldState = textFieldStateOf(repsText)
    private val time: TextFieldState = textFieldStateOf(timeText)
    private val weight: TextFieldState = textFieldStateOf(weightText)

    private val recorded: Boolean
        get() = original.start != null

    private val repsNow: Int?
        get() = reps.typed.let { if (it == repsText) original.reps else it.toIntOrNull()?.takeIf { n -> n in 1..SetsField.MAX_REPS } }

    private val secondsNow: Int?
        get() =
            time.typed.let {
                if (it == timeText) original.elapsed else parseClock(it)?.takeIf { s -> s in 1..SetsField.MAX_SECONDS }?.toInt()
            }

    /** Typed grams: blank and 0 are no weight, which [weightWrong] tells from one that can't be read. */
    private val gramsNow: Int?
        get() = weight.typed.let { if (it == weightText) grams else typedGrams(it)?.takeIf { g -> g in 1..SetsField.MAX_GRAMS }?.toInt() }

    private val repsWrong: Boolean
        get() = reps.typed.isNotEmpty() && reps.typed != repsText && repsNow == null

    private val timeWrong: Boolean
        get() = !recorded && time.typed.isNotEmpty() && time.typed != timeText && secondsNow == null

    private val weightWrong: Boolean
        get() = weight.typed.isNotEmpty() && weight.typed != weightText && gramsNow == null && typedGrams(weight.typed) != 0L

    private fun typedGrams(text: String): Long? = parseDecimal(text)?.let { WeightConversions.fromWeightUnit(it, units) }

    /** A set typed as this one is now, by its time when [timed] or it has no reps; nothing says when it was done. */
    fun copy(id: Int, timed: Boolean): DraftSet {
        val reps = repsNow.takeUnless { timed }
        val held = (if (recorded) original.elapsed else secondsNow).takeIf { reps == null }
        val start = WorkoutSet(elapsed = held, reps = reps, category = category, exercise = exercise)
        return DraftSet(id, start, place = null, category, exercise, units, grams = gramsNow)
    }

    /** Whether it can be saved as typed: a recorded set may lack its reps, and so may a hold until the athlete chose Reps ([chosen]). */
    fun ready(timed: Boolean, chosen: Boolean): Boolean =
        when {
            weightWrong -> false
            timed -> recorded || secondsNow != null
            repsWrong -> false
            else -> repsNow != null || recorded || (!chosen && original.isHold)
        }

    fun toSet(timed: Boolean): WorkoutSet {
        val reps = if (timed) null else repsNow
        val elapsed =
            when {
                recorded -> original.elapsed
                timed -> secondsNow
                // A hold typed as reps is one no longer.
                original.isHold && reps != null -> null
                else -> original.elapsed
            }
        return original.copy(category = category, exercise = exercise, reps = reps, weight = gramsNow, elapsed = elapsed)
    }

    fun entry(number: Int): SetEntry =
        SetEntry(
            id,
            number,
            reps,
            time,
            weight,
            recordedSeconds = original.elapsed?.takeIf { recorded },
            repsWrong = repsWrong,
            timeWrong = timeWrong,
            weightWrong = weightWrong,
        )
}

private val TextFieldState.typed: String
    get() = text.toString().trim()

/** Two decimals, so a 1.25 kg plate or a weight stored in the other unit reads as it is. */
private fun weightText(grams: Int, units: UnitSystem): String =
    formatDecimal(WeightConversions.toWeightUnit(grams.toLong(), units), decimals = 2, trimZeros = true, grouping = null)
