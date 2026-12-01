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
 * A small tonal label ("Follows you", a club role, "Invite only"), with an optional [icon] before it: the one badge shape and fill
 * `VisibilityBadge` draws, never violet or amber (DESIGN.md "Badges and audience"). iOS draws the same as `MarkBadge`.
 */
@Composable
fun MarkBadge(text: String, modifier: Modifier = Modifier, icon: AppIcon? = null) {
    Row(
        modifier
            .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { PlatformIcon(it, null, size = 14.dp, tint = MaterialTheme.colorScheme.onSecondaryContainer) }
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}
