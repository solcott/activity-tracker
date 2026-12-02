package io.github.solcott.activitytracker.app.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.ContentShown
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.ClubRow
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.ErrorRetryRow
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppHighlight
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.signInAgainItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_retry
import io.github.solcott.activitytracker.data.clubs.ClubInvite
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.InviteView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import org.jetbrains.compose.resources.stringResource

/**
 * The Inbox (graph/people-inbox; DESIGN.md, Inbox and Decisions lead): a banner with how many wait, then Follow requests, Activity invites
 * and Club invites (clubs/club-invites) as decision cards, each section loading and failing on its own, and one Declined fold at the end.
 */
@CircuitInject(InboxScreen::class, SessionScope::class)
@Composable
fun InboxUi(state: InboxState, modifier: Modifier = Modifier) {
    var declinedOpen by rememberSaveable { mutableStateOf(false) }
    ListScreen(
        title = InboxTexts.title.string(),
        onBack = { state.eventSink(InboxEvent.Back) },
        modifier = modifier,
        subtitle = InboxTexts.subtitle.string(),
        edgeToEdge = true,
    ) {
        // The account's own sign-in comes first; clubs alone say why clubs need it ([InboxState.notice]).
        val clubsOnly = state.clubNeedsSignIn && !state.needsSignIn
        signInAgainItem(
            state.error,
            state.needsSignIn || state.clubNeedsSignIn,
            kind = if (clubsOnly) UiError.Kind.ClubSignInAgain else UiError.Kind.SignInAgain,
        ) {
            state.eventSink(InboxEvent.SignInAgain)
        }
        // Neither section answered yet, or both failed: said once for the page (ui/content-loading).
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
        if (state.showsRequests) {
            section(
                key = "requests",
                title = InboxTexts.requests,
                shown = state.requestsShown,
                refreshError = state.sectionRefreshError(state.requestsShown),
                onRetry = { state.eventSink(InboxEvent.RetryRequests) },
            ) {
                if (state.pendingRequests.isEmpty()) {
                    EmptyListText(InboxTexts.noRequests.string())
                } else {
                    state.pendingRequests.forEach { account -> RequestCard(state, account) }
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
                state.pendingInvites.forEach { invite -> InviteCard(state, invite) }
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
                state.pendingClubInvites.forEach { invite -> ClubInviteCard(state, invite) }
            }
        }
        if (state.showsDeclined) {
            item(key = "declined") { Declined(state, declinedOpen, onToggle = { declinedOpen = !declinedOpen }) }
        }
    }
}

/**
 * The count of what's waiting, leading the page (DESIGN.md, Decisions lead): the numeral at title size over a quiet lilac (a low-chroma
 * tint of the primary, so the cards' filled action stays the loudest violet), read aloud as one phrase.
 */
@Composable
private fun WaitingBanner(state: InboxState) {
    val spoken = InboxTexts.waiting(state.waiting).string()
    val number = InboxTexts.waitingNumber(state.waiting)?.string()
    Row(
        Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = BANNER_TINT), RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (number != null) {
            Text(
                number,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.alignByBaseline(),
            )
        }
        Text(
            InboxTexts.waitingLabel(state.waiting).string(),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.alignByBaseline(),
        )
    }
}

/** How strongly the waiting banner takes the primary colour. */
private const val BANNER_TINT = 0.12f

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
        account,
        onOpen = { state.eventSink(InboxEvent.OpenProfile(account.did)) },
        asks = InboxTexts.wantsToFollow.string(),
        badge = state.badge(account),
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
        invite.inviter,
        onOpen = { state.eventSink(InboxEvent.OpenProfile(invite.inviter.did)) },
        asks = InboxTexts.inviteTitle(invite).string(),
        badge = state.badge(invite.inviter),
        detail = InboxTexts.inviteSummary(invite, LocalUnitSystem.current).string(),
        enabled = state.canAnswer(invite),
        decline = { state.eventSink(InboxEvent.DeclineInvite(invite.uri)) }.takeIf { state.offersDecline },
        primary = InboxTexts.view,
        onPrimary = { state.eventSink(InboxEvent.View(invite.uri)) },
    )
}

/**
 * A club invite as a decision card: the club's row (opening its page), its message or that it invites the athlete, when it lapses, then
 * Decline outlined and Accept filled; Accept is left out while the session predates clubs, leaving Decline.
 */
@Composable
private fun ClubInviteCard(state: InboxState, invite: ClubInvite) {
    DecisionCard(
        lead = {
            ClubRow(
                invite.club,
                onClick = { state.eventSink(InboxEvent.OpenClub(invite.club.did)) },
                placement = HighlightPlacement.Fill,
                trailing = {},
            )
        },
        asks = InboxTexts.clubInviteAsks(invite).string(),
        detail = InboxTexts.clubInviteExpiry(invite, LocalTimeZone.current)?.string(),
        enabled = state.canAnswer(invite),
        decline = { state.eventSink(InboxEvent.DeclineClubInvite(invite.uri)) },
        primary = InboxTexts.accept.takeIf { state.offersClubAccept },
        onPrimary = { state.eventSink(InboxEvent.AcceptClubInvite(invite.uri)) },
    )
}

/** A person's decision card: [account]'s person row with its [badge], opening their profile ([onOpen]). */
@Composable
@Suppress("LongParameterList") // The card's person, what they ask, and its two actions.
private fun DecisionCard(
    account: ProfileViewBasic,
    onOpen: () -> Unit,
    asks: String,
    enabled: Boolean,
    decline: (() -> Unit)?,
    primary: AppText,
    onPrimary: () -> Unit,
    detail: String? = null,
    badge: AppText? = null,
) {
    DecisionCard(
        lead = { PersonRow(account, onClick = onOpen, badge = badge) },
        asks = asks,
        enabled = enabled,
        decline = decline,
        primary = primary,
        onPrimary = onPrimary,
        detail = detail,
    )
}

/**
 * The card every request and invite is drawn as (DESIGN.md, Inbox): who asks ([lead], a person's or a club's row), what they ask (and a
 * [detail] line), then Decline outlined (left out when [decline] is null: a session that can't decline) and [primary] filled (left out when
 * null), both held while [enabled] is false.
 */
@Composable
@Suppress("LongParameterList") // Who asks, what they ask, and the card's two actions.
private fun DecisionCard(
    lead: @Composable () -> Unit,
    asks: String,
    enabled: Boolean,
    decline: (() -> Unit)?,
    primary: AppText?,
    onPrimary: () -> Unit,
    detail: String? = null,
) {
    AppCard {
        Column(Modifier.padding(horizontal = AppHighlight.CardHorizontal).padding(bottom = 16.dp)) {
            lead()
            Text(asks, style = MaterialTheme.typography.bodyLarge)
            detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                decline?.let { AppSecondaryButton(onClick = it, enabled = enabled) { Text(InboxTexts.decline.string()) } }
                primary?.let { AppButton(onClick = onPrimary, enabled = enabled) { Text(it.string()) } }
            }
        }
    }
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
                state.declinedRequests.forEachIndexed { index, account ->
                    if (index > 0) AppStripDivider()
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

@Composable
private fun Note(text: AppText) {
    Text(text.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
