package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.CardSet
import io.github.solcott.activitytracker.lexicon.app.WorkoutSet
import io.github.solcott.activitytracker.textfield.clearText
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** A form's Sets strip as it stands (feed/set-editor): its [field] (null when it isn't offered) and what a save takes from it. */
class SetsEditor
internal constructor(
    val field: SetsField?,
    /** The activity's sets as edited, rests included. */
    val sets: List<WorkoutSet>,
    /** [sets] when the athlete changed them; null otherwise. */
    val change: List<WorkoutSet>?,
) {
    /** Whether there is a set, which offers Sets under Who sees it. */
    val listsSets: Boolean
        get() = sets.any { it.active }
}

/** What the athlete has done in the strip: the sets as [edited] (null until changed), and what is open over it. */
@Stable
internal class SetsEdits {
    var edited by mutableStateOf<List<WorkoutSet>?>(null)
    var draft by mutableStateOf<SetDraft?>(null)
    var picking by mutableStateOf(false)
    val query = textFieldStateOf("")

    fun onEvent(event: SetsEvent, sets: List<WorkoutSet>, units: UnitSystem) {
        when (event) {
            SetsEvent.AddExercise -> if (sets.size < SetsField.MAX_SETS) openPicker()
            SetsEvent.ChangeExercise -> if (draft != null) openPicker()
            SetsEvent.ClosePicker -> picking = false
            is SetsEvent.Pick -> pick(event, sets, units)
            is SetsEvent.OpenExercise -> grouped(sets).getOrNull(event.index)?.let { draft = open(sets, it, units) }
            SetsEvent.AddSet -> draft?.add()
            is SetsEvent.RemoveSet -> draft?.remove(event.id)
            is SetsEvent.TimedChanged -> draft?.choose(event.timed)
            SetsEvent.RemoveExercise -> draft?.let { close(it.removed()) }
            SetsEvent.Confirm -> draft?.applied()?.let(::close)
            SetsEvent.Cancel -> {
                draft = null
                picking = false
            }
        }
    }

    private fun openPicker() {
        query.clearText()
        picking = true
    }

    private fun close(sets: List<WorkoutSet>) {
        edited = sets
        draft = null
        picking = false
    }

    private fun pick(event: SetsEvent.Pick, sets: List<WorkoutSet>, units: UnitSystem) {
        if (!picking) return
        picking = false
        val changing = draft
        if (changing != null) {
            changing.change(event.category, event.exercise)
            return
        }
        val existing = grouped(sets).firstOrNull { sets[it.first()].exerciseKey == (event.exercise ?: event.category) }
        val opened = existing?.let { open(sets, it, units) } ?: SetDraft(sets, emptyList(), event.category, event.exercise, units)
        opened.add()
        draft = opened
    }

    private fun open(sets: List<WorkoutSet>, places: List<Int>, units: UnitSystem): SetDraft {
        val first = sets[places.first()]
        return SetDraft(sets, places, first.category, first.exercise, units)
    }
}

/** The places in [sets] of each exercise's sets, in the order first done, as the sets picture groups them; rests are in none. */
private fun grouped(sets: List<WorkoutSet>): List<List<Int>> =
    sets.indices.filter { sets[it].active }.groupBy { sets[it].exerciseKey }.values.toList()

/**
 * The Sets strip of an activity of [sport] whose sets are [stored], null when they couldn't be read: then the strip says so while [holds],
 * and changes nothing. [key] is the activity: a new one starts again. [recent] reads the athlete's recent exercises as the list opens.
 */
@Composable
@Suppress("LongParameterList") // The activity's sets, what the strip follows, and the list's own read.
fun rememberSetsEditor(
    key: Any?,
    sport: String,
    stored: ImmutableList<WorkoutSet>?,
    units: UnitSystem,
    holds: Boolean = false,
    recent: suspend () -> ImmutableList<ExerciseChoice>,
): SetsEditor {
    val edits = rememberRetained(key) { SetsEdits() }
    val latestRecent by rememberUpdatedState(recent)
    val picking = edits.picking
    val recentExercises by produceState<ImmutableList<ExerciseChoice>>(persistentListOf(), picking) { if (picking) value = latestRecent() }
    return if (stored == null) {
        val unreadable = SetsField(unreadable = true, units = units).takeIf { SetsField.offers(sport) || holds }
        SetsEditor(unreadable, emptyList(), change = null)
    } else {
        editorOf(edits, sport, stored, units, recentExercises)
    }
}

/** The strip of an activity of [sport] over its [stored] sets as [edits] leave them; no field when it isn't offered. */
private fun editorOf(
    edits: SetsEdits,
    sport: String,
    stored: List<WorkoutSet>,
    units: UnitSystem,
    recent: ImmutableList<ExerciseChoice>,
): SetsEditor {
    val sets = edits.edited ?: stored
    val offered = SetsField.offers(sport) || stored.any { it.active } || sets.any { it.active }
    if (!offered) return SetsEditor(null, sets, change = null)
    val field =
        SetsField(
            rows =
                grouped(sets)
                    .map { places ->
                        val first = sets[places.first()]
                        ExerciseSets(first.category, first.exercise, places.map { sets[it].card() }.toImmutableList())
                    }
                    .toImmutableList(),
            full = sets.size >= SetsField.MAX_SETS,
            picker = if (edits.picking) picker(edits, recent) else null,
            sheet = edits.draft?.sheet(),
            units = units,
        ) { event ->
            edits.onEvent(event, edits.edited ?: stored, units)
        }
    return SetsEditor(field, sets, change = edits.edited?.takeIf { it != stored })
}

private fun picker(edits: SetsEdits, recent: ImmutableList<ExerciseChoice>): ExercisePicker {
    val typed = edits.query.text.toString()
    return ExercisePicker(
        changing = edits.draft != null,
        query = edits.query,
        searching = typed.isNotBlank(),
        recent = recent,
        all = ExerciseSearch.all,
        results = ExerciseSearch.results(typed),
    )
}

/** The set as its picture draws it. */
private fun WorkoutSet.card(): CardSet =
    CardSet(category = category, exercise = exercise, reps = reps?.coerceAtLeast(0), weight = weight?.coerceAtLeast(0))
