package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

/**
 * Two activities on one axis ([CombineLane]), as two thin tonal tracks: the first ("own") in muted ink, the other in violet, as the combine
 * picker (feed/combined-activities) and Compare (feed/duplicate-compare) draw them. Hidden from accessibility: the words beside it say the
 * same.
 */
@Composable
fun CombineLaneBar(lanes: CombineLane, modifier: Modifier = Modifier) {
    val own = MaterialTheme.colorScheme.onSurfaceVariant
    val other = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier.fillMaxWidth().height(LANES_HEIGHT).clearAndSetSemantics {}) {
        val lane = (size.height - LANE_GAP.toPx()) / 2
        fun bar(top: Float, from: Double, to: Double, color: Color) {
            drawRoundRect(track, Offset(0f, top), Size(size.width, lane), CornerRadius(lane / 2))
            val x = (from * size.width).toFloat()
            val w = ((to - from) * size.width).toFloat().coerceAtLeast(lane)
            drawRoundRect(color, Offset(x, top), Size(w, lane), CornerRadius(lane / 2))
        }
        bar(0f, lanes.ownStart, lanes.ownEnd, own)
        bar(lane + LANE_GAP.toPx(), lanes.otherStart, lanes.otherEnd, other)
    }
}

private val LANES_HEIGHT = 14.dp
private val LANE_GAP = 4.dp
