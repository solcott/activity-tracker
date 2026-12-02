package io.github.solcott.activitytracker.app.ui.chart

import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.multiplatform.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.multiplatform.cartesian.decoration.Decoration
import io.github.solcott.activitytracker.data.chart.nearestIndexBy
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** A decoration that draws nothing and keeps where its chart's layer was last drawn, for the chart's [ChartReadout]. */
@Stable
class ChartFrame : Decoration {
    var frame: AreaFrame? = null
        private set

    override fun drawOverLayers(context: CartesianDrawingContext) {
        frame = context.areaFrame()
    }
}

/**
 * A readout of the point of [points] nearest the pointer, which [StaticChart] draws over its chart: a guideline down the chart, a dot on
 * the line and on each of [others] with a point there, and [text] for the point's x and y in a bubble above it; inside one of [breaks],
 * where there is no point to mark, the guideline at the pointer and that break's readout. Points are as plotted, on the start axis's
 * [yRange], and [frame] must be one of the chart's decorations.
 */
@Immutable
@Suppress("LongParameterList") // What the readout marks, where, and the texts it reads.
class ChartReadout(
    val frame: ChartFrame,
    val points: ImmutableList<SeriesPoint>,
    val yRange: ClosedFloatingPointRange<Double>,
    val others: ImmutableList<ImmutableList<SeriesPoint>> = persistentListOf(),
    /** Told the x of the point the readout marks as it moves, and null when it goes, so a page can follow it (a map's marker). */
    val onScrub: ((Double?) -> Unit)? = null,
    val breaks: ImmutableList<SeriesBreak> = persistentListOf(),
    val text: (x: Double, y: Double) -> String,
)

/**
 * [readout] in a layer of its own over its chart, shown as [ScrubGesture] decides. Moving it redraws only this layer: Vico redraws the
 * whole chart, through full-canvas software bitmaps, each time its own marker moves.
 */
@Composable
internal fun ReadoutOverlay(readout: ChartReadout, modifier: Modifier = Modifier) {
    val current by rememberUpdatedState(readout)
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.labelMedium.copy(color = colors.inverseOnSurface)
    val measurer = rememberTextMeasurer()
    val slop = LocalViewConfiguration.current.touchSlop
    val gesture = remember(slop) { ScrubGesture(slop / 2) }
    // The pointer's x as a value, NaN while hidden. Only drawing reads it, so a move redraws this layer and nothing else.
    val pointerX = remember { mutableDoubleStateOf(Double.NaN) }
    Spacer(
        modifier
            .graphicsLayer {}
            .pointerInput(gesture) {
                awaitPointerEventScope {
                    while (true) {
                        val pointerEvent = awaitPointerEvent()
                        val change = pointerEvent.changes.first()
                        val event = scrubEvent(pointerEvent.type, change.position, pointerEvent.changes.size, size) ?: continue
                        val shows = gesture.shows(event)
                        val frame = current.frame.frame
                        val before = pointerX.doubleValue
                        pointerX.doubleValue = if (shows && frame != null) frame.valueAt(change.position.x) else Double.NaN
                        current.onScrub?.let { report -> reportScrub(before, pointerX.doubleValue, current.points, report, current.breaks) }
                    }
                }
            }
            .drawBehind {
                val x = pointerX.doubleValue
                val frame = current.frame.frame
                if (x.isNaN() || frame == null || current.points.isEmpty()) return@drawBehind
                val at = current.at(x, frame)
                val dots = at.dots
                val bounds = frame.bounds
                val lineX = dots.first().x
                drawLine(
                    colors.onSurfaceVariant.copy(alpha = GUIDELINE_ALPHA),
                    Offset(lineX, bounds.top),
                    Offset(lineX, bounds.bottom),
                    strokeWidth = 1.dp.toPx(),
                )
                val radius = DOT_SIZE.toPx() / 2
                if (at.marksPoint) {
                    dots.forEach { dot ->
                        drawCircle(colors.surface, radius, dot)
                        drawCircle(colors.primary, radius - DOT_RING.toPx(), dot)
                    }
                }
                val padX = LABEL_PADDING_X.toPx()
                val padY = LABEL_PADDING_Y.toPx()
                val text =
                    measurer.measure(
                        at.text,
                        style,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 1,
                        constraints = Constraints(maxWidth = (bounds.width - 2 * padX).toInt().coerceAtLeast(0)),
                    )
                val labelSize = Size(text.size.width + 2 * padX, text.size.height + 2 * padY)
                val topLeft = labelTopLeft(dots, labelSize, bounds)
                drawRoundRect(colors.inverseSurface, topLeft, labelSize, CornerRadius(LABEL_CORNER.toPx()))
                drawText(text, topLeft = topLeft + Offset(padX, padY))
            },
    )
}

/** What a readout shows: its [text] by its [dots], which mark a point unless the pointer is inside a break ([marksPoint]). */
private class ReadoutAt(val dots: List<Offset>, val text: String, val marksPoint: Boolean)

/**
 * The readout with the pointer at [x] in [frame]: the nearest point's, or inside one of [ChartReadout.breaks], where there's no point, the
 * break's own, its guideline at the pointer and its text halfway down.
 */
private fun ChartReadout.at(x: Double, frame: AreaFrame): ReadoutAt {
    val inBreak = breaks.firstOrNull { x >= it.from && x <= it.to }
    if (inBreak != null) return ReadoutAt(listOf(Offset(frame.x(x), frame.bounds.center.y)), inBreak.readout, marksPoint = false)
    val point = points[points.nearestIndexBy(x) { it.x }]
    return ReadoutAt(readoutDots(point, others, frame, yRange), text(point.x, point.y), marksPoint = true)
}

/**
 * Tells [report] the x of the point of [points] nearest [now] when it differs from the one nearest [before], or null when the readout went
 * ([now] NaN) after showing or moved inside one of [breaks], where it marks no point.
 */
internal fun reportScrub(
    before: Double,
    now: Double,
    points: List<SeriesPoint>,
    report: (Double?) -> Unit,
    breaks: List<SeriesBreak> = emptyList(),
) {
    if (points.isEmpty()) return
    fun nearest(x: Double) =
        if (x.isNaN() || breaks.any { x >= it.from && x <= it.to }) null else points[points.nearestIndexBy(x) { it.x }].x
    val was = nearest(before)
    val shown = nearest(now)
    if (shown != was) report(shown)
}

/** [type] as [ScrubGesture] reads it, or null for events it ignores. A second finger ends the gesture, as it does for Vico's marker. */
private fun scrubEvent(type: PointerEventType, at: Offset, pointers: Int, size: IntSize): ScrubEvent? =
    when (type) {
        PointerEventType.Press -> if (pointers == 1) ScrubEvent.Press(at) else ScrubEvent.Release
        PointerEventType.Release -> ScrubEvent.Release
        PointerEventType.Move -> ScrubEvent.Move(at)
        PointerEventType.Enter -> ScrubEvent.Enter
        PointerEventType.Exit -> ScrubEvent.Exit(at.x in 0f..size.width.toFloat() && at.y in 0f..size.height.toFloat())
        else -> null
    }

private const val GUIDELINE_ALPHA = 0.5f
private val DOT_SIZE = 10.dp
private val DOT_RING = 2.dp
private val LABEL_PADDING_X = 8.dp
private val LABEL_PADDING_Y = 4.dp
private val LABEL_CORNER = 6.dp
