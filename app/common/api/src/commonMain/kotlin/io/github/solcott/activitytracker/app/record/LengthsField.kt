package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.activity.LengthMiscount
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Edit's Lengths strip (feed/length-editor), for a swim recorded with lengths: its [pool] and how many lengths it has, what looks
 * miscounted ([toCheck]), and every length in the [sheet] while that's open. Everything goes to [eventSink], which the strip's holder
 * fills, but the pool's own events, which go to the pool's.
 */
@Immutable
data class LengthsField(
    /** The pool, chosen as a typed swim's is, with the lengths as its count. */
    val pool: PoolField = PoolField(),
    /** Every place that looks miscounted, in order. */
    val toCheck: ImmutableList<LengthCheck> = persistentListOf(),
    /** The pool and number of lengths the device recorded, while the lengths or the pool are corrected. */
    val recorded: PoolField? = null,
    /** The lengths couldn't be read: the strip says so and can't open, and a save leaves them as they are. */
    val unreadable: Boolean = false,
    /** Every length; null while the sheet is closed. */
    val sheet: LengthsSheet? = null,
    val eventSink: (LengthsEvent) -> Unit = {},
) {
    /** The ones the strip lists, so a watch that miscounted all along doesn't fill the form; the sheet marks the others. */
    val shownChecks: ImmutableList<LengthCheck>
        get() = toCheck.take(MAX_CHECKS).toImmutableList()

    /** Why Save waits: "Check the pool length", for one not typed yet too; null when it doesn't. */
    val blocked: AppText?
        get() = if (pool.typesOther && pool.pool == null) AppText.named("entry_check", AppText.named("pool_name_length")) else null

    companion object {
        const val MAX_CHECKS: Int = 3
    }
}

/** A place that looks miscounted: the length at [index], numbered [number], and what would put it right ([fix]). */
@Immutable
data class LengthCheck(val index: Int, val number: Int, val fix: LengthMiscount.Fix, val seconds: Int, val nextSeconds: Int? = null) {
    /** "Length 14 · 1:02", or "Lengths 40 and 41 · 0:14, 0:17". */
    val title: AppText
        get() = LengthCheckTexts.title(this)

    /** "Twice its neighbors: a missed turn?" */
    val reason: AppText
        get() = LengthCheckTexts.reason(fix)

    /** "Split in 2" or "Join". */
    val action: AppText
        get() = LengthCheckTexts.action(fix)

    /** What a screen reader calls the button: "Split length 14 in 2". */
    val spokenAction: AppText
        get() = LengthCheckTexts.spokenAction(this)

    /** What pressing it sends. */
    val event: LengthsEvent
        get() = LengthsEvent.Fix(index)
}

/** The sheet of every length and rest, in order, as edited there: nothing of it is the form's until [LengthsEvent.Confirm]. */
@Immutable
data class LengthsSheet(
    val rows: ImmutableList<LengthLine>,
    /** The pool, with the lengths here as its count, for what they come to. */
    val pool: PoolField = PoolField(),
    /** Rows are checkboxes, to change the stroke of several. */
    val selecting: Boolean = false,
    /** The strokes to give the opened length, or those selected. */
    val strokes: ImmutableList<StrokeChoice> = persistentListOf(),
) {
    val selectedCount: Int
        get() = rows.count { it.selected }

    /** The bar over the list while selecting: "3 selected". */
    val selectedText: AppText
        get() = AppText.count("lengths_selected", selectedCount)

    val rowCount: Int
        get() = rows.size

    fun rowAt(index: Int): LengthLine = rows[index]
}

/** A length in the sheet, or a rest at the wall ([number] is null), at [index] in the swim. */
@Immutable
data class LengthLine(
    val index: Int,
    val number: Int?,
    val seconds: Int,
    val stroke: String? = null,
    val strokes: Int? = null,
    /** What looks wrong with it. */
    val hint: LengthMiscount.Fix? = null,
    /** A rest that was a length until it was removed. */
    val removed: Boolean = false,
    /** Its actions are open under it. */
    val opened: Boolean = false,
    val selected: Boolean = false,
    /** The most lengths it can be split into; 0 when it can't. */
    val maxParts: Int = 0,
    val canJoin: Boolean = false,
    val canRemove: Boolean = false,
) {
    /** A row that opens: a length, or a removed one, which can be put back. A rest the watch recorded only reads. */
    val opens: Boolean
        get() = number != null || removed

    val numberText: AppText
        get() = number?.let(AppText::whole) ?: AppText.written("")

    /** "Freestyle", "Rest". */
    val name: AppText
        get() = LengthsTexts.name(this)

    /** Under the name: "Twice its neighbors", "Removed"; null with nothing to say. */
    val note: AppText?
        get() = LengthsTexts.note(this)

    val time: AppText
        get() = LengthsTexts.time(seconds)

    val strokesText: AppText?
        get() = strokes?.let(AppText::whole)

    /** The whole row for a screen reader: "Length 14, Freestyle, 1 minute 2 seconds, 37 strokes, Twice its neighbors". */
    val spoken: AppText
        get() = LengthsTexts.spoken(this)

    /** What can be done to it, but for its stroke, in order. */
    val actions: ImmutableList<LengthAction>
        get() = LengthsTexts.actions(this).toImmutableList()
}

/** One thing to do to a length: its button's [name], and what pressing it sends. */
@Immutable data class LengthAction(val name: AppText, val event: LengthsEvent, val removes: Boolean = false)

/** A stroke to choose. */
@Immutable
data class StrokeChoice(val stroke: String, val selected: Boolean) {
    val name: AppText
        get() = LengthsTexts.stroke(stroke)

    val pick: LengthsEvent
        get() = LengthsEvent.StrokePicked(stroke)
}

@Immutable
sealed interface LengthsEvent {
    /** Puts right what looks miscounted at [index], from the strip. */
    data class Fix(val index: Int) : LengthsEvent

    /** Puts back every recorded length and the recorded pool. */
    data object Restore : LengthsEvent

    data object OpenSheet : LengthsEvent

    /** Opens the row at [index] in the sheet, or closes it. */
    data class Toggle(val index: Int) : LengthsEvent

    data class Split(val index: Int, val parts: Int) : LengthsEvent

    /** Joins the length at [index] with the next. */
    data class Join(val index: Int) : LengthsEvent

    data class Remove(val index: Int) : LengthsEvent

    data class PutBack(val index: Int) : LengthsEvent

    /** Gives the opened length this stroke, or those selected. */
    data class StrokePicked(val stroke: String) : LengthsEvent

    /** Turns the rows into checkboxes, or back, forgetting which were selected. */
    data class SelectSeveral(val on: Boolean) : LengthsEvent

    /** Selects the length at [index] or takes it off; with [extend], selects all from the last one touched to it. */
    data class Select(val index: Int, val extend: Boolean = false) : LengthsEvent

    /** Keeps the sheet's lengths in the form and closes it. */
    data object Confirm : LengthsEvent

    /** Closes the sheet, keeping nothing of it. */
    data object Cancel : LengthsEvent
}
