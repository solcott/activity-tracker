package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.adaptive.outdent

/**
 * The one row of social actions (DESIGN.md "Action row", feed/feed-cards) on a card, a subject page's social card, a comment and a club
 * thread: each action an icon and its count, never a filled button, always in this order: [like], [comment] (a comment's Reply in its
 * place), [repost], [quote], then [menu] at the far end. A surface leaves out what it doesn't offer and can't reorder the rest. The first
 * action's icon lines up with the text 16dp inside the row; [flush] draws the row that much past its edges, so its first icon and its menu
 * line up with text on them (an item on the page, a comment's, a club thread's).
 */
@Composable
@Suppress("LongParameterList") // One slot per action, in the row's fixed order.
fun CardActionRow(
    like: (@Composable () -> Unit)?,
    comment: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    repost: (@Composable () -> Unit)? = null,
    quote: (@Composable () -> Unit)? = null,
    menu: (@Composable () -> Unit)? = null,
    flush: Boolean = false,
) {
    Row(
        modifier
            .then(if (flush) Modifier.outdent(FLUSH_INSET) else Modifier)
            .fillMaxWidth()
            .padding(start = CARD_ACTION_ROW_START, end = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        like?.invoke()
        comment?.invoke()
        repost?.invoke()
        quote?.invoke()
        if (menu != null) {
            Spacer(Modifier.weight(1f))
            menu()
        }
    }
}

/**
 * Like in a [CardActionRow]: the like icon and [count], named [label]; with [onLike] a button, amber once [liked], without one it only
 * informs. [countTap] makes the count open who liked it ([CardAction]).
 */
@Composable
@NonRestartableComposable
fun LikeAction(
    count: CardCount?,
    label: String,
    onLike: (() -> Unit)?,
    modifier: Modifier = Modifier,
    liked: Boolean = false,
    countTap: CountTap? = null,
) {
    CardAction(AppIcon.Like, count, label, onLike, modifier, given = liked, countTap = countTap)
}

/**
 * One action in a [CardActionRow]: [icon], then [text] (a comment's "Reply") or [count]'s number, which is null at zero so the icon stands
 * alone. It reads as its name, its count and its state ("Like, 3 likes", selected once [given]). With [onClick] it's a button named
 * [actionLabel]; without, it only informs (the like count on the viewer's own activity). With [countTap] (a subject's page) the number is a
 * target of its own, which opens its list, and the icon alone acts. [given] fills the icon and tints it and its number amber (a given like
 * or repost, DESIGN.md "The Amber Is Kudos Rule"); everything else stays ink muted.
 */
@Composable
@Suppress("LongParameterList") // An action, how it reads, its one or two taps, and whether it's given.
fun CardAction(
    icon: AppIcon,
    count: CardCount?,
    actionLabel: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    given: Boolean = false,
    countTap: CountTap? = null,
    text: String? = null,
) {
    val tint = actionTint(given)
    val spoken = count?.spoken?.string()
    val label = if (onClick == null) spoken ?: actionLabel else listOfNotNull(actionLabel, spoken).joinToString(", ")
    if (countTap == null || count == null) {
        Row(
            modifier
                .highlight()
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .clearAndSetSemantics { describe(label, given, onClick, actionLabel) }
                .highlightInset(clickable = onClick != null),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlatformIcon(icon, contentDescription = null, filled = given, tint = tint, size = CARD_ACTION_ICON)
            (text ?: count?.value?.string())?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = tint) }
        }
        return
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.highlight()
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick).handCursor() else Modifier)
                .clearAndSetSemantics { describe(label, given, onClick, actionLabel) }
                .heightIn(min = LocalMinimumInteractiveComponentSize.current)
                .padding(start = 12.dp, end = SPLIT_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlatformIcon(icon, contentDescription = null, filled = given, tint = tint, size = CARD_ACTION_ICON)
        }
        Row(
            Modifier.highlight()
                .clickable(role = Role.Button, onClick = countTap.onClick)
                .handCursor()
                .clearAndSetSemantics { describe(spoken.orEmpty(), false, countTap.onClick, countTap.label) }
                .heightIn(min = LocalMinimumInteractiveComponentSize.current)
                .padding(start = SPLIT_GAP, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(count.value.string(), style = MaterialTheme.typography.labelLarge, color = tint)
        }
    }
}

/** A count on a subject's page that opens its list (who liked it, the quotes): what a tap says ("Show likes") and does. */
@Immutable class CountTap(val label: String, val onClick: () -> Unit)

/** An action's semantics: one control read as [label], a button saying [clickLabel] when it does something, selected once [given]. */
private fun androidx.compose.ui.semantics.SemanticsPropertyReceiver.describe(
    label: String,
    given: Boolean,
    onClick: (() -> Unit)?,
    clickLabel: String?,
) {
    contentDescription = label
    if (onClick != null) {
        role = Role.Button
        selected = given
        onClick(clickLabel) {
            onClick()
            true
        }
    }
}

/** An action's icon and number: amber once given (a like, a repost), ink muted otherwise. Never the brand violet. */
@Composable
@ReadOnlyComposable
fun actionTint(given: Boolean): Color = if (given) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant

/** An action's icon, a little under the touch target's icon so the row stays quiet. */
private val CARD_ACTION_ICON = 20.dp

/** Half the room between a split action's icon and its number, each target's share. */
private val SPLIT_GAP = 3.dp

/** Puts the first action's icon under the card's 16dp text inset, past its highlight's 12dp inset. */
private val CARD_ACTION_ROW_START = 4.dp

/**
 * How far a flush row reaches past its edges so its first icon lines up with the text above it: the row's start and the highlight's 12dp.
 */
private val FLUSH_INSET = CARD_ACTION_ROW_START + 12.dp
