package io.github.solcott.activitytracker.app.gear

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.solcott.activitytracker.app.ui.ActivityTypeIcon
import io.github.solcott.activitytracker.app.ui.AudienceMark
import io.github.solcott.activitytracker.app.ui.MarkBadge
import io.github.solcott.activitytracker.app.ui.adaptive.AppCardColors
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.lexicon.app.ActivityType

/** How big a gear row's thumbnail is (DESIGN.md, Gear item row). */
private val GearThumbnail = 44.dp

/**
 * One gear item, drawn the same way in every list of gear (DESIGN.md, Gear item row; gear/gear-items): a 44dp [photoUrl] thumbnail, or
 * [type]'s icon ([GearTexts.iconSport]) on a tonal tile without one; the [name] in semibold; its [kind] and, for the owner, its
 * [visibility] as an [AudienceMark]; the small Retired badge when [retired]; and its main total trailing as [totalValue] over [totalUnit]
 * (none while unknown). The row opens the item on [onClick] (null: it opens nothing); [trailing] goes after the total and takes its own
 * taps. [placement] is where its highlight goes: [HighlightPlacement.Fill] in a card of rows, the default.
 */
@Composable
fun GearItemRow(
    name: String,
    type: String,
    kind: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    photoUrl: String? = null,
    visibility: String? = null,
    retired: Boolean = false,
    retiredLabel: String? = null,
    totalValue: String? = null,
    totalUnit: String? = null,
    placement: HighlightPlacement = HighlightPlacement.Fill,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        // The highlight first, so a caller's own click (a tick in a picker) draws inside it too.
        Modifier.fillMaxWidth()
            .highlight(placement = placement)
            .then(modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .highlightInset(clickable = onClick != null, placement = placement),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GearTile(type, photoUrl)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (retired && retiredLabel != null) MarkBadge(retiredLabel)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(kind, style = MaterialTheme.typography.bodySmall, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                visibility?.let {
                    AudienceMark(
                        VisibilityTexts.mark(it).string(),
                        VisibilityTexts.markDescription(it).string(),
                        VisibilityTexts.markIcon(it),
                    )
                }
            }
        }
        if (totalValue != null) {
            Column(Modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.End) {
                Text(
                    totalValue,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                )
                totalUnit?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = muted, maxLines = 1) }
            }
        }
        trailing?.invoke(this)
    }
}

/** The item's photo, or its type's icon on a tile one tonal step up from the card. */
@Composable
private fun GearTile(type: String, photoUrl: String?) {
    Box(
        Modifier.size(GearThumbnail).clip(RoundedCornerShape(8.dp)).background(AppCardColors.tile),
        contentAlignment = Alignment.Center,
    ) {
        if (photoUrl != null) {
            AsyncImage(photoUrl, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            ActivityTypeIcon(
                ActivityType(GearTexts.iconSport(type)),
                Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
