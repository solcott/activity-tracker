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
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.SentClubInvite
import io.github.solcott.activitytracker.data.clubs.membersAmong
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.profile.AthleteSearchRepository
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.dataresult.dataOrNull
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.pageOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet

/**
 * Invite people (clubs/club-invites, redesign-club-management D6): the people the athlete follows, or athletes matching the search, each
 * invited as the club into their inbox. Members are marked as members, and those already invited from here as invited, so the list never
 * changes under the athlete; someone found to have no inbox yet is marked so in their row, and nothing is written for them.
 */
@CircuitInject(ClubInvitePeopleScreen::class, SessionScope::class)
@Composable
fun ClubInvitePeoplePresenter(
    screen: ClubInvitePeopleScreen,
    navigator: Navigator,
    clubs: ClubRepository,
    athletes: AthleteSearchRepository,
    profiles: ProfileRepository,
    signIn: ClubSignIn,
): ClubInvitePeopleState {
    val query = rememberTextFieldState()
    val message = rememberTextFieldState()
    var club by rememberRetained { mutableStateOf<Did?>(null) }
    var clubName by rememberRetained { mutableStateOf<String?>(null) }
    var members by rememberRetained { mutableStateOf(emptySet<String>()) }
    var noInbox by rememberRetained { mutableStateOf(emptySet<String>()) }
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
        val view = runSuspendCatching { clubs.club(screen.club) }.getOrNull()
        val did = view?.basic?.did ?: Did(screen.club)
        clubName = view?.basic?.displayName
        club = did
        canInvite = clubs.canActAs(did)
        sent = clubs.sentInvites(did)
    }
    val text = query.text.toString().trim()
    // Fewer than two characters list the people the athlete follows; more search everyone.
    val search = text.takeIf { it.length >= ClubInvitePeopleState.MIN_QUERY }.orEmpty()
    val results =
        rememberSearchPaging(search, club, idOf = ProfileViewBasic::did, enabled = true) { cursor ->
            val page =
                if (search.isEmpty()) profiles.followsPage(clubs.athlete.value, cursor).mapData { pageOf(it.items, it.next) }
                else athletes.searchPage(search, cursor)
            val actors = page.dataOrNull()?.items.orEmpty()
            // Which of them are already members, asked of the AppView for just these athletes, so a club of any size marks its members.
            // Without an answer none are marked: an invite to a member is refused when sent.
            val did = club
            if (did != null && actors.isNotEmpty()) {
                runSuspendCatching { clubs.membersAmong(did, actors.map { it.did }) }
                    .onSuccess { found ->
                        members = members + found.map { it.value }
                    }
                // Who can't receive an invite yet: those who never told the AppView they have an inbox (clubs/club-invites). Without an
                // answer none are marked, and an invite to someone with no inbox is refused when sent.
                clubs.inboxesAmong(did, actors.map { it.did })?.let { have ->
                    noInbox = noInbox + actors.filter { it.did !in have }.map { it.did.value }
                }
            }
            page.mapData { found -> found.copy(items = found.items.filter { it.did != clubs.athlete }) }
        }
    val found = results.state.items

    return ClubInvitePeopleState(
        query = query,
        message = message,
        results = results.state,
        sent = sent.toImmutableList(),
        members = members.toImmutableSet(),
        noInbox = noInbox.toImmutableSet(),
        busy = flights.runningAmong(found.map { it.did.value }).toImmutableSet(),
        clubName = clubName,
        viewer = clubs.athlete.value,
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
                // No inbox shows in the row, in the action's place; anything else fails above the list.
                val onError = { failure: UiError ->
                    if (failure.kind == UiError.Kind.ClubInboxMissing) noInbox = noInbox + event.did else error = failure
                }
                flights.launchAction(event.did, UiError.Kind.InviteToClub, onError) {
                    val invite = clubs.invite(did, invitee, message.text.toString())
                    sent = listOf(invite) + sent.filterNot { it.invitee.did == invitee.did }
                }
            }
            ClubInvitePeopleEvent.LoadMore -> results.loadMore()
            ClubInvitePeopleEvent.Retry -> results.retry()
            ClubInvitePeopleEvent.SignInAsClub -> clubSignIn.start()
            ClubInvitePeopleEvent.DismissError -> error = null
        }
    }
}
