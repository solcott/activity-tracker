package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.segment.PlaceSignLook

/**
 * A lap track's mark in a row (segments/lap-tracks, the summit swatch's rule): its sign's board in [look]'s colour as a small rounded
 * swatch holding the lap oval in the sign's ink, so the row reads as the same place as its page's sign. Decorative: the row names the
 * track. In a dark theme it takes the sign's hairline edge.
 */
@Composable
fun TrackSwatch(look: PlaceSignLook, modifier: Modifier = Modifier) {
    val colors = look.colors()
    val shape = RoundedCornerShape(TRACK_SWATCH_CORNER)
    // In a dark theme the asphalt would sink into the card, so it takes the sign's hairline edge, as the sign does on a dark sheet.
    val edge = colors.edge?.takeIf { MaterialTheme.colorScheme.surface.luminance() < DARK_SURFACE_LUMINANCE }
    Box(
        modifier
            .size(TRACK_SWATCH)
            .testTag(TestTags.TRACK_SWATCH)
            .background(colors.panel, shape)
            .then(if (edge != null) Modifier.border(SWATCH_EDGE, edge, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(SWATCH_OVAL_WIDTH, SWATCH_OVAL_HEIGHT)) { lapOval(colors.ink, SWATCH_OVAL_STROKE.toPx()) }
    }
}

/** The lap oval: a running track's outline, a stadium of two straights joined by half circles, stroked [stroke] wide inside the canvas. */
internal fun DrawScope.lapOval(color: Color, stroke: Float) {
    val half = stroke / 2
    val height = size.height - stroke
    drawRoundRect(
        color,
        Offset(half, half),
        Size(size.width - stroke, height),
        CornerRadius(height / 2),
        style = Stroke(stroke),
    )
}

private val TRACK_SWATCH: Dp = 20.dp
private val TRACK_SWATCH_CORNER: Dp = 5.dp
private val SWATCH_OVAL_WIDTH: Dp = 14.dp
private val SWATCH_OVAL_HEIGHT: Dp = 8.dp
private val SWATCH_OVAL_STROKE: Dp = 1.5.dp
private val SWATCH_EDGE: Dp = 1.dp
private const val DARK_SURFACE_LUMINANCE = 0.5f
