package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.MapCameraRequest
import io.github.solcott.activitytracker.app.MapFrame
import io.github.solcott.activitytracker.app.RouteEnds
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.app.amenity.AmenityMark
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMapButton
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.map_expand
import io.github.solcott.activitytracker.composeApp.resources.map_recenter
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.RouteCurve
import io.github.solcott.activitytracker.location.TrackMath
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.maplibre.compose.camera.CameraAnimation
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.value.LineCap
import org.maplibre.compose.expressions.value.LineJoin
import org.maplibre.compose.interaction.ClickResult
import org.maplibre.compose.interaction.MapInteractions
import org.maplibre.compose.layers.LineLayer
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.spatialk.geojson.Position

/**
 * An activity's route on a MapLibre map, framed to fit the whole track, with its [RouteMarkers]; [gaps] are where the line breaks
 * (`feed.activity#polylineGaps`), and [ends] where its start and end are marked when not at the line's own ends.
 *
 * The map is static unless [interactive], which lets the viewer pan and zoom it (north-up) and recenter it on the route. With [onExpand], a
 * tap on the static map or its expand button calls it (`feed/route-map-viewer`). A [highlight] polyline (precision 5) is drawn over the
 * route in the accent colour, such as the stretch chosen for a new segment. [overlayTop] is the height of anything the caller draws over
 * the map's top edge, such as a segment's data credit: framing the route, first and on recenter, keeps it below that, and [coveredBottom]
 * what covers its bottom, such as a place page's resting sheet (ui/card-pages), which keeps it above that. With [cut] (a trim's preview,
 * feed/activity-trim) the route is what's cut, drawn dashed and muted, and [highlight] is what's kept, drawn in the route colour over it.
 * With [area] the line outlines a place rather than a route (a club's home area): drawn dashed in ink, as a privacy zone's ring is, never
 * the accent colour, which is for doing. [lineArrowAt] draws a cave's or cavern's line arrow at that place (cave-dive-sites). [marks] are a
 * place page's amenity discs (places/amenities), drawn from street zoom and the selected one always: a tap on one calls [onMark] with its
 * id, and on an interactive map a tap away from them calls [onMapTap]; each new [focus] request moves the map to it once. With [downstream]
 * (a one-way paddle segment) small chevrons point along the route from zoom 12 (segments/segment-direction). Previews and tests draw
 * [RoutePreview] instead. MapLibre's pre-1.0 API stays in these map files, so its churn stays here.
 */
@Composable
@Suppress(
    "CyclomaticComplexMethod",
    "LongParameterList",
) // The route, its markers, a highlight, a trim's cut or a second route, and how it moves.
fun ActivityMap(
    polyline: String,
    modifier: Modifier = Modifier,
    height: Dp = 240.dp,
    gaps: ImmutableList<Int>? = null,
    ends: RouteEnds? = null,
    onExpand: (() -> Unit)? = null,
    interactive: Boolean = false,
    highlight: String? = null,
    overlayTop: Dp = 0.dp,
    coveredBottom: Dp = 0.dp,
    cut: Boolean = false,
    area: Boolean = false,
    second: String? = null,
    secondGaps: ImmutableList<Int>? = null,
    lineArrowAt: GeoPoint? = null,
    marks: ImmutableList<AmenityMark> = persistentListOf(),
    onMark: (String) -> Unit = {},
    focus: MapCameraRequest? = null,
    onMapTap: (() -> Unit)? = null,
    downstream: Boolean = false,
) {
    // Previews, tests and screenshot tools draw the route without MapLibre, its native view or a remote style.
    if (LocalInspectionMode.current) {
        RoutePreview(
            polyline,
            modifier,
            height,
            gaps,
            ends,
            highlight,
            cut,
            area,
            second,
            secondGaps,
            lineArrowAt,
            marks,
            onMark,
            downstream,
        )
        return
    }
    // What the map draws is RouteMap's (dev/shared-display-text): curves through the stored points (feed/route-line-detail), with markers
    // and framing at the points themselves. A second route is drawn beside it to compare them (DESIGN.md "Two routes on one map").
    val map =
        remember(polyline, gaps, ends, second, secondGaps) { RouteMap.of(polyline, gaps, ends, second = second, secondGaps = secondGaps) }
            ?: return
    val route = remember(map) { lineGeoJson(map.pieces.map { it.points }) }
    val secondRoute = remember(map) { map.second.takeIf { it.isNotEmpty() }?.let { lines -> lineGeoJson(lines.map { it.points }) } }
    // A cut's markers sit at the kept stretch's ends.
    val markers =
        remember(map, highlight, cut) {
            highlight?.takeIf { cut }?.let { RouteMap.of(it) }?.let { RouteMarkers.of(it) } ?: RouteMarkers.of(map)
        }
    val color =
        when {
            area -> MaterialTheme.colorScheme.onSurface
            cut -> MaterialTheme.colorScheme.outline
            else -> MaterialTheme.colorScheme.primary
        }
    val ink = MaterialTheme.colorScheme.onSurface
    val highlightColor = if (cut) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
    val highlightData =
        remember(highlight) {
            highlight?.let(TrackMath::decodePolylineOrNull)?.takeIf { it.size >= 2 }?.let { lineGeoJson(listOf(RouteCurve.smooth(it))) }
        }
    val style = rememberAppMapStyle()
    val mapState =
        rememberMapState(baseStyle = style) {
            RouteLayers(route, markers, color, dashed = cut || area, second = secondRoute, secondColor = ink) {
                // MapLibre Compose can't replace a source's data, so a new stretch makes a new source and layer, in this place in the
                // order.
                key(highlightData) {
                    val stretch = rememberGeoJsonSource(highlightData ?: lineGeoJson(emptyList()))
                    LineLayer(
                        id = "route-highlight",
                        source = stretch,
                        color = const(highlightColor),
                        width = const(if (cut) 3.dp else 5.dp),
                        cap = const(LineCap.Round),
                        join = const(LineJoin.Round),
                    )
                }
            }
            // A river segment's downstream chevrons from zoom 12 (segments/segment-direction).
            if (downstream) DownstreamChevronLayer("route-downstream", route)
            // A place page's amenities over the route (places/amenities).
            AmenityMarkLayers(marks, onMark)
        }
    // Framed by RouteMap for the map's own size (dev/shared-display-text), as the feed's map images and the iOS map are, so a very short
    // route is drawn no closer than MapFrame.MAX_ZOOM.
    val measured = rememberMapSize()
    val size = measured.value
    val frame: (DpSize) -> MapFrame = { dp ->
        map.frame(dp.width.value.toDouble(), dp.height.value.toDouble(), overlayTop.value.toDouble(), coveredBottom.value.toDouble())
    }
    // An interactive map frames again only for a new route, so resizing the window keeps the viewer's pan, as on iOS; a static one follows
    // its size.
    FrameCamera(mapState, size, key1 = map.key, key2 = overlayTop to coveredBottom, followSize = !interactive, frame = frame)
    val scope = rememberCoroutineScope()
    var focused by rememberSaveable { mutableIntStateOf(NO_FOCUS) }
    // A page's amenity selected on its list frames its mark once (places/amenities), at street zoom.
    SideEffect(mapState, focus?.id) {
        val request = focus ?: return@SideEffect
        if (request.id != focused) {
            focused = request.id
            scope.launch { mapState.animateCamera(request.frame(0.0, 0.0).toCameraUpdate(), CameraAnimation.Fly.Standard) }
        }
    }
    val currentOnExpand by rememberUpdatedState(onExpand)
    val currentOnMapTap by rememberUpdatedState(onMapTap)
    val interactions =
        remember(interactive, onExpand != null) {
            when {
                // North-up, so the route reads as it does everywhere else; a tap away from the amenity marks closes an open one.
                interactive ->
                    MapInteractions(MapInteractions.Standard) {
                        camera {
                            rotate { enabled = false }
                            pitch { enabled = false }
                        }
                        callbacks {
                            click {
                                onUnhandled {
                                    currentOnMapTap?.invoke()
                                    ClickResult.Pass
                                }
                            }
                        }
                    }
                // Static inside the detail list, so a drag scrolls the page instead of panning the map; a tap opens the enlarged one.
                onExpand != null ->
                    MapInteractions(MapInteractions.None) {
                        callbacks {
                            click {
                                onEvent {
                                    currentOnExpand?.invoke()
                                    ClickResult.Consume
                                }
                            }
                        }
                    }
                else -> MapInteractions.None
            }
        }
    MaplibreMap(
        modifier.fillMaxWidth().height(height).mapSize(measured),
        state = mapState,
        interactions = interactions,
        overlay = {
            lineArrowAt?.let { LineArrowMapMark(Modifier.placedAt(Position(it.lng, it.lat))) }
            RouteMapOverlay(mapState) { buttonModifier ->
                when {
                    interactive ->
                        Column(buttonModifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppMapButton(
                                AppIcon.Recenter,
                                stringResource(Res.string.map_recenter),
                                onClick = {
                                    size?.let {
                                        scope.launch { mapState.animateCamera(frame(it).toCameraUpdate(), CameraAnimation.Fly.Standard) }
                                    }
                                },
                            )
                            ZoomButtons(mapState)
                        }
                    onExpand != null ->
                        AppMapButton(
                            AppIcon.Expand,
                            stringResource(Res.string.map_expand),
                            onClick = { currentOnExpand?.invoke() },
                            buttonModifier,
                        )
                }
            }
        },
    )
}

/** No focus request taken yet. */
private const val NO_FOCUS = -1

/** OpenFreeMap styles: free, no API key or request limits. Swap the URLs to change tile provider. */
internal object MapStyles {
    const val LIGHT = "https://tiles.openfreemap.org/styles/liberty"
    const val DARK = "https://tiles.openfreemap.org/styles/dark"
}
