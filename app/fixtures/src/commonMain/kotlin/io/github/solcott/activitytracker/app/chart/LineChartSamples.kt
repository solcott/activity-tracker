package io.github.solcott.activitytracker.app.chart

import io.github.solcott.activitytracker.app.detail.ActivityDetailSamples
import io.github.solcott.activitytracker.app.detail.CardLines
import io.github.solcott.activitytracker.app.detail.ChartBreak
import io.github.solcott.activitytracker.app.detail.ChartBreakKind
import io.github.solcott.activitytracker.app.detail.ChartSample
import io.github.solcott.activitytracker.app.detail.LineSeries
import io.github.solcott.activitytracker.app.detail.StreamKind
import io.github.solcott.activitytracker.app.segment.SegmentSamples
import io.github.solcott.activitytracker.app.segment.TrailRating
import io.github.solcott.activitytracker.app.segment.chart
import io.github.solcott.activitytracker.app.settings.ThresholdHistorySamples
import io.github.solcott.activitytracker.app.settings.ThresholdHistoryTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.collections.immutable.toImmutableList

/**
 * Line charts as the native design gallery shows them: one in the accent colour with a gap in its samples, a segment's profile, and a
 * threshold's steps.
 */
object LineChartSamples {
    /** Heart rate over half an hour, untinted, with no samples for two minutes in the middle. */
    val plain: LineChart
        get() {
            val points =
                (0..60).map { i ->
                    val seconds = i * SAMPLE_SECONDS
                    LinePoint(seconds, 120 + 25 * sin(seconds / 600 * PI), gapBefore = i == GAP_AT)
                }
            fun bpm(value: Double) = AppText.named("unit_bpm", AppText.whole(value.roundToInt()))
            return LineChart.of(
                points = points,
                xMin = 0.0,
                xMax = points.last().x,
                xTicks = listOf(0, 10, 20, 30).map { ChartTick(it * 60.0, AppText.written("$it:00")) },
                yLabel = ::bpm,
                readouts = points.map { bpm(it.y) },
                description = AppText.written("Heart rate"),
            )
        }

    /** The climbing segment's profile in metric units, tinted by grade. */
    val profile: LineChart
        get() = checkNotNull(SegmentSamples.elevation.profile).chart(UnitSystem.Metric)

    /** The climbing segment's profile with two stretches marked along it in their levels' colours, the second selected. */
    val spanned: LineChart
        get() =
            profile.withSpans(
                listOf(
                    ChartSpan(profile.xMin, profile.xMin + (profile.xMax - profile.xMin) * 0.4, TrailRating.EASY),
                    ChartSpan(profile.xMin + (profile.xMax - profile.xMin) * 0.55, profile.xMax, TrailRating.DIFFICULT, selected = true),
                ),
            )

    /** The sample run's pace line, as its card charts it: inverted, the faster pace at the top, its average dashed. */
    val pace: LineChart
        get() {
            val card = ActivityDetailSamples.runPace
            return checkNotNull(CardLines.chart(card.series.first(), 3_600, card.pace, UnitSystem.Metric))
        }

    /** The sample ride's heart rate line, as its card charts it, its average dashed. */
    val heartRate: LineChart
        get() = CardLines.of(ActivityDetailSamples.rideHeartRate, ActivityDetailSamples.rideCharts, UnitSystem.Metric).first().chart

    /**
     * A heart rate line whose breaks are labelled: three short pauses close together, which share one label ("3 pauses · 6:00") on a
     * phone's width, then the strap dropping out for five minutes, labelled on its own.
     */
    val clustered: LineChart
        get() {
            val breaks =
                listOf(
                    ChartBreak(900, 1_020, ChartBreakKind.Paused),
                    ChartBreak(1_080, 1_200, ChartBreakKind.Paused),
                    ChartBreak(1_260, 1_380, ChartBreakKind.Paused),
                    ChartBreak(2_400, 2_700, ChartBreakKind.NoSignal),
                )
            val samples =
                (0..120)
                    .map { i -> (i * SAMPLE_SECONDS).toInt() }
                    .filterNot { at -> breaks.any { at > it.from && at < it.to } }
                    .map { at -> ChartSample(at, 140 + 15 * sin(at / 500.0), gapBefore = breaks.any { at == it.to }) }
            val series =
                LineSeries(StreamKind.HeartRate, samples.toImmutableList(), average = 140.0, max = 160.0, breaks = breaks.toImmutableList())
            return checkNotNull(CardLines.chart(series, 3_600, pace = null, UnitSystem.Metric))
        }

    /** A threshold's step chart with its dots and values, and the same threshold as a sparkline, from threshold history's samples. */
    val steps: LineChart
        get() = checkNotNull(ThresholdHistoryTexts.chart(thresholdPower, detailed = true))

    val sparkline: LineChart
        get() = checkNotNull(ThresholdHistoryTexts.chart(thresholdPower, detailed = false))

    private val thresholdPower
        get() = checkNotNull(ThresholdHistorySamples.variants["charted"]?.groups).first().thresholds.first()

    private const val SAMPLE_SECONDS = 30.0
    private const val GAP_AT = 31
}
