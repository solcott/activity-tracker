package io.github.solcott.activitytracker.data.auth

import androidx.compose.runtime.Immutable
import co.touchlab.kermit.Logger
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.identity.HandleNotFoundException
import io.github.solcott.activitytracker.atproto.oauth.SignUpNotFinishedException
import io.github.solcott.activitytracker.atproto.oauth.SignUpUnsupportedException
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubSignIns
import io.github.solcott.activitytracker.data.toDataError
import io.github.solcott.dataresult.DataError
import io.ktor.http.decodeURLQueryComponent
import io.ktor.http.parseQueryString
import io.ktor.util.flattenEntries
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Opens the platform's browser for OAuth. The redirect comes back via [AuthCoordinator.handleRedirect]. */
fun interface AuthBrowser {
    fun open(url: String)
}

/**
 * Drives OAuth sign-in across the browser round-trip. Platform entry points (Android deep link, iOS ASWebAuthenticationSession callback,
 * web page load with `?code=`) call [handleRedirect].
 */
@SingleIn(AppScope::class)
@Inject
class AuthCoordinator(
    private val auth: AuthRepository,
    private val browser: AuthBrowser,
    private val clubSignIns: ClubSignIns,
    logger: Logger,
) {
    @Immutable
    sealed interface Status {
        data object Idle : Status

        data object Starting : Status

        data object WaitingForBrowser : Status

        data object Completing : Status

        /**
         * The host can't sign someone up through OAuth, so its own sign-up page was opened instead (auth/create-account): the athlete comes
         * back and signs in with their new handle.
         */
        data object SignUpPageOpened : Status

        /** Sign-in failed at [stage], and why when the failure was classified ([reason]); the UI never shows the failure's own text. */
        data class Failed(val stage: Stage, val reason: DataError? = null) : Status

        enum class Stage {
            /** Resolving the handle and opening the browser. */
            Start,

            /** Exchanging the redirect for tokens. */
            Complete,

            /** No account was found for the handle: a lookup answered that it points at no DID. */
            FindAccount,

            /** A sign-up came back but its account couldn't be kept; the athlete signs in with their new handle (auth/create-account). */
            FinishSignUp,
        }
    }

    private val log = logger.withTag("AuthCoordinator")

    val status: StateFlow<Status>
        field = MutableStateFlow<Status>(Status.Idle)

    suspend fun signIn(handle: String) {
        status.value = Status.Starting
        runSuspendCatching {
            browser.open(auth.beginSignIn(handle))
            status.value = Status.WaitingForBrowser
        }
            .onFailure {
                log.w(it) { "Could not start sign-in" }
                status.value =
                    if (it is HandleNotFoundException) Status.Failed(Status.Stage.FindAccount)
                    else Status.Failed(Status.Stage.Start, it.toDataError())
            }
    }

    /**
     * Creates an account at [host], a PDS's URL, through OAuth `prompt=create`, with the same statuses as [signIn]. A host that can't do
     * that gets [signUpPage] opened instead ([Status.SignUpPageOpened]).
     */
    suspend fun signUp(host: String, signUpPage: String) {
        status.value = Status.Starting
        runSuspendCatching {
            try {
                browser.open(auth.beginSignUp(host))
                status.value = Status.WaitingForBrowser
            } catch (_: SignUpUnsupportedException) {
                browser.open(signUpPage)
                status.value = Status.SignUpPageOpened
            }
        }
            .onFailure {
                log.w(it) { "Could not start sign-up" }
                status.value = Status.Failed(Status.Stage.Start, it.toDataError())
            }
    }

    /** Completes the sign-in [params] come back from: a club's (clubs/club-hosting) goes to [ClubSignIns], leaving the account's status. */
    suspend fun handleRedirect(params: Map<String, String>) {
        if (clubSignIns.owns(params["state"])) {
            clubSignIns.complete(params)
            return
        }
        status.value = Status.Completing
        runSuspendCatching {
            auth.completeSignIn(params)
            status.value = Status.Idle
        }
            .onFailure {
                log.w(it) { "Sign-in failed" }
                status.value =
                    if (it is SignUpNotFinishedException) Status.Failed(Status.Stage.FinishSignUp)
                    else Status.Failed(Status.Stage.Complete, it.toDataError())
            }
    }

    fun cancelled() {
        status.value = Status.Idle
    }
}

/** Parses the query string of an OAuth redirect URI: a parameter without `=` is left out, and a repeated one's last value wins. */
fun parseRedirectParams(url: String): Map<String, String> =
    // Ktor splits the query but leaves the decoding to [decodeUrlComponent], which tolerates a stray escape where Ktor's would throw.
    parseQueryString(url.substringAfter('?', "").substringBefore('#'), decode = false).flattenEntries().associate { (k, v) ->
        k.decodeUrlComponent() to v.decodeUrlComponent()
    }

// A stray or cut-off escape (`?x=%`, `%zz`) is kept as written, escaped as `%25` before decoding, rather than failing the whole redirect;
// the component's other escapes still decode.
private fun String.decodeUrlComponent(): String = runCatching {
    replace(STRAY_ESCAPE, "%25").decodeURLQueryComponent(plusIsSpace = true)
}
    .getOrDefault(this)

private val STRAY_ESCAPE = Regex("%(?![0-9A-Fa-f]{2})")
