package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.people.PeopleGroup
import io.github.solcott.activitytracker.app.people.PeopleSections
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.clubs.SentClubInvite
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.pagedStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

/**
 * Invite people to a club (clubs/club-invites), for its owners, admins and moderators (redesign-club-management D6): the people the athlete
 * follows, or athletes found by name or handle, under relationship sections, each with Invite becoming Invited, or why they can't be
 * invited in its place; and an optional message. Pending invites are revoked from Manage club. [club] is its DID or handle.
 */
@CircuitSerializable(SessionScope::class) data class ClubInvitePeopleScreen(val club: String) : Screen

/** What a person's row offers in place of its action (design D6). */
enum class ClubInviteAction {
    /** An outlined Invite. */
    Invite,

    /** Invited from here, pending. */
    Invited,

    /** Already a member. */
    Member,

    /** No club inbox yet: they need to open Clubs in the app first (clubs/club-invites). */
    NoInbox,
}

@Immutable
data class ClubInvitePeopleState(
    /** Who to look for. The search runs once typing pauses. */
    val query: TextFieldState,
    /** Sent with each invite; optional. */
    val message: TextFieldState,
    /** The people the athlete follows, or, once [query] has two characters, athletes matching it, a page at a time (ui/content-loading). */
    val results: PagedState<ProfileViewBasic, Unit> = pagedStateOf(),
    /** The invites this account sent as the club and hasn't revoked, newest first: their rows say Invited. */
    val sent: ImmutableList<SentClubInvite> = persistentListOf(),
    /** DIDs of [results] the AppView says are already members. */
    val members: ImmutableSet<String> = persistentSetOf(),
    /** DIDs who can't receive an invite yet: no inbox told to the AppView, or a host that refused one for it. */
    val noInbox: ImmutableSet<String> = persistentSetOf(),
    /** DIDs whose invite is on its way. */
    val busy: ImmutableSet<String> = persistentSetOf(),
    /** The club's name, for the title, once known. */
    val clubName: String? = null,
    /** The signed-in athlete, whose own row is never listed. */
    val viewer: String = "",
    /** Whether this account can write as the club here; without it the page says where it can. */
    val canInvite: Boolean = true,
    /** Whether a sign-in as the club is waiting on the browser. */
    val signingIn: Boolean = false,
    val error: UiError? = null,
    val eventSink: (ClubInvitePeopleEvent) -> Unit = {},
) : CircuitUiState {
    /** Whether the list is a search ([query] has two characters) rather than the people the athlete follows. */
    val searching: Boolean
        get() = query.text.trim().length >= MIN_QUERY

    /** What the list says with no one in it: no match for a search, or that the athlete follows no one yet. */
    val emptyText: AppText
        get() = AppText.named(if (searching) "club_invite_none" else "club_invite_no_follows")

    /**
     * The people in their relationship sections (DESIGN.md "Relationship sections"): a search's You follow then Others, the athlete's
     * follows' Mutual then You follow.
     */
    val sections: ImmutableList<PeopleGroup>
        get() = if (searching) PeopleSections.search(results.items, Did(viewer)) else PeopleSections.followList(results.items, Did(viewer))

    /** What [account]'s row offers (design D6): Invite, or Invited, Member or No inbox in its place. */
    fun action(account: ProfileViewBasic): ClubInviteAction {
        val did = account.did.value
        return when {
            did in members -> ClubInviteAction.Member
            sent.any { it.invitee.did.value == did } -> ClubInviteAction.Invited
            did in noInbox -> ClubInviteAction.NoInbox
            else -> ClubInviteAction.Invite
        }
    }

    /** Whether [did]'s invite is on its way, asked from Swift. */
    fun isBusy(did: String): Boolean = did in busy

    companion object {
        /** How many characters start a search; fewer list the athlete's follows. */
        const val MIN_QUERY = 2
    }
}

/** What Invite people says (dev/shared-display-text). */
object ClubInvitePeopleTexts {
    /** The bar names the club: "Invite to Lone Peak Riders", or "Invite people" until it's known (design D6). */
    fun title(clubName: String?): AppText =
        clubName?.let { AppText.named("club_invite_to", AppText.written(it)) } ?: AppText.named("club_invite_people")

    /** A row's action, or why it has none: Invite, Invited, Member, No inbox. */
    fun action(action: ClubInviteAction): AppText =
        AppText.named(
            when (action) {
                ClubInviteAction.Invite -> "club_invite_send"
                ClubInviteAction.Invited -> "club_invite_invited"
                ClubInviteAction.Member -> "club_member"
                ClubInviteAction.NoInbox -> "club_invite_no_inbox"
            },
        )
}

sealed interface ClubInvitePeopleEvent {
    data object Back : ClubInvitePeopleEvent

    data class Invite(val did: String) : ClubInvitePeopleEvent

    /** Asks for the next page of results. */
    data object LoadMore : ClubInvitePeopleEvent

    /** Repeats the search, or its page, that failed. */
    data object Retry : ClubInvitePeopleEvent

    /** Signs in as the club at its host, when this device holds no session as it. */
    data object SignInAsClub : ClubInvitePeopleEvent

    data object DismissError : ClubInvitePeopleEvent
}
