package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.location.GeoPoint
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.interaction.MapInteractions
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState

@Composable
actual fun LiveMap(
    route: RouteMap?,
    position: GeoPoint?,
    pins: ImmutableList<GeoPoint>,
    following: Boolean,
    onPan: () -> Unit,
    modifier: Modifier,
    coveredBottom: Dp,
) {
    // Previews, tests and screenshot tools draw it without MapLibre, its native view or a remote style.
    if (LocalInspectionMode.current) {
        LiveMapSketch(route, position, pins, modifier, coveredBottom)
        return
    }
    val color = MaterialTheme.colorScheme.primary
    val style = rememberAppMapStyle()
    val markers = remember(route) { route?.let { RouteMarkers.of(it) } }
    val mapState =
        rememberMapState(baseStyle = style) {
            // MapLibre Compose can't replace a source's data, so each new point makes the line's source again.
            key(route) {
                RouteLayers(lineGeoJson(route?.pieces?.map { it.points }.orEmpty()), markers?.copy(end = null), color) {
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
