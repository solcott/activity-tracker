package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.clubs.SentClubInvite
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.pagedStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

/**
 * Invite people to a club (clubs/club-invites), for its owners, admins and moderators: athletes found by name or handle, each with Invite,
 * an optional message, and the invites sent from this account with Revoke. [club] is its DID or handle.
 */
@CircuitSerializable(SessionScope::class) data class ClubInvitePeopleScreen(val club: String) : Screen

@Immutable
data class ClubInvitePeopleState(
    /** Who to look for. The search runs once typing pauses. */
    val query: TextFieldState,
    /** Sent with each invite; optional. */
    val message: TextFieldState,
    /**
     * Athletes matching [query] a page at a time, leaving out members and those already invited from here (ui/content-loading). Nothing
     * loads until [query] has two characters.
     */
    val results: PagedState<ProfileViewBasic, Unit> = pagedStateOf(),
    /** The invites this account sent as the club and hasn't revoked, newest first. */
    val sent: ImmutableList<SentClubInvite> = persistentListOf(),
    /** DIDs whose invite or revoke is on its way. */
    val busy: ImmutableSet<String> = persistentSetOf(),
    /** Whether this account can write as the club here; without it the page says where it can. */
    val canInvite: Boolean = true,
    /** Whether a sign-in as the club is waiting on the browser. */
    val signingIn: Boolean = false,
    val error: UiError? = null,
    val eventSink: (ClubInvitePeopleEvent) -> Unit = {},
) : CircuitUiState {
    /** What the results say when a search finds no one to invite; null before a name is typed, when they say nothing. */
    val emptyText: AppText?
        get() = if (query.text.isNotBlank()) AppText.named("club_invite_none") else null

    /** Whether [did]'s invite or revoke is on its way, asked from Swift. */
    fun isBusy(did: String): Boolean = did in busy

    /** Whether [invite]'s revoke is on its way. Naming the type here also exports it to Swift, which reads [sent] erased. */
    fun isBusy(invite: SentClubInvite): Boolean = invite.invitee.did.value in busy

    /** The sent list's heading with its count ("2 invites sent"), or null with none. */
    val sentTitle: AppText?
        get() = sent.size.takeIf { it > 0 }?.let { AppText.count("club_invites_sent", it) }
}

sealed interface ClubInvitePeopleEvent {
    data object Back : ClubInvitePeopleEvent

    data class Invite(val did: String) : ClubInvitePeopleEvent

    data class Revoke(val did: String) : ClubInvitePeopleEvent

    /** Asks for the next page of results. */
    data object LoadMore : ClubInvitePeopleEvent

    /** Repeats the search, or its page, that failed. */
    data object Retry : ClubInvitePeopleEvent

    /** Signs in as the club at its host, when this device holds no session as it. */
    data object SignInAsClub : ClubInvitePeopleEvent

    data object DismissError : ClubInvitePeopleEvent
}
