package io.github.solcott.activitytracker.app.activitylist

import io.github.solcott.activitytracker.app.chart.LineChart
import io.github.solcott.activitytracker.app.chart.LinePoint
import io.github.solcott.activitytracker.app.detail.PaceKind
import io.github.solcott.activitytracker.app.detail.StreamKind
import io.github.solcott.activitytracker.app.detail.StreamUnits
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.chart.ChartAxis
import io.github.solcott.activitytracker.data.sport.RateKind
import io.github.solcott.activitytracker.data.sport.SportCatalog
import io.github.solcott.activitytracker.data.units.UnitFactors.CM_PER_M
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * What a feed card draws for the preview [CardPreviews] chose (feed/feed-cards), for the shared and the native card alike: its laps' splits
 * or a dive's depth as a sparkline with its caption, or a ski day's first runs.
 */
object CardPreviewCharts {
    /** How many runs a card lists before saying how many more there are. */
    const val SHOWN_RUNS = 3

    /**
     * The laps' paces (or speeds, for a sport timed by speed) as a step line, fastest highest, with no ticks: a card's sparkline. Null with
     * fewer than two laps.
     */
    fun splitsChart(record: ActivityRecord, units: UnitSystem): LineChart? {
        val speeds = CardPreviews.lapSpeeds(record) ?: return null
        val pace = paceKind(record.sport)
        val values = speeds.map { lapValue(it, pace, units) }
        val sign = if (pace != null) -1.0 else 1.0
        val texts = speeds.map { lapText(it, pace, units) }
        return LineChart(
            // Each lap a step of its own width: the last one ends at one past it.
            points = (values + values.last()).mapIndexed { i, v -> LinePoint(i.toDouble(), sign * v) }.toImmutableList(),
            xMin = 0.0,
            xMax = values.size.toDouble(),
            axis = ChartAxis.of(values, inverted = pace != null, timeValues = pace != null),
            yTicks = persistentListOf(),
            xTicks = persistentListOf(),
            readouts =
                (texts + texts.last())
                    .mapIndexed { i, t -> AppText.named("card_lap_readout", AppText.whole(minOf(i + 1, texts.size)), t) }
                    .toImmutableList(),
            description = splitsCaption(record, units) ?: AppText.named("card_preview_splits"),
            steps = true,
        )
    }

    /** "Fastest lap 4:42 /km · slowest 4:58 /km" under the splits; null without them. */
    fun splitsCaption(record: ActivityRecord, units: UnitSystem): AppText? {
        val speeds = CardPreviews.lapSpeeds(record) ?: return null
        val pace = paceKind(record.sport)
        return AppText.named("card_splits_caption", lapText(speeds.max(), pace, units), lapText(speeds.min(), pace, units))
    }

    /** A dive's depth over its time, filled above the line like the page's, with no ticks: a card's sparkline. Null without a profile. */
    fun depthChart(record: ActivityRecord, units: UnitSystem): LineChart? {
        val depth = CardPreviews.depth(record) ?: return null
        val step = record.elapsedTime.toDouble() / (depth.size - 1)
        val values = depth.map { StreamUnits.convert(StreamKind.Depth, it.toDouble() / CM_PER_M, units) }
        return LineChart(
            points = values.mapIndexed { i, v -> LinePoint(i * step, -v) }.toImmutableList(),
            xMin = 0.0,
            xMax = step * (depth.size - 1),
            axis = ChartAxis.of(values, inverted = true),
            yTicks = persistentListOf(),
            xTicks = persistentListOf(),
            readouts =
                values
                    .mapIndexed { i, v ->
                        AppText.named("chart_marker", AppText.written(StatText.duration((i * step).toLong())), depthText(v, units))
                    }
                    .toImmutableList(),
            description = depthCaption(record, units) ?: AppText.named("card_preview_depth"),
            fillAbove = true,
        )
    }

    /** "Deepest 32.4 m" under the depth line; null without one. */
    fun depthCaption(record: ActivityRecord, units: UnitSystem): AppText? {
        val depth = CardPreviews.depth(record) ?: return null
        return AppText.named(
            "card_depth_caption",
            depthText(StreamUnits.convert(StreamKind.Depth, depth.max().toDouble() / CM_PER_M, units), units),
        )
    }

    /** A ski day's first [SHOWN_RUNS] runs, each "Run 1" and its time and descent; empty without runs. */
    fun runRows(record: ActivityRecord, units: UnitSystem): List<CardRunRow> =
        record.skiRuns.orEmpty().take(SHOWN_RUNS).mapIndexed { i, run ->
            CardRunRow(
                AppText.named("card_run", AppText.whole(i + 1)),
                AppText.named(
                    "text_dot_pair",
                    AppText.written(StatText.duration(run.elapsed)),
                    StatText.elevation(run.descent.toDouble(), units),
                ),
            )
        }

    /** "15 more runs" under the listed ones; null when they're all listed. */
    fun moreRuns(record: ActivityRecord): AppText? {
        val more = record.skiRuns.orEmpty().size - SHOWN_RUNS
        return AppText.countOrNull("card_runs_more", more)
    }

    private fun paceKind(sport: String): PaceKind? =
        when (SportCatalog.rate(sport)) {
            RateKind.Pace -> PaceKind.Distance
            RateKind.SwimPace -> PaceKind.Swim
            else -> null
        }

    /** A lap's [speed] as its line plots it: seconds of pace, or speed in the viewer's unit. A standstill's pace is capped. */
    private fun lapValue(speed: Long, pace: PaceKind?, units: UnitSystem): Double =
        if (pace != null) StreamUnits.paceSeconds(pace, speed.coerceAtLeast(1).toDouble(), units).coerceAtMost(MAX_PACE_SECONDS)
        else StreamUnits.convert(StreamKind.Speed, speed.toDouble(), units)

    private fun lapText(speed: Long, pace: PaceKind?, units: UnitSystem): AppText =
        if (pace != null) StreamUnits.paceText(pace, lapValue(speed, pace, units), units) else StatText.speed(speed, units)

    private fun depthText(converted: Double, units: UnitSystem): AppText = StreamUnits.text(StreamKind.Depth, converted, units)

    /** A pace past an hour per unit is a standstill: capped so it doesn't flatten the rest of the line. */
    private const val MAX_PACE_SECONDS = 3600.0
}
