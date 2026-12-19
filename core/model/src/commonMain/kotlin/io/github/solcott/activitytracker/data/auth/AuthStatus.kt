package io.github.solcott.activitytracker.data.auth

import androidx.compose.runtime.Immutable
import io.github.solcott.dataresult.DataError

/** Where sign-in stands ([AuthCoordinator.status]): idle, in the browser round-trip, or failed and why. */
@Immutable
sealed interface AuthStatus {
    data object Idle : AuthStatus

    data object Starting : AuthStatus

    data object WaitingForBrowser : AuthStatus

    data object Completing : AuthStatus

    /**
     * The host can't sign someone up through OAuth, so its own sign-up page was opened instead (auth/create-account): the athlete comes
     * back and signs in with their new handle.
     */
    data object SignUpPageOpened : AuthStatus

    /**
     * Sign-in failed at [stage], and why when the failure was classified ([reason]); the UI never shows the failure's own text. [host] is
     * the account's authorization server, for a failure that names it ([Stage.LoadPermissions]).
     */
    data class Failed(val stage: Stage, val reason: DataError? = null, val host: String? = null) : AuthStatus

    enum class Stage {
        /** Resolving the handle and opening the browser. */
        Start,

        /** Exchanging the redirect for tokens. */
        Complete,

        /** No account was found for the handle: a lookup answered that it points at no DID. */
        FindAccount,

        /** A sign-up came back but its account couldn't be kept; the athlete signs in with their new handle (auth/create-account). */
        FinishSignUp,

        /**
         * The account's server couldn't load the app's permission sets (`invalid_scope` naming one, auth/permission-sets): nothing the
         * athlete can fix, so they're told to try again later. The app never retries with wider scopes.
         */
        LoadPermissions,
    }
}
