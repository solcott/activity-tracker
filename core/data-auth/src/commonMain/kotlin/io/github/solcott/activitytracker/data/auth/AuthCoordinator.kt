package io.github.solcott.activitytracker.data.auth

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.identity.HandleNotFoundException
import io.github.solcott.activitytracker.atproto.oauth.OAuthErrorException
import io.github.solcott.activitytracker.atproto.oauth.SignUpNotFinishedException
import io.github.solcott.activitytracker.atproto.oauth.SignUpUnsupportedException
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.toDataError
import io.github.solcott.activitytracker.lexicon.Nsid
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
    private val redirects: Set<SignInRedirect>,
    logger: Logger,
) {
    private val log = logger.withTag("AuthCoordinator")

    val status: StateFlow<AuthStatus>
        field = MutableStateFlow<AuthStatus>(AuthStatus.Idle)

    /** Whether [handleRedirect] is at work. */
    private var redirecting = false

    suspend fun signIn(handle: String) {
        status.value = AuthStatus.Starting
        runSuspendCatching {
            browser.open(auth.beginSignIn(handle))
            status.value = AuthStatus.WaitingForBrowser
        }
            .onFailure {
                log.w(it) { "Could not start sign-in" }
                status.value =
                    if (it is HandleNotFoundException) AuthStatus.Failed(AuthStatus.Stage.FindAccount)
                    else it.permissionsFailure() ?: AuthStatus.Failed(AuthStatus.Stage.Start, it.toDataError())
            }
    }

    /**
     * Creates an account at [host], a PDS's URL, through OAuth `prompt=create`, with the same statuses as [signIn]. A host that can't do
     * that gets [signUpPage] opened instead ([AuthStatus.SignUpPageOpened]).
     */
    suspend fun signUp(host: String, signUpPage: String) {
        status.value = AuthStatus.Starting
        runSuspendCatching {
            try {
                browser.open(auth.beginSignUp(host))
                status.value = AuthStatus.WaitingForBrowser
            } catch (_: SignUpUnsupportedException) {
                browser.open(signUpPage)
                status.value = AuthStatus.SignUpPageOpened
            }
        }
            .onFailure {
                log.w(it) { "Could not start sign-up" }
                status.value = it.permissionsFailure() ?: AuthStatus.Failed(AuthStatus.Stage.Start, it.toDataError())
            }
    }

    /**
     * Completes the sign-in [params] come back from: one another domain owns (a club's, clubs/club-hosting) goes to its [SignInRedirect],
     * leaving the account's status. Sign-in is [AuthStatus.Completing] before this first suspends, so a page started with the redirect's
     * params says it's signing in from its first frame rather than showing sign-in itself (ui/web-shell).
     */
    suspend fun handleRedirect(params: Map<String, String>) {
        redirecting = true
        try {
            complete(params)
        } finally {
            redirecting = false
        }
    }

    private suspend fun complete(params: Map<String, String>) {
        val before = status.value
        status.value = AuthStatus.Completing
        val state = params["state"]
        redirects
            .firstOrNull { it.owns(state) }
            ?.let {
                status.compareAndSet(AuthStatus.Completing, before)
                it.complete(params)
                return
            }
        runSuspendCatching {
            auth.completeSignIn(params)
            status.value = AuthStatus.Idle
        }
            .onFailure {
                log.w(it) { "Sign-in failed" }
                status.value =
                    if (it is SignUpNotFinishedException) AuthStatus.Failed(AuthStatus.Stage.FinishSignUp)
                    else it.permissionsFailure() ?: AuthStatus.Failed(AuthStatus.Stage.Complete, it.toDataError())
            }
    }

    /** The athlete cancelled the account's own sign-in, or its last status is no longer worth showing. */
    fun cancelled() {
        status.value = AuthStatus.Idle
    }

    /**
     * The platform's browser was closed without a redirect, so no sign-in can finish: the account's, or another domain's
     * ([SignInRedirect]). Only iOS says so, whose sign-in sheet reports its own closing; elsewhere see [returnedToApp].
     */
    suspend fun browserClosed() {
        cancelled()
        redirects.forEach { it.browserClosed() }
    }

    /**
     * The app is in front again, which is all Android and desktop can tell of a browser that was closed. Nothing while a redirect is being
     * completed: that is what brought the app back. The account's own sign-in keeps waiting, since its page has a Cancel.
     */
    fun returnedToApp() {
        if (!redirecting) redirects.forEach { it.returnedToApp() }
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

/**
 * A refusal of the app's permission sets: `invalid_scope` whose description names one of them (auth/permission-sets), at the authorization
 * request or on the way back. Any other `invalid_scope` (a space declaration the server can't resolve, say) stays a plain failure.
 */
internal fun Throwable.permissionsFailure(): AuthStatus.Failed? =
    (this as? OAuthErrorException)
        ?.takeIf { it.error == INVALID_SCOPE && PERMISSION_SETS.any { set -> it.description.orEmpty().contains(set) } }
        ?.let { AuthStatus.Failed(AuthStatus.Stage.LoadPermissions, host = it.host) }

private const val INVALID_SCOPE = "invalid_scope"

private val PERMISSION_SETS = listOf(Nsid.AUTH_ATHLETE, Nsid.AUTH_CLUB)
