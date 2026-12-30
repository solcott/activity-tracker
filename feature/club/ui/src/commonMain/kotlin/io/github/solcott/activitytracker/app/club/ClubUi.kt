package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.RouteEnds
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.mentions.LinkedText
import io.github.solcott.activitytracker.app.ui.ActivityMap
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.HeaderOverColumns
import io.github.solcott.activitytracker.app.ui.ListNote
import io.github.solcott.activitytracker.app.ui.LoadMoreAtEnd
import io.github.solcott.activitytracker.app.ui.PageHeadline
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.SignInAgainNoticeUi
import io.github.solcott.activitytracker.app.ui.TitlePlace
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppConfirmDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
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
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.OverPhoto
import io.github.solcott.activitytracker.app.ui.adaptive.PageHeader
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableList
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableMaxWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WebChromeMaxWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.contentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.flushStart
import io.github.solcott.activitytracker.app.ui.adaptive.outdent
import io.github.solcott.activitytracker.app.ui.adaptive.readableSpan
import io.github.solcott.activitytracker.app.ui.adaptive.rememberHeadlineGone
import io.github.solcott.activitytracker.app.ui.adaptive.showsWebFooter
import io.github.solcott.activitytracker.app.ui.adaptive.webChromeMargin
import io.github.solcott.activitytracker.app.ui.rememberPanesScroll
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.webFooterItem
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
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * A club's page (clubs/club-page, clubs/club-feed): the club's header on its own colour ([ClubHeader]), what a member's week or a visitor's
 * goals hold, then the view row, pinned under the bar as the page scrolls, and the chosen view. From 840dp the header runs across two
 * columns: the view row and its view, and a trailing one with the week or the goals. The Member menu is in the bar, and beside the name on
 * the web, whose pages have no bar.
 */
@CircuitInject(ClubScreen::class, SessionScope::class)
@Composable
fun ClubUi(state: ClubState, modifier: Modifier = Modifier) {
    val retry = { state.eventSink(ClubEvent.Retry) }
    var confirmingLeave by rememberSaveable { mutableStateOf(false) }
    val leave = { confirmingLeave = true }
    val headline = remember { PageHeadline() }
    val look = rememberClubLook(state)
    AppScaffold(
        topBar = {
            // The name is the header's; the bar takes it only once the header's own has scrolled away.
            val name = state.view?.basic?.displayName
            AppTopBar(
                title = name ?: stringResource(Res.string.club_title),
                onBack = { state.eventSink(ClubEvent.Back) },
                titleShown = name == null || headline.gone,
                header = headline.header,
                ground = look.ground,
                actions = {
                    if (name != null && state.action == ClubAction.Member) {
                        MemberMenu(state, leave, Modifier.padding(end = 8.dp), overPhoto = headline.header == PageHeader.UnderPhoto)
                    }
                },
            )
        },
        modifier = modifier,
    ) { padding ->
        ContentStateLayout(state.content, UiError.Kind.LoadClub, retry, contentPadding = padding) { club ->
            if (club != null) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val width = WindowWidth.of(maxWidth, maxHeight)
                    val short = maxHeight < WindowWidth.EXPANDED_MIN_HEIGHT
                    if (width == WindowWidth.Expanded && state.hasTrailingColumn) {
                        WideClubPage(state, club.basic, look, padding, headline, retry, leave)
                    } else {
                        ClubColumn(state, club.basic, look, padding, headline, maxWidth, short, retry, leave)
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

/** The page in one readable column: under 840dp, and in a wider window with nothing for a trailing one. */
@Suppress("LongParameterList") // The club, how it looks, the window, the bar it tells and what it does.
@Composable
private fun ClubColumn(
    state: ClubState,
    club: ClubViewBasic,
    look: ClubLook,
    contentPadding: PaddingValues,
    headline: PageHeadline,
    window: Dp,
    short: Boolean,
    retry: () -> Unit,
    leave: () -> Unit,
) {
    val list = rememberLazyListState()
    val footer = showsWebFooter()
    val onWeb = LocalWebChrome.current != null
    val beside = window >= WindowWidth.MEDIUM_MIN
    val coveredTop = contentPadding.calculateTopPadding()
    // A phone's cover runs from the window's top, under the bar.
    val cover = state.cover.takeIf { !beside }
    val title = remember { TitlePlace() }
    val covered = with(LocalDensity.current) { coveredTop.roundToPx() }
    val gone = rememberHeadlineGone(list, 0, title.bottom, covered)
    val headerGone = rememberHeadlineGone(list, 0, title.foot, covered)
    val coverGone = rememberHeadlineGone(list, 0, with(LocalDensity.current) { (CLUB_COVER_HEIGHT - coveredTop).roundToPx() }, covered)
    val underPhoto = remember(cover != null, coverGone) { computedStateOf { cover != null && !coverGone.value } }
    SideEffect { headline.follow(gone, headerGone, underPhoto) }
    val gutter = PageRhythm.Gutter
    // On the web the words stand on the heading's margins, which the items' own gutters are part of.
    val side = if (onWeb) webChromeMargin(compact = !beside) - gutter else 0.dp
    ReadableList(list, Modifier.fillMaxSize(), contentPadding, minSidePadding = side, inset = gutter) { listPadding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            // On the web the site footer closes the page, so no gap under it (ui/web-shell).
            contentPadding = listPadding + PaddingValues(bottom = if (footer) 0.dp else PAGE_FOOT),
        ) {
            item(key = HEADER_KEY) {
                val direction = LocalLayoutDirection.current
                val start = listPadding.calculateStartPadding(direction)
                val end = listPadding.calculateEndPadding(direction)
                // Under the web's bar the photo ends on the content width, past the readable column.
                val page = readableSpan(window, contentAlignment(), WebChromeMaxWidth, inset = gutter)
                val trailing = if (onWeb && window >= WindowWidth.EXPANDED_MIN) window - page.start - page.width else end
                Box(title.item) {
                    ClubHeader(
                        state,
                        club,
                        look,
                        HeaderEdges(start + gutter, trailing + gutter, beside, coveredTop, short),
                        leave,
                        Modifier.outdent(start, end).then(title.header),
                        onTitleLayout = title::placed,
                    )
                }
            }
            item(key = "notes") { ClubNotes(state, retry) }
            visitorGoals(state)
            week(state, wide = false)
            tabs(state)
            tabContent(state)
            if (footer) webFooterItem(list, 16.dp, listPadding)
        }
    }
    LoadMoreHere(state, list)
}

/**
 * From 840dp: the header across the page, then the view row and its view beside a trailing column holding the club's week or a visitor's
 * goals. The header scrolls away with the page and the columns then scroll on their own ([HeaderOverColumns]).
 */
@Composable
private fun WideClubPage(
    state: ClubState,
    club: ClubViewBasic,
    look: ClubLook,
    contentPadding: PaddingValues,
    headline: PageHeadline,
    retry: () -> Unit,
    leave: () -> Unit,
) {
    val content = rememberLazyListState()
    val aside = rememberLazyListState()
    val page = rememberPanesScroll()
    val title = remember { TitlePlace() }
    val gone = remember(page) { computedStateOf { title.bottom?.let { page.state.value >= it } ?: false } }
    val headerGone = remember(page) { computedStateOf { page.pastHead } }
    SideEffect { headline.follow(gone, headerGone) }
    val gutter = PageRhythm.Gutter
    HeaderOverColumns(
        leadList = content,
        trailingList = aside,
        contentPadding,
        page,
        head = { start, end ->
            Column(title.item) {
                val edges = HeaderEdges(start, end, beside = true, coveredTop = contentPadding.calculateTopPadding(), short = false)
                ClubHeader(state, club, look, edges, leave, title.header, onTitleLayout = title::placed)
                ClubNotes(state, retry, Modifier.padding(start = start - gutter, end = end - gutter))
            }
        },
        // Both columns' items keep their own gutters.
        lead = { padding ->
            LazyColumn(Modifier.fillMaxSize(), state = content, contentPadding = PaddingValues(bottom = padding.calculateBottomPadding())) {
                tabs(state)
                tabContent(state)
            }
        },
        trailing = { padding ->
            LazyColumn(Modifier.fillMaxSize(), state = aside, contentPadding = PaddingValues(bottom = padding.calculateBottomPadding())) {
                visitorGoals(state)
                week(state, wide = true)
            }
        },
        leadMax = ReadableMaxWidth + gutter * 2,
    )
    LoadMoreHere(state, content)
}

/** Loads the shown view's next page once [list] nears its end. */
@Composable
private fun LoadMoreHere(state: ClubState, list: LazyListState) {
    LoadMoreAtEnd(list, state.canLoadMoreHere) {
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

/**
 * What stands right under the header, on the page's own ground: the page reloading or why it couldn't, why an action failed, and what the
 * page says of a club the AppView reads only in part.
 */
@Composable
private fun ClubNotes(state: ClubState, retry: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        RefreshStatus(state.content, UiError.Kind.LoadClub, retry, Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp))
        state.error?.let { ErrorText(it, Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp)) }
        state.accessNote?.let { ListNote(it.string()) }
    }
}

/** About, Rules, the home area and the first members. */
internal fun LazyListScope.details(state: ClubState) {
    state.about?.let { about ->
        item(key = "about") {
            AppGroup(title = stringResource(Res.string.club_about), top = groupTop(state, first = true)) {
                LinkedText(about, onOpen = { state.eventSink(ClubEvent.OpenMention(it)) })
            }
        }
    }
    if (state.rules.isNotEmpty()) {
        item(key = "rules") {
            AppRowGroup(state.rules, title = stringResource(Res.string.club_rules), top = groupTop(state, first = state.about == null)) {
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
    homeArea(state)
    if (state.members.isNotEmpty()) {
        item(key = "members") {
            AppGroup(
                title = ClubPageTexts.membersHeading(state.memberCount).string(),
                top = groupTop(state, first = state.about == null && state.rules.isEmpty() && state.homeAreaLine == null),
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
                        Modifier.padding(vertical = 4.dp).flushStart(),
                    ) {
                        Text(ClubPageTexts.allMembers(state.memberCount).string())
                    }
                }
            }
        }
    }
}

/** The club's home area on a map in the page's own colours, read as its place's name. */
private fun LazyListScope.homeArea(state: ClubState) {
    val area = state.homeAreaLine ?: return
    item(key = "homeArea") {
        AppGroup(
            title = ClubPageTexts.homeAreaHeading.string(),
            top = groupTop(state, first = state.about == null && state.rules.isEmpty()),
        ) {
            val place = state.view?.basic?.homeLocation?.name ?: ClubPageTexts.homeAreaHeading.string()
            ActivityMap(
                area,
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clearAndSetSemantics {
                    contentDescription = place
                    role = Role.Image
                },
                height = HOME_AREA_HEIGHT,
                ends = RouteEnds.HIDDEN,
                area = true,
            )
        }
    }
}

/**
 * The one way in by membership, in the header: Join or Request to join as the primary; Requested with Cancel; a muted note for an
 * invite-only club; or Accept invite and Decline. A member's is the bar's [MemberMenu].
 */
@Composable
internal fun MainAction(state: ClubState, modifier: Modifier = Modifier) {
    val send = state.eventSink
    val enabled = !state.acting
    Column(modifier.widthIn(max = ACTION_MAX).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
            ClubAction.SignInAgain -> state.signInNotice?.let { notice -> SignInAgainNoticeUi(notice, { send(ClubEvent.SignInAgain) }) }
            ClubAction.Member,
            null -> {}
        }
    }
}

/**
 * The quiet "Member ▾" menu a member's page keeps in its bar: Invite people and Manage club for managers, Show my activities here, Leave.
 * [overPhoto] sets it on a dark backing, clear of the cover under the bar.
 */
@Composable
internal fun MemberMenu(state: ClubState, leave: () -> Unit, modifier: Modifier = Modifier, overPhoto: Boolean = false) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        AppSecondaryButton(
            onClick = { open = true },
            enabled = !state.acting,
            container = if (overPhoto) OverPhoto else Color.Unspecified,
        ) {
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

internal const val HEADER_KEY = "header"

/** A joining action's widest, so a button in a wide header isn't a bar. */
private val ACTION_MAX = 420.dp
private val HOME_AREA_HEIGHT = 200.dp

/** Under the last row. */
private val PAGE_FOOT = 10.dp

/** Above a named group: less for the [first] of a view, which follows the tabs. */
private fun groupTop(state: ClubState, first: Boolean): Dp =
    when {
        !first -> PageRhythm.SectionGap
        // A viewer with one view has no tabs, so it follows the header as any group does.
        state.tabs.isEmpty() -> PageRhythm.GroupGap
        else -> PageRhythm.UnderTabs
    }
