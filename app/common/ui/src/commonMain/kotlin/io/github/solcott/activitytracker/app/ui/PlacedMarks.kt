package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import io.github.solcott.activitytracker.location.GeoPoint
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList

/**
 * One [mark] centred on each point of [at], placed by the fit a preview canvas draws [fitted] with ([canvasFit] at [pad]), so a mark lands
 * where the preview draws its place: a closed run's label, a cave's line arrow. With [apart], [at] is in priority order, highest first: a
 * mark whose centre falls closer than [apart] to one already kept drops out, as a map's colliding symbols do, and the kept ones are drawn
 * highest last, so it lies on top.
 */
@Composable
internal fun PlacedMarks(
    at: ImmutableList<GeoPoint>,
    fitted: ImmutableList<GeoPoint>,
    pad: Dp,
    modifier: Modifier = Modifier,
    apart: Dp? = null,
    mark: @Composable (index: Int) -> Unit,
) {
    if (at.isEmpty()) return
    Layout(content = { at.indices.forEach { mark(it) } }, modifier = modifier) { measurables, constraints ->
        val place = canvasFit(fitted, Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat()), pad = pad.toPx())
        val placeables = measurables.map { it.measure(Constraints()) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            if (place == null) return@layout
            val centres = at.map(place)
            val kept =
                if (apart == null) {
                    at.indices.toList()
                } else {
                    val reach = apart.toPx()
                    at.indices
                        .fold(emptyList<Int>()) { kept, i ->
                            if (kept.any { (centres[it] - centres[i]).getDistance() < reach }) kept else kept + i
                        }
                        .reversed()
                }
            kept.forEach { i ->
                val placeable = placeables[i]
                val centre = centres[i]
                placeable.place((centre.x - placeable.width / 2f).roundToInt(), (centre.y - placeable.height / 2f).roundToInt())
            }
        }
    }
}
