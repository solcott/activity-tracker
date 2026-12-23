@file:Suppress("MatchingDeclarationName") // Named for its composable, AppHeartStatus, beside its glyph states.

package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
 * The heart rate status beside the GPS status in the status pill (DESIGN.md "Heart rate status"), in ink as The Status Is Ink Rule asks: an
 * outlined heart when no sensor is paired, with three muted dots while connecting, filled with the [rate] in tabular figures (so the pill's
 * width doesn't jump) when connected, and slashed in ink muted when lost. It has no name of its own: the pill it sits in is one button
 * named for everything it shows.
 */
@Composable
fun AppHeartStatus(state: HeartGlyph, modifier: Modifier = Modifier, rate: String? = null, size: Dp = STATUS_ICON_SIZE) {
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        val icon =
            when (state) {
                HeartGlyph.NotPaired,
                HeartGlyph.Connecting -> AppIcon.HeartRate.material
                HeartGlyph.Connected -> AppIcon.HeartRate.filledMaterial
                HeartGlyph.Lost -> AppIcon.HeartRateLost.material
            }
        Icon(icon, contentDescription = null, Modifier.size(size), tint = if (state == HeartGlyph.Lost) muted else ink)
        when (state) {
            HeartGlyph.Connecting -> Icon(AppIcon.Connecting.material, contentDescription = null, Modifier.size(size), tint = muted)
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

private const val THREE_DIGITS = "000"
