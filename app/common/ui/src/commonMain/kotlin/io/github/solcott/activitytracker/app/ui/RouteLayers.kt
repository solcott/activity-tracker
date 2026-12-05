package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.location.GeoPoint
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.value.LineCap
import org.maplibre.compose.expressions.value.LineJoin
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.layers.LineLayer
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.spatialk.geojson.MultiLineString
import org.maplibre.spatialk.geojson.MultiPoint
import org.maplibre.spatialk.geojson.Position

/**
 * An activity's route as the map draws it, shared by the live map and the feed's map images: [route] (a [lineGeoJson]) as a thin line in
 * [color] with no casing, then [above] (the live map's highlighted stretch), then [markers] on top. With [second] (DESIGN.md "Two routes on
 * one map"), that route goes first, dashed in [secondColor] (ink), and [route] over it is wider with a white casing.
 */
@Composable
@Suppress("LongParameterList") // The route, its markers and colour, a dash, what goes above, and a second route under it.
internal fun RouteLayers(
    route: GeoJsonData,
    markers: RouteMarkers<GeoPoint>?,
    color: Color,
    dashed: Boolean = false,
    second: GeoJsonData? = null,
    secondColor: Color = color,
    above: @Composable () -> Unit = {},
) {
    if (second != null) {
        val secondSource = rememberGeoJsonSource(second)
        LineLayer(
            id = "route-second",
            source = secondSource,
            color = const(secondColor),
            width = const(SECOND_WIDTH),
            dasharray = const(listOf(SECOND_DASH, SECOND_SPACE)),
            cap = const(LineCap.Butt),
            join = const(LineJoin.Round),
        )
    }
    val routeSource = rememberGeoJsonSource(route)
    if (second != null) {
        LineLayer(
            id = "route-casing",
            source = routeSource,
            color = const(Color.White),
            width = const(CASED_WIDTH + CASING * 2),
            cap = const(LineCap.Round),
            join = const(LineJoin.Round),
        )
    }
    LineLayer(
        id = "route",
        source = routeSource,
        color = const(color),
        width = const(if (second != null) CASED_WIDTH else 3.dp),
        // MapLibre measures dashes in line widths: short dashes with room between, as a trim's cut parts are drawn. A solid line has no
        // dash array at all: MapLibre GL JS (the web) draws nothing for an empty one, where MapLibre Native draws it solid.
        dasharray = if (dashed) const(listOf(CUT_DASH, CUT_SPACE)) else null,
        cap = const(LineCap.Round),
        join = const(LineJoin.Round),
    )
    above()
    // MapLibre Compose can't replace a source's data, so markers that move (a trim's kept ends) make new sources.
    markers?.let { key(it) { RouteMarkerLayers(it) } }
}

/**
 * [markers] above the route, as `RoutePreview` draws them: each break's dashed connector, its stop and resume markers, then the start, then
 * the end on top.
 */
@Composable
private fun RouteMarkerLayers(markers: RouteMarkers<GeoPoint>) {
    val connectorData = remember(markers.breaks) { lineGeoJson(markers.breaks.map { listOf(it.stop, it.resume) }) }
    val connectors = rememberGeoJsonSource(connectorData)
    LineLayer(
        id = "route-break-connectors",
        source = connectors,
        color = const(RouteMarkers.BREAK_COLOR),
        width = const(RouteMarkers.CONNECTOR_WIDTH),
        // MapLibre measures dashes in line widths.
        dasharray =
            const(
                listOf(
                    RouteMarkers.CONNECTOR_DASH / RouteMarkers.CONNECTOR_WIDTH,
                    RouteMarkers.CONNECTOR_SPACE / RouteMarkers.CONNECTOR_WIDTH,
                ),
            ),
        cap = const(LineCap.Butt),
    )
    val stops = remember(markers.breaks) { markers.breaks.map { it.stop }.toImmutableList() }
    val resumes = remember(markers.breaks) { markers.breaks.map { it.resume }.toImmutableList() }
    MarkerLayer("route-break-stops", stops, RouteMarkers.BREAK_RADIUS, fill = RouteMarkers.BREAK_COLOR, ring = Color.White)
    MarkerLayer(
        "route-break-resumes",
        resumes,
        RouteMarkers.BREAK_RADIUS,
        fill = Color.White,
        ring = RouteMarkers.BREAK_COLOR,
        ringWidth = RouteMarkers.RESUME_RING,
    )
    // A hidden end still gets its (empty) layer, so the layers keep their order when it shows.
    val start = listOfNotNull(markers.start).toImmutableList()
    val end = listOfNotNull(markers.end).toImmutableList()
    MarkerLayer("route-start", start, RouteMarkers.END_RADIUS, fill = RouteMarkers.START_COLOR, ring = Color.White)
    MarkerLayer("route-end", end, RouteMarkers.END_RADIUS, fill = RouteMarkers.END_COLOR, ring = Color.White)
}

/** A dot at each of [at] of [radius], ringed [ringWidth] wide (MapLibre strokes outside a circle's radius, so the ring is taken off it). */
@Composable
internal fun MarkerLayer(
    id: String,
    at: ImmutableList<GeoPoint>,
    radius: Dp,
    fill: Color,
    ring: Color,
    ringWidth: Dp = RouteMarkers.RING,
) {
    val source = rememberGeoJsonSource(pointsGeoJson(at))
    CircleLayer(
        id = id,
        source = source,
        color = const(fill),
        radius = const(radius - ringWidth),
        strokeColor = const(ring),
        strokeWidth = const(ringWidth),
    )
}

/** A GeoJSON MultiPoint of [points]. */
internal fun pointsGeoJson(points: List<GeoPoint>): GeoJsonData = GeoJsonData.Features(MultiPoint(points.map { it.toPosition() }))

/** A GeoJSON MultiLineString of [pieces], leaving out any piece of fewer than two points, which no line string can hold. */
internal fun lineGeoJson(pieces: List<List<GeoPoint>>): GeoJsonData =
    GeoJsonData.Features(MultiLineString(pieces.filter { it.size >= 2 }.map { piece -> piece.map { it.toPosition() } }))

internal fun GeoPoint.toPosition(): Position = Position(longitude = lng, latitude = lat)

private const val CUT_DASH = 1
private const val CUT_SPACE = 2

/** A compared route's dashes, in line widths: 2 on, 1.5 off. */
private const val SECOND_DASH = 2f
private const val SECOND_SPACE = 1.5f

/** Two routes on one map: the second dashed 3 wide, the first 4 wide with a casing 1.5 each side. */
internal val SECOND_WIDTH = 3.dp
internal val CASED_WIDTH = 4.dp
internal val CASING = 1.5.dp
