package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.MapBounds
import io.github.solcott.activitytracker.app.MapCircle
import io.github.solcott.activitytracker.app.MapFrame
import kotlinx.collections.immutable.ImmutableList
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.value.LineCap
import org.maplibre.compose.expressions.value.LineJoin
import org.maplibre.compose.interaction.MapInteractions
import org.maplibre.compose.layers.LineLayer
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.sources.rememberGeoJsonSource

@Composable
actual fun CirclesMap(circles: ImmutableList<MapCircle>, bounds: MapBounds, description: String, modifier: Modifier, height: Dp) {
    // Previews, tests and screenshot tools draw the circles without MapLibre, its native view or a remote style.
    if (LocalInspectionMode.current) {
        CirclesPreview(circles, bounds, description, modifier, height)
        return
    }
    val ink = MaterialTheme.colorScheme.onSurface
    val rings = remember(circles) { lineGeoJson(circles.map { it.ring() }) }
    val style = rememberAppMapStyle()
    val mapState =
        rememberMapState(baseStyle = style) {
            val source = rememberGeoJsonSource(rings)
            LineLayer(
                id = "circles",
                source = source,
                color = const(ink),
                width = const(2.dp),
                // MapLibre measures dashes in line widths.
                dasharray = const(listOf(DASH, GAP)),
                cap = const(LineCap.Butt),
                join = const(LineJoin.Round),
            )
        }
    val measured = rememberMapSize()
    val size = measured.value
    val frame = size?.let { MapFrame.fit(bounds, it.width.value.toDouble(), it.height.value.toDouble()) }
    FrameCamera(mapState, size, key1 = frame) { frame }
    Box(modifier.fillMaxWidth().height(height).semantics { contentDescription = description }) {
        // Static: a drag scrolls the page. With no gesture to move the camera, the attribution collapses on its own (RouteMapOverlay).
        MaplibreMap(
            Modifier.fillMaxWidth().height(height).mapSize(measured),
            state = mapState,
            interactions = MapInteractions.None,
            overlay = { RouteMapOverlay(mapState) },
        )
        val shown = size
        if (frame != null && shown != null) {
            CircleLabels(circles, frame, shown.width.value.toDouble(), shown.height.value.toDouble(), ink)
        }
    }
}

private const val DASH = 3
private const val GAP = 2
