package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.location.GeoPoint
import kotlin.math.max
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.value.LineCap
import org.maplibre.compose.expressions.value.LineJoin
import org.maplibre.compose.interaction.MapInteractions
import org.maplibre.compose.layers.LineLayer
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.sources.rememberGeoJsonSource

/**
 * A live recording's map (DESIGN.md "Live capture"): the [route] so far in the route colour from its start, the athlete's [position], and a
 * pin at each of [pins] (photos taken on the way), and the route's highlight, the segment the athlete is on (record/live-segments), wider
 * in the amber accent. While [following] it keeps [position] in view above the [coveredBottom] a sheet hides; the athlete's first touch
 * calls [onPan], and the caller's Recenter sets [following] again. Filling its space.
 */
@Composable
fun LiveMap(
    route: RouteMap?,
    position: GeoPoint?,
    pins: ImmutableList<GeoPoint>,
    following: Boolean,
    onPan: () -> Unit,
    modifier: Modifier = Modifier,
    coveredBottom: Dp = 0.dp,
) {
    // Previews, tests and screenshot tools draw it without MapLibre, its native view or a remote style.
    if (LocalInspectionMode.current) {
        LiveMapSketch(route, position, pins, modifier, coveredBottom)
        return
    }
    val color = MaterialTheme.colorScheme.primary
    val highlightColor = MaterialTheme.colorScheme.tertiary
    val highlight = route?.highlight
    val style = rememberAppMapStyle()
    val markers = remember(route) { route?.let { RouteMarkers.of(it) } }
    val mapState =
        rememberMapState(baseStyle = style) {
            // MapLibre Compose can't replace a source's data, so each new point makes the line's source again.
            key(route) {
                RouteLayers(lineGeoJson(route?.pieces?.map { it.points }.orEmpty()), markers?.copy(end = null), color) {
                    key(highlight) {
                        val stretch = rememberGeoJsonSource(lineGeoJson(listOfNotNull(highlight?.points)))
                        LineLayer(
                            id = "route-highlight",
                            source = stretch,
                            color = const(highlightColor),
                            width = const(HIGHLIGHT_WIDTH),
                            cap = const(LineCap.Round),
                            join = const(LineJoin.Round),
                        )
                    }
                    MarkerLayer("photo-pins", pins, PIN_RADIUS, fill = color, ring = Color.White)
                }
            }
            key(position) {
                MarkerLayer("position", listOfNotNull(position).toImmutableList(), POSITION_RADIUS, fill = color, ring = Color.White)
            }
        }
    // Follows the athlete without animating every fix: the camera is set, not flown.
    DisposableEffect(mapState, following, position) {
        if (following && position != null) {
            mapState.setCameraPosition(CameraPosition(center = position.toPosition(), zoom = FOLLOW_ZOOM))
        }
        onDispose {}
    }
    val panned by rememberUpdatedState(onPan)
    MaplibreMap(
        modifier.fillMaxSize().pointerInput(Unit) {
            // Watching touches without taking them: the first one stops the following, and the map still pans.
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.changes.any { it.pressed }) panned()
                }
            }
        },
        state = mapState,
        interactions =
            MapInteractions(MapInteractions.Standard) {
                camera {
                    rotate { enabled = false }
                    pitch { enabled = false }
                }
            },
        // The attribution collapses on its own and sits above what the sheet covers.
        overlay = { RouteMapOverlay(mapState, bottom = coveredBottom) },
    )
}

private const val FOLLOW_ZOOM = 16.0
private val PIN_RADIUS = 6.dp
private val POSITION_RADIUS = 8.dp
private val HIGHLIGHT_WIDTH = 5.dp

/**
 * [LiveMap] drawn without tiles, for previews and screenshots: the route's pieces fitted to the space above [coveredBottom] on the
 * surface's variant, its highlight, its start, the photo pins and the position.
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
    val accent = MaterialTheme.colorScheme.tertiary
    val surface = MaterialTheme.colorScheme.surface
    val ground = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier.fillMaxSize().background(ground)) {
        val points = route?.pieces?.flatMap { it.points }.orEmpty() + route?.highlight?.points.orEmpty() + listOfNotNull(position)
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
        fun stroke(points: List<GeoPoint>, color: Color, width: Dp) {
            val path = Path()
            points.forEachIndexed { i, p -> place(p).let { if (i == 0) path.moveTo(it.x, it.y) else path.lineTo(it.x, it.y) } }
            drawPath(path, color, style = Stroke(width.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        route?.pieces?.forEach { stroke(it.points, line, 4.dp) }
        route?.highlight?.let { stroke(it.points, accent, 6.dp) }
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
