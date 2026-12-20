package io.github.solcott.activitytracker.app.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.segment.PlaceSignLook
import io.github.solcott.activitytracker.app.ui.theme.PlaceSignColors

/**
 * What each place sign has engraved or painted on its board behind its lines, in [color] (DESIGN.md "Place sign"); a [board]'s groove is
 * concentric with its corners.
 */
internal fun DrawScope.signTexture(look: PlaceSignLook, color: Color, board: Boolean = false) {
    when (look) {
        PlaceSignLook.Trail -> routedGroove(color, if (board) PLACE_SIGN_BOARD_CORNER - GROOVE_INSET else GROOVE_CORNER)
        PlaceSignLook.Paved,
        PlaceSignLook.Kerb -> edgeLines(color)
        PlaceSignLook.Dive,
        PlaceSignLook.Tartan -> Unit
        PlaceSignLook.Summit,
        PlaceSignLook.Pass -> contourRings(color)
        PlaceSignLook.Crag -> crossBedding(color)
        PlaceSignLook.Water -> swellArcs(color)
        PlaceSignLook.River -> currentLines()
        PlaceSignLook.Venue -> steelLines(color)
    }
}

/** The trail sign's routed groove, inset from its edges as a carved sign's border is, its corners [corner] round. */
private fun DrawScope.routedGroove(color: Color, corner: Dp) {
    val inset = GROOVE_INSET.toPx()
    drawRoundRect(
        color,
        Offset(inset, inset),
        Size(size.width - inset * 2, size.height - inset * 2),
        CornerRadius(corner.toPx()),
        style = Stroke(GROOVE.toPx()),
    )
}

/**
 * The summit sign's engraved contour rings: concentric ellipses around a point beyond its bottom right corner, as a topographic map's
 * contours ring a summit, faint enough to read as texture in the granite.
 */
private fun DrawScope.contourRings(color: Color) {
    val centre = Offset(size.width * RINGS_CENTRE_X, size.height * RINGS_CENTRE_Y)
    val step = RING_STEP.toPx()
    val stroke = Stroke(TEXTURE_LINE.toPx())
    val farthest = maxOf(centre.x, size.width - centre.x) + size.height * RINGS_CENTRE_Y
    clipRect {
        var radius = step
        while (radius < farthest * RINGS_REACH) {
            val ry = radius * RING_FLATTEN
            drawOval(color, Offset(centre.x - radius, centre.y - ry), Size(radius * 2, ry * 2), style = stroke)
            radius += step
        }
    }
}

/** The venue sign's faint horizontal lines, a hairline every [STEEL_STEP] down the board, as ribbed steel cladding reads. */
private fun DrawScope.steelLines(color: Color) {
    val step = STEEL_STEP.toPx()
    val line = STEEL_LINE.toPx()
    var y = step - line
    while (y < size.height) {
        drawRect(color, Offset(0f, y), Size(size.width, line))
        y += step
    }
}

/** The water sign's swell arcs: wide shallow ovals rising from below the board, as swell lines come in to a beach. */
private fun DrawScope.swellArcs(color: Color) {
    val centre = Offset(size.width / 2, size.height * SWELL_CENTRE_Y)
    val step = SWELL_STEP.toPx()
    val stroke = Stroke(TEXTURE_LINE.toPx())
    clipRect {
        var ry = step
        while (ry < centre.y + step) {
            val rx = ry * SWELL_WIDEN
            drawOval(color, Offset(centre.x - rx, centre.y - ry), Size(rx * 2, ry * 2), style = stroke)
            ry += step
        }
    }
}

/**
 * A whitewater section's current lines: long, gently waving lines running across the board in white at about 10%, so a section reads apart
 * from a surf spot on the same sea glass (segments/path-page).
 */
private fun DrawScope.currentLines() {
    val step = CURRENT_STEP.toPx()
    val swing = CURRENT_SWING.toPx()
    val wave = CURRENT_WAVE.toPx()
    val stroke = Stroke(CURRENT_LINE.toPx())
    clipRect {
        var y = step * CURRENT_FIRST
        var row = 0
        while (y < size.height + swing) {
            val path = Path()
            // Each line starts a little further along, so the board's lines don't crest together.
            var x = -wave * (row % 2) / 2
            path.moveTo(x, y)
            var up = true
            while (x < size.width) {
                path.quadraticTo(x + wave / 2, y + if (up) -swing else swing, x + wave, y)
                x += wave
                up = !up
            }
            drawPath(path, PlaceSignColors.CurrentLine, style = stroke)
            y += step
            row++
        }
    }
}

/** The crag sign's cross-bedding: faint lines sloping gently across the sandstone in sets, as a sandstone face's beds run. */
private fun DrawScope.crossBedding(color: Color) {
    val stroke = TEXTURE_LINE.toPx()
    val step = BED_STEP.toPx()
    clipRect {
        var y = -size.width * BED_SLOPE
        var set = 0
        while (y < size.height + size.width * BED_SLOPE) {
            // Alternate sets lean the other way, as cross-beds do.
            val slope = if (set % 2 == 0) BED_SLOPE else -BED_SLOPE / 2
            drawLine(color, Offset(0f, y), Offset(size.width, y + size.width * slope), stroke)
            y += step
            if ((y / step).toInt() % BED_SET == 0) set++
        }
    }
}

/** The paved sign's white edge lines along its top and bottom, as a road's fog lines run. */
private fun DrawScope.edgeLines(color: Color) {
    val inset = EDGE_LINE_INSET.toPx()
    val width = EDGE_LINE.toPx()
    drawLine(color, Offset(0f, inset), Offset(size.width, inset), width)
    drawLine(color, Offset(0f, size.height - inset), Offset(size.width, size.height - inset), width)
}

private val TEXTURE_LINE: Dp = 1.dp
private val GROOVE: Dp = 2.dp
private val GROOVE_INSET: Dp = 6.dp
private val GROOVE_CORNER: Dp = 16.dp
private val EDGE_LINE: Dp = 2.dp
private val EDGE_LINE_INSET: Dp = 5.dp
private val RING_STEP: Dp = 15.dp
private val BED_STEP: Dp = 9.dp
private const val RINGS_CENTRE_X = 0.85f
private const val RINGS_CENTRE_Y = 1.2f
private const val RINGS_REACH = 1.5f
private const val RING_FLATTEN = 0.7f
private const val BED_SLOPE = 0.12f
private const val BED_SET = 4

private const val SWELL_CENTRE_Y = 1.6f
private const val SWELL_WIDEN = 2.3f
private val SWELL_STEP: Dp = 12.dp

private val STEEL_STEP: Dp = 16.dp
private val STEEL_LINE: Dp = 1.dp

private val CURRENT_STEP: Dp = 28.dp
private const val CURRENT_FIRST = 0.7f
private val CURRENT_SWING: Dp = 5.dp
private val CURRENT_WAVE: Dp = 96.dp
private val CURRENT_LINE: Dp = 1.4.dp
