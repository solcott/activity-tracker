package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts

/**
 * Who may see a detail, as the athlete's own views mark it: a globe and "Public", or a lock and "Followers", "Mutuals" or "Only me". The
 * word sits in a box as wide as the widest mark's, so down a card the icons line up in one column and the words start at the same edge.
 * [description] ("Visible to: Followers") stands for the visible word, so a screen reader reads it once.
 */
@Composable
fun AudienceMark(audience: String, description: String?, public: Boolean, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.labelMedium
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier.clearAndSetSemantics { contentDescription = description ?: audience },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlatformIcon(if (public) AppIcon.Public else AppIcon.Lock, null, size = 14.dp, tint = color)
        Box {
            // Invisible, only to size the box to the widest mark.
            VisibilityTexts.marks.forEach { Text(it.string(), Modifier.alpha(0f), style = style, maxLines = 1) }
            Text(audience, style = style, color = color, maxLines = 1)
        }
    }
}
