package io.github.solcott.activitytracker.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.club.ClubTexts
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic

/**
 * A club in a list (Your clubs, search, invites; clubs/club-page): its avatar, name, sports and place in muted ink, the member count, and
 * the viewer's role as a small badge, or [trailing] in its place (a search row's distance, an invite's actions). Sports and places are
 * never violet: only what acts is. [placement] is the list's ([HighlightPlacement.Gutter]) or, inside a card, the card's
 * ([HighlightPlacement.Fill], lining up with a person row's).
 */
@Composable
fun ClubRow(
    club: ClubViewBasic,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    placement: HighlightPlacement = HighlightPlacement.Gutter,
    trailing: (@Composable () -> Unit)? = null,
) {
    val name = club.displayName
    // The text wraps before the badge or action at its end, at any text size, and a long line ends in an ellipsis.
    AppItemRow(
        title = { Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        modifier = modifier,
        onClick = onClick,
        placement = placement,
        leading = { Avatar(club.avatar, name, 48.dp) },
        trailing = { if (trailing != null) trailing() else ClubTexts.role(club)?.let { MarkBadge(it.string()) } },
    ) {
        ClubTexts.summary(club)?.let {
            Text(
                it.string(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            ClubTexts.members(club).string(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
