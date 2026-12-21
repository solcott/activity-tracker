package io.github.solcott.activitytracker.app.login

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import dev.zacsweers.metro.AppScope
import io.github.solcott.activitytracker.data.auth.AuthStatus
import io.github.solcott.activitytracker.textfield.TextFieldState

@CircuitSerializable(AppScope::class) data object LoginScreen : Screen

@Immutable
data class LoginState(
    val handle: TextFieldState,
    val status: AuthStatus,
    /** Set when the last session ended because it expired, rather than the athlete signing out. */
    val expired: Expiry? = null,
    /** Set when the athlete chose Sign in again on the Account page: the handle is filled in and the screen says why. */
    val signingInAgain: Boolean = false,
    /**
     * The handle of the account that just left Activity Tracker (auth/leaving): the screen says so, and its atproto account is unchanged.
     */
    val leftHandle: String? = null,
    /** The Create an account sheet, while it's open (auth/create-account). */
    val createAccount: CreateAccountState? = null,
    /** The kind of page a shared link waiting for sign-in opens, or null (auth/oauth-session). */
    val shared: SharedPage? = null,
    /** What the viewer tried on the shared page under this one, when they came from it (feed/signed-out-pages). */
    val reason: SignInReason? = null,
    /** The accounts the handle field suggests (auth/handle-typeahead). */
    val suggestions: HandleSuggestions = HandleSuggestions(),
    /** The typed handle was checked and has no account: "No account found for that handle" shows under the field. */
    val handleMissing: Boolean = false,
    val eventSink: (LoginEvent) -> Unit,
) : CircuitUiState {
    val busy: Boolean
        get() = status is AuthStatus.Starting || status is AuthStatus.Completing

    /** The one notice in the promises' place, or null for the promises (auth/oauth-session, auth/leaving). */
    val notice: LoginNotice?
        get() = LoginNotice.of(this)

    /** Create an account is offered: not while sign-in runs or waits for the browser (auth/create-account). */
    val offersCreateAccount: Boolean
        get() = !busy && status !is AuthStatus.WaitingForBrowser

    /** Whether Sign in is offered with the handle field as it is. */
    val canSubmit: Boolean
        get() = canSubmit(handle.text.toString())

    /**
     * Whether Sign in is offered with [typed] in the field: for a UI that holds the text as typed, ahead of [handle]. A handle of only
     * spaces is no handle.
     */
    fun canSubmit(typed: String): Boolean = typed.isNotBlank()
}

/**
 * Why the athlete is on the login screen, shown as one notice in the promises' place: the most specific wins, having left first, then a
 * chosen Sign in again, then an expiry, then a shared link waiting for sign-in (auth/oauth-session, auth/leaving).
 */
@Immutable
sealed interface LoginNotice {
    data class Left(val handle: String) : LoginNotice

    data object SignInAgain : LoginNotice

    data class Expired(val recording: Boolean) : LoginNotice

    /** Someone shared a [page] whose link waits for sign-in; [reason] is what they tried on it signed out, when they did. */
    data class Shared(val page: SharedPage, val reason: SignInReason? = null) : LoginNotice

    companion object {
        fun of(state: LoginState): LoginNotice? =
            when {
                state.leftHandle != null -> Left(state.leftHandle)
                state.signingInAgain -> SignInAgain
                state.expired != null -> Expired(state.expired.recording)
                state.shared != null -> Shared(state.shared, state.reason)
                else -> null
            }
    }
}

/** The last session expired; [recording] while that account's recording is still going. */
@Immutable data class Expiry(val recording: Boolean)

sealed interface LoginEvent {
    data object Submit : LoginEvent

    data object Cancel : LoginEvent

    /** Opens the Create an account page (auth/create-account). */
    data object CreateAccount : LoginEvent
}
