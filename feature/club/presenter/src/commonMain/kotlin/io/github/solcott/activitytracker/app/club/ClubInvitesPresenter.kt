package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.mapContent
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.clubs.ClubInvite
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlinx.collections.immutable.toImmutableList

/**
 * The athlete's invites (clubs/club-invites): accepting joins and opens the club, declining hides the invite on this account. One answer
 * runs at a time; an answered invite leaves the list at once, and a failed one stays with the reason.
 */
@CircuitInject(ClubInvitesScreen::class, SessionScope::class)
@Composable
fun ClubInvitesPresenter(navigator: Navigator, clubs: ClubRepository, auth: AuthRepository): ClubInvitesState {
    val reload = rememberReload()
    val loaded = produceRetainedContentState<List<ClubInvite>?>(null, reload.key) { clubs.invitesOutcome() }
    var answered by rememberRetained { mutableStateOf(emptySet<String>()) }
    var answering by rememberRetained { mutableStateOf<String?>(null) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    val flights = rememberSingleFlight()
    val invites = loaded.data.orEmpty().filter { it.uri !in answered }

    fun answer(uri: String, accept: Boolean) {
        if (flights.isRunning(ANSWER) || accept && clubs.needsSignIn) return
        val invite = invites.firstOrNull { it.uri == uri } ?: return
        answering = uri
        error = null
        flights.launchAction(
            ANSWER,
            UiError.Kind.AnswerClubInvite,
            {
                error = it
                answering = null
            },
        ) {
            if (accept) clubs.acceptInvite(invite) else clubs.declineInvite(invite)
            answered = answered + uri
            answering = null
            if (accept) navigator.goTo(ClubScreen(invite.club.did.value))
        }
    }

    return ClubInvitesState(
        content = loaded.mapContent { ClubInvitesContent(invites.toImmutableList()) },
        answering = answering.takeIf { flights.isRunning(ANSWER) },
        error = error,
        needsSignIn = clubs.needsSignIn,
    ) { event ->
        when (event) {
            ClubInvitesEvent.Back -> navigator.pop()
            ClubInvitesEvent.Retry -> reload.retry()
            is ClubInvitesEvent.Open -> navigator.goTo(ClubScreen(event.club))
            is ClubInvitesEvent.Accept -> answer(event.uri, accept = true)
            is ClubInvitesEvent.Decline -> answer(event.uri, accept = false)
            ClubInvitesEvent.DismissError -> error = null
            ClubInvitesEvent.SignInAgain -> flights.launch(ClubInvitesEvent.SignInAgain) { auth.signInAgain() }
        }
    }
}

/** The one answer in flight. */
private object ANSWER
