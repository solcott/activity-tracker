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
 * where the preview draws its place: a closed run's label, a cave's line arrow.
 */
@Composable
internal fun PlacedMarks(
    at: ImmutableList<GeoPoint>,
    fitted: ImmutableList<GeoPoint>,
    pad: Dp,
    modifier: Modifier = Modifier,
    mark: @Composable (index: Int) -> Unit,
) {
    if (at.isEmpty()) return
    Layout(content = { at.indices.forEach { mark(it) } }, modifier = modifier) { measurables, constraints ->
        val place = canvasFit(fitted, Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat()), pad = pad.toPx())
        val placeables = measurables.map { it.measure(Constraints()) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            if (place == null) return@layout
            placeables.forEachIndexed { i, placeable ->
                val centre = place(at[i])
                placeable.place((centre.x - placeable.width / 2f).roundToInt(), (centre.y - placeable.height / 2f).roundToInt())
            }
        }
    }
}
