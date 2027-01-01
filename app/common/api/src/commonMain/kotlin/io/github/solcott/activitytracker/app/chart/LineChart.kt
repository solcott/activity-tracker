package io.github.solcott.activitytracker.app.chart

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.segment.TrailRating
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.chart.BandStop
import io.github.solcott.activitytracker.data.chart.ChartAxis
import io.github.solcott.activitytracker.data.chart.ChartBreakLabel
import io.github.solcott.activitytracker.data.chart.ChartBreakLabels
import io.github.solcott.activitytracker.data.chart.ChartMarkLabels
import io.github.solcott.activitytracker.data.chart.MarkLabel
import io.github.solcott.activitytracker.data.chart.MarkLabelPlace
import io.github.solcott.activitytracker.data.chart.PixelSpan
import io.github.solcott.activitytracker.data.chart.nearestIndexBy
import kotlin.math.abs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** A point of a [LineChart]: [x] and [y] in the units its labels read. [gapBefore] when nothing was recorded for a while before it. */
@Immutable data class LinePoint(val x: Double, val y: Double, val gapBefore: Boolean = false)

/**
 * A dot on the point at [index] of a [LineChart]: [filled] (the current value) or hollow, with [label] over it when given, kept inside the
 * chart.
 */
@Immutable data class ChartDot(val index: Int, val filled: Boolean, val label: AppText? = null)

/**
 * Another line on a [LineChart], on its scale and unfilled: a left/right pair's right leg, another tank, a dive's ceiling. [tone] picks its
 * colour from the chart's other colours, in order; a [dashed] one is a reference in ink instead (a goal's even pace), never a series.
 */
@Immutable data class ChartLine(val points: ImmutableList<LinePoint>, val tone: Int = 0, val dashed: Boolean = false)

/**
 * A moment on a [LineChart]: a vertical line at [x] with its [label] (a gas switch), in the error colour when it's a [warning], or a quiet
 * [rule] in ink where the chart stands now (a goal's Today).
 */
@Immutable data class ChartMark(val x: Double, val label: AppText, val warning: Boolean = false, val rule: Boolean = false)

/**
 * A stretch of a [LineChart]'s x, from [from] to [to], marked along its bottom in the colour of its [rating] (null unrated;
 * segments/trail-ratings), as a trail segment along its trail's profile, and shaded over the chart while [selected].
 */
@Immutable data class ChartSpan(val from: Double, val to: Double, val rating: TrailRating?, val selected: Boolean = false)

/**
 * A stretch of a [LineChart]'s x, from [from] to [to], where its line breaks: drawn as a faint hatched band with its [label] at its top
 * ("Paused 4:12", "No heart rate"), or one label for a cluster of bands too close to label apart ([LineChart.breakCluster]), and [readout]
 * read out while the scrub is inside it ("Paused 4:12 · 56:20–1:00:32"). [paused] when the recorder was paused, not a channel missing, and
 * [seconds] how long it lasted: a pause's own length, which a cluster's label adds up.
 */
@Immutable
data class ChartBreakMark(
    val from: Double,
    val to: Double,
    val label: AppText,
    val readout: AppText,
    val paused: Boolean,
    val seconds: Int = (to - from).toInt(),
)

/** A labelled place on a [LineChart]'s axis: [value] on the axis and its [label]. */
@Immutable data class ChartTick(val value: Double, val label: AppText)

/**
 * What a line chart shows, chosen once for every UI (dev/shared-display-text): its [points] (sorted by x, at least two), across [xMin] to
 * [xMax], on the y [axis] with a labelled gridline at each of [yTicks], labels along the bottom at [xTicks], the text read out for each
 * point ([readouts], one per point), the [description] assistive technology reads, the [bands] it is tinted by along its width (empty when
 * it isn't), its [average], marked by a dashed line, where it has one, whether it is drawn in [steps] (each value held until the next
 * point, as a threshold holds until it changes), and the [dots] marking some of its points; the [backdrop] drawn faintly behind the line
 * (the elevation behind an effort line, already scaled onto this chart's axis by [backdropOf]), [others] lines on its scale, its [marks],
 * and whether it is filled from the line up to the top ([fillAbove], a dive's depth) rather than down to the bottom, and the [spans] marked
 * along it. A chart drawn with its larger values lower (a pace, the faster at the top) is plotted negated, on an axis [ChartAxis.of] chose
 * inverted, its labels reading the values unnegated. Its [breaks] are where its line breaks, labelled (feed/activity-page-layout). A UI
 * only lays it out.
 */
@Immutable
// A chart's data, its axes' ticks and its texts, and an accessor for each list Swift reads by index.
@Suppress("LongParameterList", "TooManyFunctions")
class LineChart(
    val points: ImmutableList<LinePoint>,
    val xMin: Double,
    val xMax: Double,
    val axis: ChartAxis,
    val yTicks: ImmutableList<ChartTick>,
    val xTicks: ImmutableList<ChartTick>,
    val readouts: ImmutableList<AppText>,
    val description: AppText,
    val bands: ImmutableList<BandStop> = persistentListOf(),
    val average: Double? = null,
    val steps: Boolean = false,
    val dots: ImmutableList<ChartDot> = persistentListOf(),
    val backdrop: ImmutableList<LinePoint> = persistentListOf(),
    val others: ImmutableList<ChartLine> = persistentListOf(),
    val marks: ImmutableList<ChartMark> = persistentListOf(),
    val fillAbove: Boolean = false,
    val spans: ImmutableList<ChartSpan> = persistentListOf(),
    val breaks: ImmutableList<ChartBreakMark> = persistentListOf(),
) {
    /** [description], for Swift: Swift export leaves out a member named `description`, so `chart.description` there is the object's own. */
    val spoken: AppText
        get() = description

    init {
        require(points.size >= 2) { "a line needs two points" }
        require(readouts.size == points.size) { "one readout per point" }
        require(dots.all { it.index in points.indices }) { "a dot marks a point" }
    }

    /** The index of the point whose x is closest to [x]; the earlier one on a tie. */
    fun nearest(x: Double): Int = points.nearestIndexBy(x) { it.x }

    /** The readout for the point nearest [x]. */
    fun readout(x: Double): AppText = readouts[nearest(x)]

    /** The point nearest [x]. */
    fun pointNear(x: Double): LinePoint = points[nearest(x)]

    /** How many band stops tint the chart. */
    val bandCount: Int
        get() = bands.size

    /** The [index]th band stop. */
    fun bandAt(index: Int): BandStop = bands[index]

    /** How many dots mark the chart's points. */
    val dotCount: Int
        get() = dots.size

    /** The [index]th dot. */
    fun dotAt(index: Int): ChartDot = dots[index]

    /** How many more lines the chart draws. */
    val otherCount: Int
        get() = others.size

    /** The [index]th other line. */
    fun otherAt(index: Int): ChartLine = others[index]

    /** How many moments the chart marks. */
    val markCount: Int
        get() = marks.size

    /** The [index]th mark. */
    fun markAt(index: Int): ChartMark = marks[index]

    /** How many stretches the chart marks. */
    val spanCount: Int
        get() = spans.size

    /** The [index]th stretch. */
    fun spanAt(index: Int): ChartSpan = spans[index]

    /** How many bands mark where the line breaks. */
    val breakCount: Int
        get() = breaks.size

    /** The [index]th break. */
    fun breakAt(index: Int): ChartBreakMark = breaks[index]

    /** The index of the break [x] is inside, or -1 when it's in none: the scrub reads that break's readout there. */
    fun breakIndexAt(x: Double): Int = breaks.indexOfFirst { x >= it.from && x <= it.to }

    /** The one label over breaks [first] to [last], clustered because they're too close to label apart ([ChartTexts.breakCluster]). */
    fun breakCluster(first: Int, last: Int): AppText = ChartTexts.breakCluster(breaks.subList(first, last + 1))

    /**
     * Where the labels over the breaks go, the breaks drawn at [bandsPx] (in order, left to right) with their labels [labelWidths] wide and
     * the label of a cluster of breaks [first] to [last] ([breakCluster]) [clusterWidth] wide ([ChartBreakLabels.place]), for the native
     * chart, which measures the text it draws.
     */
    fun breakLabels(
        bandsPx: List<PixelSpan>,
        labelWidths: List<Float>,
        gapPx: Float,
        clusterWidth: (first: Int, last: Int) -> Float,
    ): List<ChartBreakLabel> = ChartBreakLabels.place(labelWidths, bandsPx, gapPx, clusterWidth)

    /**
     * Where the marks' labels go between [from] and [to], their lines drawn at [linesPx] and their labels [labelWidths] wide, [gapPx] apart
     * ([ChartMarkLabels.place]), for the native chart, which measures the text it draws.
     */
    fun markLabels(linesPx: List<Float>, labelWidths: List<Float>, from: Float, to: Float, gapPx: Float): List<MarkLabelPlace> =
        ChartMarkLabels.place(
            marks.mapIndexed { i, mark -> MarkLabel(linesPx[i], labelWidths[i], bottom = mark.warning, early = mark.rule) },
            from,
            to,
            gapPx,
        )

    /** The selected stretch, if one is. */
    val selectedSpan: ChartSpan?
        get() = spans.firstOrNull { it.selected }

    /** This chart with [spans] marked instead. */
    fun withSpans(spans: List<ChartSpan>): LineChart =
        LineChart(
            points,
            xMin,
            xMax,
            axis,
            yTicks,
            xTicks,
            readouts,
            description,
            bands,
            average,
            steps,
            dots,
            backdrop,
            others,
            marks,
            fillAbove,
            spans.toImmutableList(),
            breaks,
        )

    /** The label of the tick in [ticks] at [value], or null when none is there. */
    fun labelAt(value: Double, ticks: List<ChartTick>): AppText? = ticks.firstOrNull { abs(it.value - value) < TICK_MATCH }?.label

    companion object {
        /**
         * A chart of [points] across [xMin] to [xMax] with labels at [xTicks]: its y axis chosen by [ChartAxis.of] (or [axis]), each
         * gridline labelled by [yLabel].
         */
        @Suppress("LongParameterList") // A chart's data, its axis's labels and its texts.
        fun of(
            points: List<LinePoint>,
            xMin: Double,
            xMax: Double,
            xTicks: List<ChartTick>,
            yLabel: (Double) -> AppText,
            readouts: List<AppText>,
            description: AppText,
            bands: List<BandStop> = emptyList(),
            axis: ChartAxis = ChartAxis.of(points.map { it.y }),
            average: Double? = null,
            steps: Boolean = false,
            dots: List<ChartDot> = emptyList(),
            backdrop: List<LinePoint> = emptyList(),
            others: List<ChartLine> = emptyList(),
            marks: List<ChartMark> = emptyList(),
            fillAbove: Boolean = false,
            breaks: List<ChartBreakMark> = emptyList(),
        ): LineChart =
            LineChart(
                points = points.toImmutableList(),
                xMin = xMin,
                xMax = xMax,
                axis = axis,
                yTicks = axis.ticks.map { ChartTick(it, yLabel(it)) }.toImmutableList(),
                xTicks = xTicks.toImmutableList(),
                readouts = readouts.toImmutableList(),
                description = description,
                bands = bands.toImmutableList(),
                average = average,
                steps = steps,
                dots = dots.toImmutableList(),
                backdrop = backdrop.toImmutableList(),
                others = others.toImmutableList(),
                marks = marks.toImmutableList(),
                fillAbove = fillAbove,
                breaks = breaks.toImmutableList(),
            )

        /**
         * [points] (an elevation) as a backdrop on [axis]: its lowest at the axis's bottom and its span (at least [minSpan]) filling
         * [BACKDROP_HEIGHT] of the chart, so the line in front stays readable and a flat route stays flat. Empty for fewer than two points.
         */
        fun backdropOf(points: List<LinePoint>, axis: ChartAxis, minSpan: Double = MIN_BACKDROP_SPAN): List<LinePoint> {
            if (points.size < 2) return emptyList()
            val low = points.minOf { it.y }
            val span = (points.maxOf { it.y } - low).coerceAtLeast(minSpan) / BACKDROP_HEIGHT
            val range = axis.max - axis.min
            return points.map { it.copy(y = axis.min + (it.y - low) / span * range) }
        }

        /** The share of a chart's height a backdrop's span fills. */
        const val BACKDROP_HEIGHT = 0.6

        /** The smallest span a backdrop is drawn over, in its unit: 20 m of elevation. */
        const val MIN_BACKDROP_SPAN = 20.0

        private const val TICK_MATCH = 1e-6
    }
}
