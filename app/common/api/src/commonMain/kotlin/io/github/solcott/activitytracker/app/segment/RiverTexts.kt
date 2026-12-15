package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.rivers.FlowRange
import io.github.solcott.activitytracker.data.rivers.FlowTrend
import io.github.solcott.activitytracker.data.rivers.FlowUnits
import io.github.solcott.activitytracker.data.rivers.RiverFlow
import io.github.solcott.activitytracker.data.rivers.RiverVerdict
import io.github.solcott.activitytracker.data.rivers.WhitewaterClass
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.formatDecimal
import io.github.solcott.activitytracker.lexicon.app.RiverView
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/**
 * A section's class on its sign's tile (segments/path-page): the class in Roman numerals ([value], "III") over the hardest rapid's in
 * parentheses ([hardest], "(IV)") when harder, read as one phrase ([spoken]: "Class III, hardest rapid IV").
 */
@Immutable data class SignClass(val value: String, val hardest: String?, val spoken: AppText)

/**
 * Where a section's reading sits in its runnable range (segments/path-page): the range from [rangeStart] to [rangeEnd] and the reading at
 * [marker], each a share of the bar from 0 to 1, with [low], the range ([range], "1,500 – 12,000 cfs") and [high] under it.
 */
@Immutable
data class FlowBar(val rangeStart: Float, val rangeEnd: Float, val marker: Float, val low: AppText, val range: AppText, val high: AppText)

/**
 * A section's flow at the head of its Conditions card (segments/path-page, `RiverFlowBlock`): the verdict [word] (Low, Runnable or High;
 * none when it can't judge), the [figure] ("4,860 cfs"; none before the gauge is read), muted when [stale], the [trend], the range [bar],
 * and the muted [line] naming the gauge and its age, which opens [gaugeUrl] (none for a section with no gauge).
 */
@Immutable
data class RiverFlowBlock(
    val word: AppText? = null,
    val figure: AppText? = null,
    val stale: Boolean = false,
    val trend: AppText? = null,
    val bar: FlowBar? = null,
    val line: AppText,
    val gaugeUrl: String? = null,
) {
    /** Whether the block leads with a figure: the word, the figure and the trend on one row. */
    val hasFigure: Boolean
        get() = figure != null
}

/**
 * What the apps say about whitewater sections (segments/whitewater-sections, dev/shared-display-text): the sign's kicker, class tile and
 * figures, the flow's word, figure, trend, range and gauge lines, the browse row's parts and the paddle one-way wording, for the shared and
 * the native UI.
 */
@Suppress("TooManyFunctions") // One per part of the sign, the flow block and the row, which both UIs ask by name.
object RiverTexts {
    /** The sign's kicker: "Whitewater · Paddle". */
    val kicker: AppText
        get() = AppText.dotted(AppText.named("river_kicker"), SegmentTexts.sportGroup(SegmentSportGroup.PADDLE))

    /** What a section is called where a trail says "Trail": "Section". */
    val section: AppText = AppText.named("river_section")

    /** Trail details' label for the class. */
    val classLabel: AppText = AppText.named("trail_detail_whitewater_class")

    /** A paddle segment's one way, in place of any other: "Downstream only" (segments/segment-direction). */
    val downstreamOnly: AppText = AppText.named("segment_one_way_downstream")

    /** "Paddle downstream only", after [sports] in a mixed line. */
    fun downstreamOnly(sports: AppText): AppText = AppText.named("segment_sports_one_way_downstream", sports)

    /** A section with no gauge, in its Conditions card. */
    val noGauge: AppText = AppText.named("river_no_gauge")

    /** [trail]'s class as written ("III (IV)"); null without one. */
    fun written(trail: TrailAttributes?): String? = WhitewaterClass.written(trail?.whitewaterClass, trail?.whitewaterHardest)

    /** "Class III (IV)" in a line; null without a class. */
    fun classLine(trail: TrailAttributes?): AppText? = written(trail)?.let { AppText.named("river_class", AppText.written(it)) }

    /** The sign's class tile; null without a class, when the tile holds the river glyph alone, unread. */
    fun signClass(trail: TrailAttributes?): SignClass? {
        val value = WhitewaterClass.roman(trail?.whitewaterClass) ?: return null
        val hardest = WhitewaterClass.roman(WhitewaterClass.harder(trail?.whitewaterClass, trail?.whitewaterHardest))
        val spoken =
            if (hardest != null) AppText.named("river_class_spoken_hardest", AppText.written(value), AppText.written(hardest))
            else AppText.named("river_class_spoken", AppText.written(value))
        return SignClass(value, hardest?.let { "($it)" }, spoken)
    }

    /**
     * The sign's figures: its Length (to a tenth, as a guidebook gives a run), its Gradient from its profile's [descentMeters] and
     * [climbMeters] (left out without a profile, or when it doesn't fall) and its [rapids] (left out at none).
     */
    fun signFigures(lengthMeters: Long, descentMeters: Double?, climbMeters: Double?, rapids: Int?, units: UnitSystem): List<SignFigure> =
        listOfNotNull(
            SignFigure(length(lengthMeters, units), AppText.named("path_figure_length")),
            gradient(lengthMeters, descentMeters, climbMeters, units)?.let { SignFigure(it, AppText.named("path_figure_gradient")) },
            rapids?.takeIf { it > 0 }?.let { SignFigure(AppText.whole(it), AppText.named("path_figure_rapids")) },
        )

    /** A section's length to a tenth ("17.1 mi"). */
    fun length(meters: Long, units: UnitSystem): AppText = StatText.distance(meters.toDouble(), units, 1)

    /**
     * How steeply it falls: its descent less its climb over its length, in feet per mile ("9 ft/mi") or metres per kilometre ("1.7 m/km",
     * to a tenth under 10); null without a profile or a length, or when it doesn't fall.
     */
    fun gradient(lengthMeters: Long, descentMeters: Double?, climbMeters: Double?, units: UnitSystem): AppText? {
        val drop = if (descentMeters != null && climbMeters != null && lengthMeters > 0) descentMeters - climbMeters else 0.0
        val perUnit = UnitConversions.toElevationUnit(drop, units) / UnitConversions.toDistanceUnit(lengthMeters.toDouble(), units)
        return when {
            drop <= 0 -> null
            units == UnitSystem.Imperial -> AppText.named("river_gradient_imperial", AppText.whole(perUnit.roundToInt()))
            else -> AppText.named("river_gradient_metric", AppText.written(formatDecimal(perUnit, if (perUnit < TENTHS_BELOW) 1 else 0)))
        }
    }

    /** The verdict's word: "Low", "Runnable", "High". */
    fun word(verdict: RiverVerdict): AppText = AppText.named("river_verdict_${verdict.name.lowercase()}")

    /** The verdict in a browse row: "Low now", "Runnable now", "High now". */
    fun nowWord(verdict: RiverVerdict): AppText = AppText.named("river_now_${verdict.name.lowercase()}")

    /** The trend's word: "Rising", "Falling", "Steady". */
    fun trend(trend: FlowTrend): AppText = AppText.named("river_trend_${trend.name.lowercase()}")

    /** [lps] in [units]: "4,860 cfs" (US), "138 m³/s" (metric). */
    fun figure(lps: Int, units: UnitSystem): AppText =
        if (units == UnitSystem.Imperial) AppText.named("river_flow_cfs", AppText.written(cfs(lps)))
        else AppText.named("river_flow_cms", AppText.written(cubicMetres(lps)))

    /** The runnable range in [units]: "1,500 – 12,000 cfs". */
    fun range(range: FlowRange, units: UnitSystem): AppText =
        if (units == UnitSystem.Imperial) {
            AppText.named("river_range_cfs", AppText.written(cfs(range.fromLps)), AppText.written(cfs(range.toLps)))
        } else {
            AppText.named("river_range_cms", AppText.written(cubicMetres(range.fromLps)), AppText.written(cubicMetres(range.toLps)))
        }

    /** A flow in cfs: whole and grouped ("4,860"), to a tenth under 10. */
    private fun cfs(lps: Int): String {
        val value = FlowUnits.lpsToCfs(lps.toDouble())
        return formatDecimal(value, if (value < TENTHS_BELOW) 1 else 0)
    }

    /** A flow in m³/s: whole from 100 ("138"), to a tenth from 10, else to a hundredth. */
    private fun cubicMetres(lps: Int): String {
        val value = FlowUnits.lpsToCubicMetres(lps.toDouble())
        val decimals =
            when {
                value >= WHOLE_FROM -> 0
                value >= TENTHS_BELOW -> 1
                else -> 2
            }
        return formatDecimal(value, decimals)
    }

    /** How long ago a reading was: "25 min ago", "7 hours ago", "2 days ago". */
    fun ago(age: Duration): AppText =
        when {
            age < 1.hours -> AppText.count("river_minutes_ago", age.inWholeMinutes.toInt().coerceAtLeast(1))
            age < 1.days -> AppText.count("river_hours_ago", age.inWholeHours.toInt())
            else -> AppText.count("river_days_ago", age.inWholeDays.toInt())
        }

    /** The gauge's name, else its site number as USGS writes it. */
    private fun gaugeName(river: RiverView): AppText =
        AppText.written(river.gaugeName?.takeIf { it.isNotBlank() } ?: river.usgsSite.orEmpty())

    /** "USGS gauge · Colorado River near CO-UT state line · 25 min ago"; without a reading, the gauge alone. */
    fun gaugeLine(river: RiverView, age: Duration?): AppText =
        if (age == null) AppText.named("river_gauge_unread", gaugeName(river))
        else AppText.named("river_gauge_line", gaugeName(river), ago(age))

    /** "Last reading 7 hours ago · USGS gauge · Colorado River near CO-UT state line". */
    fun staleLine(river: RiverView, age: Duration): AppText = AppText.named("river_stale_line", ago(age), gaugeName(river))

    /** The gauge's page on USGS's site: its monitoring location id as USGS serves it ("USGS-09163500"), which the page takes. */
    fun gaugeUrl(site: String): String = "https://waterdata.usgs.gov/monitoring-location/$site/"

    /**
     * A section's flow block at [now] in [units] (segments/path-page): from its [river], the word, figure, trend and bar while fresh and in
     * a range; the figure and trend without a range; the figure muted and the stale line once [RiverFlow.STALE_AFTER] old; the gauge line
     * alone before a reading; "No flow gauge for this section." without a gauge (no view, or one with no `usgsSite`).
     */
    fun block(river: RiverView?, now: Instant, units: UnitSystem): RiverFlowBlock {
        // The AppView serves a gaugeless section's view with no site, for its rapid count alone.
        val site = river?.usgsSite?.takeIf { it.isNotBlank() }
        val flow = RiverFlow.of(river)
        return when {
            river == null || site == null -> RiverFlowBlock(line = noGauge)
            flow == null -> RiverFlowBlock(line = gaugeLine(river, null), gaugeUrl = gaugeUrl(site))
            flow.isStale(now) ->
                RiverFlowBlock(
                    figure = figure(flow.flowLps, units),
                    stale = true,
                    line = staleLine(river, flow.age(now)),
                    gaugeUrl = gaugeUrl(site),
                )
            else -> fresh(river, site, flow, now, units)
        }
    }

    /** A fresh reading's block: the word and bar while it has a range. */
    private fun fresh(river: RiverView, site: String, flow: RiverFlow, now: Instant, units: UnitSystem): RiverFlowBlock {
        val verdict = flow.verdict(now)
        return RiverFlowBlock(
            word = verdict?.let(::word),
            figure = figure(flow.flowLps, units),
            trend = flow.trend?.let(::trend),
            bar = flow.range?.takeIf { verdict != null }?.let { bar(flow.flowLps, it, units) },
            line = gaugeLine(river, flow.age(now)),
            gaugeUrl = gaugeUrl(site),
        )
    }

    /**
     * The range bar: the range from [RANGE_START] to [RANGE_END] of the bar, a reading below it placed by its share of the range's low end
     * in what's left before it, and one above by its share of the range's high end again in what's left after it.
     */
    fun bar(lps: Int, range: FlowRange, units: UnitSystem): FlowBar {
        val marker =
            when {
                lps < range.fromLps -> RANGE_START * lps / range.fromLps
                lps > range.toLps -> RANGE_END + (1 - RANGE_END) * ((lps - range.toLps).toFloat() / range.toLps).coerceAtMost(1f)
                else -> RANGE_START + (RANGE_END - RANGE_START) * (lps - range.fromLps) / (range.toLps - range.fromLps)
            }
        return FlowBar(
            RANGE_START,
            RANGE_END,
            marker.coerceIn(0f, 1f),
            word(RiverVerdict.Low),
            range(range, units),
            word(RiverVerdict.High),
        )
    }

    /** Where the runnable range starts and ends on the bar. */
    const val RANGE_START: Float = 0.2f
    const val RANGE_END: Float = 0.8f

    private const val TENTHS_BELOW = 10.0
    private const val WHOLE_FROM = 100.0
}
