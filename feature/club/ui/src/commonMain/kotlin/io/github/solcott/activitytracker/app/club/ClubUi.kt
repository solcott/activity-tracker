package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.mentions.LinkedText
import io.github.solcott.activitytracker.app.ui.ClubAvatar
import io.github.solcott.activitytracker.app.ui.ClubBadges
import io.github.solcott.activitytracker.app.ui.ClubHeaderMosaic
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.DomainBadge
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.ListNote
import io.github.solcott.activitytracker.app.ui.LoadMoreAtEnd
import io.github.solcott.activitytracker.app.ui.PanesThenFooter
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.SignInAgainNoticeUi
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppConfirmDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppHighlight
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppRowGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripRows
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.LocalPageBleed
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.SelectableText
import io.github.solcott.activitytracker.app.ui.adaptive.SidePaneWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth
import io.github.solcott.activitytracker.app.ui.adaptive.showsWebFooter
import io.github.solcott.activitytracker.app.ui.clubAvatarShape
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.webFooterItem
import io.github.solcott.activitytracker.app.ui.withoutBottom
import io.github.solcott.activitytracker.composeApp.resources.Res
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
import io.github.solcott.activitytracker.composeApp.resources.club_request
import io.github.solcott.activitytracker.composeApp.resources.club_requested
import io.github.solcott.activitytracker.composeApp.resources.club_requested_note
import io.github.solcott.activitytracker.composeApp.resources.club_rules
import io.github.solcott.activitytracker.composeApp.resources.club_title
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubView
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * A club's page (clubs/club-page, clubs/club-feed, design D9): who it is and its one main action, then the Feed and About control and the
 * chosen tab. About holds About, Rules and Members as groups; Feed holds the members' activities the viewer may see. On Feed a narrow
 * window folds the header into one identity row so the feed starts high, and the control stays pinned under the bar as the list scrolls.
 * From 840dp the full header and the action stay in a 400dp side pane, and the control heads the content pane beside it.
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
                title = name ?: stringResource(Res.string.club_title),
                onBack = { state.eventSink(ClubEvent.Back) },
                titleShown = name == null || headerGone,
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
                        // On the web the site footer follows both columns, full width, once the page ends (ui/web-shell).
                        PanesThenFooter(persistentListOf(identityList, contentList)) { panes ->
                            // Under the web shell's heading and inside its row (ui/web-shell); elsewhere centred.
                            Row(
                                panes.readableWidth(SidePaneWidth + PANE_GAP + DETAILS_MAX_WIDTH, inset = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(PANE_GAP),
                            ) {
                                LazyColumn(
                                    Modifier.width(SidePaneWidth).fillMaxHeight(),
                                    state = identityList,
                                    contentPadding = padding + PAGE_PADDING,
                                ) {
                                    identity(state, club, retry, leave)
                                    visitorGoals(state)
                                    week(state, wide = true)
                                }
                                LazyColumn(
                                    Modifier.weight(1f, fill = false).widthIn(max = DETAILS_MAX_WIDTH).fillMaxHeight(),
                                    state = contentList,
                                    contentPadding = padding + PAGE_PADDING,
                                ) {
                                    tabs(state)
                                    tabContent(state)
                                }
                            }
                        }
                    } else {
                        // The feed's pictures run edge to edge on a phone, as in the feed (feed/feed-cards).
                        CompositionLocalProvider(LocalPageBleed provides if (width == WindowWidth.Compact) PageRhythm.Gutter else 0.dp) {
                            NarrowClubPage(state, club, identityList, padding + PAGE_PADDING, retry, leave)
                        }
                    }
                    LoadMoreAtEnd(if (wide) contentList else identityList, state.canLoadMoreHere) {
                        state.eventSink(
                            when (state.tab) {
                                ClubTab.Stats -> ClubEvent.LoadMoreBoard
                                ClubTab.Events -> ClubEvent.LoadMoreEvents
                                ClubTab.Discussions -> ClubEvent.LoadMoreThreads
                                ClubTab.Members -> ClubEvent.LoadMoreOrganizations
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
    state.statusSheet?.let { TrailStatusSheetUi(it) }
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

/** The page in one column under 840dp: the header (folded into one row on Feed for a member), then the tab's content. */
@Composable
private fun NarrowClubPage(
    state: ClubState,
    club: ClubView,
    list: LazyListState,
    listPadding: PaddingValues,
    retry: () -> Unit,
    leave: () -> Unit,
) {
    val footer = showsWebFooter()
    val direction = LocalLayoutDirection.current
    LazyColumn(
        Modifier.fillMaxSize(),
        state = list,
        // On the web the site footer closes the page, so no gap under it (ui/web-shell).
        contentPadding = if (footer) listPadding.withoutBottom(direction) else listPadding,
    ) {
        if (state.foldsHeader) memberIdentity(state, retry, leave) else identity(state, club, retry, leave)
        visitorGoals(state)
        week(state, wide = false)
        tabs(state)
        tabContent(state)
        if (footer) webFooterItem(list, 16.dp, listPadding)
    }
}

/** The header, the main action and what the page says of a club the AppView reads only in part. */
private fun LazyListScope.identity(state: ClubState, club: ClubView, retry: () -> Unit, leave: () -> Unit) =
    identityItems(state, retry, leave, showsAction = true) {
        Header(club, state)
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
internal fun LazyListScope.details(state: ClubState) {
    state.about?.let { about ->
        item(key = "about") {
            AppGroup(title = stringResource(Res.string.club_about), top = PageRhythm.GroupGap) {
                LinkedText(about, onOpen = { state.eventSink(ClubEvent.OpenMention(it)) })
            }
        }
    }
    if (state.rules.isNotEmpty()) {
        item(key = "rules") {
            AppRowGroup(state.rules, title = stringResource(Res.string.club_rules), top = groupTop(first = state.about == null)) {
                index,
                rule ->
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        ClubPageTexts.ruleHeading(index, rule.title).string(),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(rule.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    if (state.members.isNotEmpty()) {
        item(key = "members") {
            AppGroup(
                title = ClubPageTexts.membersHeading(state.memberCount).string(),
                top = groupTop(first = state.about == null && state.rules.isEmpty()),
            ) {
                AppStripRows(state.members) { _, member ->
                    PersonRow(
                        member.actor,
                        onClick = { state.eventSink(ClubEvent.OpenMember(member.actor.did.value)) },
                        badge = state.memberRole(member),
                    )
                }
                if (state.offersAllMembers) {
                    AppStripDivider()
                    // Its label starts where the page's text does.
                    AppTextButton(
                        onClick = { state.eventSink(ClubEvent.ShowAllMembers) },
                        Modifier.padding(vertical = 4.dp).offset(x = -AppHighlight.Horizontal),
                    ) {
                        Text(ClubPageTexts.allMembers(state.memberCount).string())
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
                    if (state.offersNewGoal) add(AppMenuItem(ClubPageTexts.newGoal.string()) { state.eventSink(ClubEvent.NewGoal) })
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
 * The full header (design D2): the cover and home-area mosaic, the 64px club avatar overlapping its lower edge (or alone without one), the
 * name in headline, a muted line with the sports, place and member count, and the visibility badge for a club that isn't public, an
 * approved steward's badge and its verified domain's. It sits on the page's ground, as the activity page's title block does.
 */
@Composable
private fun Header(club: ClubView, state: ClubState) {
    val mosaic = state.mosaic
    val line = ClubPageTexts.headerLine(state)
    val basic = club.basic
    val ground = MaterialTheme.colorScheme.background
    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (mosaic != null) {
            Box(Modifier.fillMaxWidth()) {
                ClubHeaderMosaic(mosaic, Modifier.padding(bottom = AVATAR_SIZE / 2))
                // Ringed in the page's colour, so the avatar reads apart from the mosaic it overlaps.
                ClubAvatar(
                    basic,
                    AVATAR_SIZE,
                    Modifier.align(Alignment.BottomStart).padding(start = 16.dp).border(AVATAR_RING, ground, clubAvatarShape(AVATAR_SIZE)),
                )
            }
        } else {
            ClubAvatar(basic, AVATAR_SIZE)
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SelectableText {
                Text(basic.displayName, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            }
            line?.let {
                Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // The visibility badge, an approved steward's "Steward of 14 trails" and its verified domain with its class
            // (clubs/trail-stewards, clubs/organization-accounts).
            ClubBadges(
                ClubTexts.visibility(basic)?.string(),
                state.stewardBadge?.string(),
                state.domain,
                organizationClass = state.organizationClass,
                marks = state.identityMarks,
                name = basic.displayName,
                onOpen = { did, isClub -> state.eventSink(ClubEvent.OpenOrganization(did, isClub)) },
            )
            // "Staff of Salt Lake County ✓ slco.gov" for a club linked to an organization account.
            state.staffOf?.let { staff ->
                val open = state.openStaffOf
                FlowRow(
                    Modifier.then(
                        if (open == null) Modifier else Modifier.clickable(role = Role.Button) { state.eventSink(open) },
                    ),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(staff.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    state.staffOfDomain?.let { DomainBadge(it, organizationClass = state.staffOfClass) }
                }
            }
        }
    }
}

/** Whether the header has scrolled up out of view, under the top bar: past it, or its bottom edge above the list's content start. */
private fun LazyListState.headerScrolledAway(): Boolean {
    val items = layoutInfo.visibleItemsInfo
    val header = items.firstOrNull { it.key == HEADER_KEY } ?: return items.isNotEmpty() && firstVisibleItemIndex > 0
    return header.offset + header.size <= 0
}

internal const val HEADER_KEY = "header"
private val AVATAR_SIZE = 64.dp
private val AVATAR_RING = 3.dp
private val DETAILS_MAX_WIDTH = 640.dp

/** The gap between the page's two panes. */
private val PANE_GAP = 8.dp
private val PAGE_PADDING = PaddingValues(vertical = 10.dp)

/** Above a named group: less for the [first] of a view, which follows the tabs. */
private fun groupTop(first: Boolean): Dp = if (first) PageRhythm.GroupGap else PageRhythm.SectionGap
