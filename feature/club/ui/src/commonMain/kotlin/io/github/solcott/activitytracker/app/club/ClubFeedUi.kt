package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ActivityListCard
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.ListNote
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppSegmentedControl
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.lexicon.app.ClubView
import kotlinx.collections.immutable.toImmutableList

// The club page's Feed (clubs/club-feed): the folded header, the Feed and About control, and the members' activities.

/**
 * The header folded for Feed and Stats in a narrow window: the avatar, the name, and the place with the member count on one row, with the
 * Member menu at its end; any other action stays full width under it, since joining is the one thing a non-member does here.
 */
internal fun LazyListScope.compactIdentity(state: ClubState, retry: () -> Unit, leave: () -> Unit) {
    item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadClub, retry, Modifier.padding(horizontal = 16.dp)) }
    item(key = HEADER_KEY) { CompactHeader(state, leave) }
    if (state.action != ClubAction.Member) item(key = "action") { MainAction(state, leave) }
    state.error?.let { error -> item(key = "error") { ErrorText(error, Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) } }
    state.accessNote?.let { note -> item(key = "access") { ListNote(note.string()) } }
}

@Composable
private fun CompactHeader(state: ClubState, leave: () -> Unit) {
    val basic = state.view?.basic ?: return
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(basic.avatar, basic.displayName, COMPACT_AVATAR_SIZE)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(basic.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            ClubPageTexts.compactLine(state)?.let {
                Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (state.action == ClubAction.Member) MemberMenu(state, !state.acting, leave)
    }
}

/** The Feed and About control, pinned under the bar while the page scrolls; none when Feed isn't offered. */
internal fun LazyListScope.tabs(state: ClubState) {
    val tabs = state.tabs
    if (tabs.isEmpty()) return
    stickyHeader(key = TABS_KEY) {
        // The page's own background behind it, so cards scroll under the control rather than through it.
        Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(horizontal = 16.dp, vertical = 8.dp)) {
            AppSegmentedControl(
                labels = tabs.map { ClubPageTexts.tab(it).string() }.toImmutableList(),
                selected = tabs.indexOf(state.tab),
                onSelect = { state.eventSink(ClubEvent.SelectTab(tabs[it])) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

internal fun LazyListScope.tabContent(state: ClubState, club: ClubView) {
    when (state.tab) {
        ClubTab.Feed -> feed(state)
        ClubTab.Stats -> stats(state)
        ClubTab.About -> details(state, club)
    }
}

/** The members' activities the viewer may see, with the timeline's card, paged as every list is. */
internal fun LazyListScope.feed(state: ClubState) {
    val retry = { state.eventSink(ClubEvent.RetryFeed) }
    pagedRefreshStatus(state.feed, UiError.Kind.LoadClubFeed, retry)
    items(state.feed.items, key = { it.uri.value }) { activity ->
        ActivityListCard(
            activity,
            state.viewerDid,
            authorClickable = true,
            state.revealed,
            onEvent = { state.eventSink(ClubEvent.Activity(it)) },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
    }
    pagedFooter(state.feed, UiError.Kind.LoadClubFeed, onRetry = retry) { EmptyListText(ClubPageTexts.feedEmpty.string()) }
}

private const val TABS_KEY = "tabs"
private val COMPACT_AVATAR_SIZE = 40.dp
