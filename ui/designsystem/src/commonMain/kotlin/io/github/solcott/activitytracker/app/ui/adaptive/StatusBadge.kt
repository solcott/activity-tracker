package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * A state on a small badge (Pending, Cancelled, Full, Retired, a trail's Open or Closed): [icon] then [text] in the small badge's shape, on
 * the secondary container so a state reads apart from a role's quiet `MarkBadge`, or on the error container when [alert] (a closure, as a
 * trail page's band shows it). Never violet, amber or a trail-sign colour (DESIGN.md "Badges and audience"). On a coloured panel (a place
 * sign) [onPanel] is the panel's ink, and the badge is that ink over a faint fill of it.
 */
@Composable
fun StatusBadge(text: String, icon: AppIcon, modifier: Modifier = Modifier, alert: Boolean = false, onPanel: Color? = null) {
    val colors = MaterialTheme.colorScheme
    val fill =
        when {
            alert -> colors.errorContainer
            onPanel != null -> onPanel.copy(alpha = PANEL_FILL_ALPHA)
            else -> colors.secondaryContainer
        }
    val ink = if (alert) colors.onErrorContainer else onPanel ?: colors.onSecondaryContainer
    Row(
        modifier.background(fill, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlatformIcon(icon, null, size = 14.dp, tint = ink)
        Text(text, style = MaterialTheme.typography.labelMedium, color = ink, maxLines = 1)
    }
}

/** How much of a panel's ink tints a badge on it. */
private const val PANEL_FILL_ALPHA = 0.15f
