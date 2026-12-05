package io.github.solcott.activitytracker.app.club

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.ClubHeaderMosaic
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.ListNote
import io.github.solcott.activitytracker.app.ui.LoadMoreAtEnd
import io.github.solcott.activitytracker.app.ui.MarkBadge
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.SignInAgainNoticeUi
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppConfirmDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.SidePaneWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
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
                            if (state.tab != ClubTab.About) compactIdentity(state, retry, leave) else identity(state, club, retry, leave)
                            tabs(state)
                            tabContent(state, club)
                        }
                    }
                    LoadMoreAtEnd(if (wide) contentList else identityList, state.canLoadMoreHere) {
                        state.eventSink(
                            when (state.tab) {
                                ClubTab.Stats -> ClubEvent.LoadMoreBoard
                                ClubTab.Events -> ClubEvent.LoadMoreEvents
                                ClubTab.Discussions -> ClubEvent.LoadMoreThreads
                                else -> ClubEvent.LoadMoreFeed
                            },
                        )
                    }
                }
            }
        }
    }
    state.compose?.let { ClubThreadSheet(it) }
    if (state.rulesOpen) RulesSheet(state)
    ClubEventSeriesSheet(state)
    val name = state.view?.basic?.displayName
    if (confirmingLeave && name != null) {
        AppConfirmDialog(
            title = stringResource(Res.string.club_leave_title, name),
            message = stringResource(Res.string.club_leave_body),
            confirmLabel = stringResource(Res.string.club_leave),
            destructive = true,
            onConfirm = {
                confirmingLeave = false
                state.eventSink(ClubEvent.Leave)
            },
            onDismiss = { confirmingLeave = false },
        )
    }
    if (state.askingListing) {
        AppConfirmDialog(
            title = ClubPageTexts.listingAskTitle.string(),
            message = ClubPageTexts.listingAskBody(state).string(),
            confirmLabel = ClubPageTexts.listingAskShow.string(),
            destructive = false,
            onConfirm = { state.eventSink(ClubEvent.AnswerListing(show = true)) },
            onDismiss = { state.eventSink(ClubEvent.AnswerListing(show = false)) },
            cancelLabel = ClubPageTexts.listingAskNotNow.string(),
        )
    }
}

/** The header, the main action and what the page says of a club the AppView reads only in part. */
private fun LazyListScope.identity(state: ClubState, club: ClubView, retry: () -> Unit, leave: () -> Unit) =
    identityItems(state, retry, leave, showsAction = true) {
        Header(club, state.mosaic, state.membersText, state.members, state.viewerRole)
    }

/**
 * What every club header has around it: the refresh status, the [header], the main action when [showsAction], why an action failed, and
 * what the page says of a club the AppView reads only in part.
 */
internal fun LazyListScope.identityItems(
    state: ClubState,
    retry: () -> Unit,
    leave: () -> Unit,
    showsAction: Boolean,
    header: @Composable () -> Unit,
) {
    item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadClub, retry, Modifier.padding(horizontal = 16.dp)) }
    item(key = HEADER_KEY) { header() }
    if (showsAction) item(key = "action") { MainAction(state, leave) }
    state.error?.let { error -> item(key = "error") { ErrorText(error, Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) } }
    state.accessNote?.let { note -> item(key = "access") { ListNote(note.string()) } }
}

/** About, Rules and the first members. */
internal fun LazyListScope.details(state: ClubState, club: ClubView) {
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
                            Text(ClubPageTexts.ruleHeading(index, rule.title).string(), style = MaterialTheme.typography.titleSmall)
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
internal fun MainAction(state: ClubState, leave: () -> Unit) {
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
            ClubAction.Banned -> Muted(ClubModerationTexts.banned.string())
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
            ClubAction.SignInAgain -> state.signInNotice?.let { notice -> SignInAgainNoticeUi(notice, { send(ClubEvent.SignInAgain) }) }
            null -> {}
        }
    }
}

/** The quiet "Member ▾" menu a member's page leads with: Invite people and Manage club for managers, Show my activities here, Leave. */
@Composable
internal fun MemberMenu(state: ClubState, enabled: Boolean, leave: () -> Unit) {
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
                        add(
                            AppMenuItem(ClubPageTexts.showMineHere.string(), checked = shown) {
                                state.eventSink(ClubEvent.SetShownHere(!shown))
                            },
                        )
                    }
                    state.listedHere?.let { listed ->
                        add(
                            AppMenuItem(ClubStatsTexts.listMeHere.string(), checked = listed) {
                                state.eventSink(ClubEvent.SetListedHere(!listed))
                            },
                        )
                    }
                    state.shownToNonMembers?.let { shown ->
                        add(
                            AppMenuItem(ClubPageTexts.showMeToNonMembers.string(), checked = shown) {
                                state.eventSink(ClubEvent.SetShownToNonMembers(!shown))
                            },
                        )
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

internal const val HEADER_KEY = "header"
private const val MAX_FACES = 5
private val FACE_SIZE = 28.dp
private val FACE_TUCK = 6.dp
private val AVATAR_SIZE = 64.dp
private val DETAILS_MAX_WIDTH = 640.dp
private val PAGE_PADDING = PaddingValues(vertical = 10.dp)

/** A titled card: the heading 8dp above it, as DESIGN.md's card pages lay groups out. A card of rows lets its rows span it. */
@Composable
private fun Section(title: String, padded: Boolean = true, content: @Composable () -> Unit) {
    ClubSection(title) { AppCard { Column(if (padded) Modifier.padding(16.dp) else Modifier) { content() } } }
}

/** The club's rules to agree to before joining (clubs/club-moderation), numbered, then Agree and join (or request). */
@Composable
private fun RulesSheet(state: ClubState) {
    val close = { state.eventSink(ClubEvent.CloseRules) }
    AppBottomSheet(onDismiss = close, sheetState = rememberAppSheetState()) {
        Column(
            Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                ClubModerationTexts.rulesTitle.string(),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                ClubModerationTexts.rulesIntro(state.view?.basic?.displayName.orEmpty()).string(),
                style = MaterialTheme.typography.bodyLarge,
            )
            state.rules.forEachIndexed { index, rule ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        ClubModerationTexts.numberedRule(index + 1, rule.title).string(),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    rule.text
                        .takeIf { it.isNotBlank() }
                        ?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                AppTextButton(onClick = close) { Text(stringResource(Res.string.action_cancel)) }
                AppButton(onClick = { state.eventSink(ClubEvent.AgreeAndJoin) }, enabled = !state.acting) {
                    Text(state.rulesAgree.string())
                }
            }
        }
    }
}
