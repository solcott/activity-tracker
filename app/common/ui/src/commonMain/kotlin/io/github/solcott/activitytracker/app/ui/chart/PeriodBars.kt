package io.github.solcott.activitytracker.app.ui.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.chart.PeriodBarChart
import io.github.solcott.activitytracker.app.chart.PeriodBarKind
import io.github.solcott.activitytracker.app.ui.string

/**
 * A repeating goal's periods as bars (DESIGN.md "Period bars"), oldest first, against a dashed target line: met in the chart colour, missed
 * in grey, skipped hatched, paused a flat stub, the current one lighter. The whole chart reads as one sentence,
 * [PeriodBarChart.description]; its two ends are labelled under it when [labelled].
 */
@Composable
fun PeriodBars(chart: PeriodBarChart, modifier: Modifier = Modifier, height: Dp = 96.dp, labelled: Boolean = true) {
    val description = chart.description.string()
    val colors = MaterialTheme.colorScheme
    val met = colors.primary
    val current = colors.primary.copy(alpha = CURRENT_ALPHA)
    val missed = colors.outline
    val ink = colors.onSurfaceVariant
    Column(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val count = chart.bars.size
            if (count == 0) return@Canvas
            val slot = size.width / count
            val barWidth = slot * BAR_SHARE
            chart.bars.forEachIndexed { i, bar ->
                val left = i * slot + (slot - barWidth) / 2
                val barHeight =
                    when (bar.kind) {
                        PeriodBarKind.Paused -> STUB.toPx()
                        else -> (bar.fraction.toFloat() * size.height).coerceAtLeast(STUB.toPx())
                    }
                val top = size.height - barHeight
                when (bar.kind) {
                    PeriodBarKind.Met -> bar(left, top, barWidth, barHeight, met)
                    PeriodBarKind.Current -> bar(left, top, barWidth, barHeight, current)
                    PeriodBarKind.Missed -> bar(left, top, barWidth, barHeight, missed)
                    PeriodBarKind.Paused -> bar(left, top, barWidth, barHeight, ink)
                    PeriodBarKind.Skipped -> hatched(left, top, barWidth, barHeight, ink)
                }
            }
            val y = size.height - chart.target.toFloat() * size.height
            drawLine(
                ink,
                Offset(0f, y),
                Offset(size.width, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH.toPx(), GAP.toPx())),
            )
        }
        if (labelled && (chart.first != null || chart.last != null)) {
            Row(Modifier.fillMaxWidth().height(LABEL_ROW), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(chart.first?.string().orEmpty(), style = MaterialTheme.typography.labelSmall, color = ink)
                Text(chart.last?.string().orEmpty(), style = MaterialTheme.typography.labelSmall, color = ink)
            }
        }
    }
}

/** A legend's mark for a [kind] of period, drawn as [PeriodBars] draws its bar, so the legend reads without colour too. */
@Composable
fun PeriodBarSwatch(kind: PeriodBarKind, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val ink = colors.onSurfaceVariant
    Canvas(modifier.size(SWATCH_WIDTH, SWATCH_HEIGHT)) {
        when (kind) {
            PeriodBarKind.Met -> bar(0f, 0f, size.width, size.height, colors.primary)
            PeriodBarKind.Current -> bar(0f, 0f, size.width, size.height, colors.primary.copy(alpha = CURRENT_ALPHA))
            PeriodBarKind.Missed -> bar(0f, 0f, size.width, size.height, colors.outline)
            PeriodBarKind.Paused -> bar(0f, size.height - STUB.toPx(), size.width, STUB.toPx(), ink)
            PeriodBarKind.Skipped -> hatched(0f, 0f, size.width, size.height, ink)
        }
    }
}

private fun DrawScope.bar(left: Float, top: Float, width: Float, height: Float, color: Color) {
    drawRoundRect(color, Offset(left, top), Size(width, height), CornerRadius(RADIUS.toPx()))
}

/** A skipped period: an outline with diagonal hatching, so it reads apart from a missed one without colour. */
private fun DrawScope.hatched(left: Float, top: Float, width: Float, height: Float, color: Color) {
    val stroke = 1.dp.toPx()
    drawRoundRect(
        color,
        Offset(left, top),
        Size(width, height),
        CornerRadius(RADIUS.toPx()),
        style = Stroke(stroke),
    )
    clipRect(left, top, left + width, top + height) {
        val step = HATCH.toPx()
        var x = left - height
        while (x < left + width) {
            drawLine(color, Offset(x, top + height), Offset(x + height, top), strokeWidth = stroke)
            x += step
        }
    }
}

private const val BAR_SHARE = 0.62f
// Strong enough that the current bar reads as violet beside a missed one, on a night card too.
private const val CURRENT_ALPHA = 0.6f
private val STUB = 3.dp
private val RADIUS = 3.dp
private val DASH = 4.dp
private val GAP = 3.dp
private val HATCH = 5.dp
private val LABEL_ROW = 18.dp
private val SWATCH_WIDTH = 8.dp
private val SWATCH_HEIGHT = 12.dp
