package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.SignInAgainNotice
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.data.clubs.ClubInvite
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.uistate.ContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** The athlete's pending club invites (clubs/club-invites), each accepted or declined in place. */
@CircuitSerializable(SessionScope::class) data object ClubInvitesScreen : Screen

@Immutable data class ClubInvitesContent(val invites: ImmutableList<ClubInvite> = persistentListOf())

@Immutable
data class ClubInvitesState(
    /** The pending invites, loaded (ui/content-loading); an answered one leaves the list. */
    val content: ContentState<ClubInvitesContent> = ContentState(ClubInvitesContent()),
    /** The invite being accepted or declined, by URI; its buttons wait while it is. */
    val answering: String? = null,
    /** Why the last answer failed; the invite stays listed. */
    val error: UiError? = null,
    /** Whether the session predates clubs (spaces/client-protocol): Accept is hidden and the list offers to sign in again. */
    val needsSignIn: Boolean = false,
    val eventSink: (ClubInvitesEvent) -> Unit = {},
) : CircuitUiState {
    /** The list's notice: why the last answer failed, or that the session must sign in again; null for neither. */
    val notice: SignInAgainNotice?
        get() = SignInAgainNotice.of(error, needsSignIn, UiError.Kind.ClubSignInAgain)

    /** Whether each invite offers Accept: not in a session that must sign in again first. */
    val canAccept: Boolean
        get() = !needsSignIn

    /** The invites, typed for Swift. */
    val invites: ImmutableList<ClubInvite>
        get() = content.data.invites
}

sealed interface ClubInvitesEvent {
    data object Back : ClubInvitesEvent

    data object Retry : ClubInvitesEvent

    /** Opens the inviting club's page, to read it before answering. */
    data class Open(val club: String) : ClubInvitesEvent

    /** Joins with the invite, then opens the club. */
    data class Accept(val uri: String) : ClubInvitesEvent

    data class Decline(val uri: String) : ClubInvitesEvent

    data object DismissError : ClubInvitesEvent

    data object SignInAgain : ClubInvitesEvent
}

/** What an invite says (dev/shared-display-text). */
object ClubInvitesTexts {
    /** "Expires 9 Dec", in [zone]; null for an invite that doesn't lapse. */
    fun expiry(invite: ClubInvite, zone: TimeZone): AppText? =
        invite.expiresAt?.let { AppText.named("club_invite_expires", DateText.of(it.toLocalDateTime(zone).date)) }

    /** The club's message, or null for none. */
    fun message(invite: ClubInvite): AppText? = invite.message?.takeIf { it.isNotBlank() }?.let(AppText::written)
}
