package io.github.solcott.activitytracker.app.feed

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.calendar.DateRange
import io.github.solcott.activitytracker.app.calendar.GridCell
import io.github.solcott.activitytracker.app.calendar.MonthGrid
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime

/** One month of a batch's activities (feed/import-cards): its heading ("Nov 2025") and its activities, in the order loaded. */
@Immutable data class ImportBatchMonth(val key: String, val heading: AppText, val activities: ImmutableList<ActivityView>)

/** What the batch page says and how it groups its activities, for the shared and the native page (dev/shared-display-text). */
object ImportBatchTexts {
    /** The page's title: who imported the batch, as its card showed them. */
    fun title(state: ImportBatchState): AppText = AppText.named("import_batch_title", LabelText.name(state.name))

    /** [state]'s loaded activities by month, as [months] groups them. */
    fun months(state: ImportBatchState, zone: TimeZone): List<ImportBatchMonth> = months(state.activities.items, zone)

    /** [activities] by month of their start in the viewer's [zone], in the order they come (newest started first, as loaded). */
    fun months(activities: List<ActivityView>, zone: TimeZone): List<ImportBatchMonth> =
        activities
            .groupBy { it.effectiveRecord().startedAt.toLocalDateTime(zone).date.let { d -> d.year to d.month.number } }
            .map { (month, inMonth) ->
                val (year, number) = month
                ImportBatchMonth(
                    key = "month-$year-$number",
                    heading = DateText.monthYear(year, number),
                    activities = inMonth.toImmutableList(),
                )
            }

    /** The day [activity] started on its own clock (its UTC offset, else UTC): where the grid marks it. */
    fun day(activity: ActivityView): LocalDate {
        val record = activity.effectiveRecord()
        return MonthGrid.dayOf(record.startedAt.epochSeconds, record.utcOffset ?: 0)
    }

    /** [activities] whose day is in [range]; all of them with none. */
    fun inRange(activities: List<ActivityView>, range: DateRange?): List<ActivityView> =
        if (range == null) activities else activities.filter { day(it) in range }

    /** The months the loaded activities started in, oldest first: the grid's steps. */
    fun gridMonths(state: ImportBatchState): ImmutableList<LocalDate> = MonthGrid.months(state.activities.items.map(::day))

    /** The month the grid shows: the one chosen, else the newest loaded. */
    fun gridMonth(state: ImportBatchState): LocalDate? = state.month ?: gridMonths(state).lastOrNull()

    /** The grid's cells for the month shown, a dot on each day with a loaded activity, the range marked. */
    fun cells(state: ImportBatchState): ImmutableList<GridCell> {
        val month = gridMonth(state) ?: return MonthGrid.noCells
        return MonthGrid.cells(month, MonthGrid.marks(state.activities.items.map(::day), emptyList()), state.pick.range)
    }

    /** The month before or after the one shown among the loaded ones; null at either end. */
    fun step(state: ImportBatchState, forward: Boolean): LocalDate? =
        gridMonth(state)?.let { MonthGrid.step(gridMonths(state), it, forward) }

    /** "4 of 14 shown" while a range narrows the list; null otherwise. */
    fun shownCount(state: ImportBatchState): AppText? =
        state.pick.range?.let { MonthGrid.shown(state.shown.size, state.activities.items.size) }

    /**
     * Whether another page should load for the range: it starts before the oldest activity loaded (newest come first) and more are left to
     * load.
     */
    fun needsMoreFor(state: ImportBatchState): Boolean {
        val range = state.pick.range
        val oldest = state.activities.items.lastOrNull()?.let(::day)
        return range != null && oldest != null && range.start < oldest && state.activities.canLoadMore
    }
}
