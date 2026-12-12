package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.reducesMotion
import io.github.solcott.activitytracker.app.ui.theme.WebChromeColors
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList

/**
 * One day of the athlete's week as the web sky draws it (ui/web-shell): its weekday ([label], "Fri"), its moving time in whole [minutes],
 * the [text] its peak's label shows ("Fri · 1 h 35 m"), and whether it is still [toCome], which is flat ground with no label.
 */
@Immutable data class SkyDay(val label: String, val minutes: Int, val text: String, val toCome: Boolean)

/**
 * The athlete's weeks as the web sky's two ranges (ui/web-shell): [thisWeek] the near range and [lastWeek] the far one, seven days each
 * from Monday, and the [description] a screen reader reads for them ("This week: 4 activities, 4 h 22 m. Last week: 6 activities, 7 h").
 */
@Immutable data class SkyWeek(val thisWeek: ImmutableList<SkyDay>, val lastWeek: ImmutableList<SkyDay>, val description: String)

/**
 * The sky's ranges drawn from the athlete's weeks: a peak a day, as tall as its time, across the content's width with low foothills beyond
 * (or the window's width when [compact]). Pointing at a day of this week, or focusing the ranges (one stop, the arrow keys moving along the
 * days), shows its label over the peak. They rise from the ground once per page visit ([rememberSkyGrowth]).
 */
@Composable
internal fun WeekRanges(week: SkyWeek, colors: WebChromeColors, compact: Boolean, modifier: Modifier = Modifier) {
    val growth = rememberSkyGrowth(skyShares(week))
    var hovered by remember(week) { mutableStateOf<Int?>(null) }
    var keyed by remember(week) { mutableStateOf<Int?>(null) }
    val today = week.thisWeek.indexOfLast { !it.toCome }.coerceAtLeast(0)
    val shown = hovered ?: keyed
    val background = MaterialTheme.colorScheme.background
    Box(
        modifier
            .testTag(TestTags.SKY_WEEK)
            .semantics {
                contentDescription = week.description
                shown?.let { stateDescription = week.thisWeek[it].text }
            }
            .pointerInput(week, compact) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        hovered =
                            when (event.type) {
                                PointerEventType.Exit -> null
                                else -> {
                                    val x = event.changes.first().position.x
                                    SkySpan.of(size.width.toFloat(), compact, this).dayAt(x)?.takeUnless { week.thisWeek[it].toCome }
                                }
                            }
                    }
                }
            }
            .onFocusChanged { keyed = if (it.isFocused) today else null }
            .onKeyEvent { event ->
                val from = keyed ?: return@onKeyEvent false
                val step =
                    when (event.key) {
                        Key.DirectionLeft -> -1
                        Key.DirectionRight -> 1
                        else -> return@onKeyEvent false
                    }
                if (event.type == KeyEventType.KeyDown) keyed = (from + step).coerceIn(0, today)
                true
            }
            .focusable(),
    ) {
        Spacer(
            Modifier.fillMaxSize().drawWithCache {
                val width = size.width
                val height = size.height
                val span = SkySpan.of(width, compact, this)
                val ground = height * GROUND
                val shares = growth.shown
                fun range(days: List<Float>, top: Float, default: List<Offset>): Path {
                    val hills = if (compact) emptyList() else foothills(projected(default, width, height), span, height, ground)
                    return rangePath(weekRange(days, top, span, height, ground, hills), width, height)
                }
                val far = range(shares.lastWeek, FAR_TOP, FarRange)
                val near = range(shares.thisWeek, NEAR_TOP, NearRange)
                val strip = GROUND_STRIP.toPx()
                onDrawBehind {
                    drawRect(colors.sky)
                    drawPath(far, colors.farRange)
                    drawPath(near, colors.nearRange)
                    drawRect(background, topLeft = Offset(0f, height - strip))
                }
            },
        )
        shown?.let { DayLabel(week.thisWeek[it].text, it, growth, compact, colors.sky) }
    }
}

/** A day's label: a white pill in the sky's ink, 8dp over a 4dp dot on the summit, kept inside the week's width. */
@Composable
private fun DayLabel(text: String, day: Int, growth: SkyGrowth, compact: Boolean, ink: Color) {
    Layout(
        content = {
            Text(
                text,
                style = MaterialTheme.typography.labelMedium,
                color = ink,
                maxLines = 1,
                // The ranges' state description says it; the pill is for the eye.
                modifier =
                    Modifier.testTag(TestTags.SKY_DAY_LABEL)
                        .clearAndSetSemantics {}
                        .background(Color.White, CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
            )
            Box(Modifier.size(DOT).background(Color.White, CircleShape))
        },
        modifier = Modifier.fillMaxSize(),
    ) { measurables, constraints ->
        val pill = measurables[0].measure(Constraints())
        val dot = measurables[1].measure(Constraints())
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val span = SkySpan.of(width, compact, this)
        layout(constraints.maxWidth, constraints.maxHeight) {
            // Read while placing, so the grow-in moves the label without measuring it again.
            val peak = peakY(growth.shown.thisWeek[day], NEAR_TOP, height, height * GROUND)
            val x = span.dayX(day)
            dot.place((x - dot.width / 2f).roundToInt(), (peak - dot.height / 2f).roundToInt())
            val left = (x - pill.width / 2f).coerceIn(span.start, maxOf(span.start, span.end - pill.width))
            pill.place(left.roundToInt(), (peak - dot.height / 2f - LABEL_GAP.toPx() - pill.height).roundToInt())
        }
    }
}

/** Each day's share of the tallest a peak can be, this week's and last week's. */
@Immutable internal data class SkyShares(val thisWeek: List<Float>, val lastWeek: List<Float>)

/**
 * Each day's height as a share of the tallest a peak can be: its time over the busiest day of either week, never over less than an hour
 * ([MIN_SCALE_MINUTES]). A day to come is ground.
 */
internal fun skyShares(week: SkyWeek): SkyShares {
    val busiest = (week.thisWeek + week.lastWeek).filterNot { it.toCome }.maxOfOrNull { it.minutes } ?: 0
    val scale = maxOf(MIN_SCALE_MINUTES, busiest).toFloat()
    fun shares(days: List<SkyDay>) = days.map { if (it.toCome) 0f else (it.minutes / scale).coerceIn(0f, 1f) }
    return SkyShares(shares(week.thisWeek), shares(week.lastWeek))
}

/** Where the week's seven days sit across the sky, in pixels: the content's width from 600dp, else the window's. */
internal class SkySpan(val start: Float, val end: Float) {
    val dayWidth: Float
        get() = (end - start) / DAYS

    /** The middle of [day]'s seventh, where its peak stands. */
    fun dayX(day: Int): Float = start + (day + 0.5f) * dayWidth

    /** The day under [x], or null over the foothills. */
    fun dayAt(x: Float): Int? = if (x < start || x > end) null else ((x - start) / dayWidth).toInt().coerceIn(0, DAYS - 1)

    companion object {
        fun of(width: Float, compact: Boolean, density: Density): SkySpan =
            with(density) {
                if (compact) {
                    SkySpan(0f, width)
                } else {
                    val content = minOf(width, WebChromeMaxWidth.toPx()) - webChromeMargin(compact = false).toPx() * 2
                    val left = (width - content) / 2
                    SkySpan(left, left + content)
                }
            }
    }
}

/** The summit's height for a day's [share] on a range whose tallest peak reaches [top] of [height] above its foot. */
internal fun peakY(share: Float, top: Float, height: Float, ground: Float): Float = ground - share * (ground - (1 - top) * height)

/**
 * A week's range through [span]: ground at each day's edge, a summit at each day's middle, with the [foothills] outside the week (half a
 * day clear of it, so their slopes run down to its ground).
 */
internal fun weekRange(
    shares: List<Float>,
    top: Float,
    span: SkySpan,
    height: Float,
    ground: Float,
    foothills: List<Offset>,
): List<Offset> {
    val clear = span.dayWidth / 2
    val days = buildList {
        add(Offset(span.start, ground))
        shares.forEachIndexed { day, share ->
            add(Offset(span.dayX(day), peakY(share, top, height, ground)))
            add(Offset(span.start + (day + 1) * span.dayWidth, ground))
        }
    }
    return foothills.filter { it.x < span.start - clear } + days + foothills.filter { it.x > span.end + clear }
}

/**
 * The default range's [points] (pixels) brought down to foothills: the same rises and falls, from the ground (its lowest point) to at most
 * [FOOTHILL_TOP] of the height (its highest).
 */
internal fun foothills(points: List<Offset>, span: SkySpan, height: Float, ground: Float): List<Offset> {
    if (span.start <= 0f || points.isEmpty()) return emptyList()
    val highest = points.minOf { it.y }
    val lowest = points.maxOf { it.y }
    if (lowest <= highest) return emptyList()
    val tallest = ground - (1 - FOOTHILL_TOP) * height
    return points.map { Offset(it.x, ground - (lowest - it.y) / (lowest - highest) * tallest) }
}

/**
 * The days' shown heights: from the ground to the week's over [GROW_MILLIS] the first time a page shows them in a visit, from the old
 * heights to the new when the week changes afterwards, and at once with reduced motion.
 */
@Stable
internal class SkyGrowth(initial: SkyShares, grown: Boolean) {
    private val progress = Animatable(if (grown) 1f else 0f)
    private var from by mutableStateOf(if (grown) initial else initial.flat())
    private var to by mutableStateOf(initial)

    val shown: SkyShares
        get() {
            val t = progress.value
            return SkyShares(lerp(from.thisWeek, to.thisWeek, t), lerp(from.lastWeek, to.lastWeek, t))
        }

    suspend fun settle(target: SkyShares, animate: Boolean) {
        if (target != to) {
            from = shown
            to = target
            progress.snapTo(0f)
        }
        if (animate) progress.animateTo(1f, tween(GROW_MILLIS, easing = FastOutSlowInEasing)) else progress.snapTo(1f)
    }

    private fun SkyShares.flat() = SkyShares(thisWeek.map { 0f }, lastWeek.map { 0f })

    private fun lerp(a: List<Float>, b: List<Float>, t: Float) = b.mapIndexed { i, end -> (a.getOrElse(i) { 0f }) * (1 - t) + end * t }
}

/** The days' heights for [target], grown in once per page visit (kept in the page's saved state) and never under reduced motion. */
@Composable
internal fun rememberSkyGrowth(target: SkyShares): SkyGrowth {
    var grown by rememberSaveable { mutableStateOf(false) }
    val reduced = reducesMotion()
    val growth = remember { SkyGrowth(target, grown = grown || reduced) }
    LaunchedEffect(growth, target, reduced) {
        grown = true
        growth.settle(target, animate = !reduced)
    }
    return growth
}

private const val DAYS = 7

/** The tallest a near peak and a far peak can be, as a share of the ranges' height; the foothills' tallest. */
internal const val NEAR_TOP = 0.82f
internal const val FAR_TOP = 0.78f
private const val FOOTHILL_TOP = 0.30f

/** Where the ranges' ground is, as a share of their height from the top: the default near range's valleys. */
internal const val GROUND = 0.89f

/** A day is measured against the busiest day, or an hour when every day is shorter. */
private const val MIN_SCALE_MINUTES = 60

internal const val GROW_MILLIS = 600

private val GROUND_STRIP = 6.dp
private val DOT = 4.dp
private val LABEL_GAP = 8.dp
