package io.github.solcott.activitytracker.app.calendar

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * One day of a week strip (DESIGN.md "Week strip"): its initial over a mark, bold [today], muted when [past], ringed when [marked]. A
 * marked day is a button that [spoken] names ("Saturday: Saturday ride"); an unmarked one is part of the strip's one description.
 */
@Immutable
data class WeekDay(
    val date: LocalDate,
    val label: AppText,
    val today: Boolean,
    val past: Boolean,
    val marked: Boolean,
    val spoken: AppText?,
)

/** A week from Monday to Sunday, each day marked by what it holds: the rules the shared and the native strips lay out. */
object WeekStrip {
    /** The Monday of [day]'s week. */
    fun monday(day: LocalDate): LocalDate = day.minus(DatePeriod(days = day.dayOfWeek.isoDayNumber - 1))

    /** Whether [day] falls in the week holding [today], Monday to Sunday. */
    fun inWeek(day: LocalDate, today: LocalDate): Boolean {
        val first = monday(today)
        return day >= first && day < first.plus(DatePeriod(days = DAYS_PER_WEEK))
    }

    /** [today]'s week from Monday, each day in [marks] ringed and named by what it holds. */
    fun days(today: LocalDate, marks: Map<LocalDate, AppText>): ImmutableList<WeekDay> {
        val first = monday(today)
        return (0 until DAYS_PER_WEEK)
            .map { offset ->
                val date = first.plus(DatePeriod(days = offset))
                val mark = marks[date]
                WeekDay(
                    date = date,
                    label = AppText.named("weekday_initial_${offset + 1}"),
                    today = date == today,
                    past = date < today,
                    marked = mark != null,
                    spoken = mark?.let { AppText.named("week_strip_day", weekdayName(date), it) },
                )
            }
            .toImmutableList()
    }

    /** [day]'s weekday in full: "Saturday". */
    fun weekdayName(day: LocalDate): AppText = DateText.weekdayLong(day)

    private const val DAYS_PER_WEEK = 7
}
