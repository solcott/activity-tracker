package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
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
import io.github.solcott.activitytracker.app.MapSegmentLine
import io.github.solcott.activitytracker.app.MapSegmentRole
import io.github.solcott.activitytracker.app.SegmentsMap
import io.github.solcott.activitytracker.app.amenity.AmenityMark
import io.github.solcott.activitytracker.app.browse.MapPlaceMark
import io.github.solcott.activitytracker.app.segment.TrailRating
import io.github.solcott.activitytracker.app.ui.map.TrailRatingColors
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.TrackMath
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet

/**
 * [SegmentsMap]'s stand-in where MapLibre can't run (previews, tests and screenshot tools): every line scaled together to fit, runs in
 * their rating level's colour on its casing (segments/trail-ratings), lifts dashed and muted, and the [selected] and [hovered] runs in the
 * accent colour, on the surface colour rather than map tiles, with the map's legend in its top-start corner.
 */
@Composable
internal fun SegmentsPreview(
    segments: ImmutableList<MapSegmentLine>,
    selected: String?,
    modifier: Modifier = Modifier,
    hovered: String? = null,
    hoveredLines: ImmutableSet<String> = persistentSetOf(),
    marker: GeoPoint? = null,
    legend: Boolean = true,
    selectionHalo: Boolean = false,
    marks: ImmutableList<AmenityMark> = persistentListOf(),
    onMark: (String) -> Unit = {},
    places: ImmutableList<MapPlaceMark> = persistentListOf(),
    onSelect: (String?) -> Unit = {},
) {
    val map =
        remember(segments, selected, hovered, hoveredLines) {
            SegmentsMap.of(segments, selected, hoveredLines = hoveredLines + setOfNotNull(hovered))
        }
    val ratings = TrailRatingColors.current()
    val plain = MaterialTheme.colorScheme.primary
    val lift = MaterialTheme.colorScheme.outline
    val highlight = MaterialTheme.colorScheme.tertiary
    val ringColor = MaterialTheme.colorScheme.surface
    Box(modifier) {
        Canvas(Modifier.matchParentSize().background(MaterialTheme.colorScheme.surfaceContainer)) {
            val at = canvasFit(map.allPoints, size, pad = PREVIEW_PAD.toPx()) ?: return@Canvas

            val dashes = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
            // In the shared drawing order: lifts, then runs, then the selected and hovered runs on top.
            for (line in map.drawn) {
                val path =
                    Path().apply {
                        line.points.map { at(it) }.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
                    }
                fun stroke(color: Color, width: Dp, effect: PathEffect? = null) =
                    drawPath(path, color, style = Stroke(width.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect))
                when (line.role) {
                    MapSegmentRole.Lift -> stroke(lift, 2.dp, dashes)
                    MapSegmentRole.Selected if selectionHalo -> {
                        // The run's own colour on its casing over a wide violet halo, as the browse map draws it.
                        stroke(plain.copy(alpha = SELECTION_HALO_ALPHA), SELECTION_HALO_WIDTH)
                        if (line.trail) {
                            val level = line.rating?.ordinal
                            stroke(ratings.casing(level), LINE_WIDTH + CASING_EXTRA)
                            stroke(ratings.line(level), LINE_WIDTH)
                            if (line.rating == TrailRating.EXTREME) stroke(TrailRatingColors.EXTREME_CENTRE, LINE_WIDTH / 3)
                        } else {
                            stroke(plain, LINE_WIDTH)
                        }
                    }
                    MapSegmentRole.Selected -> stroke(highlight, 5.dp)
                    MapSegmentRole.Run if !line.trail -> stroke(lift, OUTLINE_WIDTH)
                    MapSegmentRole.Run -> {
                        val level = line.rating?.ordinal
                        stroke(ratings.casing(level), LINE_WIDTH + CASING_EXTRA)
                        stroke(ratings.line(level), LINE_WIDTH)
                        if (line.rating == TrailRating.EXTREME) stroke(TrailRatingColors.EXTREME_CENTRE, LINE_WIDTH / 3)
                    }
                }
            }
            marker?.let { drawMarker(at(it), highlight, ringColor) }
        }
        DownstreamChevrons(segments, map, selected, selectionHalo, Modifier.matchParentSize())
        ClosedLabels(segments, map, Modifier.matchParentSize())
        LineArrows(segments, map, Modifier.matchParentSize())
        val allPoints = remember(map) { map.allPoints.toImmutableList() }
        PreviewAmenityMarks(marks, allPoints, PREVIEW_PAD, onMark, Modifier.matchParentSize())
        PreviewPlaceMarks(
            places,
            setOfNotNull(selected, hovered).toImmutableSet(),
            allPoints,
            PREVIEW_PAD,
            onSelect,
            Modifier.matchParentSize(),
        )
        if (legend) RatingLegend(map.legend, Modifier.align(Alignment.TopStart).padding(8.dp))
    }
}

/**
 * A section's downstream chevrons (segments/segment-direction) along each downstream line, placed by the same fit the canvas draws the
 * lines with; on browse ([selectionHalo]) only along the [selected] one, as the map draws them.
 */
@Composable
private fun DownstreamChevrons(
    segments: ImmutableList<MapSegmentLine>,
    map: SegmentsMap,
    selected: String?,
    selectionHalo: Boolean,
    modifier: Modifier = Modifier,
) {
    val downstream =
        remember(segments, selected, selectionHalo) {
            segments
                .filter { it.downstream && (!selectionHalo || it.uri == selected) }
                .mapNotNull { TrackMath.decodePolylineOrNull(it.polyline)?.takeIf { points -> points.size >= 2 } }
        }
    if (downstream.isEmpty()) return
    val fill = MaterialTheme.colorScheme.surface
    val edge = MaterialTheme.colorScheme.onSurface
    Canvas(modifier.testTag(TestTags.DOWNSTREAM_CHEVRONS)) {
        val at = canvasFit(map.allPoints, size, pad = PREVIEW_PAD.toPx()) ?: return@Canvas
        downstream.forEach { line -> chevronsAlong(line.map { at(it) }, fill, edge) }
    }
}

/** A [ClosedMapLabel] centred on each closed line's middle, placed by the same fit the canvas draws the lines with. */
@Composable
private fun ClosedLabels(segments: ImmutableList<MapSegmentLine>, map: SegmentsMap, modifier: Modifier = Modifier) {
    val closed = remember(segments) { segments.mapNotNull(::closedLabelAt).toImmutableList() }
    val allPoints = remember(map) { map.allPoints.toImmutableList() }
    PlacedMarks(closed, allPoints, PREVIEW_PAD, modifier) { _ -> ClosedMapLabel() }
}

/** A [LineArrowMapMark] at each cave's or cavern's centre (sites/cave-dive-sites), as the map puts it. */
@Composable
private fun LineArrows(segments: ImmutableList<MapSegmentLine>, map: SegmentsMap, modifier: Modifier = Modifier) {
    val arrows = remember(segments) { segments.mapNotNull { it.lineArrowAt }.toImmutableList() }
    val allPoints = remember(map) { map.allPoints.toImmutableList() }
    PlacedMarks(arrows, allPoints, PREVIEW_PAD, modifier) { _ -> LineArrowMapMark() }
}

/** The marker a [SegmentsMap] puts at a place: a dot in [fill] ringed in [ring], as the map draws it. */
private fun DrawScope.drawMarker(center: Offset, fill: Color, ring: Color) {
    drawCircle(ring, MARKER_RADIUS.toPx(), center)
    drawCircle(fill, (MARKER_RADIUS - MARKER_RING).toPx(), center)
}

/** The room the preview keeps round its lines. */
private val PREVIEW_PAD = 16.dp

/** A selected run's violet halo on the browse map: its width and its opacity. */
internal val SELECTION_HALO_WIDTH = 14.dp
internal const val SELECTION_HALO_ALPHA = 0.28f

/** The marker's radius and its ring's width, on every map of segments. */
internal val MARKER_RADIUS = 7.dp
internal val MARKER_RING = 2.dp
