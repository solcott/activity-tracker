package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.reducesMotion
import io.github.solcott.activitytracker.app.ui.theme.WebChromeColors
import io.github.solcott.activitytracker.data.layout.SkyPalette
import io.github.solcott.activitytracker.data.layout.SkyRanges
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * One day of the athlete's week as the web sky draws it (ui/web-shell): its weekday ([label], "Fri"), its moving time in whole [minutes],
 * the [text] its peak's label shows ("Fri · 1 h 35 m"), and whether it is still [toCome], which is flat ground with no label. On an Android
 * tab's heading (ui/phone-sky) its [initial] stands under its peak, and [today]'s peak is white.
 */
@Immutable
data class SkyDay(
    val label: String,
    val minutes: Int,
    val text: String,
    val toCome: Boolean,
    val initial: String = "",
    val today: Boolean = false,
)

/**
 * The athlete's weeks as the web sky's two ranges (ui/web-shell): [thisWeek] the near range and [lastWeek] the far one, seven days each
 * from Monday, [lastWeekLabel] ("Last week") over the far range's peak on [lastWeekDay] (null: none), and the [description] a screen reader
 * reads for them ("This week: 4 activities, 4 h 22 m. Last week: 6 activities, 7 h").
 */
@Immutable
data class SkyWeek(
    val thisWeek: ImmutableList<SkyDay>,
    val lastWeek: ImmutableList<SkyDay>,
    val description: String,
    val lastWeekLabel: String = "",
    val lastWeekDay: Int? = null,
) {
    companion object {
        /**
         * A page that shows the week before it has loaded: flat ground with the foothills, nothing to point at or read, so the week rises
         * from what is already on screen rather than replacing the default ranges.
         */
        val Pending: SkyWeek = SkyWeek(persistentListOf(), persistentListOf(), "")
    }
}

/**
 * The sky's ranges drawn from the athlete's weeks: a peak a day, as tall as its time, across the content's width with low foothills beyond
 * (or the window's width when [compact]). Pointing at a day of this week, or focusing the ranges (one stop, the arrow keys moving along the
 * days), shows its label over the peak. They rise from the ground once per page visit ([rememberSkyGrowth]).
 *
 * With a [memory] they are an Android tab's (ui/phone-sky): the days' initials stand along a deeper foot, today's peak is white, and a
 * finger along them shows each day with a tick. The heights last seen are kept there, so an activity saved while the page was covered grows
 * today's peak as the athlete comes back, with its label over it for a moment.
 */
@Composable
internal fun WeekRanges(
    week: SkyWeek,
    colors: WebChromeColors,
    compact: Boolean,
    grown: Boolean,
    onGrow: () -> Unit,
    modifier: Modifier = Modifier,
    memory: SkyMemory? = null,
) {
    val shares = skyShares(week)
    val growth = rememberSkyGrowth(shares, grown, from = memory?.shares, onGrow = onGrow)
    val current by rememberUpdatedState(week)
    // Kept across a change to the week, which only narrows them, so a label under the pointer or keyboard stays.
    val named = memory != null
    val pointer = remember(named) { SkyPointer(touches = named) }
    if (memory != null) SkyLanding(memory, shares, week, pointer)
    if (named) SkyTouches(pointer)
    val shown = pointer.shown(week)
    val background = MaterialTheme.colorScheme.background
    val interactive = if (week.thisWeek.isEmpty()) Modifier else Modifier.skyWeekInput(week, shown, compact, pointer) { current }
    Box(modifier.then(interactive)) {
        Spacer(
            Modifier.fillMaxSize().drawWithCache {
                val width = size.width
                val height = size.height
                val span = SkySpan.of(width, compact, this)
                val ground = groundOf(height, named)
                val shares = growth.shown
                fun range(days: List<Float>, top: Float, hills: FoothillStyle): Path {
                    val foot = if (compact) Foothills.None else foothills(span, width, height, ground, hills, hills.step.toPx())
                    return rangePath(weekRange(days, top, span, height, ground, foot), width, height)
                }
                val far = range(shares.lastWeek, FAR_TOP, FoothillStyle.Far)
                val near = range(shares.thisWeek, NEAR_TOP, FoothillStyle.Near)
                val today = if (named) todayPeak(week, shares.thisWeek, span, height, ground) else null
                val strip = GROUND_STRIP.toPx()
                onDrawBehind {
                    drawRect(colors.sky)
                    drawPath(far, colors.farRange)
                    drawPath(near, colors.nearRange)
                    today?.let { drawPath(it, Color(SkyPalette.Light.today)) }
                    if (!named) drawRect(background, topLeft = Offset(0f, height - strip))
                }
            },
        )
        if (named) DayInitials(week, compact)
        // One label at a time: a day's own takes its place.
        if (shown == null) week.lastWeekDay?.let { LastWeekLabel(week.lastWeekLabel, it, growth, compact, named) }
        shown?.let { DayLabel(week.thisWeek[it].text, it, growth, compact, named, colors.sky) }
    }
}

/**
 * The day the pointer is over and the day the keyboard is on, either of which shows its label. With [touches] a finger reads days too
 * ([skyTouch]).
 */
@Stable
internal class SkyPointer(val touches: Boolean = false) {
    var hovered by mutableStateOf<Int?>(null)
    var keyed by mutableStateOf<Int?>(null)

    /** Today, for a moment after an activity grew its peak ([SkyLanding]). */
    var landed by mutableStateOf<Int?>(null)

    /** Whether the finger that chose [hovered] has lifted, so its label goes after a moment ([SkyTouches]). */
    var lifted by mutableStateOf(false)

    /** The day whose label shows: one of this week's days so far, never while the week is pending. */
    fun shown(week: SkyWeek): Int? {
        val today = week.today
        return (hovered ?: keyed ?: landed)?.takeIf { week.thisWeek.isNotEmpty() && it <= today && !week.thisWeek[it].toCome }
    }
}

/** The last of this week's days that isn't to come. */
internal val SkyWeek.today: Int
    get() = thisWeek.indexOfLast { !it.toCome }.coerceAtLeast(0)

/**
 * The ranges as one stop for the pointer, the keyboard and a screen reader: [week]'s description, the [shown] day's text as its state, the
 * day under the pointer (with [SkyPointer.touches] a finger's too, [skyTouch]), and the arrow keys along the days so far. [current] is the
 * latest week, read as the pointer moves.
 */
private fun Modifier.skyWeekInput(
    week: SkyWeek,
    shown: Int?,
    compact: Boolean,
    pointer: SkyPointer,
    current: () -> SkyWeek,
): Modifier =
    testTag(TestTags.SKY_WEEK)
        .semantics {
            contentDescription = week.description
            shown?.let { stateDescription = week.thisWeek[it].text }
        }
        .then(if (pointer.touches) Modifier.skyTouch(compact, pointer, current) else Modifier)
        .pointerInput(compact, pointer) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    if (pointer.touches && event.changes.first().type == PointerType.Touch) continue
                    pointer.hovered =
                        if (event.type == PointerEventType.Exit) {
                            null
                        } else {
                            val days = current().thisWeek
                            SkySpan.of(size.width.toFloat(), compact, this).dayAt(event.changes.first().position.x)?.takeUnless {
                                days.getOrNull(it)?.toCome != false
                            }
                        }
                }
            }
        }
        .onFocusChanged { pointer.keyed = if (it.isFocused) current().today else null }
        .onKeyEvent { event ->
            val from = pointer.keyed ?: return@onKeyEvent false
            val step =
                when (event.key) {
                    Key.DirectionLeft -> -1
                    Key.DirectionRight -> 1
                    else -> return@onKeyEvent false
                }
            val today = current().today
            if (event.type == KeyEventType.KeyDown) pointer.keyed = (from.coerceAtMost(today) + step).coerceIn(0, today)
            true
        }
        .focusable()

/**
 * A day's label: a white pill in the sky's ink, 8dp over a 4dp dot on the summit as drawn, kept inside the week's width and the page's
 * margins.
 */
@Composable
private fun DayLabel(text: String, day: Int, growth: SkyGrowth, compact: Boolean, named: Boolean, ink: Color) {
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
        val margin = webChromeMargin(compact).toPx()
        val lo = maxOf(span.start, margin)
        val hi = minOf(span.end, width - margin)
        layout(constraints.maxWidth, constraints.maxHeight) {
            // Read while placing, so the grow-in moves the label without measuring it again.
            val peak = SkyRanges.summitY(growth.shown.thisWeek[day], NEAR_TOP, height, groundOf(height, named))
            val x = span.dayX(day)
            dot.place((x - dot.width / 2f).roundToInt(), (peak - dot.height / 2f).roundToInt())
            val gap = LABEL_GAP.toPx()
            val above = peak - dot.height / 2f - gap - pill.height
            if (above >= 0f) {
                val left = (x - pill.width / 2f).coerceIn(lo, maxOf(lo, hi - pill.width))
                pill.place(left.roundToInt(), above.roundToInt())
            } else {
                // A summit too near the top for the pill over it: beside it instead, on the side with room, so it never covers the
                // heading or its actions.
                val right = x + dot.width / 2f + gap
                val left = if (right + pill.width <= hi) right else x - dot.width / 2f - gap - pill.width
                pill.place(
                    left.coerceIn(lo, maxOf(lo, hi - pill.width)).roundToInt(),
                    (peak - pill.height / 2f).roundToInt().coerceAtLeast(0),
                )
            }
        }
    }
}

/** "Last week", quiet over the far range's peak on [day], inside the week's width and the page's margins. */
@Composable
private fun LastWeekLabel(text: String, day: Int, growth: SkyGrowth, compact: Boolean, named: Boolean) {
    Layout(
        content = {
            // The ranges' description says it.
            Text(
                text,
                Modifier.testTag(TestTags.SKY_LAST_WEEK).clearAndSetSemantics {},
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = LAST_WEEK_ALPHA),
                maxLines = 1,
            )
        },
        modifier = Modifier.fillMaxSize(),
    ) { measurables, constraints ->
        val label = measurables.single().measure(Constraints())
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val span = SkySpan.of(width, compact, this)
        val margin = webChromeMargin(compact).toPx()
        val lo = maxOf(span.start, margin)
        val hi = minOf(span.end, width - margin)
        layout(constraints.maxWidth, constraints.maxHeight) {
            val share = growth.shown.lastWeek.getOrNull(day) ?: return@layout
            val peak = SkyRanges.summitY(share, FAR_TOP, height, groundOf(height, named))
            val left = (span.dayX(day) - label.width / 2f).coerceIn(lo, maxOf(lo, hi - label.width))
            label.place(left.roundToInt(), (peak - LAST_WEEK_GAP.toPx() - label.height).roundToInt().coerceAtLeast(0))
        }
    }
}

/** Each day's share of the tallest a peak can be, this week's and last week's. */
@Immutable internal data class SkyShares(val thisWeek: List<Float>, val lastWeek: List<Float>)

/**
 * Each day's height as a share of the tallest a peak can be: its time over the busiest day of either week, never over less than an hour
 * ([SkyRanges.share]). A day to come is ground.
 */
internal fun skyShares(week: SkyWeek): SkyShares {
    val busiest = (week.thisWeek + week.lastWeek).filterNot { it.toCome }.maxOfOrNull { it.minutes } ?: 0
    fun shares(days: List<SkyDay>) = days.map { if (it.toCome) 0f else SkyRanges.share(it.minutes, busiest) }
    return SkyShares(shares(week.thisWeek), shares(week.lastWeek))
}

/** Where the week's seven days sit across the sky, in pixels: the content's width from 600dp, else the window's. */
internal class SkySpan(val start: Float, val end: Float) {
    val dayWidth: Float
        get() = (end - start) / DAYS

    /** The middle of [day]'s seventh, where its peak stands. */
    fun dayX(day: Int): Float = start + (day + HALF) * dayWidth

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

/**
 * A week's range through [span]: ground at each day's edge, a summit at each day's middle, with the [foothills] either side of it (their
 * first slope starting at the week's edge).
 */
// The range's frame (span, height, ground) is what the drawing and the label share; a holder for it would only be unpacked again.
@Suppress("LongParameterList")
internal fun weekRange(
    shares: List<Float>,
    top: Float,
    span: SkySpan,
    height: Float,
    ground: Float,
    foothills: Foothills = Foothills.None,
): List<Offset> {
    val days = buildList {
        add(Offset(span.start, ground))
        if (shares.isEmpty()) add(Offset(span.end, ground))
        shares.forEachIndexed { day, share ->
            add(Offset(span.dayX(day), SkyRanges.peakY(share, top, height, ground)))
            add(Offset(span.start + (day + 1) * span.dayWidth, ground))
        }
    }
    return foothills.left + days + foothills.right
}

/** A range's foothills: how tall their tallest is ([top] of the height), how far apart they stand, and the run of their heights. */
// The two ranges' foothills, tuned by eye against the brief's sketch: each value is named by its parameter.
@Suppress("MagicNumber")
internal enum class FoothillStyle(val top: Float, val step: Dp, val heights: List<Float>) {
    Near(top = 0.24f, step = 56.dp, heights = listOf(0.75f, 1f, 0.55f, 0.85f, 0.4f, 0.7f)),
    Far(top = 0.30f, step = 80.dp, heights = listOf(1f, 0.6f, 0.9f, 0.5f, 0.75f)),
}

/** The foothills left and right of the week, in order across the window. */
internal class Foothills(val left: List<Offset>, val right: List<Offset>) {
    companion object {
        val None = Foothills(emptyList(), emptyList())
    }
}

/**
 * Low peaks in the margins beside the week, [step] (pixels) apart, from the week's edge to the window's, lower as they go out, so the
 * ranges reach the edges without competing with the week. None when the week spans the window.
 */
@Suppress("LongParameterList") // As weekRange: the range's frame and the style it is drawn in.
internal fun foothills(span: SkySpan, width: Float, height: Float, ground: Float, style: FoothillStyle, step: Float): Foothills {
    if (span.start <= 0f) return Foothills.None
    val rise = ground - (1 - style.top) * height
    // Each side's run as (distance from the week, y), a summit then a valley per step; the right starts further into the run.
    fun side(room: Float, offset: Int): List<Pair<Float, Float>> {
        val count = kotlin.math.ceil(room / step).toInt()
        return (0 until count).flatMap { k ->
            val taper = 1f - FOOTHILL_TAPER * k / count
            listOf((k + HALF) * step to ground - rise * style.heights[(k + offset) % style.heights.size] * taper, (k + 1f) * step to ground)
        }
    }
    return Foothills(
        left = side(span.start, offset = 0).map { (d, y) -> Offset(span.start - d, y) }.reversed(),
        right = side(width - span.end, offset = 2).map { (d, y) -> Offset(span.end + d, y) },
    )
}

/**
 * The days' shown heights, one animation each so an interrupted one carries its speed into the next: from the ground to the week's over
 * [GROW_MILLIS], easing out ([RISE]), the first time a page shows the week in a visit; from the old heights to the new on a no-bounce
 * spring when the week changes afterwards; and at once with reduced motion.
 */
@Stable
internal class SkyGrowth(initial: SkyShares, grown: Boolean) {
    private var near by mutableStateOf(initial.thisWeek.map { Animatable(if (grown) it else 0f) })
    private var far by mutableStateOf(initial.lastWeek.map { Animatable(if (grown) it else 0f) })

    val shown: SkyShares
        get() = SkyShares(near.map { it.value }, far.map { it.value })

    /** Moves to [target] by [spec], or at once without one; days new to the range start from the ground when [rise], else at [target]. */
    suspend fun settle(target: SkyShares, spec: AnimationSpec<Float>?, rise: Boolean) = coroutineScope {
        fun sized(current: List<Animatable<Float, AnimationVector1D>>, to: List<Float>) =
            if (current.size == to.size) current else to.map { Animatable(if (rise) 0f else it) }
        near = sized(near, target.thisWeek)
        far = sized(far, target.lastWeek)
        (near.zip(target.thisWeek) + far.zip(target.lastWeek)).forEach { (day, to) ->
            launch { if (spec == null) day.snapTo(to) else day.animateTo(to, spec) }
        }
    }
}

/**
 * The days' heights for [target]: grown in once per page visit ([grown] until [onGrow], kept in the page's saved state above the choice of
 * ranges), starting at [from] when the page has shown a week before, never under reduced motion, and not while the week is still
 * [SkyWeek.Pending], which stays ground.
 */
@Composable
internal fun rememberSkyGrowth(target: SkyShares, grown: Boolean, from: SkyShares? = null, onGrow: () -> Unit): SkyGrowth {
    val reduced = reducesMotion()
    val growth = remember { SkyGrowth(from?.takeUnless { reduced } ?: target, grown = grown || reduced) }
    val hasGrown by rememberUpdatedState(grown)
    val markGrow by rememberUpdatedState(onGrow)
    LaunchedEffect(growth, target, reduced) {
        if (target.thisWeek.isEmpty()) return@LaunchedEffect
        val rise = !hasGrown && !reduced
        markGrow()
        val spec: AnimationSpec<Float>? =
            when {
                reduced -> null
                rise -> tween(GROW_MILLIS, easing = RISE)
                else -> spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
            }
        growth.settle(target, spec, rise)
    }
    return growth
}

/** The first rise's curve: decelerating from the first frame (Material's emphasized decelerate), since it starts as the page loads. */
private val RISE = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

private const val DAYS = 7

/** Half a day's or a foothill's width: where its summit stands. */
private const val HALF = 0.5f

/** The tallest a near peak and a far peak can be, as a share of the ranges' height. */
internal const val NEAR_TOP = SkyRanges.NEAR_TOP
internal const val FAR_TOP = SkyRanges.FAR_TOP

/** How much lower the outermost foothill is than one beside the week. */
private const val FOOTHILL_TAPER = 0.5f

/** Where the ranges' ground is, as a share of their height from the top: the default near range's valleys. */
internal const val GROUND = 0.89f

internal const val GROW_MILLIS = 600

private val GROUND_STRIP = 6.dp
private val DOT = 4.dp
private val LABEL_GAP = 8.dp

/** "Last week" over its peak, in the sky's muted white. */
private val LAST_WEEK_GAP = 4.dp
private const val LAST_WEEK_ALPHA = 0.8f
