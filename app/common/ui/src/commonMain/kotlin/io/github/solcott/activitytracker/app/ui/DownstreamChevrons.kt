package io.github.solcott.activitytracker.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.MapSegmentLine
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.dsl.image
import org.maplibre.compose.expressions.value.IconRotationAlignment
import org.maplibre.compose.expressions.value.SymbolPlacement
import org.maplibre.compose.layers.SymbolLayer
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource

/**
 * Small chevrons along a whitewater section's or one-way paddle segment's line on a MapLibre map (segments/segment-direction, DESIGN.md's
 * downstream chevrons): in the surface colour edged in ink, pointing the way the line is drawn (downstream), spaced along it and drawn from
 * [MapSegmentLine.DOWNSTREAM_MIN_ZOOM]. [data] holds the lines; a new one makes a new source and layer in this place in the order.
 */
@Composable
internal fun DownstreamChevronLayer(id: String, data: GeoJsonData) {
    val fill = MaterialTheme.colorScheme.surface
    val edge = MaterialTheme.colorScheme.onSurface
    val chevron = remember(fill, edge) { ChevronPainter(fill, edge) }
    key(data) {
        SymbolLayer(
            id = id,
            source = rememberGeoJsonSource(data),
            minZoom = MapSegmentLine.DOWNSTREAM_MIN_ZOOM.toFloat(),
            placement = const(SymbolPlacement.Line),
            spacing = const(CHEVRON_SPACING),
            iconImage = image(chevron, CHEVRON_IMAGE),
            iconRotationAlignment = const(IconRotationAlignment.Map),
            iconAllowOverlap = const(true),
        )
    }
}

/** A chevron pointing along +x, as a line-placed symbol is turned to point along its line. */
private class ChevronPainter(private val fill: Color, private val edge: Color) : Painter() {
    override val intrinsicSize: Size = Size.Unspecified

    override fun DrawScope.onDraw() {
        drawChevron(Offset(size.width / 2, size.height / 2), 0f, fill, edge)
    }
}

/**
 * The chevrons along [points] (on screen) a map's preview stand-in draws: one every [CHEVRON_SPACING] from half a spacing in, each turned
 * to the way the line runs there, as the live map places them.
 */
internal fun DrawScope.chevronsAlong(points: List<Offset>, fill: Color, edge: Color) {
    if (points.size < 2) return
    val spacing = CHEVRON_SPACING.toPx()
    var next = spacing / 2
    var walked = 0f
    for (i in 1 until points.size) {
        val a = points[i - 1]
        val b = points[i]
        val length = hypot(b.x - a.x, b.y - a.y)
        if (length <= 0f) continue
        val angle = (atan2(b.y - a.y, b.x - a.x) * 180 / PI).toFloat()
        while (next <= walked + length) {
            val t = (next - walked) / length
            drawChevron(Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t), angle, fill, edge)
            next += spacing
        }
        walked += length
    }
}

/** One chevron centred on [at], turned [degrees] from +x: a filled arrowhead in [fill] edged in [edge]. */
private fun DrawScope.drawChevron(at: Offset, degrees: Float, fill: Color, edge: Color) {
    val half = CHEVRON.toPx() / 2
    val notch = half * NOTCH
    val path =
        Path().apply {
            moveTo(at.x - half, at.y - half)
            lineTo(at.x + half, at.y)
            lineTo(at.x - half, at.y + half)
            lineTo(at.x - half + notch, at.y)
            close()
        }
    rotate(degrees, at) {
        drawPath(path, fill)
        drawPath(path, edge, style = Stroke(EDGE.toPx(), join = StrokeJoin.Round))
    }
}

/** How far apart the chevrons are along a line, on the live map and its stand-in. */
private val CHEVRON_SPACING: Dp = 72.dp

/** A chevron's size and its symbol's image, with room for its edge. */
private val CHEVRON: Dp = 9.dp
private val CHEVRON_IMAGE = DpSize(12.dp, 12.dp)
private val EDGE: Dp = 1.dp
private const val NOTCH = 0.9f
