@file:Suppress("TooManyFunctions") // The Inbox and one small function per section and card it draws.

package io.github.solcott.activitytracker.app.inbox

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.ContentShown
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.club.ClubRowKind
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.ClubRow
import io.github.solcott.activitytracker.app.ui.DecisionCard
import io.github.solcott.activitytracker.app.ui.ErrorRetryRow
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.ListRefresh
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.WaitingBanner
import io.github.solcott.activitytracker.app.ui.WaitingFigure
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripRows
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.signInAgainItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_retry
import io.github.solcott.activitytracker.data.clubs.ClubInvite
import io.github.solcott.activitytracker.data.clubs.ClubReportsWaiting
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.InviteView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * The Inbox (graph/people-inbox; DESIGN.md, Inbox and Decisions lead): a banner with how many wait and how many are new, then Follow
 * requests, Activity invites, Club invites (clubs/club-invites) and Club reports as decision cards and Your clubs (clubs/club-updates), a
 * long section folded, then one Declined fold, and last Latest (graph/inbox-updates, graph/inbox-reactions), each section loading and
 * failing on its own, Your clubs with Latest.
 */
@CircuitInject(InboxScreen::class, SessionScope::class)
@Composable
fun InboxUi(state: InboxState, modifier: Modifier = Modifier) {
    var declinedOpen by rememberSaveable { mutableStateOf(false) }
    ListScreen(
        title = InboxTexts.title.string(),
        onBack = { state.eventSink(InboxEvent.Back) },
        modifier = modifier,
        edgeToEdge = true,
        inset = 16.dp,
        canLoadMore = state.listsComments && state.comments.canLoadMore,
        onLoadMore = { state.eventSink(InboxEvent.LoadMoreComments) },
        refresh = ListRefresh(state.isRefreshing) { state.eventSink(InboxEvent.Retry) },
    ) {
        // The account's own sign-in comes first; clubs alone say why clubs need it ([InboxState.notice]).
        val accountNeedsSignIn = state.needsSignIn || state.commentsNeedSignIn
        val clubsOnly = state.clubNeedsSignIn && !accountNeedsSignIn
        signInAgainItem(
            state.error,
            accountNeedsSignIn || state.clubNeedsSignIn,
            kind = if (clubsOnly) UiError.Kind.ClubSignInAgain else UiError.Kind.SignInAgain,
        ) {
            state.eventSink(InboxEvent.SignInAgain)
        }
        // No section answered yet, or all failed: said once for the page (ui/content-loading).
        state.pageShown?.let { page ->
            item(key = "page") { SectionStatus(page, onRetry = { state.eventSink(InboxEvent.Retry) }) }
            return@ListScreen
        }
        state.pageRefreshError?.let { error ->
            item(key = "refresh") {
                ErrorRetryRow(
                    error,
                    onRetry = { state.eventSink(InboxEvent.Retry) },
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag(TestTags.REFRESH_ERROR),
                )
            }
        }
        item(key = "waiting") { WaitingBanner(state) }
        kinds(state)
        if (state.showsYourClubs) yourClubs(state)
        if (state.showsDeclined) {
            item(key = "declined") { Declined(state, declinedOpen, onToggle = { declinedOpen = !declinedOpen }) }
        }
        if (state.listsComments) comments(state)
    }
}

/** Each kind's section, in the Inbox's order, while it shows: Follow requests, Activity invites, then Club invites. */
private fun LazyListScope.kinds(state: InboxState) {
    if (state.showsRequests) {
        section(
            key = "requests",
            title = InboxTexts.requests,
            shown = state.requestsShown,
            refreshError = state.sectionRefreshError(state.requestsShown),
            onRetry = { state.eventSink(InboxEvent.RetryRequests) },
        ) {
            if (state.pendingRequests.isEmpty()) {
                NothingHere(InboxTexts.noRequests)
            } else {
                FoldedCards(state.pendingRequests.size) { RequestCard(state, state.pendingRequests[it]) }
            }
            if (state.requests.data.truncated) Note(InboxTexts.truncated)
        }
    }
    if (state.showsInvites) {
        section(
            key = "invites",
            title = InboxTexts.invites,
            shown = state.invitesShown,
            refreshError = state.sectionRefreshError(state.invitesShown),
            onRetry = { state.eventSink(InboxEvent.RetryInvites) },
        ) {
            FoldedCards(state.pendingInvites.size) { InviteCard(state, state.pendingInvites[it]) }
        }
    }
    if (state.showsClubInvites) {
        section(
            key = "clubInvites",
            title = InboxTexts.clubInvitesTitle,
            shown = state.clubInvitesShown,
            refreshError = state.sectionRefreshError(state.clubInvitesShown),
            onRetry = { state.eventSink(InboxEvent.RetryClubInvites) },
        ) {
            FoldedCards(state.pendingClubInvites.size) { ClubInviteCard(state, state.pendingClubInvites[it]) }
        }
    }
    if (state.showsClubReports) {
        section(
            key = "clubReports",
            title = InboxTexts.clubReportsTitle,
            shown = state.clubReportsShown,
            refreshError = state.sectionRefreshError(state.clubReportsShown),
            onRetry = { state.eventSink(InboxEvent.RetryClubReports) },
        ) {
            FoldedCards(state.waitingClubReports.size) { ClubReportsCard(state, state.waitingClubReports[it]) }
        }
    }
}

/** How many wait and how many are new, leading the page (DESIGN.md, Decisions lead), read aloud as one phrase. */
@Composable
private fun WaitingBanner(state: InboxState) {
    val lead = state.lead
    WaitingBanner(lead.figures.map { WaitingFigure(it.number?.string(), it.label.string()) }.toImmutableList(), lead.spoken.string())
}

/** A section's cards, the first few until the athlete asks for all of them, so the comments under them stay within reach. */
@Composable
private fun FoldedCards(count: Int, card: @Composable (Int) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    repeat(InboxFold.shown(count, open)) { card(it) }
    ShowAll(count, open) { open = true }
}

/** Shows all [count] of a folded section, while it isn't [open]. */
@Composable
internal fun ShowAll(count: Int, open: Boolean, onShow: () -> Unit) {
    if (!InboxFold.offersAll(count, open)) return
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        AppTextButton(onClick = onShow) { Text(InboxTexts.showAll(count).string()) }
    }
}

/** What was said to the athlete, last on the page: one card of rows split by hairlines, a page at a time, or that nothing has been yet. */
private fun LazyListScope.comments(state: InboxState) {
    val retry = { state.eventSink(InboxEvent.RetryComments) }
    item(key = "comments-heading") {
        AppSectionHeader(InboxTexts.comments.string(), Modifier.padding(horizontal = 16.dp).padding(top = 16.dp))
    }
    state.commentsRefreshError?.let { error ->
        item(key = "comments-refresh") {
            ErrorRetryRow(error, retry, Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag(TestTags.REFRESH_ERROR))
        }
    }
    if (state.comments.items.isNotEmpty()) {
        item(key = "comments", contentType = "comments") {
            AppStripCard(state.comments.items, Modifier.padding(horizontal = 16.dp)) { _, item -> InboxCommentRow(state, item) }
        }
    }
    pagedFooter(
        state.comments,
        UiError.Kind.LoadInboxComments,
        retry,
        empty = { NothingHere(InboxTexts.noComments, Modifier.padding(horizontal = 16.dp)) },
    )
}

/**
 * One kind's section: its heading over [content] once loaded, progress before, or its own failure with Try again ([onRetry]), so one
 * section failing leaves the other listed (ui/content-loading).
 */
@Suppress("LongParameterList") // The section's key and heading, its load and refresh failure, its retry and its cards.
private fun LazyListScope.section(
    key: String,
    title: AppText,
    shown: ContentShown,
    refreshError: UiError?,
    onRetry: () -> Unit,
    content: @Composable () -> Unit,
) {
    item(key = key) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 16.dp)) {
            AppSectionHeader(title.string())
            when (shown) {
                is ContentShown.Content -> {
                    refreshError?.let { ErrorRetryRow(it, onRetry, Modifier.padding(bottom = 8.dp).testTag(TestTags.REFRESH_ERROR)) }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
                }
                else -> SectionStatus(shown, onRetry)
            }
        }
    }
}

/** Progress before an answer, or the failure with Try again ([onRetry]); nothing for loaded content. */
@Composable
private fun SectionStatus(shown: ContentShown, onRetry: () -> Unit) {
    when (shown) {
        ContentShown.Progress ->
            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                AppProgressIndicator(Modifier.testTag(TestTags.LOADING), small = true)
            }
        is ContentShown.Failure ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                ErrorText(shown.error, Modifier.weight(1f).testTag(TestTags.LOAD_ERROR))
                AppTextButton(onClick = onRetry, Modifier.testTag(TestTags.RETRY)) { Text(stringResource(Res.string.action_retry)) }
            }
        is ContentShown.Content -> Unit
    }
}

/** A follow request as a decision card: the requester's row, what they ask, Decline outlined and Approve the card's one filled action. */
@Composable
private fun RequestCard(state: InboxState, account: ProfileViewBasic) {
    DecisionCard(
        lead = { PersonRow(account, onClick = { state.eventSink(InboxEvent.OpenProfile(account.did)) }, badge = state.badge(account)) },
        asks = InboxTexts.wantsToFollow.string(),
        enabled = state.canAnswer(account),
        decline = { state.eventSink(InboxEvent.DeclineRequest(account.did)) }.takeIf { state.offersDecline },
        primary = InboxTexts.approve,
        onPrimary = { state.eventSink(InboxEvent.Approve(account.did)) },
    )
}

/** An activity invite as a decision card: the inviter's row, the activity's title, distance and time, Decline and View. */
@Composable
private fun InviteCard(state: InboxState, invite: InviteView) {
    DecisionCard(
        lead = {
            PersonRow(
                invite.inviter,
                onClick = { state.eventSink(InboxEvent.OpenProfile(invite.inviter.did)) },
                badge = state.badge(invite.inviter),
            )
        },
        asks = InboxTexts.inviteTitle(invite).string(),
        detail = InboxTexts.inviteSummary(invite, LocalUnitSystem.current).string(),
        enabled = state.canAnswer(invite),
        decline = { state.eventSink(InboxEvent.DeclineInvite(invite.uri)) }.takeIf { state.offersDecline },
        primary = InboxTexts.view,
        onPrimary = { state.eventSink(InboxEvent.View(invite.uri)) },
    )
}

/**
 * A club invite as a decision card: the club's row (opening its page), that it invites the athlete, its message, when it lapses, then
 * Decline outlined and Accept filled; Accept is left out while the session predates clubs, leaving Decline.
 */
@Composable
private fun ClubInviteCard(state: InboxState, invite: ClubInvite) {
    DecisionCard(
        lead = {
            ClubRow(
                invite.club,
                ClubRowKind.Invite,
                onClick = { state.eventSink(InboxEvent.OpenClub(invite.club.did)) },
                placement = HighlightPlacement.Fill,
            )
        },
        asks = InboxTexts.clubInviteAsks.string(),
        message = InboxTexts.clubInviteMessage(invite)?.string(),
        detail = InboxTexts.clubInviteExpiry(invite, LocalTimeZone.current)?.string(),
        enabled = state.canAnswer(invite),
        decline = { state.eventSink(InboxEvent.DeclineClubInvite(invite.uri)) },
        primary = InboxTexts.accept.takeIf { state.offersClubAccept },
        onPrimary = { state.eventSink(InboxEvent.AcceptClubInvite(invite.uri)) },
    )
}

/** A club the athlete moderates with open reports (clubs/club-moderation): its row, how many wait, and Review, its one action. */
@Composable
private fun ClubReportsCard(state: InboxState, waiting: ClubReportsWaiting) {
    val open = { state.eventSink(InboxEvent.ReviewClub(waiting.club)) }
    DecisionCard(
        lead = {
            val club = waiting.view
            if (club != null) {
                ClubRow(
                    club,
                    ClubRowKind.Member,
                    onClick = { state.eventSink(InboxEvent.OpenClub(club.did)) },
                    placement = HighlightPlacement.Fill,
                )
            } else {
                Text(
                    InboxTexts.clubName(waiting).string(),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        },
        asks = InboxTexts.clubReports(waiting).string(),
        enabled = true,
        decline = null,
        primary = InboxTexts.review,
        onPrimary = open,
    )
}

/** [DecisionCard] with the Inbox's Decline and [primary]. */
@Composable
@Suppress("LongParameterList") // Who asks, what they ask, and the card's two actions.
internal fun DecisionCard(
    lead: @Composable () -> Unit,
    asks: String,
    enabled: Boolean,
    decline: (() -> Unit)?,
    primary: AppText?,
    onPrimary: () -> Unit,
    detail: String? = null,
    message: String? = null,
) {
    DecisionCard(
        lead = lead,
        asks = asks,
        enabled = enabled,
        declineLabel = InboxTexts.decline.string(),
        onDecline = decline,
        primary = primary?.string(),
        onPrimary = onPrimary,
        detail = detail,
        message = message,
    )
}

/**
 * Both kinds' declined ones, folded at the end with how many it holds (graph/people-inbox, The Inbox's Declined section): open, each kind
 * under its note, a declined request with Approve and a declined invite with View.
 */
@Composable
private fun Declined(state: InboxState, open: Boolean, onToggle: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 16.dp, bottom = 16.dp)) {
        AppStripCard {
            AppSummaryStrip(
                title = InboxTexts.declined(state.declinedCount).string(),
                // The first kind's note is the fold's summary; the second's heads its own rows.
                summary =
                    when {
                        state.declinedRequests.isNotEmpty() -> InboxTexts.declinedRequestsNote
                        state.declinedInvites.isNotEmpty() -> InboxTexts.declinedInvitesNote
                        else -> InboxTexts.declinedClubInvitesNote
                    }.string(),
                isOpen = open,
                onToggle = onToggle,
            ) {
                AppStripRows(state.declinedRequests) { _, account ->
                    PersonRow(account, onClick = { state.eventSink(InboxEvent.OpenProfile(account.did)) }) {
                        AppSecondaryButton(
                            onClick = { state.eventSink(InboxEvent.Approve(account.did)) },
                            enabled = state.canAnswer(account),
                        ) {
                            Text(InboxTexts.approve.string())
                        }
                    }
                }
                if (state.declinedInvites.isNotEmpty()) {
                    if (state.declinedRequests.isNotEmpty()) {
                        AppStripDivider()
                        Note(InboxTexts.declinedInvitesNote)
                    }
                    state.declinedInvites.forEach { invite ->
                        PersonRow(
                            invite.inviter,
                            onClick = { state.eventSink(InboxEvent.OpenProfile(invite.inviter.did)) },
                            activity = InboxTexts.inviteTitle(invite),
                        ) {
                            AppSecondaryButton(onClick = { state.eventSink(InboxEvent.View(invite.uri)) }) {
                                Text(InboxTexts.view.string())
                            }
                        }
                    }
                }
                if (state.declinedClubInvites.isNotEmpty()) {
                    if (state.declinedRequests.isNotEmpty() || state.declinedInvites.isNotEmpty()) {
                        AppStripDivider()
                        Note(InboxTexts.declinedClubInvitesNote)
                    }
                    state.declinedClubInvites.forEach { invite ->
                        ClubRow(
                            invite.club,
                            ClubRowKind.Invite,
                            onClick = { state.eventSink(InboxEvent.OpenClub(invite.club.did)) },
                            placement = HighlightPlacement.Fill,
                        ) {
                            if (state.offersClubAccept) {
                                AppSecondaryButton(
                                    onClick = { state.eventSink(InboxEvent.AcceptClubInvite(invite.uri)) },
                                    enabled = state.canAnswer(invite),
                                ) {
                                    Text(InboxTexts.accept.string())
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** That a section holds nothing: one quiet line in line with the cards' text, so what comes after it stays near. */
@Composable
private fun NothingHere(text: AppText, modifier: Modifier = Modifier) {
    Text(
        text.string(),
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Note(text: AppText) {
    Text(text.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
