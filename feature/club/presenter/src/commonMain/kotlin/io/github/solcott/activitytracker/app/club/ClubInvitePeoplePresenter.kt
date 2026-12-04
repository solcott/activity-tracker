package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.rememberSearchPaging
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.SentClubInvite
import io.github.solcott.activitytracker.data.clubs.membersAmong
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.profile.AthleteSearchRepository
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.dataresult.dataOrNull
import io.github.solcott.dataresult.mapData
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet

/**
 * Invite people (clubs/club-invites): athletes matching the search, leaving out the club's members and those already invited from here,
 * each invited as the club into their inbox, and this account's sent invites, each revocable. Someone with no inbox yet is told to open
 * Clubs first; nothing is written for them.
 */
@CircuitInject(ClubInvitePeopleScreen::class, SessionScope::class)
@Composable
fun ClubInvitePeoplePresenter(
    screen: ClubInvitePeopleScreen,
    navigator: Navigator,
    clubs: ClubRepository,
    athletes: AthleteSearchRepository,
    signIn: ClubSignIn,
): ClubInvitePeopleState {
    val query = rememberTextFieldState()
    val message = rememberTextFieldState()
    var club by rememberRetained { mutableStateOf<Did?>(null) }
    var sent by rememberRetained { mutableStateOf(emptyList<SentClubInvite>()) }
    var canInvite by rememberRetained { mutableStateOf(true) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    val flights = rememberSingleFlight()
    val clubSignIn =
        rememberClubSignInFlow(
            club,
            signIn,
            flights,
            onSignedIn = {
                canInvite = true
                error = null
            },
            onError = { error = it },
        )

    // The club's DID (the screen may name a handle) and what this account sent.
    LaunchedEffect(screen.club) {
        val did = runSuspendCatching { clubs.club(screen.club).basic.did }.getOrNull() ?: Did(screen.club)
        club = did
        canInvite = clubs.canActAs(did)
        sent = clubs.sentInvites(did)
    }
    val text = query.text.toString().trim()
    val results =
        rememberSearchPaging(text, club, idOf = ProfileViewBasic::did, enabled = text.length >= MIN_QUERY) { cursor ->
            val page = athletes.searchPage(text, cursor)
            val actors = page.dataOrNull()?.items.orEmpty()
            // Which of them are already members, asked of the AppView for just these athletes, so a club of any size leaves its members
            // out. Without an answer none are left out: an invite to a member is refused when sent.
            val did = club
            val members =
                if (did == null || actors.isEmpty()) emptySet()
                else runSuspendCatching { clubs.membersAmong(did, actors.map { it.did }) }.getOrDefault(emptySet())
            val invited = sent.mapTo(HashSet()) { it.invitee.did }
            page.mapData { found ->
                found.copy(items = found.items.filter { it.did !in members && it.did !in invited && it.did != clubs.athlete })
            }
        }
    val found = results.state.items

    return ClubInvitePeopleState(
        query = query,
        message = message,
        results = results.state,
        sent = sent.toImmutableList(),
        busy = flights.runningAmong(found.map { it.did.value } + sent.map { it.invitee.did.value }).toImmutableSet(),
        canInvite = canInvite,
        signingIn = clubSignIn.signingIn,
        error = error,
    ) { event ->
        when (event) {
            ClubInvitePeopleEvent.Back -> navigator.pop()
            is ClubInvitePeopleEvent.Invite -> {
                val did = club ?: return@ClubInvitePeopleState
                val invitee = found.firstOrNull { it.did.value == event.did } ?: return@ClubInvitePeopleState
                error = null
                flights.launchAction(event.did, UiError.Kind.InviteToClub, { error = it }) {
                    val invite = clubs.invite(did, invitee, message.text.toString())
                    sent = listOf(invite) + sent.filterNot { it.invitee.did == invitee.did }
                    results.update { items -> items.filterNot { it.did == invitee.did } }
                }
            }
            is ClubInvitePeopleEvent.Revoke -> {
                val did = club ?: return@ClubInvitePeopleState
                val invite = sent.firstOrNull { it.invitee.did.value == event.did } ?: return@ClubInvitePeopleState
                error = null
                flights.launchAction(event.did, UiError.Kind.RevokeClubInvite, { error = it }) {
                    clubs.revokeInvite(did, invite)
                    sent = sent - invite
                }
            }
            ClubInvitePeopleEvent.LoadMore -> results.loadMore()
            ClubInvitePeopleEvent.Retry -> results.retry()
            ClubInvitePeopleEvent.SignInAsClub -> clubSignIn.start()
            ClubInvitePeopleEvent.DismissError -> error = null
        }
    }
}

private const val MIN_QUERY = 2
