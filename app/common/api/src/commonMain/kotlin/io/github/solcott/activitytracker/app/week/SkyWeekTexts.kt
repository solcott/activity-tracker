package io.github.solcott.activitytracker.app.week

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.data.activity.WeekDay
import io.github.solcott.activitytracker.data.activity.WeekSummary
import kotlin.time.Duration
import kotlinx.datetime.isoDayNumber

/**
 * One day of a week as the web sky's ranges draw it (ui/web-shell): its weekday ("Fri"), its moving time in whole minutes, the label over
 * its peak ("Fri · 1 h 35 m"), and whether it is still to come, which draws as ground and shows no label.
 */
@Immutable data class SkyDayText(val label: AppText, val minutes: Int, val text: AppText, val toCome: Boolean)

/**
 * What the web sky's ranges say of the athlete's week (ui/web-shell): this week's and last week's days, and the sentence a screen reader
 * reads for them. Only for a week with an activity in it ([shows]); otherwise the sky keeps its default ranges.
 */
object SkyWeekTexts {
    /** Whether the ranges draw the week: an activity this week or last. */
    fun shows(week: WeekSummary): Boolean = week.thisWeekTotals.activities + week.lastWeekTotals.activities > 0

    /** This week's seven days, Monday first; the days after today are to come. */
    fun thisWeek(week: WeekSummary): List<SkyDayText> = week.thisWeek.map { day(it, toCome = it.date > week.today) }

    /** Last week's seven days, Monday first. */
    fun lastWeek(week: WeekSummary): List<SkyDayText> = week.lastWeek.map { day(it, toCome = false) }

    /** "This week: 4 activities, 4 h 22 m. Last week: 6 activities, 7 h". */
    fun description(week: WeekSummary): AppText =
        AppText.named(
            "sky_week_description",
            AppText.count(ACTIVITIES, week.thisWeekTotals.activities),
            time(week.thisWeekTotals.movingTime),
            AppText.count(ACTIVITIES, week.lastWeekTotals.activities),
            time(week.lastWeekTotals.movingTime),
        )

    /** A day's or week's time: "1 h 35 m", "7 h", or "35 m" (and "0 m") under an hour. */
    fun time(duration: Duration): AppText {
        val minutes = duration.inWholeMinutes
        val hours = AppText.written((minutes / MINUTES_PER_HOUR).toString())
        val rest = AppText.written((minutes % MINUTES_PER_HOUR).toString())
        return when {
            minutes < MINUTES_PER_HOUR -> AppText.named("sky_minutes", rest)
            minutes % MINUTES_PER_HOUR == 0L -> AppText.named("sky_hours", hours)
            else -> AppText.named("sky_hours_minutes", hours, rest)
        }
    }

    private fun day(day: WeekDay, toCome: Boolean): SkyDayText {
        val label = DateText.weekdayShort(day.date.dayOfWeek.isoDayNumber)
        return SkyDayText(label, day.movingTime.inWholeMinutes.toInt(), AppText.named("sky_day", label, time(day.movingTime)), toCome)
    }

    /** "4 activities": the Your week card's spoken count, the same words. */
    private const val ACTIVITIES = "your_week_spoken_activities"
    private const val MINUTES_PER_HOUR = 60L
}
