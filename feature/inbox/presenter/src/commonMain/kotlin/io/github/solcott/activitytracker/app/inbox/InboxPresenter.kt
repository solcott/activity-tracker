package io.github.solcott.activitytracker.app.inbox

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.club.ClubReviewScreen
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.invites.AcceptInviteScreen
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.mapContent
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.profile.rememberApprovesFollowers
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.clubs.ClubInvites
import io.github.solcott.activitytracker.data.clubs.ClubModerationRepository
import io.github.solcott.activitytracker.data.clubs.ClubReportsWaiting
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.invites.ActivityInvitesRepository
import io.github.solcott.activitytracker.data.invites.Incoming
import io.github.solcott.activitytracker.data.profile.FollowRequests
import io.github.solcott.activitytracker.data.profile.FollowRequestsRepository
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.atgrp.RequestJoin
import io.github.solcott.uistate.circuit.produceRetainedContentState
import io.github.solcott.dataresult.mapData
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.map
import kotlinx.collections.immutable.toImmutableSet

/** A request's answer, keyed by account. */
private data class RequestKey(val did: Did)

/** An invite's decline, keyed by invite. */
private data class InviteKey(val uri: AtUri)

/** A club invite's answer, keyed by invite. */
private data class ClubInviteKey(val uri: String)

/**
 * The Inbox (graph/people-inbox): the follow requests, the activity invites and the club invites, each loaded and retried on its own,
 * answered through the same writes their old pages used ([FollowRequestsRepository.approve] and `decline`,
 * [ActivityInvitesRepository.decline], [ClubRepository.acceptInvite] and `declineInvite`). Accepting a club invite opens the club.
 */
@CircuitInject(InboxScreen::class, SessionScope::class)
@Composable
@Suppress("CyclomaticComplexMethod") // One branch per Inbox event; each hands off to a repository or the navigator.
fun InboxPresenter(
    navigator: Navigator,
    answers: FollowRequestsRepository,
    invites: ActivityInvitesRepository,
    profiles: ProfileRepository,
    clubs: ClubRepository,
    moderation: ClubModerationRepository,
    auth: AuthRepository,
): InboxState {
    val requestsReload = rememberReload()
    val invitesReload = rememberReload()
    val clubInvitesReload = rememberReload()
    val clubReportsReload = rememberReload()
    // Retained, so coming back from a profile or an invite shows the Inbox at once; a retry reloads under it.
    val loadedRequests = produceRetainedContentState<FollowRequests?>(null, requestsReload.key) { answers.followRequestsOutcome() }
    val loadedInvites = produceRetainedContentState<Incoming?>(null, invitesReload.key) { invites.incomingOutcome() }
    val loadedClubInvites = produceRetainedContentState<ClubInvites?>(null, clubInvitesReload.key) { clubs.inboxOutcome() }
    val clubReports =
        produceRetainedContentState(persistentListOf<ClubReportsWaiting>(), clubReportsReload.key) {
            moderation.waitingOutcome().map { outcome -> outcome.mapData { it.toImmutableList() } }
        }
    val approves = rememberApprovesFollowers(profiles)
    // Answers given here, laid over every load for as long as the screen lives: the AppView lists a request as pending until it catches
    // up. The invites repository lays its own answers over each load.
    var approved by rememberRetained { mutableStateOf(emptySet<Did>()) }
    var declinedHere by rememberRetained { mutableStateOf(emptyList<ProfileViewBasic>()) }
    // Club invites answered here: accepted ones leave, declined ones move to Declined until the next load says so too.
    var clubAccepted by rememberRetained { mutableStateOf(emptySet<String>()) }
    var clubDeclined by rememberRetained { mutableStateOf(emptySet<String>()) }
    var error by remember { mutableStateOf<UiError?>(null) }
    val flights = rememberSingleFlight()

    val answered = approved + declinedHere.map { it.did }
    val requests = loadedRequests.data?.pending.orEmpty().filterNot { it.did in answered }.toImmutableList()
    val declinedRequests = (declinedHere + loadedRequests.data?.declined.orEmpty().filterNot { it.did in answered }).toImmutableList()
    val everyone = requests + declinedRequests
    val pendingInvites = loadedInvites.data?.pending.orEmpty().toImmutableList()
    val declinedInvites = loadedInvites.data?.declined.orEmpty().toImmutableList()
    val everyClubInvite = loadedClubInvites.data.let { it?.pending.orEmpty() + it?.declined.orEmpty() }.filterNot { it.uri in clubAccepted }
    val wasDeclined = loadedClubInvites.data?.declined.orEmpty().map { it.uri }.toSet() + clubDeclined
    val (declinedClubInvites, pendingClubInvites) = everyClubInvite.partition { it.uri in wasDeclined }

    return InboxState(
        requests = loadedRequests.mapContent { InboxRequests(requests, declinedRequests, truncated = it?.truncated == true) },
        invites = loadedInvites.mapContent { InboxInvites(pendingInvites, declinedInvites) },
        clubInvites =
            loadedClubInvites.mapContent { InboxClubInvites(pendingClubInvites.toImmutableList(), declinedClubInvites.toImmutableList()) },
        clubReports = clubReports,
        approvesFollowers = approves,
        // Without the decline scope every request and invite shows as pending; declining needs the athlete to sign in again.
        needsSignIn = loadedRequests.data?.needsSignIn == true || loadedInvites.data?.needsSignIn == true,
        answeringRequests = flights.runningAmong(everyone.map { RequestKey(it.did) }).map { it.did }.toImmutableSet(),
        unanswerable = everyone.map { it.did }.filterNot { answers.canAnswer(it) }.toImmutableSet(),
        answeringInvites =
            flights.runningAmong((pendingInvites + declinedInvites).map { InviteKey(it.uri) }).map { it.uri }.toImmutableSet(),
        clubNeedsSignIn = clubs.needsSignIn,
        answeringClubInvites = flights.runningAmong(everyClubInvite.map { ClubInviteKey(it.uri) }).map { it.uri }.toImmutableSet(),
        error = error,
        viewer = profiles.did,
    ) { event ->
        when (event) {
            InboxEvent.Back -> {
                navigator.pop()
            }

            is InboxEvent.Approve -> {
                val wasDeclined = declinedRequests.any { it.did == event.did }
                flights.launchAction(RequestKey(event.did), UiError.Kind.AnswerFollowRequest, { error = it }) {
                    answers.approve(event.did, declined = wasDeclined)
                    approved = approved + event.did
                    declinedHere = declinedHere.filterNot { declined -> declined.did == event.did }
                    error = null
                }
            }

            is InboxEvent.DeclineRequest -> {
                flights.launchAction(RequestKey(event.did), UiError.Kind.AnswerFollowRequest, { error = it }) {
                    answers.decline(event.did)
                    val account = requests.firstOrNull { request -> request.did == event.did }
                    if (account != null) {
                        approved = approved - event.did
                        declinedHere = listOf(account) + declinedHere.filterNot { declined -> declined.did == event.did }
                    }
                    error = null
                }
            }

            is InboxEvent.View -> {
                navigator.goTo(AcceptInviteScreen(event.invite.value))
            }

            is InboxEvent.DeclineInvite -> {
                flights.launchAction(InviteKey(event.invite), UiError.Kind.AnswerActivityInvite, { error = it }) {
                    // The repository lays the decline over the invites at once, so the card moves to Declined.
                    invites.decline(event.invite)
                    error = null
                }
            }

            is InboxEvent.AcceptClubInvite -> {
                val invite = everyClubInvite.firstOrNull { it.uri == event.uri }
                if (invite != null && !clubs.needsSignIn) {
                    flights.launchAction(ClubInviteKey(event.uri), UiError.Kind.AnswerClubInvite, { error = it }) {
                        // Admitted, or taken as a request, which the club's page shows as Requested: answered either way.
                        val status = clubs.acceptInvite(invite)
                        error = null
                        if (status == RequestJoin.Status.ADMITTED || status == RequestJoin.Status.PENDING) {
                            clubAccepted = clubAccepted + event.uri
                            navigator.goTo(ClubScreen(invite.club.did.value))
                        }
                    }
                }
            }

            is InboxEvent.DeclineClubInvite -> {
                val invite = everyClubInvite.firstOrNull { it.uri == event.uri }
                if (invite != null) {
                    flights.launchAction(ClubInviteKey(event.uri), UiError.Kind.AnswerClubInvite, { error = it }) {
                        clubs.declineInvite(invite)
                        clubDeclined = clubDeclined + event.uri
                        error = null
                    }
                }
            }

            is InboxEvent.OpenClub -> {
                navigator.goTo(ClubScreen(event.did.value))
            }

            InboxEvent.RetryClubInvites -> {
                clubInvitesReload.retry()
            }

            is InboxEvent.ReviewClub -> {
                navigator.goTo(ClubReviewScreen(event.did.value))
            }

            InboxEvent.RetryClubReports -> {
                clubReportsReload.retry()
            }

            is InboxEvent.OpenProfile -> {
                navigator.goTo(ProfileScreen(event.did.value))
            }

            InboxEvent.Retry -> {
                requestsReload.retry()
                invitesReload.retry()
                clubInvitesReload.retry()
                clubReportsReload.retry()
            }

            InboxEvent.RetryRequests -> {
                requestsReload.retry()
            }

            InboxEvent.RetryInvites -> {
                invitesReload.retry()
            }

            InboxEvent.SignInAgain -> {
                flights.launch(InboxEvent.SignInAgain) { auth.signInAgain() }
            }
        }
    }
}
