package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.location.GeoPoint
import kotlin.math.max
import kotlinx.collections.immutable.ImmutableList

/**
 * A live recording's map (DESIGN.md "Live capture"): the [route] so far in the route colour from its start, the athlete's [position], and a
 * pin at each of [pins] (photos taken on the way). While [following] it keeps [position] in view above the [coveredBottom] a sheet hides;
 * the athlete's first touch calls [onPan], and the caller's Recenter sets [following] again. Filling its space.
 */
@Composable
expect fun LiveMap(
    route: RouteMap?,
    position: GeoPoint?,
    pins: ImmutableList<GeoPoint>,
    following: Boolean,
    onPan: () -> Unit,
    modifier: Modifier = Modifier,
    coveredBottom: Dp = 0.dp,
)

/**
 * [LiveMap] drawn without tiles, for previews, screenshots and the web: the route's pieces fitted to the space above [coveredBottom] on the
 * surface's variant, its start, the photo pins and the position.
 */
@Composable
internal fun LiveMapSketch(
    route: RouteMap?,
    position: GeoPoint?,
    pins: ImmutableList<GeoPoint>,
    modifier: Modifier = Modifier,
    coveredBottom: Dp = 0.dp,
) {
    val line = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surface
    val ground = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier.fillMaxSize().background(ground)) {
        val points = route?.pieces?.flatMap { it.points }.orEmpty() + listOfNotNull(position)
        if (points.isEmpty()) return@Canvas
        val pad = 48.dp.toPx()
        val height = (size.height - coveredBottom.toPx()).coerceAtLeast(pad * 3)
        val west = points.minOf { it.lng }
        val east = points.maxOf { it.lng }
        val south = points.minOf { it.lat }
        val north = points.maxOf { it.lat }
        val scale = minOf((size.width - pad * 2) / max(east - west, MIN_SPAN), (height - pad * 2) / max(north - south, MIN_SPAN))
        fun place(p: GeoPoint) =
            Offset(
                (size.width / 2 + (p.lng - (west + east) / 2) * scale).toFloat(),
                (height / 2 - (p.lat - (south + north) / 2) * scale).toFloat(),
            )
        route?.pieces?.forEach { piece ->
            val path = Path()
            piece.points.forEachIndexed { i, p -> place(p).let { if (i == 0) path.moveTo(it.x, it.y) else path.lineTo(it.x, it.y) } }
            drawPath(path, line, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        route?.start?.let {
            drawCircle(surface, 7.dp.toPx(), place(it))
            drawCircle(RouteMarkers.START_COLOR, 5.dp.toPx(), place(it))
        }
        pins.forEach {
            drawCircle(surface, 7.dp.toPx(), place(it))
            drawCircle(line, 5.dp.toPx(), place(it))
        }
        position?.let {
            drawCircle(line.copy(alpha = HALO_ALPHA), 16.dp.toPx(), place(it))
            drawCircle(surface, 9.dp.toPx(), place(it))
            drawCircle(line, 6.dp.toPx(), place(it))
        }
    }
}

private const val MIN_SPAN = 0.002
private const val HALO_ALPHA = 0.2f
