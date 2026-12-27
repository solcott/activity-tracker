package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.UiComposable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.MapBounds
import io.github.solcott.activitytracker.app.MapCircle
import io.github.solcott.activitytracker.app.MapFrame
import kotlinx.collections.immutable.ImmutableList
import org.maplibre.compose.expression.dsl.const
import org.maplibre.compose.expression.value.LineCap
import org.maplibre.compose.expression.value.LineJoin
import org.maplibre.compose.interaction.GestureOptions
import org.maplibre.compose.layer.LineLayer
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.source.rememberGeoJsonSource

/**
 * [circles] on a static map fitted to [bounds], each a dashed ink ring with its label at its centre (privacy zones, profile/privacy-zones).
 * It is drawn over MapLibre's tiles; previews and tests draw [CirclesPreview] on a plain ground instead, since inspection loads no tiles.
 * [description] is what a screen reader calls the map.
 */
@Composable
@UiComposable // Named, since the compiler reads MapLibre's from the layers declared in it.
fun CirclesMap(
    circles: ImmutableList<MapCircle>,
    bounds: MapBounds,
    description: String,
    modifier: Modifier = Modifier,
    height: Dp = 200.dp,
) {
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
            LineLayer(id = "circles", source = source) {
                color = const(ink)
                width = const(2.dp)
                // MapLibre measures dashes in line widths.
                dasharray = const(listOf(MAP_DASH, MAP_GAP))
                cap = const(LineCap.Butt)
                join = const(LineJoin.Round)
            }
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
            gestureOptions = GestureOptions.None,
            overlay = { RouteMapOverlay(mapState) },
        )
        if (frame != null) {
            CircleLabels(circles, frame, size.width.value.toDouble(), size.height.value.toDouble(), ink)
        }
    }
}

private const val MAP_DASH = 3
private const val MAP_GAP = 2

/** [circles] drawn on a plain ground where no tiles load: each ring dashed in ink, framed as the map frames them, and its label. */
@Composable
fun CirclesPreview(
    circles: ImmutableList<MapCircle>,
    bounds: MapBounds,
    description: String,
    modifier: Modifier = Modifier,
    height: Dp = 200.dp,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    BoxWithConstraints(
        modifier.fillMaxWidth().height(height).background(MaterialTheme.colorScheme.surfaceContainerHigh).semantics {
            contentDescription = description
        },
    ) {
        val width = maxWidth.value.toDouble()
        val tall = maxHeight.value.toDouble()
        val frame = MapFrame.fit(bounds, width, tall)
        Canvas(Modifier.fillMaxSize()) {
            val scale = size.width / width.toFloat()
            for (circle in circles) {
                val path = Path()
                circle.ring().forEachIndexed { index, point ->
                    val at = frame.project(point, width, tall)
                    val offset = Offset(at.x.toFloat() * scale, at.y.toFloat() * scale)
                    if (index == 0) path.moveTo(offset.x, offset.y) else path.lineTo(offset.x, offset.y)
                }
                path.close()
                drawPath(path, ink, style = circleStroke(scale))
            }
        }
        CircleLabels(circles, frame, width, tall, ink)
    }
}

/** Each circle's label, centred on its centre as [frame] places it on a map [width] by [height] */
@Composable
internal fun CircleLabels(
    circles: ImmutableList<MapCircle>,
    frame: MapFrame,
    width: Double,
    height: Double,
    ink: Color,
    modifier: Modifier = Modifier,
) {
    // One box at the map's corner, so the labels place from its origin as they would from the map's.
    Box(modifier) {
        for (circle in circles) {
            val at = frame.project(circle.center, width, height)
            Box(
                Modifier.layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    layout(placeable.width, placeable.height) {
                        placeable.place(
                            (at.x.dp.roundToPx() - placeable.width / 2),
                            (at.y.dp.roundToPx() - placeable.height / 2),
                        )
                    }
                },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    circle.label.string(),
                    Modifier.background(MaterialTheme.colorScheme.surface.copy(alpha = LABEL_ALPHA), MaterialTheme.shapes.small)
                        .padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = ink,
                )
            }
        }
    }
}

/** A ring's dashed stroke, at [scale] pixels a map unit. */
private fun circleStroke(scale: Float) =
    Stroke(width = RING_WIDTH * scale, pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH * scale, GAP * scale)))

private const val RING_WIDTH = 2f
private const val DASH = 6f
private const val GAP = 4f
private const val LABEL_ALPHA = 0.85f
