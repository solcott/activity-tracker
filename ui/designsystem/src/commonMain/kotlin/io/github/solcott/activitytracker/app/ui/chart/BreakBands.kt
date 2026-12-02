package io.github.solcott.activitytracker.app.ui.chart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.multiplatform.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.multiplatform.cartesian.decoration.Decoration
import com.patrykandpatrick.vico.multiplatform.common.Position
import com.patrykandpatrick.vico.multiplatform.common.component.TextComponent
import io.github.solcott.activitytracker.data.chart.ChartBreakLabels
import io.github.solcott.activitytracker.data.chart.PixelSpan

/**
 * [breaks] as faint bands hatched at 45° in [hatch] under the layers, each with its label at the top of the chart over them in [style],
 * grouped by [ChartBreakLabels]: bands too close to label apart share one label centred over them, [clusterLabel] for the first and last
 * break it covers (none drawn when it's blank). Drawn straight onto the chart's canvas, like [SpanMarks].
 */
internal class BreakBands(
    private val breaks: List<SeriesBreak>,
    hatch: Color,
    private val style: TextComponent,
    private val clusterLabel: (first: Int, last: Int) -> String,
) : Decoration {
    private val paint = Paint().apply { color = hatch }

    override fun drawUnderLayers(context: CartesianDrawingContext) {
        with(context) {
            val frame = areaFrame()
            val spacing = HATCH_SPACING.pixels
            paint.strokeWidth = HATCH_WIDTH.pixels
            breaks.forEach { gap ->
                val band = bandOf(gap, frame)
                canvas.save()
                canvas.clipRect(band)
                // Lines rising at 45° from the bottom, every [spacing] along it, from far enough left to cover the band's top left.
                var x = band.left - band.height
                while (x < band.right) {
                    canvas.drawLine(Offset(x, band.bottom), Offset(x + band.height, band.top), paint)
                    x += spacing
                }
                canvas.restore()
            }
        }
    }

    override fun drawOverLayers(context: CartesianDrawingContext) {
        with(context) {
            if (breaks.isEmpty()) return
            val frame = areaFrame()
            // Laid out along the chart from its left, which reverses the breaks' order right to left.
            val order = if (isLtr) breaks.indices.toList() else breaks.indices.reversed().toList()
            val bands = order.map { bandOf(breaks[it], frame) }
            fun text(first: Int, last: Int): String {
                val a = order[first]
                val b = order[last]
                return if (a == b) breaks[a].label else clusterLabel(minOf(a, b), maxOf(a, b))
            }
            val labels =
                ChartBreakLabels.place(
                    labelWidths = order.map { style.getWidth(this, breaks[it].label) },
                    bandsPx = bands.map { PixelSpan(it.left, it.right) },
                    gapPx = LABEL_GAP.pixels,
                    clusterWidth = { first, last -> style.getWidth(this, text(first, last)) },
                )
            canvas.save()
            canvas.clipRect(layerBounds)
            labels.forEach { label ->
                val text = text(label.first, label.last)
                if (text.isBlank()) return@forEach
                val half = minOf(label.width / 2, layerBounds.width / 2)
                style.draw(
                    this,
                    text,
                    x = label.centre.coerceIn(layerBounds.left + half, layerBounds.right - half),
                    y = layerBounds.top + LABEL_TOP.pixels,
                    horizontalPosition = Position.Horizontal.Center,
                    verticalPosition = Position.Vertical.Bottom,
                )
            }
            canvas.restore()
        }
    }

    /** [gap]'s x across the layer's whole height, at least a hairline wide. */
    private fun CartesianDrawingContext.bandOf(gap: SeriesBreak, frame: AreaFrame): Rect {
        val a = frame.x(gap.from)
        val b = frame.x(gap.to)
        val left = minOf(a, b)
        return Rect(left, layerBounds.top, maxOf(maxOf(a, b), left + MIN_WIDTH.pixels), layerBounds.bottom)
    }

    private companion object {
        val HATCH_SPACING = 6.dp
        val HATCH_WIDTH = 1.dp
        val MIN_WIDTH = 2.dp
        val LABEL_GAP = 8.dp
        val LABEL_TOP = 2.dp
    }
}
