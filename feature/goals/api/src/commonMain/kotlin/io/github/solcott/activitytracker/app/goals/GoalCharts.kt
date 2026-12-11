package io.github.solcott.activitytracker.app.goals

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
import io.github.solcott.activitytracker.lexicon.app.GoalDayValue
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.goalDate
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
    @Suppress("ReturnCount") // Each missing part returns as soon as it shows.
    fun pace(goal: GoalView, series: List<GoalDayValue>, today: LocalDate, units: UnitSystem): LineChart? {
        val period = goal.current ?: return null
        val start = goalDate(period.start) ?: return null
        val end = goalDate(period.end) ?: return null
        val days = series.mapNotNull { day -> goalDate(day.day)?.let { start.daysUntil(it).toDouble() to day.value.toDouble() } }
        if (days.size < 2) return null
        val length = start.daysUntil(end).toDouble().coerceAtLeast(1.0)
        val target = period.target.toDouble()
        val axis = ChartAxis(min = 0.0, max = maxOf(target, days.maxOf { it.second }, 1.0) * HEADROOM, step = target.coerceAtLeast(1.0))
        val record = goal.record
        val todayX = start.daysUntil(today).toDouble()
        return LineChart(
            points = days.map { LinePoint(it.first, it.second) }.toImmutableList(),
            xMin = 0.0,
            xMax = length,
            axis = axis,
            yTicks = persistentListOf(ChartTick(target, GoalTexts.value(record, period.target.toLong(), units))),
            xTicks =
                persistentListOf(ChartTick(0.0, GoalTexts.shortDate(start, today)), ChartTick(length, GoalTexts.shortDate(end, today))),
            readouts =
                series
                    .map { day ->
                        val date = goalDate(day.day)?.let(DateText::of) ?: AppText.written(day.day)
                        AppText.named("goal_chart_pace", date, GoalTexts.value(record, day.value.toLong(), units))
                    }
                    .filterIndexed { i, _ -> goalDate(series[i].day) != null }
                    .toImmutableList(),
            description = GoalTexts.paceChart(goal, today, units) ?: GoalTexts.name(record, units),
            others = persistentListOf(ChartLine(persistentListOf(LinePoint(0.0, 0.0), LinePoint(length, target)), dashed = true)),
            marks =
                if (todayX in 0.0..length) persistentListOf(ChartMark(todayX, AppText.named("goal_event_today"), rule = true))
                else persistentListOf(),
        )
    }

    /** A skipped period's least height, so its hatching shows and never reads as a paused period's flat dash. */
    private const val SKIPPED_MIN = 0.12

    /** Room above the highest of the target and the values. */
    private const val HEADROOM = 1.15
}
