package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.people.PeopleGroup
import io.github.solcott.activitytracker.app.people.PeopleTexts
import io.github.solcott.activitytracker.app.people.RowFollow
import io.github.solcott.activitytracker.app.people.RowFollows
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.uistate.PagedState
import kotlinx.collections.immutable.ImmutableList

/** How big a person row's avatar is (DESIGN.md, Person row). */
private val PersonAvatar = 44.dp

/**
 * One person, drawn the same way in every list of people (DESIGN.md, Person row; graph/people-lists): a 44dp avatar, the name in semibold
 * with an optional relationship [badge], the handle, then a muted line of their [sports] as icons and their latest [activity], and one
 * [trailing] action (Follow, Remove, Unblock, an Inbox's answers). The row opens the profile on [onClick] (null: a row that opens nothing,
 * like Join activity's inviter); the action takes its own taps. [placement] is where its highlight goes: [HighlightPlacement.Fill] in a
 * card of rows, the default.
 */
@Composable
fun PersonRow(
    account: ProfileViewBasic,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    badge: AppText? = null,
    sports: ImmutableList<String> = PeopleTexts.sports(account),
    activity: AppText? = null,
    placement: HighlightPlacement = HighlightPlacement.Fill,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val name = account.shownName
    Row(
        if (onClick == null)
            modifier.fillMaxWidth().highlight(placement = placement).highlightInset(clickable = false, placement = placement)
        else modifier.fillMaxWidth().highlight(placement = placement).clickable(onClick = onClick).highlightInset(placement = placement),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(account.avatar, name, PersonAvatar)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // The badge goes under a long name rather than squeezing it. FlowRow, not FlexBox: a FlexBox item never shrinks below its
            // longest word, so a long name would run under the trailing button instead of ending in an ellipsis.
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
                badge?.let { PersonBadge(it.string()) }
            }
            Text(
                handleLabel(account.handle.value),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (sports.isNotEmpty() || activity != null) {
                // The activity line wraps whole under the icons rather than in a narrow column beside them.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    sports.forEach { sport ->
                        ActivityTypeIcon(
                            ActivityType(sport),
                            Modifier.size(16.dp),
                            contentDescription = sportLabel(sport),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    activity?.let {
                        Text(
                            it.string(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        trailing?.invoke(this)
    }
}

/** The small relationship badge (DESIGN.md, Badges and audience): a 4dp corner on a quiet fill, never amber or violet. */
@Composable
private fun PersonBadge(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        modifier =
            Modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/**
 * A person row's follow action (graph/people-lists, Following from a row): Follow as an outlined pill with a violet label, Following and
 * Requested quiet, with progress and held while [pending]. Never a filled pill, which every row would repeat.
 */
@Composable
fun PersonFollowButton(follow: RowFollow, pending: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AppSecondaryButton(onClick = onClick, modifier = modifier, enabled = !pending) {
        if (pending) {
            AppProgressIndicator(small = true)
        } else {
            val quiet = follow != RowFollow.Follow
            Text(
                PeopleTexts.follow(follow).string(),
                color = if (quiet) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** [account]'s follow action from [follows], or nothing on the viewer's own row. */
@Composable
fun PersonFollowButton(account: ProfileViewBasic, follows: RowFollows, modifier: Modifier = Modifier) {
    val follow = follows.follow(account) ?: return
    PersonFollowButton(follow, follows.isPending(account), onClick = { follows.eventSink(follows.toggle(account)) }, modifier)
}

/**
 * A titled group of people (DESIGN.md, Relationship sections): [title] (a section's name with its count) as the one section heading, over a
 * card of [accounts], each drawn by [row] (a [PersonRow]) with a hairline between, and [trailing] beside the heading (Recent's Clear).
 */
@Composable
fun PeopleCard(
    title: String?,
    accounts: ImmutableList<ProfileViewBasic>,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    row: @Composable (ProfileViewBasic) -> Unit,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 16.dp)) {
        title?.let { AppSectionHeader(it, trailing = trailing) }
        AppStripCard {
            accounts.forEachIndexed { index, account ->
                if (index > 0) AppStripDivider()
                row(account)
            }
        }
    }
}

/**
 * [groups] of a paged list of people, each a [PeopleCard] under its heading and count, between the paged list's refresh status and footer
 * (ui/content-loading), so loading, failures, the empty message and the next page show as they do for any paged list.
 */
@Suppress("LongParameterList") // The list and its groups, how a failure reads and retries, the empty text and the row.
fun LazyListScope.pagedPeople(
    state: PagedState<ProfileViewBasic, *>,
    groups: ImmutableList<PeopleGroup>,
    errorKind: UiError.Kind,
    onRetry: () -> Unit,
    empty: (@Composable () -> Unit)?,
    row: @Composable (ProfileViewBasic) -> Unit,
) {
    pagedRefreshStatus(state, errorKind, onRetry)
    groups.forEach { group ->
        item(key = "people-${group.section.name}", contentType = "people") { PeopleCard(group.title.string(), group.accounts, row = row) }
    }
    pagedFooter(state, errorKind, onRetry, empty ?: {})
}
