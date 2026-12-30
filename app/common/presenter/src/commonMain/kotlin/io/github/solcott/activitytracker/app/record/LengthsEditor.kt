package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.data.activity.LengthEdits
import io.github.solcott.activitytracker.data.activity.LengthMiscounts
import io.github.solcott.activitytracker.data.activity.LengthsChange
import io.github.solcott.activitytracker.data.activity.SwimLengths
import io.github.solcott.activitytracker.data.activity.isSwum
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.Length
import io.github.solcott.activitytracker.lexicon.app.SwimStroke
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.toImmutableList

/** A recorded swim's lengths and pool as last saved ([shown]) and as its device [recorded] them. */
data class StoredLengths(val shown: SwimLengths, val recorded: SwimLengths)

/** Edit's Lengths strip as it stands (feed/length-editor): its [field] (null when it isn't offered) and what a save takes from it. */
class LengthsEditor
internal constructor(
    val field: LengthsField?,
    /** The lengths or the pool differ from those stored, to something that can be saved or not. */
    val changed: Boolean = false,
    /** What a save changes; null when nothing is [changed], or it can't be saved. */
    val change: LengthsChange? = null,
)

/** What the athlete has done in the strip of a swim [stored] so: the lengths and pool as edited, and the sheet while it's open. */
@Stable
internal class LengthsEdits(private val stored: StoredLengths) {
    private var lengths by mutableStateOf(stored.shown.lengths)
    private var draft by mutableStateOf<LengthsDraft?>(null)
    private val pool = PoolEditor(textFieldStateOf(""), textFieldStateOf(""), PoolChoices.unsaved()).also { it.show(stored.shown.pool) }

    private val miscounts by derivedStateOf { LengthMiscounts.of(lengths) }

    fun editor(units: UnitSystem): LengthsEditor {
        val shownPool = pool.field(units).let { it.copy(count = lengths.count { length -> length.isSwum }, canClear = false) }
        val now = SwimLengths(lengths, shownPool.pool?.centimeters)
        val numbers = lengths.numbers()
        val field =
            LengthsField(
                pool = shownPool,
                toCheck =
                    miscounts
                        .map {
                            LengthCheck(
                                it.index,
                                number = checkNotNull(numbers[it.index]),
                                it.fix,
                                lengths[it.index].elapsed,
                                nextSeconds = if (it.fix.parts == 1) lengths[it.index + 1].elapsed else null,
                            )
                        }
                        .toImmutableList(),
                recorded = if (now == stored.recorded) null else recorded(units),
                sheet = draft?.sheet(shownPool),
                eventSink = ::onEvent,
            )
        // A pool of another length being typed is a change already, though one that can't be saved yet.
        val changed = now != stored.shown || field.blocked != null
        return LengthsEditor(
            field,
            changed,
            LengthsChange(lengths, now.pool, stored.recorded.lengths).takeIf { changed && field.blocked == null },
        )
    }

    private fun recorded(units: UnitSystem) =
        PoolField(pool = stored.recorded.pool?.let(PoolSize::of), count = stored.recorded.count, units = units)

    private fun onEvent(event: LengthsEvent) {
        when (event) {
            // Found again, so a second press on a button already used does nothing.
            is LengthsEvent.Fix -> miscounts.firstOrNull { it.index == event.index }?.let { lengths = it.fixed(lengths) }
            LengthsEvent.Restore -> {
                lengths = stored.recorded.lengths
                pool.show(stored.recorded.pool)
            }
            LengthsEvent.OpenSheet -> if (draft == null) draft = LengthsDraft(lengths, stored.recorded.lengths)
            LengthsEvent.Confirm -> {
                draft?.let { lengths = it.lengths }
                draft = null
            }
            LengthsEvent.Cancel -> draft = null
            else -> draft?.onEvent(event)
        }
    }
}

/** The sheet's own copy of the lengths, with which row is open or which are selected. */
@Stable
internal class LengthsDraft(lengths: List<Length>, private val recorded: List<Length>) {
    var lengths by mutableStateOf(lengths)
        private set

    private var opened by mutableStateOf<Int?>(null)
    private var selecting by mutableStateOf(false)
    private var selected by mutableStateOf(emptySet<Int>())

    // The last row touched while selecting, which a selection extends from.
    private var anchor: Int? = null

    private val lines by derivedStateOf { lines() }

    fun sheet(pool: PoolField): LengthsSheet =
        LengthsSheet(
            rows = lines.map { it.copy(opened = it.index == opened, selected = it.index in selected) }.toImmutableList(),
            pool = pool.copy(count = lengths.count { it.isSwum }),
            selecting = selecting,
            strokes = strokes().toImmutableList(),
        )

    fun onEvent(event: LengthsEvent) {
        when (event) {
            is LengthsEvent.Toggle -> toggle(event.index)
            is LengthsEvent.Split -> lengths = LengthEdits.split(lengths, event.index, event.parts)
            is LengthsEvent.Join -> lengths = LengthEdits.join(lengths, event.index)
            is LengthsEvent.Remove -> lengths = LengthEdits.remove(lengths, event.index)
            is LengthsEvent.PutBack -> lengths = LengthEdits.putBack(lengths, event.index, recorded)
            is LengthsEvent.StrokePicked -> lengths = LengthEdits.withStroke(lengths, targets(), event.stroke)
            is LengthsEvent.SelectSeveral -> {
                selecting = event.on
                selected = emptySet()
                anchor = null
                opened = null
            }
            is LengthsEvent.Select -> if (selecting) select(event.index, event.extend)
            else -> Unit
        }
    }

    private fun toggle(index: Int) {
        if (!selecting) opened = index.takeIf { it != opened && lines.getOrNull(it)?.opens == true }
    }

    private fun select(index: Int, extend: Boolean) {
        if (lengths.getOrNull(index)?.isSwum != true) return
        val from = anchor
        selected =
            when {
                extend && from != null -> selected + (minOf(from, index)..maxOf(from, index)).filter { lengths[it].isSwum }
                index in selected -> selected - index
                else -> selected + index
            }
        anchor = index
    }

    /** The lengths a stroke is for: those selected, or the one opened. */
    private fun targets(): Set<Int> = if (selecting) selected else setOfNotNull(opened)

    /** Every stroke the app knows, after any of theirs that it doesn't, the one they all have selected. */
    private fun strokes(): List<StrokeChoice> {
        val swum = targets().mapNotNull { lengths.getOrNull(it) }.filter { it.isSwum }
        if (swum.isEmpty()) return emptyList()
        val theirs = swum.map { it.stroke }.distinct()
        return (theirs.filterNotNull() + STROKES)
            .distinct()
            .sortedBy { it in STROKES }
            .map { StrokeChoice(it, theirs.singleOrNull() == it) }
    }

    private fun lines(): List<LengthLine> {
        val numbers = lengths.numbers()
        val count = lengths.count { it.isSwum }
        val hints =
            LengthMiscounts.of(lengths).flatMap { found -> (0..if (found.fix.parts == 1) 1 else 0).map { found.index + it to found.fix } }
        val hinted = hints.toMap()
        return lengths.mapIndexed { index, length ->
            LengthLine(
                index,
                numbers[index],
                length.elapsed,
                length.stroke.takeIf { length.isSwum },
                length.strokes.takeIf { length.isSwum },
                hint = hinted[index],
                removed = LengthEdits.isRemoved(lengths, index, recorded),
                maxParts = LengthEdits.splits(lengths, index).maxOrNull() ?: 0,
                canJoin = LengthEdits.canJoin(lengths, index),
                canRemove = length.isSwum && count > 1,
            )
        }
    }
}

/** Each length's number, from 1; null for a rest. */
private fun List<Length>.numbers(): List<Int?> {
    var number = 0
    return map { if (it.isSwum) ++number else null }
}

/** The strokes to choose from, as the page names them. */
private val STROKES =
    listOf(
        SwimStroke.FREESTYLE,
        SwimStroke.BACKSTROKE,
        SwimStroke.BREASTSTROKE,
        SwimStroke.BUTTERFLY,
        SwimStroke.IM,
        SwimStroke.MIXED,
        SwimStroke.DRILL,
    )

/**
 * The Lengths strip of the swim [key], its lengths and pool [stored], or null when it has none to correct. While they are [unreadable], the
 * strip says so and changes nothing. Other lengths stored under the same [key] (a trim) start it again.
 */
@Composable
fun rememberLengthsEditor(key: Any?, stored: StoredLengths?, unreadable: Boolean, units: UnitSystem): LengthsEditor {
    if (stored == null) return LengthsEditor(LengthsField(unreadable = true).takeIf { unreadable })
    return rememberRetained(key, stored) { LengthsEdits(stored) }.editor(units)
}
