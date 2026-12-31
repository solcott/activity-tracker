package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ActivityListCard
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTabs
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.underTabs
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.vouchedOrganizations
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.errorOrNull
import io.github.solcott.uistate.hasLoaded
import kotlinx.collections.immutable.toImmutableList

// The club page's Feed (clubs/club-feed): the view row and the members' activities.

/**
 * The Feed, Events, Discussions, Stats and About control (Discussions with its unread count), pinned under the bar while the page scrolls;
 * none when Feed isn't offered.
 */
internal fun LazyListScope.tabs(state: ClubState) {
    val tabs = state.tabs
    if (tabs.isEmpty()) return
    stickyHeader(key = TABS_KEY) {
        // The page's own background behind it, so cards scroll under the control rather than through it.
        Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
            AppTabs(
                labels = tabs.map { state.tabLabel(it).string() }.toImmutableList(),
                selected = tabs.indexOf(state.tab),
                onSelect = { state.eventSink(ClubEvent.SelectTab(tabs[it])) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

internal fun LazyListScope.tabContent(state: ClubState) {
    when (state.tab) {
        ClubTab.Feed -> feed(state)
        ClubTab.Events -> events(state)
        ClubTab.Trails -> trails(state)
        ClubTab.Members ->
            vouchedOrganizations(
                state.organizations,
                onOpen = { did, isClub -> state.eventSink(ClubEvent.OpenOrganization(did, isClub)) },
                onRetry = { state.eventSink(ClubEvent.RetryOrganizations) },
                inset = PageRhythm.Gutter,
                top = PageRhythm.UnderTabs,
            )
        ClubTab.Discussions -> discussions(state)
        ClubTab.Stats -> stats(state)
        ClubTab.About -> details(state)
    }
}

/** The members' activities the viewer may see, with the timeline's card, paged as every list is. */
internal fun LazyListScope.feed(state: ClubState) {
    val retry = { state.eventSink(ClubEvent.RetryFeed) }
    pagedRefreshStatus(state.feed, UiError.Kind.LoadClubFeed, retry)
    itemsIndexed(state.feed.items, key = { _, item -> item.uri.value }, contentType = { _, _ -> "activity" }) { i, activity ->
        ActivityListCard(
            activity,
            state.viewerDid,
            authorClickable = true,
            state.revealed,
            onEvent = { state.eventSink(ClubEvent.Activity(it)) },
            // The card keeps some space of its own over the author.
            modifier = Modifier.padding(horizontal = 16.dp).padding(top = if (i == 0) underTabs(AVATAR) - CARD_TOP else 0.dp),
            divider = i > 0,
        )
    }
    pagedFooter(state.feed, UiError.Kind.LoadClubFeed, onRetry = retry) { EmptyListText(ClubPageTexts.feedEmpty.string()) }
}

// What the first activity opens with: its author's picture, and the space ActivityCard keeps over it.
private val AVATAR = 32.dp
private val CARD_TOP = 4.dp

/** A button that opens a view (New event, New thread), under the tabs. */
@Composable
internal fun ViewAction(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(
                start = 16.dp,
                top = underTabs(MaterialTheme.typography.labelLarge, BUTTON_PADDING, atLeast = BUTTON),
                end = 16.dp,
                bottom = 6.dp,
            ),
    ) {
        AppButton(onClick = onClick) { Text(label) }
    }
}

private val BUTTON = 40.dp

/** A button's space over and under its label. */
private val BUTTON_PADDING = 16.dp

private const val TABS_KEY = "tabs"

/** Over a view's first load: its spinner stands under the tabs as the view's content will. A failure has its own space around it. */
internal fun spinnerTop(content: ContentState<*>): Modifier =
    if (content.hasLoaded || content.errorOrNull != null) Modifier else Modifier.padding(top = PageRhythm.UnderTabs)
