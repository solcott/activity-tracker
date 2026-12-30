package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.app.detail.StructureTableTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.activity.LengthMiscount

/** What the Lengths strip and its sheet say (feed/length-editor), for the shared and the native forms. */
@Suppress("TooManyFunctions") // One per line, so both UIs say each the same.
object LengthsTexts {
    /** The strip's and the sheet's title, which the save bar names a change by too. */
    val title: AppText = AppText.named("detail_section_lengths")

    /** Over the pools, and what a screen reader calls the choice. */
    val pool: AppText = PoolTexts.title
    val checkThese: AppText = AppText.named("lengths_check_these")

    /** Under the row that opens the sheet. */
    val allSummary: AppText = AppText.named("lengths_all_summary")
    val restore: AppText = AppText.named("entry_restore")
    val restoreSpoken: AppText = AppText.named("lengths_restore_spoken")
    val selectSeveral: AppText = AppText.named("lengths_select_several")

    /** Ends selecting. */
    val stopSelecting: AppText = AppText.named("lengths_stop_selecting")
    val changeStroke: AppText = AppText.named("lengths_change_stroke")

    /** At the sheet's foot: how a split shares what was recorded. */
    val splitNote: AppText = AppText.named("lengths_split_note")

    /** The closed strip: "62 × 25 m · 2 to check", or that the lengths couldn't be loaded. */
    fun summary(field: LengthsField): AppText {
        if (field.unreadable) return AppText.named("lengths_unreadable")
        val swum = PoolTexts.summary(field.pool)
        val check = field.toCheck.size
        return if (check == 0) swum else AppText.dotted(swum, AppText.named("lengths_to_check", AppText.whole(check)))
    }

    /** "All 62 lengths". */
    fun all(field: LengthsField): AppText = AppText.count("lengths_all", field.pool.count ?: 0)

    /** "Recorded 60 × 25 m"; null while nothing is corrected. */
    fun recorded(field: LengthsField): AppText? = field.recorded?.let { AppText.named("entry_recorded_distance", PoolTexts.summary(it)) }

    internal fun stroke(token: String): AppText = StructureTableTexts.stroke(token)

    internal fun time(seconds: Int): AppText = AppText.written(StatText.duration(seconds.toLong()))

    internal fun name(line: LengthLine): AppText =
        when {
            line.number == null -> AppText.named("table_rest")
            else -> line.stroke?.let(::stroke) ?: AppText.named("lengths_no_stroke")
        }

    internal fun note(line: LengthLine): AppText? =
        if (line.removed) AppText.named("lengths_removed") else line.hint?.let(LengthCheckTexts::hint)

    internal fun spoken(line: LengthLine): AppText {
        val length = line.number?.let { AppText.named("table_cell_description", AppText.named("length_number"), AppText.whole(it)) }
        val strokes = line.strokes?.let { AppText.count("lengths_spoken_strokes", it) }
        return checkNotNull(
            AppText.joined(listOfNotNull(length, name(line), StatText.spokenDuration(line.seconds.toLong()), strokes, note(line))),
        )
    }

    internal fun actions(line: LengthLine): List<LengthAction> =
        if (line.removed) {
            listOf(LengthAction(AppText.named("lengths_put_back"), LengthsEvent.PutBack(line.index)))
        } else {
            (2..line.maxParts).map { LengthAction(LengthCheckTexts.split(it), LengthsEvent.Split(line.index, it)) } +
                listOfNotNull(
                    line.number
                        ?.takeIf { line.canJoin }
                        ?.let { LengthAction(AppText.named("lengths_join_with", AppText.whole(it + 1)), LengthsEvent.Join(line.index)) },
                    LengthAction(AppText.named("lengths_remove"), LengthsEvent.Remove(line.index), removes = true).takeIf {
                        line.canRemove
                    },
                )
        }
}

/** What each likely miscount says. */
internal object LengthCheckTexts {
    fun title(check: LengthCheck): AppText {
        val number = AppText.whole(check.number)
        val time = LengthsTexts.time(check.seconds)
        return check.nextSeconds?.let {
            val times = AppText.named("text_list_pair", time, LengthsTexts.time(it))
            AppText.dotted(AppText.named("lengths_pair", number, AppText.whole(check.number + 1)), times)
        } ?: AppText.dotted(AppText.named("table_cell_description", AppText.named("length_number"), number), time)
    }

    fun reason(fix: LengthMiscount.Fix): AppText =
        AppText.named(
            when (fix) {
                LengthMiscount.Fix.SplitIn2 -> "lengths_missed_turn"
                LengthMiscount.Fix.SplitIn3 -> "lengths_missed_turns"
                LengthMiscount.Fix.Join -> "lengths_extra_turn"
            },
        )

    /** On its row in the sheet, which has its actions beside it. */
    fun hint(fix: LengthMiscount.Fix): AppText =
        AppText.named(
            when (fix) {
                LengthMiscount.Fix.SplitIn2 -> "lengths_twice"
                LengthMiscount.Fix.SplitIn3 -> "lengths_three_times"
                LengthMiscount.Fix.Join -> "lengths_half"
            },
        )

    fun action(fix: LengthMiscount.Fix): AppText = if (fix == LengthMiscount.Fix.Join) AppText.named("lengths_join") else split(fix.parts)

    fun spokenAction(check: LengthCheck): AppText {
        val number = AppText.whole(check.number)
        return if (check.fix == LengthMiscount.Fix.Join) AppText.named("lengths_join_spoken", number, AppText.whole(check.number + 1))
        else AppText.named("lengths_split_spoken", number, AppText.whole(check.fix.parts))
    }

    fun split(parts: Int): AppText = AppText.named("lengths_split", AppText.whole(parts))
}
