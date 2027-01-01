package io.github.solcott.activitytracker.app.ui.chart

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.multiplatform.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.multiplatform.cartesian.CartesianMeasuringContext
import com.patrykandpatrick.vico.multiplatform.cartesian.axis.Axis
import com.patrykandpatrick.vico.multiplatform.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.multiplatform.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.multiplatform.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.multiplatform.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.multiplatform.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.multiplatform.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.multiplatform.cartesian.decoration.HorizontalLine
import com.patrykandpatrick.vico.multiplatform.cartesian.layer.CartesianLayerDimensions
import com.patrykandpatrick.vico.multiplatform.cartesian.layer.CartesianLayerPadding
import com.patrykandpatrick.vico.multiplatform.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.multiplatform.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.multiplatform.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.multiplatform.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.multiplatform.common.DashedShape
import com.patrykandpatrick.vico.multiplatform.common.Fill
import com.patrykandpatrick.vico.multiplatform.common.Insets
import com.patrykandpatrick.vico.multiplatform.common.component.rememberLineComponent
import com.patrykandpatrick.vico.multiplatform.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.multiplatform.common.component.rememberTextComponent
import io.github.solcott.activitytracker.data.chart.ChartAxis
import kotlin.math.ceil
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Values over an activity, filled beneath, on the y [axis] a caller chose ([ChartAxis]) with [yLabels] at its gridlines and [xLabels]
 * exactly at their values across [xRange] (none when empty). Every label is resolved by the caller: the chart chooses no text and no tick.
 * [average] draws a reference line. [step] holds each value until the next point, for values like gears. [dots] mark points of the line,
 * filled or hollow, each with its label above it, kept inside the chart. [backdrop] is drawn as a grey silhouette behind the line, on the
 * same axis (elevation behind an effort chart, already scaled onto it); the marker skips it. Hovering, tapping or dragging across an
 * [interactive] chart shows [markerLabel] for the nearest point, in a [ChartReadout] over the chart; one that isn't (a sparkline) leaves
 * every touch to what holds it. A line read with larger values lower (a pace, a dive's depth) is given negated, on an axis chosen inverted.
 * [fillAbove] fills from the line up to the top, as a dive's depth reads. [others] are more lines on the same scale, unfilled and in their
 * own colours (another tank, or a dive's ceiling under its depth), or dashed in ink where [dashedOthers] says (a goal's even pace). [rules]
 * mark where the chart stands now with a quiet labelled line in ink (a goal's Today). [events] mark moments with a labelled vertical line,
 * like a gas switch, and [warnings] mark them in the error colour, labelled along the bottom, like a dive computer's alert. Every line, its
 * fill and the backdrop break, drawing nothing, into a point that follows a gap in the samples ([SeriesPoint.gapBefore]). The backdrop, and
 * the fill of a line with gaps, are [AreaUnderlay]s drawn under Vico's layers, so they cost little more than the line itself. [lineBrush]
 * and [areaBrush] paint the line and its fill across the chart instead of the theme's colour, as an elevation profile is tinted by grade
 * ([GradeBands]); a line with gaps keeps its plain fill. [spans] mark stretches of x along the bottom, a selected one shaded over the chart
 * ([SeriesSpan]), and [onScrub] is told the x of the point the readout marks, and null when it goes. [breaks] are faint hatched bands where
 * the line breaks, each labelled at the top, or one label for a cluster too close to label apart ([breakCluster] for its first and last
 * break; [BreakBands]), and the readout inside one is its own; [description], what assistive technology reads, should name them, as
 * `LineChart`'s does.
 */
@Composable
@Suppress("LongParameterList") // A chart's data, its labels and what it draws with them.
fun TimeSeriesChart(
    points: ImmutableList<SeriesPoint>,
    xRange: ClosedFloatingPointRange<Double>,
    description: String,
    axis: ChartAxis,
    yLabels: ImmutableList<AxisLabel>,
    xLabels: ImmutableList<AxisLabel>,
    markerLabel: (x: Double, y: Double) -> String,
    modifier: Modifier = Modifier,
    average: Double? = null,
    step: Boolean = false,
    dots: ImmutableList<SeriesDot> = persistentListOf(),
    backdrop: ImmutableList<SeriesPoint>? = null,
    fillAbove: Boolean = false,
    others: ImmutableList<ImmutableList<SeriesPoint>> = persistentListOf(),
    dashedOthers: ImmutableList<Boolean> = persistentListOf(),
    events: ImmutableList<SeriesLabel> = persistentListOf(),
    rules: ImmutableList<SeriesLabel> = persistentListOf(),
    warnings: ImmutableList<SeriesLabel> = persistentListOf(),
    lineBrush: Brush? = null,
    areaBrush: Brush? = null,
    height: Dp = 140.dp,
    interactive: Boolean = true,
    spans: ImmutableList<SeriesSpan> = persistentListOf(),
    onScrub: ((Double?) -> Unit)? = null,
    breaks: ImmutableList<SeriesBreak> = persistentListOf(),
    breakCluster: (first: Int, last: Int) -> String = { _, _ -> "" },
) {
    if (points.size < 2) return
    val colors = chartColors(FILL_ALPHA)
    val extra = remember(others) { others.filter { it.size >= 2 } }
    val extraDashed =
        remember(others, dashedOthers) { others.indices.filter { others[it].size >= 2 }.map { dashedOthers.getOrElse(it) { false } } }
    val behind = backdrop?.takeIf { it.size >= 2 }
    val gaps = remember(points) { gapsIn(points) }
    // A line with gaps draws its fill apart, under the line, with no area across each gap.
    val separateFill = gaps.isNotEmpty()
    val model = remember(points, extra) { CartesianChartModel(linesModel(listOf(points) + extra)) }
    val minY = axis.min
    val maxY = axis.max
    val connector = if (step) StepConnector else LineCartesianLayer.PointConnector.Sharp
    val areaFill =
        remember(colors, minY, maxY, fillAbove, areaBrush) {
            LineCartesianLayer.AreaFill.single(fillOf(areaBrush, colors.area), splitY = { if (fillAbove) maxY else minY })
        }
    val line =
        LineCartesianLayer.rememberLine(
            fill = remember(colors, lineBrush) { LineCartesianLayer.LineFill.single(fillOf(lineBrush, colors.line)) },
            stroke = LineCartesianLayer.LineStroke.Continuous(thickness = 1.5.dp, cap = StrokeCap.Round),
            areaFill = areaFill.takeIf { !separateFill },
            pointConnector = remember(connector, gaps) { if (gaps.isEmpty()) connector else GapConnector(connector, gaps) },
            pointProvider = rememberDots(dots, colors.line),
        )
    val rangeProvider =
        remember(minY, maxY, xRange) {
            CartesianLayerRangeProvider.fixed(minX = xRange.start, maxX = xRange.endInclusive, minY = minY, maxY = maxY)
        }
    val fillUnder =
        remember(separateFill, points, minY, maxY, colors, fillAbove, step) {
            if (separateFill) AreaUnderlay(points, minY, maxY, colors.area, fromTop = fillAbove, step = step) else null
        }
    val backdropUnder = behind?.let { rememberBackdrop(it, minY, maxY) }
    val otherLines =
        rememberOtherLines(
            remember(extra) { extra.map(::gapsIn).toImmutableList() },
            remember(extraDashed) { extraDashed.toImmutableList() },
        )
    val frame = remember { ChartFrame() }
    val currentLabel by rememberUpdatedState(markerLabel)
    val currentScrub by rememberUpdatedState(onScrub)
    val scrubs = onScrub != null
    val readout =
        remember(points, extra, minY, maxY, frame, scrubs, breaks) {
            ChartReadout(
                frame,
                points,
                minY..maxY,
                extra.map { it.toImmutableList() }.toImmutableList(),
                onScrub = if (scrubs) { x -> currentScrub?.invoke(x) } else null,
                breaks = breaks,
            ) { x, y ->
                currentLabel(x, y)
            }
        }
    val shade = MaterialTheme.colorScheme.onSurface.copy(alpha = SPAN_SHADE_ALPHA)
    val spanMarks = remember(spans, shade) { SpanMarks(spans, shade).takeIf { spans.isNotEmpty() } }
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    // A little room between each axis's labels and the plot, so a label doesn't touch the line, its fill or the spans along the bottom.
    val label = rememberTextComponent(labelStyle)
    val hatch = MaterialTheme.colorScheme.outlineVariant.copy(alpha = HATCH_ALPHA)
    val currentCluster by rememberUpdatedState(breakCluster)
    val breakBands =
        remember(breaks, hatch, label) {
            BreakBands(breaks, hatch, label) { first, last -> currentCluster(first, last) }.takeIf { breaks.isNotEmpty() }
        }
    val yLabel = rememberTextComponent(labelStyle, margins = Y_LABEL_MARGINS)
    val xLabel = rememberTextComponent(labelStyle, margins = X_LABEL_MARGINS)
    val grid = rememberLineComponent(Fill(colors.grid), thickness = 1.dp)
    // Dashed, so the average reads as a reference rather than another series.
    val averageLine =
        rememberLineComponent(
            Fill(colors.baseline),
            thickness = 1.dp,
            shape = remember { DashedShape(dashLength = 4.dp, gapLength = 3.dp) },
        )
    val yFormatter = remember(yLabels) { CartesianValueFormatter { _, value, _ -> labelAt(yLabels, value) } }
    val xFormatter = remember(xLabels) { CartesianValueFormatter { _, value, _ -> labelAt(xLabels, value) } }
    val xStep = xRange.endInclusive - xRange.start
    val labelsAbove = rememberDotLabels(dots)
    val eventLine = rememberLineComponent(Fill(MaterialTheme.colorScheme.tertiary), thickness = 1.dp)
    // On the page's ground, so the chart's own line doesn't run through a label.
    val backing = rememberShapeComponent(Fill(MaterialTheme.colorScheme.surface.copy(alpha = MARK_BACKING_ALPHA)), MARK_BACKING)
    val markLabel = rememberTextComponent(labelStyle, padding = MARK_PADDING, background = backing)
    val ruleLine = rememberLineComponent(Fill(MaterialTheme.colorScheme.onSurfaceVariant), thickness = 1.dp)
    val warningColor = MaterialTheme.colorScheme.error
    val warningLine = rememberLineComponent(Fill(warningColor), thickness = 1.dp)
    val warningLabel = rememberTextComponent(labelStyle.copy(color = warningColor), padding = MARK_PADDING, background = backing)
    val eventMarks =
        remember(events, rules, warnings, markLabel, warningLabel, eventLine, ruleLine, warningLine) {
            fun marks(of: List<SeriesLabel>) = of.map { EventMark(it.x, it.text) }
            EventMarks(
                listOf(
                    EventMarkGroup(marks(events), eventLine, markLabel),
                    EventMarkGroup(marks(rules), ruleLine, markLabel, early = true),
                    EventMarkGroup(marks(warnings), warningLine, warningLabel, atBottom = true),
                ),
            )
        }
    val sideRoom = if (dots.isEmpty()) 0.dp else DOT_ROOM
    val chart =
        rememberCartesianChart(
            rememberLineCartesianLayer(
                LineCartesianLayer.LineProvider.series(listOf(line) + otherLines),
                rangeProvider = rangeProvider,
                verticalAxisPosition = Axis.Position.Vertical.Start,
            ),
            startAxis =
                VerticalAxis.rememberStart(
                    line = null,
                    label = yLabel.takeIf { yLabels.isNotEmpty() },
                    valueFormatter = yFormatter,
                    tick = null,
                    guideline = grid,
                    // Labels exactly at the chart's ticks, so each gridline is at the value its label shows.
                    itemPlacer = remember(yLabels, axis.step) { TickYLabels(yLabels.map { it.value }, axis.step) },
                ),
            bottomAxis =
                HorizontalAxis.rememberBottom(
                    line = rememberLineComponent(Fill(colors.baseline), thickness = 1.dp),
                    label = xLabel.takeIf { xLabels.isNotEmpty() },
                    valueFormatter = xFormatter,
                    tick = null,
                    guideline = null,
                    itemPlacer = remember(xLabels) { FixedXLabels(xLabels.map { it.value }) },
                ),
            decorations =
                remember(
                    backdropUnder,
                    breakBands,
                    fillUnder,
                    spanMarks,
                    average,
                    averageLine,
                    labelsAbove,
                    eventMarks,
                    frame,
                ) {
                    listOfNotNull(
                        // Under the layers in this order: the backdrop, the breaks' bands, the line's fill, then a selected span's shading.
                        backdropUnder,
                        breakBands,
                        fillUnder,
                        spanMarks,
                        average?.let { avg ->
                            HorizontalLine(y = { avg }, line = averageLine, verticalAxisPosition = Axis.Position.Vertical.Start)
                        },
                        labelsAbove.takeIf { dots.any { dot -> dot.label != null } },
                        eventMarks.takeIf { events.isNotEmpty() || rules.isNotEmpty() || warnings.isNotEmpty() },
                        frame,
                    )
                },
            getXStep = { _, _, _ -> xStep },
            // Room at each side for a dot on the first or last point.
            layerPadding = remember(sideRoom) { { CartesianLayerPadding(unscalableStart = sideRoom, unscalableEnd = sideRoom) } },
        )
    StaticChart(chart, model, description, height, modifier, readout.takeIf { interactive })
}

/** [brush] as a fill when there is one, else [color]. */
private fun fillOf(brush: Brush?, color: Color): Fill = if (brush != null) Fill(brush) else Fill(color)

private const val FILL_ALPHA = 0.18f
private const val SPAN_SHADE_ALPHA = 0.10f
private const val HATCH_ALPHA = 0.7f

/** Between a y label and the plot. */
private val Y_LABEL_MARGINS = Insets(end = 6.dp)

/** Between an x label and the plot's bottom. */
private val X_LABEL_MARGINS = Insets(top = 4.dp)
private const val BACKDROP_ALPHA = 0.12f

private fun linesModel(lines: List<List<SeriesPoint>>) = LineCartesianLayerModel.build {
    lines.forEach { points -> series(points.map { it.x }, points.map { it.y }) }
}

/** More lines, one breaking at each of [gaps], unfilled, each in the next of the theme's other colours. */
@Composable
private fun rememberOtherLines(gaps: ImmutableList<ImmutableList<Double>>, dashed: ImmutableList<Boolean>): List<LineCartesianLayer.Line> {
    val palette = listOf(MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.error)
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    return remember(gaps, dashed, palette, ink) {
        var tone = 0
        gaps.mapIndexed { i, at ->
            val isDashed = dashed.getOrElse(i) { false }
            LineCartesianLayer.Line(
                fill = LineCartesianLayer.LineFill.single(Fill(if (isDashed) ink else palette[tone++ % palette.size])),
                stroke =
                    if (isDashed) LineCartesianLayer.LineStroke.Dashed(thickness = 1.dp, dashLength = 4.dp, gapLength = 3.dp)
                    else LineCartesianLayer.LineStroke.Continuous(thickness = 1.5.dp, cap = StrokeCap.Round),
                pointConnector =
                    if (at.isEmpty()) LineCartesianLayer.PointConnector.Sharp
                    else GapConnector(LineCartesianLayer.PointConnector.Sharp, at),
            )
        }
    }
}

/** [points] as a grey area on the chart's axis, from [minY] to [maxY]: already scaled so the line in front stays readable. */
@Composable
private fun rememberBackdrop(points: ImmutableList<SeriesPoint>, minY: Double, maxY: Double): AreaUnderlay {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    return remember(points, minY, maxY, color) { AreaUnderlay(points, minY, maxY, color.copy(alpha = BACKDROP_ALPHA)) }
}

/** How close to an edge, in x, a label counts as at it. */
private const val EDGE = 1e-6

/** Room each fixed x label needs, as a share of the widest label's width, so neighbours keep a gap. */
private const val LABEL_ROOM = 1.3

/**
 * Labels exactly at [values] inside the range, with room past either end for a label near it, so it isn't cut off. When they don't all fit,
 * every nth is kept, always the first and the last, so no two overlap.
 */
private class FixedXLabels(private val values: List<Double>) : HorizontalAxis.ItemPlacer {
    override fun getLabelValues(
        context: CartesianDrawingContext,
        visibleXRange: ClosedFloatingPointRange<Double>,
        fullXRange: ClosedFloatingPointRange<Double>,
        maxLabelWidth: Float,
    ): List<Double> {
        // One exactly at an edge has no width to draw in.
        val shown = values.filter { it in fullXRange && it > context.ranges.minX + EDGE && it < context.ranges.maxX - EDGE }
        if (shown.isEmpty()) return shown
        val span = fullXRange.endInclusive - fullXRange.start
        val closest = shown.zipWithNext { a, b -> b - a }.minOrNull()?.takeIf { span > 0 }
        val every = closest?.let { ceil(maxLabelWidth * LABEL_ROOM / (it * context.layerBounds.width / span)).toInt() } ?: 1
        return everyNth(shown, every)
    }

    /** Every [n]th of [shown] from the first, and the last, which takes the place of a kept one too close before it. */
    private fun everyNth(shown: List<Double>, n: Int): List<Double> {
        if (n <= 1) return shown
        val kept = shown.filterIndexed { i, _ -> i % n == 0 }.toMutableList()
        if (kept.last() != shown.last()) {
            if (kept.size > 1 && shown.size - 1 - shown.indexOf(kept.last()) < n) kept.removeAt(kept.lastIndex)
            kept += shown.last()
        }
        return kept
    }

    override fun getWidthMeasurementLabelValues(
        context: CartesianMeasuringContext,
        layerDimensions: CartesianLayerDimensions,
        fullXRange: ClosedFloatingPointRange<Double>,
    ): List<Double> = values.filter { it in fullXRange }

    override fun getHeightMeasurementLabelValues(
        context: CartesianMeasuringContext,
        layerDimensions: CartesianLayerDimensions,
        fullXRange: ClosedFloatingPointRange<Double>,
        maxLabelWidth: Float,
    ): List<Double> = values.filter { it in fullXRange }

    override fun getLineValues(
        context: CartesianDrawingContext,
        visibleXRange: ClosedFloatingPointRange<Double>,
        fullXRange: ClosedFloatingPointRange<Double>,
        maxLabelWidth: Float,
    ): List<Double> = emptyList()

    override fun getStartLayerMargin(
        context: CartesianMeasuringContext,
        layerDimensions: CartesianLayerDimensions,
        tickThickness: Float,
        maxLabelWidth: Float,
    ): Float {
        val start = context.ranges.minX
        val first = values.filter { it > start + EDGE }.minOrNull() ?: return 0f
        return room(first - start, context, maxLabelWidth)
    }

    override fun getEndLayerMargin(
        context: CartesianMeasuringContext,
        layerDimensions: CartesianLayerDimensions,
        tickThickness: Float,
        maxLabelWidth: Float,
    ): Float {
        val end = context.ranges.maxX
        val last = values.filter { it < end - EDGE }.maxOrNull() ?: return 0f
        return room(end - last, context, maxLabelWidth)
    }

    /**
     * Room past the plot for half of a label [distance] from its edge, so it isn't cut off. A label exactly at an edge gets none: Vico
     * gives it no width to draw in, so it isn't drawn (as Compose's charts never drew the start and end of an activity's time). The
     * distance is measured across the chart's whole width, since the chart fits its width (no zoom or scroll) and Vico asks for margins
     * before it scales its spacing to fit: measured on that spacing, a label far from the edge got room it doesn't need.
     */
    private fun room(distance: Double, context: CartesianMeasuringContext, width: Float): Float {
        val span = context.ranges.maxX - context.ranges.minX
        if (span <= 0) return 0f
        val pixels = (distance / span * context.canvasSize.width).toFloat()
        return (width / 2 - pixels).coerceAtLeast(0f)
    }
}

/**
 * Y labels and gridlines exactly at [values], the chart's ticks, which need not be whole [step]s of its axis (a threshold's lowest and
 * highest). The margins are the step placer's, so a label at the top or bottom isn't cut off.
 */
private class TickYLabels(private val values: List<Double>, step: Double) :
    VerticalAxis.ItemPlacer by VerticalAxis.ItemPlacer.step({ step }) {
    override fun getLabelValues(
        context: CartesianDrawingContext,
        axisHeight: Float,
        maxLabelHeight: Float,
        position: Axis.Position.Vertical,
    ): List<Double> = inRange(context.ranges.getYRange(position).let { it.minY..it.maxY })

    override fun getWidthMeasurementLabelValues(
        context: CartesianMeasuringContext,
        axisHeight: Float,
        maxLabelHeight: Float,
        position: Axis.Position.Vertical,
    ): List<Double> = inRange(context.ranges.getYRange(position).let { it.minY..it.maxY })

    override fun getHeightMeasurementLabelValues(context: CartesianMeasuringContext, position: Axis.Position.Vertical): List<Double> =
        inRange(context.ranges.getYRange(position).let { it.minY..it.maxY })

    override fun getLineValues(
        context: CartesianDrawingContext,
        axisHeight: Float,
        maxLabelHeight: Float,
        position: Axis.Position.Vertical,
    ): List<Double> = getLabelValues(context, axisHeight, maxLabelHeight, position)

    private fun inRange(range: ClosedFloatingPointRange<Double>) = values.filter {
        it >= range.start - EDGE && it <= range.endInclusive + EDGE
    }
}

/** A rule's text (a goal's Today) keeps out of the chart's last stretch, where a goal's even pace climbs to its top. */
private const val MARK_BACKING_ALPHA = 0.85f
private val MARK_BACKING = RoundedCornerShape(4.dp)
private val MARK_PADDING = Insets(horizontal = 3.dp)
