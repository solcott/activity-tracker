package io.github.solcott.activitytracker.app.calendar

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_MINUTE
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/** Two days, [start] on or before [end], and every day between: what a month grid's range filters a list to. */
@Immutable
data class DateRange(val start: LocalDate, val end: LocalDate) {
    operator fun contains(day: LocalDate): Boolean = day in start..end

    companion object {
        /** The days from [a] to [b], whichever comes first. */
        fun between(a: LocalDate, b: LocalDate): DateRange = if (a <= b) DateRange(a, b) else DateRange(b, a)
    }
}

/** One day of a month grid that holds items: how many, and of those how many need a decision (a duplicate). */
@Immutable
data class GridDay(val date: LocalDate, val items: Int, val decisions: Int) {
    /** A dot marks an ordinary item. */
    val dot: Boolean
        get() = items > decisions

    /** A diamond marks one that needs a decision, apart from the dots by shape, not colour (DESIGN.md "Month grid"). */
    val diamond: Boolean
        get() = decisions > 0
}

/** One cell of a month's grid: the day, or none before the first and after the last; and what it holds and whether it's in the range. */
@Immutable
data class GridCell(val date: LocalDate?, val marks: GridDay?, val inRange: Boolean, val rangeEnd: Boolean) {
    /** The day of the month as written, for the cell's number. */
    val label: String
        get() = date?.day?.toString().orEmpty()
}

/** The range being chosen on a grid: the first tap's day, waiting for the second, and the range once both are tapped. */
@Immutable
data class RangePick(val anchor: LocalDate? = null, val range: DateRange? = null) {
    /** After tapping [day]: a first tap filters to that day and waits; a second makes the range from the first; a third starts over. */
    fun tap(day: LocalDate): RangePick =
        if (anchor == null) RangePick(anchor = day, range = DateRange(day, day))
        else RangePick(anchor = null, range = DateRange.between(anchor, day))

    companion object {
        val None = RangePick()
    }
}

/**
 * A month grid over a dated list (DESIGN.md "Month grid"): one month at a time, the months that hold items a step apart, each day marked by
 * what it holds, a tapped range's ends and the days between shown, and the count shown. The shared and the native grids lay it out; the
 * rules are here once.
 */
object MonthGrid {
    /** The day [epochSeconds] falls on, on the clock [utcOffsetMinutes] from UTC: an item's own day. */
    fun dayOf(epochSeconds: Long, utcOffsetMinutes: Int): LocalDate =
        Instant.fromEpochSeconds(epochSeconds).toLocalDateTime(UtcOffset(seconds = utcOffsetMinutes * SECONDS_PER_MINUTE).asTimeZone()).date

    /** The first day of each month that holds one of [days], oldest first: the months the grid steps through. */
    fun months(days: Collection<LocalDate>): ImmutableList<LocalDate> =
        days.map { LocalDate(it.year, it.month, 1) }.distinct().sorted().toImmutableList()

    /** The month after or before [month] among [months], or null at either end. */
    fun step(months: List<LocalDate>, month: LocalDate, forward: Boolean): LocalDate? {
        val index = months.indexOf(month)
        if (index < 0) return months.firstOrNull()
        return months.getOrNull(if (forward) index + 1 else index - 1)
    }

    /**
     * [month]'s cells, Monday first, a week to a row, with blanks before the first day and after the last; each day with its [marks] and
     * whether it's in [range].
     */
    fun cells(month: LocalDate, marks: Map<LocalDate, GridDay>, range: DateRange?): ImmutableList<GridCell> {
        val first = LocalDate(month.year, month.month, 1)
        val days = first.daysUntil(first.plus(DatePeriod(months = 1)))
        val lead = first.dayOfWeek.isoDayNumber - DayOfWeek.MONDAY.isoDayNumber
        val cells = mutableListOf<GridCell>()
        repeat(lead) { cells += GridCell(null, null, inRange = false, rangeEnd = false) }
        repeat(days) { offset ->
            val day = first.plus(DatePeriod(days = offset))
            cells += GridCell(day, marks[day], range?.contains(day) == true, range != null && (day == range.start || day == range.end))
        }
        while (cells.size % DAYS_PER_WEEK != 0) cells += GridCell(null, null, inRange = false, rangeEnd = false)
        return cells.toImmutableList()
    }

    /** The weekday initials over the grid's columns, Monday first. */
    val weekdays: ImmutableList<AppText> = (1..DAYS_PER_WEEK).map { AppText.named("weekday_initial_$it") }.toImmutableList()

    /** The month's heading: "Sep 2024". */
    fun title(month: LocalDate): AppText = DateText.monthYear(month.year, month.month.ordinal + 1)

    /** The range's chip: "Sep 17 – 21", "Sep 28 – Oct 3", or one day, "Sep 17". */
    fun rangeLabel(range: DateRange): AppText {
        val start = DateText.monthDay(range.start.month.ordinal + 1, range.start.day)
        if (range.start == range.end) return start
        val end =
            if (range.end.month == range.start.month && range.end.year == range.start.year) AppText.written(range.end.day.toString())
            else DateText.monthDay(range.end.month.ordinal + 1, range.end.day)
        return AppText.named("month_grid_range", start, end)
    }

    /** How many of the list show under the range: "4 of 14 shown". */
    fun shown(shown: Int, total: Int): AppText =
        AppText.named("month_grid_shown", AppText.whole(shown.toLong()), AppText.whole(total.toLong()))

    /** What the legend under the grid names its marks. */
    val dotLegend: AppText = AppText.named("month_grid_legend_dot")
    val diamondLegend: AppText = AppText.named("month_grid_legend_diamond")
    val showAll: AppText = AppText.named("month_grid_show_all")
    val clearRange: AppText = AppText.named("month_grid_clear")
    val previousMonth: AppText = AppText.named("month_grid_previous")
    val nextMonth: AppText = AppText.named("month_grid_next")

    /** What a screen reader says for a day with marks: "Sep 17, 2024: 2 activities, 1 duplicate". */
    fun spoken(cell: GridCell): AppText? = cell.date?.let { day -> cell.marks?.let { spokenWithMarks(day, it) } ?: DateText.of(day) }

    private fun spokenWithMarks(day: LocalDate, marks: GridDay): AppText {
        val items = AppText.count("month_grid_items", marks.items)
        val said =
            if (marks.decisions > 0) {
                AppText.named("activity_form_line", items, AppText.count("month_grid_decisions", marks.decisions))
            } else {
                items
            }
        return AppText.named("month_grid_day", DateText.of(day), said)
    }

    /** The marks for [days] (one per item), [decisions] saying which of those items need a decision, in the same order. */
    fun marks(days: List<LocalDate>, decisions: List<Boolean>): Map<LocalDate, GridDay> =
        days.indices.groupBy({ days[it] }, { decisions.getOrElse(it) { false } }).mapValues { (day, needs) ->
            GridDay(day, needs.size, needs.count { it })
        }

    /** None, for a default. */
    val noCells: ImmutableList<GridCell> = persistentListOf()

    private const val DAYS_PER_WEEK = 7
}
