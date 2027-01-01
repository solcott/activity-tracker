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
import io.github.solcott.activitytracker.app.visibility.AudienceIcon
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts

/**
 * Who may see a detail, as the athlete's own views mark it: [icon] ([VisibilityTexts.markIcon]: a globe, two people, two people trading
 * arrows or a lock) and "Public", "Followers", "Mutuals" or "Only me". The word sits in a box as wide as the widest mark's, so down a card
 * the icons line up in one column and the words start at the same edge. [description] ("Visible to: Followers") stands for the visible
 * word, so a screen reader reads it once.
 */
@Composable
fun AudienceMark(audience: String, description: String?, icon: AudienceIcon, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.labelMedium
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier.clearAndSetSemantics { contentDescription = description ?: audience },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlatformIcon(icon.appIcon(), null, size = 14.dp, tint = color)
        Box {
            // Invisible, only to size the box to the widest mark.
            VisibilityTexts.marks.forEach { Text(it.string(), Modifier.alpha(0f), style = style, maxLines = 1) }
            Text(audience, style = style, color = color, maxLines = 1)
        }
    }
}

/** The mark of a stored [visibility] ("public", "followers"…), its word, description and icon as [VisibilityTexts] gives them. */
@Composable
fun AudienceMark(visibility: String, modifier: Modifier = Modifier) {
    AudienceMark(
        VisibilityTexts.mark(visibility).string(),
        VisibilityTexts.markDescription(visibility).string(),
        VisibilityTexts.markIcon(visibility),
        modifier,
    )
}

/** The app's icon for [this] tier's mark. */
private fun AudienceIcon.appIcon(): AppIcon =
    when (this) {
        AudienceIcon.Public -> AppIcon.Public
        AudienceIcon.Followers -> AppIcon.People
        AudienceIcon.Mutuals -> AppIcon.Mutuals
        AudienceIcon.OnlyMe -> AppIcon.Lock
    }
