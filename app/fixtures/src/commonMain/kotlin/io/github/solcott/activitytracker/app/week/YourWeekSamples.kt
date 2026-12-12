package io.github.solcott.activitytracker.app.week

import io.github.solcott.activitytracker.data.activity.WeekDay
import io.github.solcott.activitytracker.data.activity.WeekSummary
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** The athlete's week as the Your week card (ui/app-shell) draws it, in the week of `Fixed.NOW` (Monday, June 1, 2026). */
object YourWeekSamples {
    private val monday = LocalDate(2026, 6, 1)

    /** One day: [time] over [activities] activities and [meters]. */
    private data class Day(val time: Duration, val meters: Long, val activities: Int = 1)

    private fun week(today: LocalDate, thisWeek: Map<Int, Day>, lastWeek: Map<Int, Day> = lastWeek()): WeekSummary {
        fun days(start: LocalDate, days: Map<Int, Day>) =
            List(WeekSummary.DAYS) { offset ->
                val date = start.plus(DatePeriod(days = offset))
                days[offset]?.let { WeekDay(date, it.time, it.meters, it.activities) } ?: WeekDay(date)
            }
        return WeekSummary(today, days(monday, thisWeek), days(monday.plus(DatePeriod(days = -WeekSummary.DAYS)), lastWeek))
    }

    /** Last week: three runs and a long ride, its longest day Saturday's 3 h. */
    @Suppress("MagicNumber") // A sample week's days, times and distances, as written.
    private fun lastWeek() =
        mapOf(
            0 to Day(48.minutes, 8_400),
            2 to Day(1.hours + 28.minutes, 14_200),
            3 to Day(35.minutes, 6_000),
            5 to Day(3.hours, 72_000),
        )

    /** Thursday, four activities on three days: 6 h 12, 31.4 mi (50.5 km) and 4. */
    val full: WeekSummary =
        week(
            today = monday.plus(DatePeriod(days = 3)),
            thisWeek =
                mapOf(
                    0 to Day(1.hours + 10.minutes, 12_100),
                    2 to Day(2.hours + 50.minutes, 26_000),
                    3 to Day(2.hours + 12.minutes, 12_430, activities = 2),
                ),
        )

    /** Monday morning before any activity: the card folds to one line. */
    val folded: WeekSummary = week(today = monday, thisWeek = emptyMap())

    /** Friday, one 32-minute run on Wednesday; last week's longest day was Wednesday's 1 h 28. */
    val oneRun: WeekSummary =
        week(
            today = monday.plus(DatePeriod(days = 4)),
            thisWeek = mapOf(2 to Day(32.minutes, 5_100)),
            lastWeek = mapOf(2 to Day(1.hours + 28.minutes, 14_200)),
        )

    /** Saturday, a 3 h 30 ride today, longer than any day of either week, after two runs. */
    val bestDay: WeekSummary =
        week(
            today = monday.plus(DatePeriod(days = 5)),
            thisWeek =
                mapOf(
                    0 to Day(1.hours + 10.minutes, 12_100),
                    2 to Day(45.minutes, 8_000),
                    5 to Day(3.hours + 30.minutes, 90_000),
                ),
        )

    /**
     * Friday's ride (ui/web-shell): 45 min Monday, 1 h 12 Tuesday, nothing Wednesday, 50 min Thursday and a 1 h 35 ride today, Friday; the
     * sky's tallest near peak. Last week is the three runs and the long ride.
     */
    val fridaysRide: WeekSummary =
        week(
            today = monday.plus(DatePeriod(days = 4)),
            thisWeek =
                mapOf(
                    0 to Day(45.minutes, 8_000),
                    1 to Day(1.hours + 12.minutes, 13_000),
                    3 to Day(50.minutes, 9_000),
                    4 to Day(1.hours + 35.minutes, 40_000),
                ),
        )

    /** A new athlete's: nothing this week or last, so the sky keeps its default ranges. */
    val empty: WeekSummary = week(today = monday.plus(DatePeriod(days = 2)), thisWeek = emptyMap(), lastWeek = emptyMap())
}
