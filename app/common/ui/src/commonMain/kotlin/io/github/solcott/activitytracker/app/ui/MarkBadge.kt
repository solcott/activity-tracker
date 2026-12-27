package io.github.solcott.activitytracker.app.ui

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
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon

/**
 * A small label ("Follows you", a club role, "Invite only", Retired), with an optional [icon] before it: `VisibilityBadge`'s shape on a
 * quiet neutral fill in ink muted, never violet or amber (DESIGN.md "Badges and audience", "Small badges"). iOS draws the same as
 * `MarkBadge`, on the system's fill. [solid] turns it round, the surface's colour on ink, for the one mark that leads its list (a PR on an
 * effort's row, Best on a segment's page).
 */
@Composable
fun MarkBadge(text: String, modifier: Modifier = Modifier, icon: AppIcon? = null, solid: Boolean = false) {
    val fill = if (solid) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceContainerHighest
    val ink = if (solid) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier.background(fill, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { PlatformIcon(it, null, size = 14.dp, tint = ink) }
        Text(text, style = MaterialTheme.typography.labelMedium, color = ink)
    }
}
