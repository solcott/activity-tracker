package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.app.calendar.GridCell
import io.github.solcott.activitytracker.app.calendar.GridDay
import io.github.solcott.activitytracker.app.calendar.MonthGrid
import io.github.solcott.activitytracker.app.text.AppText
import kotlinx.collections.immutable.ImmutableList
import kotlinx.datetime.LocalDate

/**
 * The batch form's month grid and what leads it (feed/batch-import; DESIGN.md "Month grid", "Decisions lead"): each row's day, the grid's
 * months and marks (a diamond for a duplicate), what the filters show together, why each duplicate is one and what saving will do. The
 * shared and the native batch forms ask it.
 */
object BatchCalendar {
    /** The day [row] started on its own clock. */
    fun day(row: ImportRow): LocalDate = MonthGrid.dayOf(row.start.epochSeconds, row.start.utcOffsetMinutes)

    /** The months [batch] holds activities in, oldest first. */
    fun months(batch: ImportBatch): ImmutableList<LocalDate> = MonthGrid.months(batch.rows.map(::day))

    /** The month the grid shows: the one chosen, else the first. */
    fun month(batch: ImportBatch): LocalDate? = batch.month ?: months(batch).firstOrNull()

    /** Each day's activities and duplicates, over every row whatever the filter. */
    fun marks(batch: ImportBatch): Map<LocalDate, GridDay> = MonthGrid.marks(batch.rows.map(::day), batch.rows.map { it.duplicate != null })

    /** The cells of the month the grid shows, the range marked; empty for an empty batch. */
    fun cells(batch: ImportBatch): ImmutableList<GridCell> =
        month(batch)?.let { MonthGrid.cells(it, marks(batch), batch.pick.range) } ?: MonthGrid.noCells

    /** The month before or after the one shown, among those holding activities; null at either end. */
    fun step(batch: ImportBatch, forward: Boolean): LocalDate? = month(batch)?.let { MonthGrid.step(months(batch), it, forward) }

    /** "4 of 14 shown" while the range or a filter narrows the list; null while every activity shows. */
    fun shownCount(batch: ImportBatch): AppText? =
        batch.shown.size.takeIf { it < batch.rows.size }?.let { MonthGrid.shown(it, batch.rows.size) }

    /** The banner over the grid while duplicates need a look: "3 duplicates need a look". */
    fun duplicatesBanner(batch: ImportBatch): AppText? =
        batch.duplicateCount.takeIf { it > 0 }?.let { AppText.count("import_duplicates_need_look", it) }

    val review: AppText = AppText.named("import_review")

    /**
     * Why [info] is a duplicate, in a line: an exact copy, recorded twice in this batch, hours apart without a time zone, or on another
     * device.
     */
    fun reason(info: DuplicateInfo): AppText =
        AppText.named(
            when {
                info.exactCopy -> "import_reason_exact_copy"
                info.inBatchIndex != null -> "import_reason_twice_in_batch"
                info.hoursApart != 0 -> "import_reason_hours_apart"
                else -> "import_reason_other_device"
            },
        )

    /** What a duplicate repeats: "In your log" or "Earlier in this batch". */
    fun repeats(info: DuplicateInfo): AppText = AppText.named(if (info.existing != null) "import_repeats_log" else "import_repeats_batch")

    /** What saving will do, "13 to save · 11 new · 2 combined · 1 ignored", leaving out a kind there's none of beyond the first. */
    fun saveSummary(batch: ImportBatch): AppText {
        val parts =
            listOfNotNull(
                AppText.count("import_summary_to_save", batch.selectedCount),
                AppText.count("import_summary_new", batch.newToSave).takeIf { batch.newToSave > 0 },
                AppText.count("import_summary_combined", batch.combinedToSave).takeIf { batch.combinedToSave > 0 },
                AppText.count("import_summary_ignored", batch.ignoredCount).takeIf { batch.ignoredCount > 0 },
            )
        return parts.reduce { line, next -> AppText.named("activity_form_line", line, next) }
    }
}
