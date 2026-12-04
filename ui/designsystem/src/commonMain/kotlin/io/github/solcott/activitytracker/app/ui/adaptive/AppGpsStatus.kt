package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.gps_status_good
import io.github.solcott.activitytracker.composeApp.resources.gps_status_lost
import io.github.solcott.activitytracker.composeApp.resources.gps_status_searching
import io.github.solcott.activitytracker.composeApp.resources.gps_status_weak
import org.jetbrains.compose.resources.stringResource

/**
 * The GPS status glyph (DESIGN.md "GPS status"): a target with three signal bars, drawn rather than an icon so the bars scale with it. Its
 * accessible name says the state ("GPS is good"), so a screen reader reads it wherever it sits. Ink for Good, ink muted for Weak, a dashed
 * outline for Searching and the error colour, slashed, for Lost; never violet or amber.
 */
@Composable
fun AppGpsStatus(state: GpsGlyph, modifier: Modifier = Modifier, size: Dp = GLYPH_SIZE) {
    val name = stringResource(gpsStatusName(state))
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val faint = MaterialTheme.colorScheme.outlineVariant
    val error = MaterialTheme.colorScheme.error
    Canvas(modifier.size(width = size * WIDTH_RATIO, height = size).semantics { contentDescription = name }) {
        val colour =
            when (state) {
                GpsGlyph.Searching -> muted
                GpsGlyph.Weak -> muted
                GpsGlyph.Good -> ink
                GpsGlyph.Lost -> error
            }
        drawTarget(colour, dashed = state == GpsGlyph.Searching)
        val lit =
            when (state) {
                GpsGlyph.Searching,
                GpsGlyph.Lost -> 0
                GpsGlyph.Weak -> 1
                GpsGlyph.Good -> BARS
            }
        drawBars(lit, colour, faint)
        if (state == GpsGlyph.Lost) drawSlash(colour)
    }
}

/**
 * The pill that floats over a live map's top edge holding statuses (DESIGN.md "Live capture"): the [AppGpsStatus] first, then any sensor
 * beside it. A surface in the sheet's colour with a small shadow so it reads on any map.
 */
@Composable
fun AppStatusPill(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Surface(modifier, shape = CircleShape, color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
        Row(
            Modifier.heightIn(min = PILL_HEIGHT).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/**
 * The status pill as one button (record/sensors): tapping anywhere on it calls [onClick], and a screen reader reads it as [label] alone
 * (Material keeps its touch target at least 48dp tall), "GPS good, heart rate 142. Sensors", in place of each glyph's name.
 */
@Composable
fun AppStatusPill(onClick: () -> Unit, label: String, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Surface(
        onClick = onClick,
        modifier =
            modifier.clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
            },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
    ) {
        Row(
            Modifier.heightIn(min = PILL_HEIGHT).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/** The name a screen reader reads for [state], which the sheet also says once when the signal turns Weak or Lost. */
fun gpsStatusName(state: GpsGlyph) =
    when (state) {
        GpsGlyph.Searching -> Res.string.gps_status_searching
        GpsGlyph.Weak -> Res.string.gps_status_weak
        GpsGlyph.Good -> Res.string.gps_status_good
        GpsGlyph.Lost -> Res.string.gps_status_lost
    }

/** The target: a ring (dashed while searching) with a dot at its centre, in the glyph's square on the leading side. */
private fun DrawScope.drawTarget(colour: Color, dashed: Boolean) {
    val side = size.height
    val stroke = side * STROKE_RATIO
    val centre = Offset(side / 2, side / 2)
    val radius = side / 2 - stroke
    val effect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(side * DASH_RATIO, side * DASH_RATIO)) else null
    drawCircle(colour, radius, centre, style = Stroke(stroke, pathEffect = effect))
    if (!dashed) drawCircle(colour, side * DOT_RATIO, centre)
}

/** [BARS] rising bars after the target, [lit] of them in [colour] and the rest in [faint]. */
private fun DrawScope.drawBars(lit: Int, colour: Color, faint: Color) {
    val side = size.height
    val barWidth = side * BAR_WIDTH_RATIO
    val gap = side * BAR_GAP_RATIO
    val left = side + gap * 2
    repeat(BARS) { index ->
        val height = side * (index + 1) / BARS
        drawRoundRect(
            if (index < lit) colour else faint,
            topLeft = Offset(left + index * (barWidth + gap), side - height),
            size = Size(barWidth, height),
            cornerRadius = CornerRadius(barWidth / 2),
        )
    }
}

/** The slash across the whole glyph for Lost. */
private fun DrawScope.drawSlash(colour: Color) {
    val stroke = size.height * STROKE_RATIO
    drawLine(colour, Offset(stroke, size.height - stroke), Offset(size.width - stroke, stroke), stroke, StrokeCap.Round)
}

private val GLYPH_SIZE = 18.dp
private val PILL_HEIGHT = 36.dp
private const val BARS = 3
private const val WIDTH_RATIO = 1.9f
private const val STROKE_RATIO = 0.11f
private const val DOT_RATIO = 0.14f
private const val DASH_RATIO = 0.16f
private const val BAR_WIDTH_RATIO = 0.16f
private const val BAR_GAP_RATIO = 0.1f
