package io.github.solcott.activitytracker.app.goals

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.formatWhole
import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.GoalHistorySummary
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMeasure
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.goalDate
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.lexicon.app.repeats
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.number
import kotlinx.datetime.plus

/** The words the goal screens show (goals/goals-page), chosen once for the Compose and SwiftUI screens (dev/shared-display-text). */
@Suppress("TooManyFunctions") // One function per line of text the screens show.
object GoalTexts {
    private const val SECONDS_PER_HOUR = 3600
    private const val SECONDS_PER_MINUTE = 60

    /** "Goals". */
    val title: AppText = AppText.named("goals_title")

    /** A goal's name: the athlete's, else one built from its kind and target ("Run 40 km a week"), or "A goal from a newer version". */
    @Suppress("ReturnCount") // Each missing part returns as soon as it shows.
    fun name(record: GoalRecord, units: UnitSystem): AppText {
        record.name
            ?.takeIf { it.isNotBlank() }
            ?.let {
                return AppText.written(it)
            }
        if (!record.known) return newerVersion
        val sport = sportsWord(record.sports)
        val target = record.targets?.lastOrNull()?.value ?: 0
        return when (record.kind) {
            GoalKind.MARK -> MarkTexts.name(record)
            GoalKind.EVENT ->
                goalDate(record.event?.date)?.let { AppText.named("goal_name_event", DateText.of(it)) } ?: AppText.named("goal_kind_event")
            GoalKind.SESSIONS ->
                if (record.repeats) {
                    AppText.named("goal_name_every", sessions(record.sports, target), every(record.every))
                } else {
                    AppText.named("goal_name_span", sessions(record.sports, target), span(record))
                }
            else ->
                if (record.repeats) {
                    AppText.named("goal_name_volume_every", sport, amount(record.measure, target.toLong(), units), every(record.every))
                } else {
                    AppText.named("goal_name_volume_span", sport, amount(record.measure, target.toLong(), units), span(record))
                }
        }
    }

    /** What a goal of a kind this version doesn't know is listed as. */
    val newerVersion: AppText = AppText.named("goal_newer_version")

    /** The kicker over a goal's name: its sports and how often ("Run · Every week"), or an event's date; UIs set it in capitals. */
    fun kicker(record: GoalRecord): AppText =
        when {
            record.kind == GoalKind.EVENT -> goalDate(record.event?.date)?.let(DateText::of) ?: AppText.named("goal_kind_event")
            record.kind == GoalKind.MARK -> MarkTexts.subject(record.mark?.subject)
            record.repeats -> AppText.dotted(sportsWord(record.sports), AppText.named("goal_every_${record.every}"))
            else -> AppText.dotted(sportsWord(record.sports), span(record))
        }

    /** The sports a goal counts, joined, or "Every sport". */
    fun sportsWord(sports: List<String>?): AppText = LabelText.sports(sports.orEmpty(), AppText.named("goal_every_sport"))

    /** "a week", "a month", "a year". */
    fun every(every: String?): AppText = AppText.Named("goal_a_$every", fallback = AppText.written(every.orEmpty()))

    /** A one-span goal's dates in its name: "in December", "in 2027", or "Dec 1 to Feb 28". */
    fun span(record: GoalRecord): AppText = span(record.start, record.end)

    /** Dates from [start] to [end] in a name: "in December", "in 2027", or "Dec 1 to Feb 28". */
    fun span(start: String?, end: String?): AppText =
        when (val whole = wholeSpan(start, end)) {
            null -> spanDates(start, end)
            else -> AppText.named("goal_in_span", whole)
        }

    /** A one-span goal's dates as a title: "December", "2027", or "Dec 1 to Feb 28". */
    fun spanTitle(record: GoalRecord): AppText = spanTitle(record.start, record.end)

    /** Dates from [start] to [end] as a title: "December", "2027", or "Dec 1 to Feb 28". */
    fun spanTitle(start: String?, end: String?): AppText = wholeSpan(start, end) ?: spanDates(start, end)

    // A whole month or year, by its name; null for other dates.
    @Suppress("ReturnCount") // Each missing part returns as soon as it shows.
    private fun wholeSpan(startDate: String?, endDate: String?): AppText? {
        val start = goalDate(startDate) ?: return null
        val end = goalDate(endDate) ?: return null
        return when {
            start.day == 1 && start.month == end.month && start.year == end.year && end.plusDays(1).month != end.month ->
                AppText.named("month_long_${start.month.number}")
            start.day == 1 && start.month.number == 1 && end.month.number == DECEMBER && end.day == LAST_DAY && start.year == end.year ->
                AppText.written(start.year.toString())
            else -> null
        }
    }

    @Suppress("ReturnCount") // Each missing part returns as soon as it shows.
    private fun spanDates(startDate: String?, endDate: String?): AppText {
        val start = goalDate(startDate) ?: return AppText.written("")
        val end = goalDate(endDate) ?: return DateText.of(start)
        return AppText.named("goal_dates", DateText.of(start), DateText.of(end))
    }

    /** A volume in its measure's unit: distance in km or mi, moving time in hours and minutes, elevation in m or ft. */
    fun amount(measure: String?, value: Long, units: UnitSystem): AppText =
        when (measure) {
            GoalMeasure.MOVING_TIME -> time(value)
            GoalMeasure.ELEVATION_GAIN -> StatText.elevation(value.toDouble(), units)
            else -> StatText.distance(value.toDouble(), units, 0)
        }

    /** A length of time as hours and minutes: "5 h", "5 h 20 min", "40 min". */
    fun time(seconds: Long): AppText {
        val hours = seconds / SECONDS_PER_HOUR
        val minutes = (seconds % SECONDS_PER_HOUR) / SECONDS_PER_MINUTE
        return when {
            hours == 0L -> AppText.named("goal_time_min", AppText.whole(minutes))
            minutes == 0L -> AppText.named("goal_time_h", AppText.whole(hours))
            else -> AppText.named("goal_time_h_min", AppText.whole(hours), AppText.whole(minutes))
        }
    }

    /** A number of sessions in the sports' own word: "3 runs", "1 ride", "4 sessions". */
    fun sessions(sports: List<String>?, count: Int): AppText = AppText.count("goal_sessions_${sessionWord(sports)}", count)

    private fun sessionWord(sports: List<String>?): String =
        when (sports?.singleOrNull()) {
            Sport.RUN -> "run"
            Sport.RIDE -> "ride"
            Sport.SWIM -> "swim"
            Sport.WALK -> "walk"
            Sport.HIKE -> "hike"
            else -> "any"
        }

    /** A period's value in the goal's measure: "22 km", "2 runs". */
    fun value(record: GoalRecord, value: Long, units: UnitSystem): AppText =
        when (record.kind) {
            GoalKind.SESSIONS -> sessions(record.sports, value.toInt())
            GoalKind.MARK -> MarkTexts.value(record.mark?.subject, value)
            else -> amount(record.measure, value, units)
        }

    /** "22 of 40 km"; for sessions "2 of 3 runs"; for a mark its best against its target ([MarkTexts.progress]). */
    fun progress(record: GoalRecord, period: GoalPeriodView, units: UnitSystem): AppText =
        if (record.kind == GoalKind.MARK) MarkTexts.progress(record, period)
        else
            AppText.named(
                "goal_progress",
                progressNumber(record, period.value.toLong(), units),
                value(record, period.target.toLong(), units),
            )

    private fun progressNumber(record: GoalRecord, value: Long, units: UnitSystem): AppText =
        if (record.kind == GoalKind.SESSIONS) AppText.whole(value) else number(record.measure, value, units)

    /** The number before "of" in a volume's progress, without its unit: "3,920", "5 h 20 min", "1,200". */
    fun number(measure: String?, value: Long, units: UnitSystem): AppText =
        when (measure) {
            GoalMeasure.MOVING_TIME -> time(value)
            GoalMeasure.ELEVATION_GAIN -> AppText.whole(UnitConversions.toElevationUnit(value.toDouble(), units).roundToLong())
            else -> AppText.written(formatWhole(UnitConversions.toDistanceUnit(value.toDouble(), units).roundToLong()))
        }

    /** What's left of a period: "18 km", "1 run"; null once met. */
    fun left(record: GoalRecord, period: GoalPeriodView, units: UnitSystem): AppText? {
        val left = period.target.toLong() - period.value.toLong()
        return if (left <= 0) null else value(record, left, units)
    }

    /**
     * This week's sentence over [goals], the weekly goals the card shows, with [today] in the week ending on [end]: what's left across the
     * ones that count and the days left ("18 km and 1 run to go, 3 days left"), or that they're all met ("Both weekly goals met, a day to
     * spare"). Skipped and paused goals are left out; null when none counts.
     */
    @Suppress("ReturnCount") // Each missing part returns as soon as it shows.
    fun weekSentence(goals: List<GoalView>, today: LocalDate, end: LocalDate, units: UnitSystem): AppText? {
        val counting = goals.mapNotNull { goal ->
            goal.current?.takeIf { it.outcome != GoalOutcome.SKIPPED && it.outcome != GoalOutcome.PAUSED }?.let { goal to it }
        }
        if (counting.isEmpty()) return null
        val daysLeft = today.daysUntil(end).coerceAtLeast(0)
        val left = counting.mapNotNull { (goal, period) -> left(goal.record, period, units) }
        if (left.isEmpty()) {
            val met =
                when (counting.size) {
                    1 -> AppText.named("goal_week_met_one")
                    2 -> AppText.named("goal_week_met_both")
                    else -> AppText.named("goal_week_met_all", AppText.whole(counting.size))
                }
            return if (daysLeft == 0) met else AppText.named("goal_week_met_spare", met, AppText.count("goal_days_to_spare", daysLeft))
        }
        val joined = left.reduce { list, next -> AppText.named("goal_and_pair", list, next) }
        return if (daysLeft == 0) {
            AppText.named("goal_week_left_today", joined)
        } else {
            AppText.named("goal_week_left", joined, AppText.count("goal_days_left", daysLeft))
        }
    }

    /**
     * This week's sentence when none of [goals] counts: "Paused until Dec 24" (the earliest end) when all are paused, "Skipped this week"
     * when all are skipped, else "Nothing due this week".
     */
    fun weekSetAside(goals: List<GoalView>): AppText =
        when {
            goals.isNotEmpty() && goals.all { it.isPaused } ->
                paused(goals.mapNotNull { goal -> goal.pausedUntil?.takeIf { goalDate(it) != null } }.minOrNull())
            goals.isNotEmpty() && goals.all { it.isSkipped } -> skipped(GoalEvery.WEEK)
            else -> AppText.named("goal_week_nothing_due")
        }

    /** What's left of [goals] this week, without the days: "18 km and 1 run to go"; null when all are met or none counts. */
    fun weekLeft(goals: List<GoalView>, units: UnitSystem): AppText? =
        goals
            .mapNotNull { goal -> goal.current?.takeIf { goal.counts }?.let { left(goal.record, it, units) } }
            .reduceOrNull { list, next -> AppText.named("goal_and_pair", list, next) }
            ?.let { AppText.named("goal_to_go", it) }

    /** The This week card's kicker: "This week · Dec 7–13"; UIs set it in capitals. */
    fun weekKicker(start: LocalDate, end: LocalDate): AppText = AppText.dotted(AppText.named("goal_this_week"), dates(start, end))

    /** A period's dates: "Dec 7–13", "Nov 30–Dec 6", "Dec 2026". */
    fun dates(start: LocalDate, end: LocalDate): AppText =
        when {
            start.month == end.month && start.year == end.year && start.day == 1 && end.plusDays(1).month != end.month ->
                DateText.monthYear(start.year, start.month.number)
            start.month == end.month ->
                AppText.named("goal_dates_same_month", DateText.monthDay(start.month.number, start.day), AppText.whole(end.day))
            else ->
                AppText.named(
                    "goal_dates_range",
                    DateText.monthDay(start.month.number, start.day),
                    DateText.monthDay(end.month.number, end.day),
                )
        }

    /**
     * How a one-span goal stands against even pace on [today] ("3 days ahead", "2 days behind", "On pace"), from its [period]'s value and
     * target; null before it starts or once it ends.
     */
    @Suppress("ReturnCount") // Each missing part returns as soon as it shows.
    fun pace(period: GoalPeriodView, today: LocalDate): AppText? {
        val start = goalDate(period.start) ?: return null
        val end = goalDate(period.end) ?: return null
        val length = start.daysUntil(end) + 1
        val elapsed = start.daysUntil(today) + 1
        if (elapsed <= 0 || elapsed > length || period.target <= 0) return null
        val perDay = period.target.toDouble() / length
        val ahead = (period.value / perDay - elapsed).roundToInt()
        return when {
            ahead > 0 -> AppText.count("goal_days_ahead", ahead)
            ahead < 0 -> AppText.count("goal_days_behind", -ahead)
            else -> AppText.named("goal_on_pace")
        }
    }

    /** [goal]'s bar: its current value as a share of the target, 0 with no period or target. */
    fun share(goal: GoalView): Double = goal.current?.let { share(it) } ?: 0.0

    /** [period]'s value as a share of its target, 0 to 1 (0 with no target): a goal's or a club goal's bar. */
    fun share(period: GoalPeriodView): Double = if (period.target > 0) (period.value.toDouble() / period.target).coerceIn(0.0, 1.0) else 0.0

    /** Where even pace stands on [goal]'s bar on [today] ([paceShare] of its current period); null with none. */
    fun paceShare(goal: GoalView, today: LocalDate): Double? = goal.current?.let { paceShare(it, today) }

    /** Where even pace stands on [period]'s bar on [today], as a share of the target; null outside the period. */
    @Suppress("ReturnCount") // No start, no end, or today outside the period.
    fun paceShare(period: GoalPeriodView, today: LocalDate): Double? {
        val start = goalDate(period.start) ?: return null
        val end = goalDate(period.end) ?: return null
        if (today < start || today > end) return null
        return (start.daysUntil(today) + 1).toDouble() / (start.daysUntil(end) + 1)
    }

    /** A one-span goal's line on its card: "248 km · 3 days ahead". */
    fun spanLine(goal: GoalView, today: LocalDate, units: UnitSystem): AppText? {
        val period = goal.current ?: return null
        val figure = value(goal.record, period.value.toLong(), units)
        return pace(period, today)?.let { AppText.dotted(figure, it) } ?: figure
    }

    /** An event's line: its target time and distance, and the weeks to go ("3:30:00 · 42.2 km · 21 weeks to go"). */
    @Suppress("ReturnCount") // Each missing part returns as soon as it shows.
    fun eventLine(record: GoalRecord, today: LocalDate, units: UnitSystem): AppText? {
        val event = record.event ?: return null
        val date = goalDate(event.date) ?: return null
        val parts =
            listOfNotNull(
                event.time?.let { AppText.written(StatText.duration(it.toLong())) },
                event.distance?.let { StatText.distance(it.toDouble(), units, 1) },
                weeksToGo(today, date),
            )
        return AppText.dotted(parts)
    }

    private fun weeksToGo(today: LocalDate, date: LocalDate): AppText? {
        val days = today.daysUntil(date)
        return when {
            days < 0 -> null
            days == 0 -> AppText.named("goal_event_today")
            days < DAYS_PER_WEEK -> AppText.count("goal_days_to_go", days)
            else -> AppText.count("goal_weeks_to_go", days / DAYS_PER_WEEK)
        }
    }

    /** When a goal that hasn't started begins: "Starts Jan 4". */
    fun starts(record: GoalRecord): AppText? = goalDate(record.start)?.let { AppText.named("goal_starts", DateText.of(it)) }

    /** "Paused until Jan 4", or "Paused" with no end. */
    fun paused(until: String?): AppText =
        goalDate(until)?.let { AppText.named("goal_paused_until", DateText.of(it)) } ?: AppText.named("goal_paused")

    /** "Skipped this week" (month, year). */
    fun skipped(every: String?): AppText = AppText.Named("goal_skipped_$every", fallback = AppText.named("goal_skipped"))

    /** The Skip choice: "Skip this week" (month, year). */
    fun skipChoice(every: String?): AppText = AppText.Named("goal_skip_$every", fallback = AppText.named("goal_skip"))

    /** Under the Skip choice: the period's dates and that the run carries on ("Dec 7–13 · Your run of met weeks carries on"). */
    fun skipHelp(every: String?, start: LocalDate, end: LocalDate): AppText =
        AppText.dotted(dates(start, end), AppText.Named("goal_skip_help_$every", fallback = AppText.named("goal_skip_help")))

    /** A repeating goal's history headline, "Met 7 of 9 counted"; null before any period has an outcome. */
    fun historyHeadline(summary: GoalHistorySummary?): AppText? {
        if (summary == null || listOf(summary.counted, summary.skipped, summary.paused).all { it == 0 }) return null
        return AppText.named("goal_history_met", AppText.whole(summary.met), AppText.whole(summary.counted))
    }

    /**
     * The line under the headline: "2 skipped · 1 paused · 3 in a row", leaving out the parts that are zero; null with none. Apart from the
     * headline, so a narrow window wraps neither into the other.
     */
    fun historyDetail(summary: GoalHistorySummary?, run: Int?): AppText? {
        summary ?: return null
        val parts =
            listOfNotNull(
                AppText.countOrNull("goal_history_skipped", summary.skipped),
                AppText.countOrNull("goal_history_paused", summary.paused),
                run?.takeIf { it > 1 }?.let { AppText.named("goal_history_run", AppText.whole(it)) },
            )
        return parts.takeIf { it.isNotEmpty() }?.let { AppText.dotted(it) }
    }

    /** A repeating goal with no finished period yet: "Your first week ends Sun, Dec 13". */
    fun firstPeriodEnds(every: String?, end: LocalDate): AppText {
        val day = DateText.weekdayDate(end)
        return AppText.Named("goal_history_first_$every", persistentListOf(day), fallback = AppText.named("goal_history_first", day))
    }

    /** A date in a figure or on an axis: "Nov 23" within [today]'s year, "Nov 23, 2025" outside it. */
    fun shortDate(date: LocalDate, today: LocalDate): AppText =
        if (date.year == today.year) DateText.monthDay(date.month.number, date.day) else DateText.of(date)

    /** The history's figures as stat blocks, value over label: average, best (its date under it) and when it started. */
    fun figures(record: GoalRecord, summary: GoalHistorySummary?, today: LocalDate, units: UnitSystem): List<LabeledText> {
        val every = record.every
        return listOfNotNull(
            summary
                ?.takeIf { it.counted > 0 }
                ?.let {
                    LabeledText(
                        label = AppText.Named("goal_figure_average_$every", fallback = AppText.named("goal_figure_average")),
                        value = value(record, it.average.toLong(), units),
                    )
                },
            summary
                ?.takeIf { it.best > 0 && goalDate(it.bestStart) != null }
                ?.let {
                    LabeledText(
                        label = AppText.Named("goal_figure_best_$every", fallback = AppText.named("goal_figure_best")),
                        value = value(record, it.best.toLong(), units),
                    )
                },
            goalDate(record.start)?.let { LabeledText(label = AppText.named("goal_figure_started"), value = shortDate(it, today)) },
        )
    }

    /**
     * What a screen reader says for the recent periods' bars: "Last 8 weeks: 40 km met 6 times", or "…: met no times". One sentence for the
     * whole chart.
     */
    fun recentChart(record: GoalRecord, periods: List<GoalPeriodView>, units: UnitSystem): AppText {
        val met = periods.count { it.outcome == GoalOutcome.MET }
        val target = record.targets?.lastOrNull()?.value?.toLong() ?: 0
        return AppText.named(
            "goal_chart_recent",
            AppText.count("goal_last_${record.every}", periods.size),
            value(record, target, units),
            AppText.count("goal_met_times", met),
        )
    }

    /** What a screen reader says for a one-span goal's chart: "December: 248 of 600 km, 3 days ahead". */
    fun paceChart(goal: GoalView, today: LocalDate, units: UnitSystem): AppText? {
        val period = goal.current ?: return null
        val line = progress(goal.record, period, units)
        val head = AppText.named("goal_chart_pace", spanTitle(goal.record), line)
        return pace(period, today)?.let { AppText.named("goal_chart_pace_standing", head, it) } ?: head
    }

    /** A bar or tile as its goal, value and target, for a screen reader: "Run 40 km a week: 22 of 40 km". */
    fun barDescription(goal: GoalView, units: UnitSystem): AppText {
        val name = name(goal.record, units)
        val period = goal.current ?: return name
        return AppText.named("goal_bar_description", name, progress(goal.record, period, units))
    }

    /** That a change to the goal hasn't reached the athlete's server yet. */
    val saveWaiting: AppText = AppText.named("goal_save_waiting")

    /** The empty page's lines: the athlete's own, which go on to the kinds of goal, and anyone else's, who is served none. */
    val emptyTitle: AppText = AppText.named("goals_empty_title")
    val emptyLine: AppText = AppText.named("goals_empty_line")
    val othersEmptyTitle: AppText = AppText.named("goals_empty_others_title")
    val othersEmptyLine: AppText = AppText.named("goals_empty_others_line")

    /** An example per kind on the empty page: "Run 40 km a week", "Run 3 times a week", "Salt Lake Marathon on May 3". */
    fun kindName(kind: String): AppText = AppText.Named("goal_kind_$kind", fallback = newerVersion)

    fun kindExample(kind: String, units: UnitSystem): AppText {
        val fallback = AppText.Named("goal_kind_example_$kind", fallback = AppText.written(""))
        // A distance example in the athlete's units: 25 mi is the round figure near 40 km.
        return if (units == UnitSystem.Imperial) AppText.Named("goal_kind_example_${kind}_imperial", fallback = fallback) else fallback
    }

    /** A card's heading: "Distance & time" or "Events". */
    fun cardTitle(card: GoalCardKind): AppText = AppText.named("goal_card_${card.name.lowercase()}")

    private const val DAYS_PER_WEEK = 7
    private const val DECEMBER = 12
    private const val LAST_DAY = 31

    private fun LocalDate.plusDays(days: Int): LocalDate = plus(days, DateTimeUnit.DAY)

    /** Which periods [GoalEvery] lists, in order. */
    val everyOptions: ImmutableList<String> = persistentListOf(GoalEvery.WEEK, GoalEvery.MONTH, GoalEvery.YEAR)
}
