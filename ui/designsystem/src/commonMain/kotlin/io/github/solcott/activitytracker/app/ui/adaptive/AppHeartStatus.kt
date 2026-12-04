@file:Suppress("MatchingDeclarationName") // Named for its composable, AppHeartStatus, beside its glyph states.

package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The four states of [AppHeartStatus] (DESIGN.md "Heart rate status"). */
enum class HeartGlyph {
    /** No sensor paired: an outlined heart, the way into pairing. */
    NotPaired,

    /** Paired and connecting: an outlined heart with three muted dots. */
    Connecting,

    /** Connected: a filled heart and the rate. */
    Connected,

    /** It stopped answering: a slashed outlined heart in ink muted, never the error colour, since the recording goes on. */
    Lost,
}

/**
 * The heart rate status beside the GPS glyph in the status pill (DESIGN.md "Heart rate status"), in ink as The Status Is Ink Rule asks: an
 * outlined heart when no sensor is paired, with three muted dots while connecting, filled with the [rate] in tabular figures (so the pill's
 * width doesn't jump) when connected, and slashed in ink muted when lost. It has no name of its own: the pill it sits in is one button
 * named for everything it shows.
 */
@Composable
fun AppHeartStatus(state: HeartGlyph, modifier: Modifier = Modifier, rate: String? = null, size: Dp = GLYPH_SIZE) {
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val surface = MaterialTheme.colorScheme.surface
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(size)) {
            when (state) {
                HeartGlyph.NotPaired,
                HeartGlyph.Connecting -> drawHeart(ink, filled = false)
                HeartGlyph.Connected -> drawHeart(ink, filled = true)
                HeartGlyph.Lost -> {
                    drawHeart(muted, filled = false)
                    // A gap in the surface's colour under the slash, so it cuts the outline rather than running into it.
                    drawSlash(surface, widthScale = SLASH_GAP_SCALE)
                    drawSlash(muted)
                }
            }
        }
        when (state) {
            HeartGlyph.Connecting -> Canvas(Modifier.size(width = size, height = size)) { drawDots(muted) }
            HeartGlyph.Connected ->
                if (rate != null) {
                    // As wide as three digits whatever the rate, so the pill keeps its width from 99 to 100.
                    val style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold)
                    Box(contentAlignment = Alignment.CenterEnd) {
                        Text(THREE_DIGITS, Modifier.alpha(0f), style = style)
                        Text(rate, style = style, color = ink)
                    }
                }
            HeartGlyph.NotPaired,
            HeartGlyph.Lost -> Unit
        }
    }
}

/** A heart filling the square, outlined or [filled]. */
private fun DrawScope.drawHeart(colour: Color, filled: Boolean) {
    val stroke = size.height * STROKE_RATIO
    val inset = if (filled) 0f else stroke / 2
    val heart = heartPath(Size(size.width - inset * 2, size.height - inset * 2), Offset(inset, inset))
    drawPath(heart, colour, style = if (filled) Fill else Stroke(stroke))
}

/** The slash across the heart, for Lost. */
private fun DrawScope.drawSlash(colour: Color, widthScale: Float = 1f) {
    val inset = size.height * STROKE_RATIO
    drawLine(colour, Offset(inset, size.height - inset), Offset(size.width - inset, inset), inset * widthScale, StrokeCap.Round)
}

/** Three dots on the line's middle, for Connecting. */
private fun DrawScope.drawDots(colour: Color) {
    val radius = size.height * DOT_RATIO
    val step = size.width / DOTS
    repeat(DOTS) { drawCircle(colour, radius, Offset(step * (it + HALF), size.height * HALF)) }
}

/** The heart's outline in a [box] at [origin]: two lobes meeting at a point below, as fractions of the box. */
@Suppress("MagicNumber") // The outline's control points.
internal fun heartPath(box: Size, origin: Offset = Offset.Zero): Path {
    fun x(f: Float) = origin.x + box.width * f
    fun y(f: Float) = origin.y + box.height * f
    return Path().apply {
        moveTo(x(0.5f), y(0.92f))
        cubicTo(x(0.2f), y(0.7f), x(0.02f), y(0.52f), x(0.02f), y(0.32f))
        cubicTo(x(0.02f), y(0.15f), x(0.15f), y(0.05f), x(0.29f), y(0.05f))
        cubicTo(x(0.39f), y(0.05f), x(0.46f), y(0.11f), x(0.5f), y(0.19f))
        cubicTo(x(0.54f), y(0.11f), x(0.61f), y(0.05f), x(0.71f), y(0.05f))
        cubicTo(x(0.85f), y(0.05f), x(0.98f), y(0.15f), x(0.98f), y(0.32f))
        cubicTo(x(0.98f), y(0.52f), x(0.8f), y(0.7f), x(0.5f), y(0.92f))
        close()
    }
}

private val GLYPH_SIZE = 18.dp
private const val STROKE_RATIO = 0.11f
private const val HALF = 0.5f
private const val DOT_RATIO = 0.09f
private const val DOTS = 3
private const val SLASH_GAP_SCALE = 3f
private const val THREE_DIGITS = "000"
