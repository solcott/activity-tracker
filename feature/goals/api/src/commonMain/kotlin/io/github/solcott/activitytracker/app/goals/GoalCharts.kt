package io.github.solcott.activitytracker.app.goals

import io.github.solcott.activitytracker.app.chart.ChartDot
import io.github.solcott.activitytracker.app.chart.ChartLine
import io.github.solcott.activitytracker.app.chart.ChartMark
import io.github.solcott.activitytracker.app.chart.ChartTick
import io.github.solcott.activitytracker.app.chart.LineChart
import io.github.solcott.activitytracker.app.chart.LinePoint
import io.github.solcott.activitytracker.app.chart.PeriodBar
import io.github.solcott.activitytracker.app.chart.PeriodBarChart
import io.github.solcott.activitytracker.app.chart.PeriodBarKind
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.data.chart.ChartAxis
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import io.github.solcott.activitytracker.lexicon.app.GoalDayValue
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.goalDate
import io.github.solcott.activitytracker.lexicon.app.markReached
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/**
 * The goal charts both UIs lay out (goals/goals-page): a repeating goal's periods as bars, and a span's running total against even pace.
 */
object GoalCharts {
    /**
     * [periods] (oldest first, the current one last) as bars against the goal's target; null with none. A bar's height is its value against
     * the larger of the target and the best period, with room above.
     */
    fun bars(record: GoalRecord, periods: List<GoalPeriodView>, units: UnitSystem, today: LocalDate): PeriodBarChart? {
        if (periods.isEmpty()) return null
        val target = periods.last().target.toDouble()
        val top = maxOf(target, periods.maxOf { it.value }.toDouble(), 1.0) * HEADROOM
        val bars = periods.mapIndexed { i, period ->
            PeriodBar(
                fraction = (period.value / top).let { if (period.outcome == GoalOutcome.SKIPPED) it.coerceAtLeast(SKIPPED_MIN) else it },
                kind = kindOf(period, current = i == periods.lastIndex),
                spoken = spoken(record, period, units),
            )
        }
        return PeriodBarChart(
            bars = bars.toImmutableList(),
            target = target / top,
            description = GoalTexts.recentChart(record, periods, units),
            first = goalDate(periods.first().start)?.let { GoalTexts.shortDate(it, today) },
            last = goalDate(periods.last().start)?.let { GoalTexts.shortDate(it, today) },
        )
    }

    private fun kindOf(period: GoalPeriodView, current: Boolean): PeriodBarKind =
        when (period.outcome) {
            GoalOutcome.MET -> PeriodBarKind.Met
            GoalOutcome.SKIPPED -> PeriodBarKind.Skipped
            GoalOutcome.PAUSED -> PeriodBarKind.Paused
            else -> if (current) PeriodBarKind.Current else PeriodBarKind.Missed
        }

    /** A bar as its dates and figure: "Dec 7–13: 22 of 40 km", or "…: skipped". */
    private fun spoken(record: GoalRecord, period: GoalPeriodView, units: UnitSystem): AppText {
        val start = goalDate(period.start)
        val end = goalDate(period.end)
        val dates = if (start != null && end != null) GoalTexts.dates(start, end) else AppText.written(period.start)
        val figure =
            when (period.outcome) {
                GoalOutcome.SKIPPED,
                GoalOutcome.PAUSED -> AppText.named("goal_outcome_${period.outcome}")
                else -> GoalTexts.progress(record, period, units)
            }
        return AppText.named("goal_chart_pace", dates, figure)
    }

    /**
     * A one-span goal's running total by day ([series]) against a dashed line at even pace from nothing at its start to the target at its
     * end, with a Today rule; null without a current period or two days of series.
     */
    fun pace(goal: GoalView, series: List<GoalDayValue>, today: LocalDate, units: UnitSystem): LineChart? {
        val period = goal.current ?: return null
        val record = goal.record
        return pace(period, series, today, { GoalTexts.value(record, it, units) }) {
            GoalTexts.paceChart(goal, today, units) ?: GoalTexts.name(record, units)
        }
    }

    /** A club goal's running total by day against even pace to its target (goals/club-goals), as [pace] draws a goal's own. */
    fun clubPace(goal: ClubGoalView, today: LocalDate, units: UnitSystem): LineChart? =
        pace(goal.period, goal.days.orEmpty(), today, { ClubGoalTexts.value(goal.record, it, units) }) {
            ClubGoalTexts.chart(goal, today, units)
        }

    @Suppress("ReturnCount") // Each missing part returns as soon as it shows.
    private fun pace(
        period: GoalPeriodView,
        series: List<GoalDayValue>,
        today: LocalDate,
        valueOf: (Long) -> AppText,
        description: () -> AppText,
    ): LineChart? {
        val start = goalDate(period.start) ?: return null
        val end = goalDate(period.end) ?: return null
        val days = series.mapNotNull { day -> goalDate(day.day)?.let { start.daysUntil(it).toDouble() to day.value.toDouble() } }
        if (days.size < 2) return null
        val length = start.daysUntil(end).toDouble().coerceAtLeast(1.0)
        val target = period.target.toDouble()
        val axis = ChartAxis(min = 0.0, max = maxOf(target, days.maxOf { it.second }, 1.0) * HEADROOM, step = target.coerceAtLeast(1.0))
        val todayX = start.daysUntil(today).toDouble()
        return LineChart(
            points = days.map { LinePoint(it.first, it.second) }.toImmutableList(),
            xMin = 0.0,
            xMax = length,
            axis = axis,
            yTicks = persistentListOf(ChartTick(target, valueOf(period.target.toLong()))),
            xTicks =
                persistentListOf(ChartTick(0.0, GoalTexts.shortDate(start, today)), ChartTick(length, GoalTexts.shortDate(end, today))),
            readouts =
                series
                    .map { day ->
                        val date = goalDate(day.day)?.let(DateText::of) ?: AppText.written(day.day)
                        AppText.named("goal_chart_pace", date, valueOf(day.value.toLong()))
                    }
                    .filterIndexed { i, _ -> goalDate(series[i].day) != null }
                    .toImmutableList(),
            description = description(),
            others = persistentListOf(ChartLine(persistentListOf(LinePoint(0.0, 0.0), LinePoint(length, target)), dashed = true)),
            marks =
                if (todayX in 0.0..length) persistentListOf(ChartMark(todayX, AppText.named("goal_event_today"), rule = true))
                else persistentListOf(),
        )
    }

    /**
     * A mark's attempts (goals/goal-marks) as dots by date against a dashed line at its target, the one that met it filled and labelled
     * "Met"; null with fewer than two, since a line needs two points and the best above already says one. A time's axis runs as a time
     * does, faster lower.
     */
    @Suppress("ReturnCount") // No period, or fewer than two attempts with a date.
    fun marks(goal: GoalView, today: LocalDate): LineChart? {
        val period = goal.current ?: return null
        val start = goalDate(period.start) ?: return null
        val attempts = period.attempts.orEmpty().mapNotNull { a -> goalDate(a.day)?.let { it to a.value } }
        if (attempts.size < 2) return null
        val subject = goal.record.mark?.subject
        val target = period.target.toDouble()
        val last = maxOf(goalDate(period.end) ?: today, attempts.last().first)
        val length = start.daysUntil(last).toDouble().coerceAtLeast(1.0)
        val values = attempts.map { it.second.toDouble() } + target
        val low = values.min()
        val high = values.max()
        val room = ((high - low) * MARK_ROOM).coerceAtLeast(1.0)
        val axis = ChartAxis(min = (low - room).coerceAtLeast(0.0), max = high + room, step = room)
        val met = metIndex(goal, attempts.map { it.second })
        return LineChart(
            points = attempts.map { (day, value) -> LinePoint(start.daysUntil(day).toDouble(), value.toDouble()) }.toImmutableList(),
            xMin = 0.0,
            xMax = length,
            axis = axis,
            yTicks = persistentListOf(ChartTick(target, MarkTexts.value(subject, period.target.toLong()))),
            xTicks =
                persistentListOf(ChartTick(0.0, GoalTexts.shortDate(start, today)), ChartTick(length, GoalTexts.shortDate(last, today))),
            readouts =
                attempts
                    .map { (day, value) -> AppText.named("goal_chart_pace", DateText.of(day), MarkTexts.value(subject, value.toLong())) }
                    .toImmutableList(),
            description = MarkTexts.attemptsHeadline(goal.record, period) ?: GoalTexts.name(goal.record, UnitSystem.Metric),
            dots =
                attempts.indices
                    .map { i -> ChartDot(i, filled = i == met, label = if (i == met) AppText.named("goal_mark_met") else null) }
                    .toImmutableList(),
            others = persistentListOf(ChartLine(persistentListOf(LinePoint(0.0, target), LinePoint(length, target)), dashed = true)),
        )
    }

    /** The first attempt that reached the target, as the AppView judges a met mark; null while none has. */
    private fun metIndex(goal: GoalView, values: List<Int>): Int? {
        val target = goal.current?.target ?: return null
        return values.indexOfFirst { markReached(goal.record.mark?.subject, it.toLong(), target.toLong()) }.takeIf { it >= 0 }
    }

    /** Room above and below a mark's attempts and target, as a share of their spread. */
    private const val MARK_ROOM = 0.2

    /** A skipped period's least height, so its hatching shows and never reads as a paused period's flat dash. */
    private const val SKIPPED_MIN = 0.12

    /** Room above the highest of the target and the values. */
    private const val HEADROOM = 1.15
}
