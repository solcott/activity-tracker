package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexAlignItems
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.ActivityListCard
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.ClubHeaderMosaic
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.ListNote
import io.github.solcott.activitytracker.app.ui.LoadMoreAtEnd
import io.github.solcott.activitytracker.app.ui.MarkBadge
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppAlertDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppDialogAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSegmentedControl
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.SidePaneWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.action_sign_in_again
import io.github.solcott.activitytracker.composeApp.resources.club_about
import io.github.solcott.activitytracker.composeApp.resources.club_accept_invite
import io.github.solcott.activitytracker.composeApp.resources.club_cancel_request
import io.github.solcott.activitytracker.composeApp.resources.club_invite_decline
import io.github.solcott.activitytracker.composeApp.resources.club_invite_only_note
import io.github.solcott.activitytracker.composeApp.resources.club_invite_people
import io.github.solcott.activitytracker.composeApp.resources.club_join
import io.github.solcott.activitytracker.composeApp.resources.club_leave
import io.github.solcott.activitytracker.composeApp.resources.club_leave_body
import io.github.solcott.activitytracker.composeApp.resources.club_leave_title
import io.github.solcott.activitytracker.composeApp.resources.club_manage
import io.github.solcott.activitytracker.composeApp.resources.club_member
import io.github.solcott.activitytracker.composeApp.resources.club_members_title
import io.github.solcott.activitytracker.composeApp.resources.club_request
import io.github.solcott.activitytracker.composeApp.resources.club_requested
import io.github.solcott.activitytracker.composeApp.resources.club_requested_note
import io.github.solcott.activitytracker.composeApp.resources.club_rules
import io.github.solcott.activitytracker.composeApp.resources.club_title
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubMemberView
import io.github.solcott.activitytracker.lexicon.app.ClubView
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * A club's page (clubs/club-page, clubs/club-feed, design D9): who it is and its one main action, then the Feed and About control and the
 * chosen tab. About holds About, Rules and Members as cards 12dp apart; Feed holds the members' activities the viewer may see. On Feed a
 * narrow window folds the header into one identity row so the feed starts high, and the control stays pinned under the bar as the list
 * scrolls. From 840dp the full header and the action stay in a 400dp side pane, and the control heads the content pane beside it.
 */
@CircuitInject(ClubScreen::class, SessionScope::class)
@Composable
fun ClubUi(state: ClubState, modifier: Modifier = Modifier) {
    val retry = { state.eventSink(ClubEvent.Retry) }
    var confirmingLeave by rememberSaveable { mutableStateOf(false) }
    // The list that holds the header: the whole page, or the side pane from 840dp.
    val identityList = rememberLazyListState()
    // The list that holds the tab's content: the whole page again, or the content pane from 840dp.
    val contentList = rememberLazyListState()
    val headerGone by remember(identityList) { derivedStateOf { identityList.headerScrolledAway() } }
    AppScaffold(
        topBar = {
            // The name is the header's; the bar takes it only once the header has scrolled away.
            val name = state.view?.basic?.displayName
            AppTopBar(
                title =
                    when {
                        name == null -> stringResource(Res.string.club_title)
                        headerGone -> name
                        else -> ""
                    },
                onBack = { state.eventSink(ClubEvent.Back) },
            )
        },
        modifier = modifier,
    ) { padding ->
        ContentStateLayout(state.content, UiError.Kind.LoadClub, retry, contentPadding = padding) { club ->
            if (club != null) {
                WithWindowWidth(Modifier.fillMaxSize()) { width ->
                    val leave = { confirmingLeave = true }
                    val wide = width == WindowWidth.Expanded
                    if (wide) {
                        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                            LazyColumn(
                                Modifier.width(SidePaneWidth).fillMaxHeight(),
                                state = identityList,
                                contentPadding = padding + PAGE_PADDING,
                            ) {
                                identity(state, club, retry, leave)
                            }
                            LazyColumn(
                                Modifier.weight(1f, fill = false).widthIn(max = DETAILS_MAX_WIDTH).fillMaxHeight(),
                                state = contentList,
                                contentPadding = padding + PAGE_PADDING,
                            ) {
                                tabs(state)
                                tabContent(state, club)
                            }
                        }
                    } else {
                        LazyColumn(Modifier.fillMaxSize(), state = identityList, contentPadding = padding + PAGE_PADDING) {
                            if (state.tab == ClubTab.Feed) compactIdentity(state, retry, leave) else identity(state, club, retry, leave)
                            tabs(state)
                            tabContent(state, club)
                        }
                    }
                    LoadMoreAtEnd(if (wide) contentList else identityList, state.tab == ClubTab.Feed && state.feed.canLoadMore) {
                        state.eventSink(ClubEvent.LoadMoreFeed)
                    }
                }
            }
        }
    }
    val name = state.view?.basic?.displayName
    if (confirmingLeave && name != null) {
        AppAlertDialog(
            title = stringResource(Res.string.club_leave_title, name),
            message = stringResource(Res.string.club_leave_body),
            actions =
                persistentListOf(
                    AppDialogAction(stringResource(Res.string.club_leave), destructive = true) {
                        confirmingLeave = false
                        state.eventSink(ClubEvent.Leave)
                    },
                ),
            cancelLabel = stringResource(Res.string.action_cancel),
            onDismiss = { confirmingLeave = false },
        )
    }
}

/**
 * The header folded for Feed in a narrow window: the avatar, the name, and the place with the member count on one row, with the Member menu
 * at its end; any other action stays full width under it, since joining is the one thing a non-member does here.
 */
private fun LazyListScope.compactIdentity(state: ClubState, retry: () -> Unit, leave: () -> Unit) {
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
private fun LazyListScope.tabs(state: ClubState) {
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

private fun LazyListScope.tabContent(state: ClubState, club: ClubView) {
    when (state.tab) {
        ClubTab.Feed -> feed(state)
        ClubTab.About -> details(state, club)
    }
}

/** The members' activities the viewer may see, with the timeline's card, paged as every list is. */
private fun LazyListScope.feed(state: ClubState) {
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

/** The header, the main action and what the page says of a club the AppView reads only in part. */
private fun LazyListScope.identity(state: ClubState, club: ClubView, retry: () -> Unit, leave: () -> Unit) {
    item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadClub, retry, Modifier.padding(horizontal = 16.dp)) }
    item(key = HEADER_KEY) { Header(club, state.mosaic, state.membersText, state.members, state.viewerRole) }
    item(key = "action") { MainAction(state, leave) }
    state.error?.let { error -> item(key = "error") { ErrorText(error, Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) } }
    state.accessNote?.let { note -> item(key = "access") { ListNote(note.string()) } }
}

/** About, Rules and the first members. */
private fun LazyListScope.details(state: ClubState, club: ClubView) {
    club.description
        ?.takeIf { it.isNotBlank() }
        ?.let { about ->
            item(key = "about") {
                Section(stringResource(Res.string.club_about)) { Text(about, style = MaterialTheme.typography.bodyMedium) }
            }
        }
    if (state.rules.isNotEmpty()) {
        item(key = "rules") {
            Section(stringResource(Res.string.club_rules)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    state.rules.forEachIndexed { index, rule ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${index + 1}. ${rule.title}", style = MaterialTheme.typography.titleSmall)
                            Text(rule.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
    if (state.members.isNotEmpty()) {
        item(key = "members") {
            Section(stringResource(Res.string.club_members_title), padded = false) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    state.members.forEach { member ->
                        PersonRow(
                            member.actor,
                            onClick = { state.eventSink(ClubEvent.OpenMember(member.actor.did.value)) },
                            badge = state.memberRole(member),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The one way in, or out, by membership (design D9): Join or Request to join as the primary; Requested with Cancel; a muted note for an
 * invite-only club; Accept invite and Decline; or, for a member, a quiet Member menu holding Leave.
 */
@Composable
private fun MainAction(state: ClubState, leave: () -> Unit) {
    val send = state.eventSink
    val enabled = !state.acting
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        when (state.action) {
            ClubAction.Join ->
                AppButton(onClick = { send(ClubEvent.Join) }, Modifier.fillMaxWidth(), enabled = enabled) {
                    Text(stringResource(Res.string.club_join))
                }
            ClubAction.Request ->
                AppButton(onClick = { send(ClubEvent.Join) }, Modifier.fillMaxWidth(), enabled = enabled) {
                    Text(stringResource(Res.string.club_request))
                }
            ClubAction.Requested -> {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(Res.string.club_requested), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    AppSecondaryButton(onClick = { send(ClubEvent.CancelRequest) }, enabled = enabled) {
                        Text(stringResource(Res.string.club_cancel_request))
                    }
                }
                Muted(stringResource(Res.string.club_requested_note))
            }
            ClubAction.InviteOnly -> Muted(stringResource(Res.string.club_invite_only_note))
            ClubAction.Invited ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppButton(onClick = { send(ClubEvent.AcceptInvite) }, Modifier.weight(1f), enabled = enabled) {
                        Text(stringResource(Res.string.club_accept_invite))
                    }
                    AppTextButton(onClick = { send(ClubEvent.DeclineInvite) }, enabled = enabled) {
                        Text(stringResource(Res.string.club_invite_decline))
                    }
                }
            ClubAction.Member -> MemberMenu(state, enabled, leave)
            ClubAction.SignInAgain ->
                state.signInNotice?.let { notice ->
                    ErrorText(notice.error)
                    AppSecondaryButton(onClick = { send(ClubEvent.SignInAgain) }, enabled = enabled) {
                        Text(stringResource(Res.string.action_sign_in_again))
                    }
                }
            null -> {}
        }
    }
}

/** The quiet "Member ▾" menu a member's page leads with: Invite people and Manage club for managers, Show my activities here, Leave. */
@Composable
private fun MemberMenu(state: ClubState, enabled: Boolean, leave: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        AppSecondaryButton(onClick = { open = true }, enabled = enabled) {
            Text(stringResource(Res.string.club_member))
            PlatformIcon(AppIcon.ChevronDown, null, Modifier.padding(start = 4.dp))
        }
        AppMenu(
            expanded = open,
            onDismiss = { open = false },
            items = buildList {
                    if (state.canInvite) {
                        add(AppMenuItem(stringResource(Res.string.club_invite_people)) { state.eventSink(ClubEvent.InvitePeople) })
                    }
                    if (state.canManage) add(AppMenuItem(stringResource(Res.string.club_manage)) { state.eventSink(ClubEvent.Manage) })
                    state.shownHere?.let { shown ->
                        add(AppMenuItem(ClubPageTexts.showMineHere.string(), checked = shown) { state.eventSink(ClubEvent.SetShownHere(!shown)) })
                    }
                    add(AppMenuItem(stringResource(Res.string.club_leave), destructive = true, onClick = leave))
                }
                    .toImmutableList(),
        )
    }
}

@Composable
private fun Muted(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * The club's header: its cover and home-area mosaic, then a card with the avatar beside the name, sports and place, member count with up to
 * five members' faces, how to join and, for a non-public club, its visibility. Without a mosaic, the card alone.
 */
@Composable
private fun Header(club: ClubView, mosaic: ClubMosaic?, members: AppText?, faces: ImmutableList<ClubMemberView>, role: AppText?) {
    val basic = club.basic
    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        mosaic?.let { ClubHeaderMosaic(it) }
        AppCard {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Avatar(basic.avatar, basic.displayName, AVATAR_SIZE)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(basic.displayName, style = MaterialTheme.typography.headlineSmall)
                    ClubTexts.summary(basic)?.let {
                        Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    members?.let { MemberCount(it.string(), faces) }
                    FlexBox(
                        config = {
                            wrap(FlexWrap.Wrap)
                            gap(6.dp)
                        },
                    ) {
                        role?.let { MarkBadge(it.string()) }
                        MarkBadge(ClubTexts.joinPolicy(basic).string())
                        ClubTexts.visibility(basic)?.let { MarkBadge(it.string()) }
                    }
                }
            }
        }
    }
}

/** The member count with the first [faces], up to five, overlapping beside it. The faces are decorative: the count says it. */
@Composable
private fun MemberCount(count: String, faces: ImmutableList<ClubMemberView>) {
    FlexBox(
        config = {
            wrap(FlexWrap.Wrap)
            alignItems(FlexAlignItems.Center)
            columnGap(8.dp)
            rowGap(4.dp)
        },
    ) {
        if (faces.isNotEmpty()) {
            Row(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(-FACE_TUCK)) {
                faces.take(MAX_FACES).forEach { member ->
                    Avatar(
                        member.actor.avatar,
                        member.actor.shownName,
                        FACE_SIZE,
                        // Ringed in the card's colour, so each face reads apart from the one it overlaps.
                        Modifier.border(2.dp, MaterialTheme.colorScheme.surfaceContainerLow, CircleShape),
                    )
                }
            }
        }
        Text(count, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Whether the header has scrolled up out of view, under the top bar: past it, or its bottom edge above the list's content start. */
private fun LazyListState.headerScrolledAway(): Boolean {
    val items = layoutInfo.visibleItemsInfo
    val header = items.firstOrNull { it.key == HEADER_KEY } ?: return items.isNotEmpty() && firstVisibleItemIndex > 0
    return header.offset + header.size <= 0
}

private const val HEADER_KEY = "header"
private const val TABS_KEY = "tabs"
private const val MAX_FACES = 5
private val FACE_SIZE = 28.dp
private val FACE_TUCK = 6.dp
private val AVATAR_SIZE = 64.dp
private val COMPACT_AVATAR_SIZE = 40.dp
private val DETAILS_MAX_WIDTH = 640.dp
private val PAGE_PADDING = PaddingValues(vertical = 10.dp)

/** A titled card: the heading 8dp above it, as DESIGN.md's card pages lay groups out. A card of rows lets its rows span it. */
@Composable
private fun Section(title: String, padded: Boolean = true, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        AppSectionHeader(title)
        AppCard { Column(if (padded) Modifier.padding(16.dp) else Modifier) { content() } }
    }
}
