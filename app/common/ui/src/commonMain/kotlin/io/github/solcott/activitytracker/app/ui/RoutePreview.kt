package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.RouteEnds
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.app.amenity.AmenityMark
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.RouteCurve
import io.github.solcott.activitytracker.location.TrackMath
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Draws an encoded polyline scaled to fit, broken at [gaps] (`feed.activity#polylineGaps`), with its [RouteMarkers] (the start and end at
 * [ends] when given), and a [highlight] polyline over it in the accent colour, as `ActivityMap` draws one; an [area]'s outline is dashed in
 * ink. A [second] route (DESIGN.md "Two routes on one map") is drawn dashed in ink under it, and the first gets a white casing. The maps'
 * stand-in: under a feed card's map image until it's drawn or when it can't be (`RouteMapTile`), and in previews and tests, where it also
 * draws a page's amenity [marks] (a tap on one calls [onMark]).
 */
@Composable
@Suppress(
    "CyclomaticComplexMethod",
    "LongMethod",
    "LongParameterList",
) // The route, its markers and breaks, a highlight, a trim's cut, a second route.
fun RoutePreview(
    polyline: String,
    modifier: Modifier = Modifier,
    height: Dp = 160.dp,
    gaps: ImmutableList<Int>? = null,
    ends: RouteEnds? = null,
    highlight: String? = null,
    cut: Boolean = false,
    area: Boolean = false,
    second: String? = null,
    secondGaps: ImmutableList<Int>? = null,
    lineArrowAt: GeoPoint? = null,
    marks: ImmutableList<AmenityMark> = persistentListOf(),
    onMark: (String) -> Unit = {},
    downstream: Boolean = false,
) {
    val map =
        remember(polyline, gaps, ends, second, secondGaps) { RouteMap.of(polyline, gaps, ends, second = second, secondGaps = secondGaps) }
            ?: return
    val points =
        remember(polyline, second) {
            TrackMath.decodePolylineOrNull(polyline).orEmpty() + second?.let(TrackMath::decodePolylineOrNull).orEmpty()
        }
    val secondCurves = map.second.map { it.points }
    val ink = MaterialTheme.colorScheme.onSurface
    val stretch = remember(highlight) { highlight?.let(TrackMath::decodePolylineOrNull).orEmpty() }
    val highlightColor = if (cut) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
    // A cut's markers sit at the kept stretch's ends.
    val markers =
        remember(map, highlight, cut) {
            highlight?.takeIf { cut }?.let { RouteMap.of(it) }?.let { RouteMarkers.of(it) } ?: RouteMarkers.of(map)
        }
    // Drawn as curves through the stored points (feed/route-line-detail); markers and framing keep the points themselves.
    val curves = map.pieces.map { it.points }
    val stretchCurve = remember(stretch) { RouteCurve.smooth(stretch) }
    val color =
        when {
            area -> MaterialTheme.colorScheme.onSurface
            cut -> MaterialTheme.colorScheme.outline
            else -> MaterialTheme.colorScheme.primary
        }
    Box(modifier.fillMaxWidth().height(height)) {
        Canvas(Modifier.matchParentSize()) {
            val at = canvasFit(points, size, pad = ROUTE_PAD.toPx()) ?: return@Canvas
            val path =
                Path().apply {
                    for (piece in curves) {
                        moveTo(at(piece.first()).x, at(piece.first()).y)
                        for (p in piece.drop(1)) lineTo(at(p).x, at(p).y)
                    }
                }
            // A cut's short dashes with room between; an area's as a privacy zone's ring is drawn (2dp, 6 on and 4 off).
            val lineDashes =
                when {
                    area -> PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
                    cut -> PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 6.dp.toPx()))
                    else -> null
                }
            if (secondCurves.isNotEmpty()) {
                val secondPath =
                    Path().apply {
                        for (piece in secondCurves) {
                            moveTo(at(piece.first()).x, at(piece.first()).y)
                            for (p in piece.drop(1)) lineTo(at(p).x, at(p).y)
                        }
                    }
                val dashes = PathEffect.dashPathEffect(floatArrayOf(SECOND_WIDTH.toPx() * 2, SECOND_WIDTH.toPx() * 1.5f))
                drawPath(secondPath, ink, style = Stroke(width = SECOND_WIDTH.toPx(), join = StrokeJoin.Round, pathEffect = dashes))
                drawPath(
                    path,
                    Color.White,
                    style = Stroke(width = (CASED_WIDTH + CASING * 2).toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            val lineWidth =
                when {
                    area -> 2.dp
                    secondCurves.isNotEmpty() -> CASED_WIDTH
                    else -> 3.dp
                }
            drawPath(
                path,
                color,
                style = Stroke(width = lineWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = lineDashes),
            )
            drawHighlight(stretchCurve.map { at(it) }, highlightColor, width = if (cut) 3.dp else 5.dp)
            markers.let { (start, end, breaks) ->
                val dashes =
                    PathEffect.dashPathEffect(floatArrayOf(RouteMarkers.CONNECTOR_DASH.toPx(), RouteMarkers.CONNECTOR_SPACE.toPx()))
                for ((stop, resume) in breaks) {
                    drawLine(RouteMarkers.BREAK_COLOR, at(stop), at(resume), RouteMarkers.CONNECTOR_WIDTH.toPx(), pathEffect = dashes)
                }
                for ((stop) in breaks) drawMarker(at(stop), RouteMarkers.BREAK_RADIUS, fill = RouteMarkers.BREAK_COLOR, ring = Color.White)
                for ((_, resume) in breaks) {
                    drawMarker(
                        at(resume),
                        RouteMarkers.BREAK_RADIUS,
                        fill = Color.White,
                        ring = RouteMarkers.BREAK_COLOR,
                        RouteMarkers.RESUME_RING,
                    )
                }
                start?.let { drawMarker(at(it), RouteMarkers.END_RADIUS, fill = RouteMarkers.START_COLOR, ring = Color.White) }
                end?.let { drawMarker(at(it), RouteMarkers.END_RADIUS, fill = RouteMarkers.END_COLOR, ring = Color.White) }
            }
        }
        // A river segment's downstream chevrons along it (segments/segment-direction), as the map draws them from zoom 12.
        if (downstream) {
            val fill = MaterialTheme.colorScheme.surface
            val edge = MaterialTheme.colorScheme.onSurface
            Canvas(Modifier.matchParentSize().testTag(TestTags.DOWNSTREAM_CHEVRONS)) {
                val at = canvasFit(points, size, pad = ROUTE_PAD.toPx()) ?: return@Canvas
                curves.forEach { piece -> chevronsAlong(piece.map { at(it) }, fill, edge) }
            }
        }
        // A cave's or cavern's line arrow at its centre, placed by the canvas's fit (sites/cave-dive-sites).
        lineArrowAt?.let { arrow ->
            val fitted = remember(points) { points.toImmutableList() }
            PlacedMarks(persistentListOf(arrow), fitted, ROUTE_PAD, Modifier.matchParentSize()) { _ -> LineArrowMapMark() }
        }
        // Amenities' discs (places/amenities), every one: a preview has no zoom.
        if (marks.isNotEmpty()) {
            val fitted = remember(points) { points.toImmutableList() }
            PreviewAmenityMarks(marks, fitted, ROUTE_PAD, onMark, Modifier.matchParentSize())
        }
    }
}

/** The room the preview keeps round its route. */
private val ROUTE_PAD = 12.dp

/** [points], a highlighted stretch already placed on the canvas, as a wider line over the route; nothing for fewer than two. */
private fun DrawScope.drawHighlight(points: List<Offset>, color: Color, width: Dp = 5.dp) {
    if (points.size < 2) return
    val path =
        Path().apply {
            moveTo(points.first().x, points.first().y)
            for (p in points.drop(1)) lineTo(p.x, p.y)
        }
    drawPath(path, color, style = Stroke(width = width.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** A dot of [radius] filled with [fill] and ringed with [ring], [ringWidth] wide, as `ActivityMap` draws its markers. */
private fun DrawScope.drawMarker(center: Offset, radius: Dp, fill: Color, ring: Color, ringWidth: Dp = RouteMarkers.RING) {
    drawCircle(ring, radius.toPx(), center)
    drawCircle(fill, (radius - ringWidth).toPx(), center)
}
