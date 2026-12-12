package io.github.solcott.activitytracker.app.week

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.activity.WeekSummary
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.formatDecimal
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number

/** Where a day of the Your week card stands beside today. */
enum class WeekDayWhen {
    Past,
    Today,
    Future,
}

/**
 * One day's bar on the Your week card (ui/app-shell): its weekday's initial, its height as a share of full height (0 with nothing in it,
 * which the card draws as a low empty bar), where it stands beside today, and whether it had any activity.
 */
@Immutable data class WeekBar(val initial: AppText, val fraction: Double, val day: WeekDayWhen, val active: Boolean)

/**
 * What the Your week card says and draws (ui/app-shell), chosen once for Compose's `YourWeekCard` and the native one
 * (dev/shared-display-text): the kicker and the week's dates, this week's time, distance and activities in the athlete's units, the seven
 * day bars, whether it folds to one line, and the sentence a screen reader reads for it.
 */
@Suppress("TooManyFunctions") // One per piece of the card both UIs draw, and the spoken sentence's parts.
object YourWeekTexts {
    /** "Your week". */
    fun kicker(): AppText = AppText.named("your_week")

    /** "Nothing yet this week": the folded card's line. */
    fun nothingYet(): AppText = AppText.named("your_week_nothing")

    /** Whether the card folds to one line: nothing yet this week. It opens with the week's first activity. */
    fun folded(week: WeekSummary): Boolean = week.thisWeekTotals.activities == 0

    /** This week's Monday to Sunday: "Dec 8 – 14", or "Dec 29 – Jan 4" across a month. */
    fun dates(week: WeekSummary): AppText = range(week, spoken = false)

    /** This week's time: "6 h 12", or "32 min" under an hour. */
    fun time(week: WeekSummary): AppText = time(week.thisWeekTotals.movingTime)

    /** This week's distance to a tenth, in the athlete's units: "31.4 mi". */
    fun distance(week: WeekSummary, units: UnitSystem): AppText =
        StatText.distance(week.thisWeekTotals.distance.toDouble(), units, DISTANCE_DECIMALS)

    /** This week's number of activities: "4". */
    fun activities(week: WeekSummary): AppText = AppText.whole(week.thisWeekTotals.activities)

    /** The card's three figures, each value over its label: Time, Distance and Activities. */
    fun figures(week: WeekSummary, units: UnitSystem): List<LabeledText> =
        listOf(
            LabeledText(AppText.named("stat_time"), time(week)),
            LabeledText(AppText.named("stat_distance"), distance(week, units)),
            LabeledText(AppText.named("your_week_activities"), activities(week)),
        )

    /**
     * This week's seven bars, Monday first. A bar's height is its day's time over the longest day of this week or last, whichever is
     * longer, so a new best day is full height and the rest shrink to its scale.
     */
    fun bars(week: WeekSummary): List<WeekBar> {
        val longest = (week.thisWeek + week.lastWeek).maxOfOrNull { it.movingTime } ?: Duration.ZERO
        return week.thisWeek.map { day ->
            WeekBar(
                initial = AppText.named("weekday_initial_${day.date.dayOfWeek.isoDayNumber}"),
                fraction = if (longest > Duration.ZERO) (day.movingTime / longest).coerceIn(0.0, 1.0) else 0.0,
                day =
                    when {
                        day.date < week.today -> WeekDayWhen.Past
                        day.date == week.today -> WeekDayWhen.Today
                        else -> WeekDayWhen.Future
                    },
                active = day.activities > 0,
            )
        }
    }

    /**
     * What a screen reader reads for the whole card: "Your week, Dec 8 to 14: 1 hour 10 minutes, 8.7 miles, 2 activities. Active Monday and
     * Wednesday." Folded, "Your week, nothing yet this week" (its Add is a button of its own).
     */
    fun spoken(week: WeekSummary, units: UnitSystem): AppText {
        if (folded(week)) return AppText.named("your_week_spoken_folded")
        val totals = week.thisWeekTotals
        val summary =
            AppText.named(
                "your_week_spoken",
                range(week, spoken = true),
                spokenTime(totals.movingTime),
                spokenDistance(totals.distance, units),
                AppText.count("your_week_spoken_activities", totals.activities),
            )
        val days = week.thisWeek.filter { it.activities > 0 }.map { DateText.weekdayLong(it.date) }
        val active = AppText.named("your_week_spoken_active", spokenList(days))
        return AppText.named("text_sentence_pair", summary, active)
    }

    private fun range(week: WeekSummary, spoken: Boolean): AppText {
        val monday = week.thisWeek.first().date
        val sunday = week.thisWeek.last().date
        val start = DateText.monthDay(monday.month.number, monday.day)
        val end =
            if (sunday.month == monday.month) AppText.written(sunday.day.toString()) else DateText.monthDay(sunday.month.number, sunday.day)
        return if (spoken) AppText.named("your_week_spoken_range", start, end) else AppText.range(start, end)
    }

    private fun time(duration: Duration): AppText {
        val minutes = duration.inWholeMinutes
        return if (minutes < MINUTES_PER_HOUR) {
            AppText.named("your_week_minutes", AppText.written(minutes.toString()))
        } else {
            AppText.named(
                "your_week_hours_minutes",
                AppText.written((minutes / MINUTES_PER_HOUR).toString()),
                AppText.written((minutes % MINUTES_PER_HOUR).toString().padStart(2, '0')),
            )
        }
    }

    private fun spokenTime(duration: Duration): AppText {
        val minutes = duration.inWholeMinutes
        val hours = (minutes / MINUTES_PER_HOUR).toInt()
        val rest = (minutes % MINUTES_PER_HOUR).toInt()
        val hoursText = AppText.count("your_week_spoken_hours", hours)
        val minutesText = AppText.count("your_week_spoken_minutes", rest)
        return when {
            hours == 0 -> minutesText
            rest == 0 -> hoursText
            else -> AppText.named("your_week_spoken_hours_minutes", hoursText, minutesText)
        }
    }

    private fun spokenDistance(meters: Long, units: UnitSystem): AppText {
        val value = UnitConversions.toDistanceUnit(meters.toDouble(), units)
        val text = formatDecimal(value, DISTANCE_DECIMALS, trimZeros = true)
        val name =
            when (units) {
                UnitSystem.Metric -> "your_week_spoken_kilometers"
                UnitSystem.Imperial -> "your_week_spoken_miles"
            }
        val quantity = if ((value * TENTHS).roundToInt() == TENTHS) 1 else 2
        return AppText.Plural(name, quantity, persistentListOf(AppText.written(text)))
    }

    /** "Monday", "Monday and Wednesday", "Monday, Wednesday and Friday". */
    private fun spokenList(items: List<AppText>): AppText {
        val head = items.takeIf { it.size > 1 }?.let { AppText.joined(it.dropLast(1)) }
        return if (head == null) items.last() else AppText.named("your_week_spoken_and", head, items.last())
    }

    private const val DISTANCE_DECIMALS = 1
    private const val MINUTES_PER_HOUR = 60L
    private const val TENTHS = 10
}
