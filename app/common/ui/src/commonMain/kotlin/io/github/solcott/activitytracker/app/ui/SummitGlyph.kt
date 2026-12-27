package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.theme.PlaceSignColors

/**
 * A summit's or pass's mark in a place row: the sign's granite as a small rounded swatch holding the peak glyph, or with [pass] the saddle,
 * in the sign's ink, so the row reads as the same place as its page's sign.
 */
@Composable
internal fun SummitSwatch(pass: Boolean, modifier: Modifier = Modifier) {
    val colors = PlaceSignColors.Summit
    Box(
        modifier.size(SUMMIT_SWATCH).background(colors.panel, RoundedCornerShape(SUMMIT_SWATCH_CORNER)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(SWATCH_GLYPH * GLYPH_ASPECT, SWATCH_GLYPH)) { if (pass) saddle(colors.ink) else peak(colors.ink) }
    }
}

/** The peak glyph alone in [tint], [size] wide as the icons beside it: a first visit to a summit or pass (feed/activity-highlights). */
@Composable
fun SummitIcon(size: Dp, tint: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) { Canvas(Modifier.size(size, size / GLYPH_ASPECT)) { peak(tint) } }
}

/** The peak glyph: a main summit with a lower shoulder to its right, on a flat base. */
internal fun DrawScope.peak(color: Color) {
    val w = size.width
    val h = size.height
    val path =
        Path().apply {
            moveTo(0f, h)
            lineTo(w * PEAK_TOP_X, 0f)
            lineTo(w * PEAK_NOTCH_X, h * PEAK_NOTCH_Y)
            lineTo(w * PEAK_SHOULDER_X, h * PEAK_SHOULDER_Y)
            lineTo(w, h)
            close()
        }
    drawPath(path, color)
}

/** The saddle glyph: two rises with the dip of the pass between them, on a flat base. */
internal fun DrawScope.saddle(color: Color) {
    val w = size.width
    val h = size.height
    val path =
        Path().apply {
            moveTo(0f, h)
            lineTo(w * SADDLE_RISE_X, 0f)
            quadraticTo(w / 2, h * SADDLE_DIP_Y, w * (1 - SADDLE_RISE_X), 0f)
            lineTo(w, h)
            close()
        }
    drawPath(path, color)
}

/** A summit glyph's width over its height. */
internal const val GLYPH_ASPECT = 1.75f
private const val PEAK_TOP_X = 6f / 14
private const val PEAK_NOTCH_X = 9f / 14
private const val PEAK_NOTCH_Y = 0.5f
private const val PEAK_SHOULDER_X = 10.5f / 14
private const val PEAK_SHOULDER_Y = 2.5f / 8
private const val SADDLE_RISE_X = 0.22f
private const val SADDLE_DIP_Y = 1.1f
private val SUMMIT_SWATCH: Dp = 22.dp
private val SUMMIT_SWATCH_CORNER: Dp = 5.dp
private val SWATCH_GLYPH: Dp = 10.dp
