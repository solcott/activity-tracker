package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.activitylist.CardCount
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset

/**
 * A card's one quiet row of actions (feed/feed-cards), at its foot: each an icon and its count, never a filled button. Its first action's
 * icon lines up with the card's text above it; a trailing menu goes after a [androidx.compose.foundation.layout.Spacer] of weight 1.
 */
@Composable
fun CardActionRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().padding(start = CARD_ACTION_ROW_START, end = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * One action in a [CardActionRow]: [icon] and [count]'s number, read as the count ("3 likes"). With [onClick] the two are one button whose
 * action says [actionLabel] (Like, Show comments); without, the count only informs (the like count on the viewer's own activity). [given]
 * fills the icon in amber (a given like or repost, DESIGN.md "The Amber Is Kudos Rule"); everything else stays ink muted. Without [count]
 * (the post page, whose social card counts) the icon stands alone.
 */
@Composable
@Suppress("LongParameterList") // An action, how it reads, and whether it's given.
fun CardAction(
    icon: AppIcon,
    count: CardCount?,
    actionLabel: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    given: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val tint = if (given) colors.tertiary else colors.onSurfaceVariant
    val spoken = count?.spoken?.string()
    Row(
        modifier
            .highlight()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .clearAndSetSemantics {
                contentDescription = spoken ?: actionLabel
                if (onClick != null) {
                    role = Role.Button
                    if (given) selected = true
                    onClick(actionLabel) {
                        onClick()
                        true
                    }
                }
            }
            .highlightInset(clickable = onClick != null),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlatformIcon(icon, contentDescription = null, filled = given, tint = tint, size = CARD_ACTION_ICON)
        count?.let { Text(it.value.string(), style = MaterialTheme.typography.labelLarge, color = tint) }
    }
}

/** An action's icon, a little under the touch target's icon so the row stays quiet. */
private val CARD_ACTION_ICON = 20.dp

/** Puts the first action's icon under the card's 16dp text inset, past its highlight's 12dp inset. */
private val CARD_ACTION_ROW_START = 4.dp
