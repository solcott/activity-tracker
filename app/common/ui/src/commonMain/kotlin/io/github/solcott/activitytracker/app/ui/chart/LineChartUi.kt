package io.github.solcott.activitytracker.app.ui.chart

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.chart.ChartMark
import io.github.solcott.activitytracker.app.chart.ChartTick
import io.github.solcott.activitytracker.app.chart.LineChart
import io.github.solcott.activitytracker.app.chart.LinePoint
import io.github.solcott.activitytracker.app.detail.timeFormat
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.load
import io.github.solcott.activitytracker.app.ui.map.TrailRatingColors
import io.github.solcott.activitytracker.app.ui.string
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * [chart] as the shared UI draws it, on Vico's [TimeSeriesChart], as the native iOS `LineChartView` draws it on Swift Charts
 * (dev/shared-display-text): every label, readout and the description are the chart's, and its axis, average, steps, dots, backdrop, other
 * lines, marks and fill are drawn as given, [height] tall. One that isn't [interactive] (a sparkline in a tile) shows no readout. A chart
 * with bands is tinted by grade ([GradeBands]). Its spans are marked in their rating levels' colours ([TrailRatingColors]), as the map
 * draws their lines, and [onScrub] is told the x of the point the readout marks, null when it goes. Its breaks are labelled bands
 * (`BreakBands`) on an [interactive] chart, and none on a sparkline. It chooses no text and no tick of its own.
 */
@Composable
fun LineChartUi(
    chart: LineChart,
    modifier: Modifier = Modifier,
    height: Dp = 140.dp,
    interactive: Boolean = true,
    onScrub: ((Double?) -> Unit)? = null,
) {
    // Keyed on the chart's parts rather than the chart, so a chart re-marked with other spans (withSpans) keeps its points and readouts.
    val points = remember(chart.points) { chart.points.toSeries() }
    val yLabels = axisLabels(chart.yTicks)
    val xLabels = axisLabels(chart.xTicks)
    // A readout for every point is too many texts to read in a composition: they are read once, off it, and shown when ready. A preview
    // (and layoutlib's screenshots, which can't read resources off a composition) shows no readout, so reads none.
    val zone = LocalTimeZone.current
    val format = timeFormat()
    val preview = LocalInspectionMode.current
    val readouts by
        produceState<List<String>?>(null, chart.readouts, zone, format, preview, interactive) {
            if (!preview && interactive) value = chart.readouts.map { it.load(zone, format) }
        }
    val dots = dots(chart)
    val events = marks(chart) { !it.warning && !it.rule }
    val warnings = marks(chart) { it.warning }
    val rules = marks(chart) { it.rule && !it.warning }
    val dashed = remember(chart) { chart.others.map { it.dashed }.toImmutableList() }
    val others = remember(chart) { chart.others.map { it.points.toSeries() }.toImmutableList() }
    val backdrop = remember(chart) { chart.backdrop.takeIf { it.isNotEmpty() }?.toSeries() }
    val tinted = chart.bands.isNotEmpty()
    val colors = GradeBands.colors()
    val line = remember(chart, colors) { if (tinted) GradeBands.brush(chart.bands, colors) else null }
    val area = remember(chart, colors) { if (tinted) GradeBands.brush(chart.bands, colors, alpha = TINTED_AREA_ALPHA) else null }
    val ratings = TrailRatingColors.current()
    val spans =
        remember(chart, ratings) {
            chart.spans
                .map { SeriesSpan(it.from, it.to, ratings.line(it.rating?.ordinal), ratings.casing(it.rating?.ordinal), it.selected) }
                .toImmutableList()
        }
    val breaks = breaks(chart, interactive)
    val clusters = clusterTexts(chart, breaks.isNotEmpty())
    TimeSeriesChart(
        points = points,
        xRange = chart.xMin..chart.xMax,
        description = chart.description.string(),
        axis = chart.axis,
        yLabels = yLabels,
        xLabels = xLabels,
        markerLabel = { x, _ -> readouts?.getOrNull(chart.nearest(x)).orEmpty() },
        modifier = modifier,
        average = chart.average,
        step = chart.steps,
        dots = dots,
        backdrop = backdrop,
        fillAbove = chart.fillAbove,
        others = others,
        dashedOthers = dashed,
        events = events,
        rules = rules,
        warnings = warnings,
        lineBrush = line,
        areaBrush = area,
        height = height,
        interactive = interactive,
        spans = spans,
        onScrub = onScrub,
        breaks = breaks,
        breakCluster = { first, last -> clusters[chart.breakCluster(first, last)].orEmpty() },
    )
}

/** [chart]'s breaks with their labels and readouts read; none when it isn't [interactive]. */
@Composable
private fun breaks(chart: LineChart, interactive: Boolean): ImmutableList<SeriesBreak> {
    val marks = if (interactive) chart.breaks else persistentListOf()
    val labels = marks.map { it.label.string() }
    val readouts = marks.map { it.readout.string() }
    return remember(marks, labels, readouts) {
        marks.mapIndexed { i, mark -> SeriesBreak(mark.from, mark.to, labels[i], readouts[i]) }.toImmutableList()
    }
}

/**
 * The label of each cluster of [chart]'s breaks that `BreakBands` may draw, read: every run of two or more neighbours, as the chart's width
 * decides which form. A few are read in composition, so a preview shows them; more off it, as readouts are; past [MAX_CLUSTERED] breaks
 * none, and a cluster draws its bands unlabelled.
 */
@Composable
private fun clusterTexts(chart: LineChart, shown: Boolean): Map<AppText, String> {
    val texts =
        remember(chart.breaks, shown) {
            val count = chart.breakCount.takeIf { shown && it <= MAX_CLUSTERED } ?: 0
            buildSet { for (first in 0 until count) for (last in first + 1 until count) add(chart.breakCluster(first, last)) }.toList()
        }
    if (texts.size <= READ_IN_COMPOSITION) {
        val read = texts.map { it.string() }
        return remember(texts, read) { texts.zip(read).toMap() }
    }
    val zone = LocalTimeZone.current
    val format = timeFormat()
    val loaded by produceState(emptyMap(), texts, zone, format) { value = texts.associateWith { it.load(zone, format) } }
    return loaded
}

/** Above this many breaks, a chart's clusters go unlabelled: too many runs of them to read. */
private const val MAX_CLUSTERED = 60

/** Cluster labels read in composition at most: a chart of up to 8 breaks. */
private const val READ_IN_COMPOSITION = 28

/** [ticks] with their labels read. */
@Composable
private fun axisLabels(ticks: ImmutableList<ChartTick>): ImmutableList<AxisLabel> {
    val texts = ticks.map { it.label.string() }
    return remember(ticks, texts) { ticks.mapIndexed { i, tick -> AxisLabel(tick.value, texts[i]) }.toImmutableList() }
}

/** [chart]'s dots on their points, with their labels read. */
@Composable
private fun dots(chart: LineChart): ImmutableList<SeriesDot> {
    val texts = chart.dots.map { it.label?.string() }
    return remember(chart, texts) {
        chart.dots.mapIndexed { i, dot -> chart.points[dot.index].let { SeriesDot(it.x, it.y, dot.filled, texts[i]) } }.toImmutableList()
    }
}

/** [chart]'s marks, its warnings or the rest, with their labels read. */
@Composable
private fun marks(chart: LineChart, which: (ChartMark) -> Boolean): ImmutableList<SeriesLabel> {
    val marks = chart.marks.filter(which)
    val texts = marks.map { it.label.string() }
    return remember(chart, texts) { marks.mapIndexed { i, mark -> SeriesLabel(mark.x, 0.0, texts[i]) }.toImmutableList() }
}

private fun List<LinePoint>.toSeries(): ImmutableList<SeriesPoint> = map { SeriesPoint(it.x, it.y, it.gapBefore) }.toImmutableList()

private const val TINTED_AREA_ALPHA = 0.45f
