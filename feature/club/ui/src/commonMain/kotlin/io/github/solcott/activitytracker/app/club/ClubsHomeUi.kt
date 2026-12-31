package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.subcircuit.SubCircuitContent
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.CLUB_AVATAR
import io.github.solcott.activitytracker.app.ui.ClubAvatar
import io.github.solcott.activitytracker.app.ui.ClubEventCard
import io.github.solcott.activitytracker.app.ui.ClubRow
import io.github.solcott.activitytracker.app.ui.ClubRowsCard
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppNotice
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppTabs
import io.github.solcott.activitytracker.app.ui.adaptive.AppTintedRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableList
import io.github.solcott.activitytracker.app.ui.adaptive.TabSky
import io.github.solcott.activitytracker.app.ui.adaptive.paddedRowsMaxWidth
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.adaptive.showsWebFooter
import io.github.solcott.activitytracker.app.ui.clubAvatarShape
import io.github.solcott.activitytracker.app.ui.signInAgainItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.webFooterItem
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.clubs_create
import io.github.solcott.activitytracker.composeApp.resources.clubs_empty
import io.github.solcott.activitytracker.composeApp.resources.clubs_search_action
import io.github.solcott.activitytracker.composeApp.resources.clubs_title
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * The Clubs tab (clubs/club-page, redesign-clubs-home design D1): the title with a search action, then tabs for Your clubs and Discover, in
 * one readable column at every width.
 * - **Your clubs:** the invite row while any invite waits, Coming up (the next events across the athlete's clubs), "Your clubs (n)" over
 *   its rows with the clubs asked to join last, marked Pending.
 * - **Discover:** club search ([ClubDiscoverSubScreen]).
 *
 * Create club is the bar's add icon beside search, in both views.
 *
 * A new athlete's views lead with a notice on what clubs are, and a session that must sign in again shows that notice instead, with no
 * Create club (design D6, D7).
 */
@CircuitInject(ClubsHomeScreen::class, SessionScope::class)
@Composable
fun ClubsHomeUi(state: ClubsHomeState, modifier: Modifier = Modifier) {
    val scrollBehavior = rememberAppTopBarScrollBehavior(tabSky = true)
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                title = stringResource(Res.string.clubs_title),
                onBack = {},
                scrollBehavior = scrollBehavior,
                tabSky = TabSky(),
                actions = {
                    AppIconButton(
                        AppIcon.Search,
                        stringResource(Res.string.clubs_search_action),
                        { state.eventSink(ClubsHomeEvent.Search) },
                    )
                    // Creating a club is rare, so it waits in the bar, in reach however many clubs the list holds (DESIGN.md "Create
                    // actions").
                    if (state.canCreate) {
                        AppIconButton(AppIcon.Add, stringResource(Res.string.clubs_create), { state.eventSink(ClubsHomeEvent.Create) })
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            AppTabs(
                state.viewLabels.map { it.string() }.toImmutableList(),
                selected = state.view.ordinal,
                onSelect = { state.eventSink(ClubsHomeEvent.ViewChosen(ClubsView.entries[it])) },
                modifier = Modifier.readableWidth(paddedRowsMaxWidth(), inset = 16.dp),
            )
            val below = PaddingValues(bottom = padding.calculateBottomPadding())
            when (state.view) {
                ClubsView.Yours -> Yours(state, below)
                ClubsView.Discover -> Discover(state, below)
            }
        }
    }
}

/** Your clubs, loaded (ui/content-loading): a spinner or why it failed until it has, then its rows. */
@Composable
private fun Yours(state: ClubsHomeState, padding: PaddingValues) {
    val retry = { state.eventSink(ClubsHomeEvent.Retry) }
    ContentStateLayout(state.content, UiError.Kind.LoadClubs, retry, contentPadding = padding) {
        val listState = rememberLazyListState()
        // On the web the site footer closes the page, so no gap under the list (ui/web-shell).
        val footer = showsWebFooter()
        ReadableList(listState, Modifier.fillMaxSize(), padding, minSidePadding = 0.dp, inset = 16.dp, max = paddedRowsMaxWidth()) {
            listPadding ->
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                contentPadding = listPadding + PaddingValues(bottom = if (footer) 0.dp else 16.dp),
            ) {
                item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadClubs, retry, Modifier.padding(horizontal = 16.dp)) }
                intro(state)
                if (state.inviteTitle != null) item(key = "invites") { InviteRow(state) }
                comingUp(state)
                yours(state)
                if (footer) webFooterItem(listState, 16.dp, listPadding)
            }
        }
    }
}

/** Coming up (add-club-events, design D4): the next events across the athlete's clubs, each row naming its club; nothing with none. */
private fun LazyListScope.comingUp(state: ClubsHomeState) {
    if (state.comingUp.isEmpty()) return
    item(key = "coming-up") {
        AppGroupHeader(
            ClubEventTexts.comingUp.string(),
            top = if (state.inviteTitle == null) opensTop(state) else PageRhythm.SectionGap,
        )
    }
    itemsIndexed(state.comingUp, key = { _, upcoming -> "coming-" + upcoming.event.uri.value }, contentType = { _, _ -> "event" }) {
        index,
        upcoming ->
        AppGroupRow(first = index == 0) {
            ClubEventCard(
                upcoming.event,
                onClick = { state.eventSink(ClubsHomeEvent.OpenEvent(upcoming.event.uri.value)) },
                club = upcoming.club,
            )
        }
    }
}

/** "Your clubs (n)" over its rows: the athlete's clubs with their role, then those asked to join, marked Pending. */
private fun LazyListScope.yours(state: ClubsHomeState) {
    val heading = state.yoursHeading ?: return
    item(key = "yours") {
        val clubs = state.clubs
        val requested = state.requested
        val open = { club: ClubViewBasic -> state.eventSink(ClubsHomeEvent.Open(club.did.value)) }
        // The first thing on the page unless an invite or something coming up leads it.
        val top = if (state.comingUp.isEmpty() && state.inviteTitle == null) opensTop(state) else PageRhythm.SectionGap
        ClubRowsCard(heading.string(), clubs.size + requested.size, top = top) { index ->
            if (index < clubs.size) {
                ClubRow(clubs[index], ClubRowKind.Member, onClick = { open(clubs[index]) })
            } else {
                val club = requested[index - clubs.size]
                ClubRow(club, ClubRowKind.Requested, onClick = { open(club) })
            }
        }
    }
}

/** Whether an intro opens the view ([intro]). */
private val ClubsHomeState.hasIntro: Boolean
    get() = needsSignIn || isNew

/** Over Your clubs' first group: right under the tabs, or a group after the intro. */
private fun opensTop(state: ClubsHomeState) = if (state.hasIntro) PageRhythm.GroupGap else PageRhythm.UnderTabs

/** The view's intro: signing in again for a session that predates clubs, else what clubs are for a new athlete (design D6, D7). */
private fun LazyListScope.intro(state: ClubsHomeState) {
    if (state.needsSignIn) {
        signInAgainItem(null, state.needsSignIn, UiError.Kind.ClubSignInAgain) { state.eventSink(ClubsHomeEvent.SignInAgain) }
    } else if (state.isNew) {
        item(key = "new") {
            AppNotice(
                stringResource(Res.string.clubs_title),
                stringResource(Res.string.clubs_empty),
                Modifier.fillMaxWidth().padding(start = 16.dp, top = PageRhythm.UnderTabs, end = 16.dp, bottom = 8.dp),
            )
        }
    }
}

/** Discover: club search, its notice leading it and its field focused when the bar's search asks. */
@Composable
private fun Discover(state: ClubsHomeState, padding: PaddingValues) {
    val frame =
        ClubDiscoverFrame(
            contentPadding = padding,
            focus = state.focusSearch,
            onFocused = { state.eventSink(ClubsHomeEvent.SearchFocused) },
            lead = { intro(state) },
            top = if (state.hasIntro) 8.dp else PageRhythm.UnderTabs,
        )
    CompositionLocalProvider(LocalClubDiscoverFrame provides frame) {
        SubCircuitContent(
            state.discover,
            modifier = Modifier.fillMaxSize(),
            outerEventSink = { event ->
                when (event) {
                    is ClubDiscoverOuterEvent.Open -> state.eventSink(ClubsHomeEvent.Open(event.club))
                }
            },
        )
    }
}

/**
 * The invites waiting, in the Inbox's quiet lilac (design D3): one invite's club avatar, name, and sports and member count, or several
 * clubs' first three avatars overlapped and their count, with one filled View. It and the whole row open the Inbox, where invites are
 * answered, and it reads as one element ("Invite from Sandy Trail Runners, View").
 */
@Composable
private fun InviteRow(state: ClubsHomeState) {
    val open = { state.eventSink(ClubsHomeEvent.OpenInvites) }
    val label = state.inviteLabel?.string().orEmpty()
    AppTintedRow(
        // The row has 8dp of its own.
        Modifier.padding(top = opensTop(state) - 8.dp),
        onClick = open,
        contentModifier =
            Modifier.clearAndSetSemantics {
                contentDescription = label
                onClick {
                    open()
                    true
                }
            },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InviteAvatars(state.inviteClubs)
        Column(Modifier.weight(1f)) {
            state.inviteTitle?.let {
                Text(
                    it.string(),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            state.inviteLine?.let {
                Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        AppButton(onClick = open) { Text(state.inviteView.string()) }
    }
}

/** One club's avatar, or up to three overlapped, each ringed in the tint's surface so the edges read. */
@Composable
private fun InviteAvatars(clubs: ImmutableList<ClubViewBasic>) {
    if (clubs.size == 1) {
        ClubAvatar(clubs.single(), CLUB_AVATAR)
        return
    }
    val size = 32.dp
    val step = 24.dp
    Box(Modifier.size(width = size + step * (clubs.size - 1), height = size)) {
        clubs.forEachIndexed { index, club ->
            ClubAvatar(
                club,
                size,
                Modifier.offset(x = step * index).border(2.dp, MaterialTheme.colorScheme.surface, clubAvatarShape(size)),
            )
        }
    }
}
