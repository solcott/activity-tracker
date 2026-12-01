package io.github.solcott.activitytracker.app.settings

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.data.training.Zone
import kotlinx.collections.immutable.ImmutableList

/** A card of strips split by hairlines, as Edit profile's details and the activity page's strips are. */
@Composable
internal fun StripCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    AppCard(modifier) { Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), content = content) }
}

/** The 1dp line between two strips of a [StripCard]. */
@Composable
internal fun StripDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

/**
 * One strip: [title] over [summary], anything [trailing] (who sees it), and a chevron, the row toggling it open. Open, [content] follows,
 * growing in place with the platform's own resize.
 */
@Composable
internal fun FoldStrip(
    title: String,
    summary: String,
    isOpen: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.animateContentSize()) {
        Row(
            Modifier.fillMaxWidth()
                .highlight(placement = HighlightPlacement.Bleed)
                .clickable(role = Role.Button, onClick = onToggle)
                .highlightInset(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            trailing?.invoke(this)
            PlatformIcon(if (isOpen) AppIcon.ChevronUp else AppIcon.ChevronDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (isOpen) Column(Modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

/**
 * [zones] as one bar, each segment as wide as [ZoneBar.weights] makes it and the brand's violet growing stronger toward the hardest. Only a
 * picture of the rows under it, so screen readers skip it.
 */
@Composable
internal fun ZoneBarUi(zones: ImmutableList<Zone>, modifier: Modifier = Modifier) {
    if (zones.isEmpty()) return
    val weights = ZoneBar.weights(zones)
    val primary = MaterialTheme.colorScheme.primary
    val ground = MaterialTheme.colorScheme.surfaceContainerLow
    Row(
        modifier.fillMaxWidth().height(ZONE_BAR_HEIGHT).clip(RoundedCornerShape(4.dp)).clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        weights.forEachIndexed { index, weight ->
            val tone = ZoneBar.tone(index, weights.size)
            Box(Modifier.weight(weight.toFloat()).height(ZONE_BAR_HEIGHT).background(primary.copy(alpha = tone).compositeOver(ground)))
        }
    }
}

private val ZONE_BAR_HEIGHT = 8.dp
