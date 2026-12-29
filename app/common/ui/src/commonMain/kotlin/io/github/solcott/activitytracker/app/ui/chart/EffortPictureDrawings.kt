package io.github.solcott.activitytracker.app.ui.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.activitylist.BarsPicture
import io.github.solcott.activitytracker.app.activitylist.ExerciseRow
import io.github.solcott.activitytracker.app.activitylist.RoutesPicture
import io.github.solcott.activitytracker.app.activitylist.SetsPicture
import io.github.solcott.activitytracker.app.ui.adaptive.AppTileDefaults
import io.github.solcott.activitytracker.app.ui.string

/** An exercise's sets as blocks [BLOCK_HEIGHT] tall, each as long as its weight or reps. */
@Composable
internal fun Blocks(row: ExerciseRow, sets: SetsPicture, width: Dp) {
    val color = MaterialTheme.colorScheme.primary
    val unit = sets.blockUnit(width.value.toDouble())
    val gap = sets.blockGap(width.value.toDouble())
    Canvas(Modifier.size(width, BLOCK_HEIGHT)) {
        var x = 0f
        row.blocks.forEach { block ->
            val length = (block.length * unit).dp.toPx().coerceAtLeast(1f)
            blockAt(color, Offset(x, 0f), Size(length, size.height), block.outlined)
            x += length + gap.dp.toPx()
        }
    }
}

/** Bars standing on a line: tinted under a [EDGE] edge, or [solid], as a workout's blocks are. */
@Composable
internal fun BarsUi(picture: BarsPicture, solid: Boolean, modifier: Modifier = Modifier) {
    val colors = chartColors(BAR_FILL_ALPHA)
    Canvas(modifier) {
        val edge = EDGE.toPx()
        val spans = picture.place(size.width.toDp().value.toDouble(), BAR_GAP)
        picture.bars.forEachIndexed { i, bar ->
            val x = spans[i].x.dp.toPx()
            val width = spans[i].width.dp.toPx()
            val height = (size.height * bar.height).toFloat().coerceAtLeast(edge)
            val top = Offset(x, size.height - height)
            if (solid || bar.outlined) {
                blockAt(colors.line, top, Size(width, height), bar.outlined)
            } else {
                drawRect(colors.area, top, Size(width, height))
                drawRect(colors.line, top, Size(width, edge))
            }
        }
        drawLine(colors.baseline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
    }
}

private fun DrawScope.blockAt(color: Color, at: Offset, size: Size, outlined: Boolean) {
    val corner = CornerRadius(minOf(BLOCK_CORNER.toPx(), size.width / 2))
    if (!outlined) {
        drawRoundRect(color, at, size, corner)
        return
    }
    val line = OUTLINE.toPx()
    val inside = Size((size.width - line).coerceAtLeast(0f), (size.height - line).coerceAtLeast(0f))
    drawRoundRect(color, at + Offset(line / 2, line / 2), inside, corner, Stroke(line))
}

/**
 * Routes from the ground up to a mark at their grade: a send's line solid and its mark filled, an attempt's dashed and hollow, so neither
 * depends on colour. Grades stand over their marks while each has room for its own, else over the hardest alone.
 */
@Composable
internal fun RoutesUi(picture: RoutesPicture, labelled: Boolean, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val ground = MaterialTheme.colorScheme.onSurfaceVariant
    val ink = MaterialTheme.colorScheme.onSurface
    val tile = AppTileDefaults.color
    val style = MaterialTheme.typography.labelMedium
    val measurer = rememberTextMeasurer()
    val labels = picture.lines.map { line -> line.label?.string()?.takeIf { labelled } }
    val texts = remember(labels, style, measurer) { labels.map { label -> label?.let { measurer.measure(it, style, maxLines = 1) } } }
    Canvas(modifier) {
        val slot = size.width / picture.lines.size
        val fits = texts.filterNotNull().all { it.size.width <= slot }
        val hardest = picture.lines.indices.maxByOrNull { picture.lines[it].height }
        val radius = (if (labelled && picture.lines.size <= LARGE_MARKS) MARK else SMALL_MARK).toPx()
        val stroke = ROUTE_STROKE.toPx()
        val label = texts.filterNotNull().maxOfOrNull { it.size.height }?.let { it + LABEL_GAP.toPx() } ?: 0f
        val head = radius + MARK_EDGE.toPx() + label
        picture.lines.forEachIndexed { i, line ->
            val x = slot * (i + HALF)
            val y = size.height - ((size.height - head) * line.height).toFloat()
            val dash = if (line.sent) null else PathEffect.dashPathEffect(floatArrayOf(DASH.toPx(), DASH.toPx()))
            drawLine(color, Offset(x, size.height), Offset(x, y + radius), stroke, pathEffect = dash)
            drawCircle(if (line.sent) color else tile, radius, Offset(x, y))
            drawCircle(color, radius, Offset(x, y), style = Stroke(MARK_EDGE.toPx()))
            texts[i]?.takeIf { fits || i == hardest }?.let { routeLabel(it, ink, x, y - radius - LABEL_GAP.toPx()) }
        }
        drawLine(ground, Offset(0f, size.height), Offset(size.width, size.height), 2.dp.toPx())
    }
}

/** [text] centred over [x] with its foot at [bottom], kept inside the picture. */
private fun DrawScope.routeLabel(text: TextLayoutResult, color: Color, x: Float, bottom: Float) {
    val left = (x - text.size.width / 2f).coerceIn(0f, (size.width - text.size.width).coerceAtLeast(0f))
    drawText(text, color, Offset(left, bottom - text.size.height))
}

private const val HALF = 0.5f

private val BLOCK_HEIGHT = 12.dp
private val BLOCK_CORNER = 3.dp
private val OUTLINE = 1.5.dp
private val EDGE = 2.dp
private const val BAR_GAP = 8.0
private const val BAR_FILL_ALPHA = 0.18f

/** Up to this many routes have the larger mark. */
private const val LARGE_MARKS = 9
private val MARK = 7.dp
private val SMALL_MARK = 5.dp
private val MARK_EDGE = 2.dp
private val ROUTE_STROKE = 3.dp
private val LABEL_GAP = 4.dp
private val DASH = 4.dp
