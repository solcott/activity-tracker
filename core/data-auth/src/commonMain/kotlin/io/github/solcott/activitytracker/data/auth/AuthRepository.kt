package io.github.solcott.activitytracker.data.auth

import androidx.compose.runtime.Immutable
import co.touchlab.kermit.Logger
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.oauth.OAuthSession
import io.github.solcott.activitytracker.atproto.oauth.OAuthSessionManager
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.location.ActivityRecorder
import io.ktor.client.HttpClient
import io.ktor.client.plugins.cache.HttpCache
import io.ktor.client.plugins.pluginOrNull
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.withContext

/**
 * The account whose session last ended without the athlete leaving it, so the login screen can fill in its handle and say why
 * (auth/oauth-session).
 */
@Immutable
data class EndedSession(val did: Did, val handle: Handle, val reason: Reason) {
    enum class Reason {
        /** Its refresh was refused. */
        Expired,

        /** The athlete chose Sign in again, to renew the session's grant (auth/account-page). */
        SignInAgain,

        /** The athlete left Activity Tracker, here or on another device (auth/leaving); their atproto account is unchanged. */
        Left,
    }
}

@SingleIn(AppScope::class)
@Inject
@Suppress("TooManyFunctions", "LongParameterList") // Each way a session starts and ends, and what each start and end touches.
class AuthRepository(
    private val sessionManager: OAuthSessionManager,
    private val db: AppDatabase,
    private val http: HttpClient,
    private val recorder: ActivityRecorder,
    private val knownAccounts: KnownAccounts,
    cleanups: Set<AccountCleanup>,
    logger: Logger,
) {
    private val log = logger.withTag("AuthRepository")

    /** What each domain keeps for an account on this device, in the order they drop it. */
    private val cleanups = cleanups.sortedBy { it.order }

    val session: StateFlow<OAuthSession?>
        get() = sessionManager.session

    /**
     * Set when a session ends because it expired or the athlete chose Sign in again; cleared by the next completed sign-in or chosen
     * sign-out, so a sign-in cancelled in the browser keeps it.
     */
    val lastEnd: StateFlow<EndedSession?>
        field = MutableStateFlow<EndedSession?>(null)

    suspend fun restore(): OAuthSession? = sessionManager.restore()

    /** Returns the authorization URL to open in a browser. */
    suspend fun beginSignIn(handleOrDid: String): String = sessionManager.beginSignIn(handleOrDid)

    /** Returns the authorization URL that creates an account at [host] (auth/create-account). */
    suspend fun beginSignUp(host: String): String = sessionManager.beginSignUp(host)

    /** [callback] are the query parameters of the OAuth redirect. */
    suspend fun completeSignIn(callback: Map<String, String>): OAuthSession =
        sessionManager.completeSignIn(callback).also { session ->
            lastEnd.value = null
            // Sign-in's list offers it next time (auth/handle-typeahead); failing to remember it never fails the sign-in.
            runSuspendCatching { knownAccounts.remember(session.did, session.handle) }
                .onFailure { e -> log.w(e) { "Couldn't remember the account signed in" } }
        }

    /**
     * The athlete's chosen sign-out. With [forget], sign-in stops offering the account on this device too (auth/account-page); its queued
     * writes are kept either way, keyed by its DID, and still upload when it signs in here again.
     */
    suspend fun signOut(forget: Boolean = false) = endSession(expired = null, forget = forget)

    /**
     * Ends the session as a chosen sign-out does, then keeps its account for the login screen, which fills in the handle and says signing
     * in again renews the app's permissions (auth/account-page).
     */
    suspend fun signInAgain() {
        val ending = sessionManager.session.value ?: return
        endSession(expired = null, signingInAgain = ending)
    }

    /**
     * Ends the session after the athlete left Activity Tracker (auth/leaving), or discarded what this device held after they left on
     * another one: as a chosen sign-out, with the login screen saying they left. What the leave discarded is gone already, so nothing is
     * kept for a next sign-in.
     */
    suspend fun left() {
        val ending = sessionManager.session.value ?: return
        withContext(NonCancellable) {
            discardAccount(ending.did)
            db.clubDiscussionSeen().clear(ending.did.value)
            lastEnd.value = EndedSession(ending.did, ending.handle, EndedSession.Reason.Left)
            sessionManager.signOut(revoke = true)
            db.feed().clearAll()
            http.pluginOrNull(HttpCache)?.clearAllCaches()
            forget(ending.did)
        }
    }

    /**
     * Runs every domain's [AccountCleanup] for [did] in order, as signing out and leaving do. One that fails is logged and the rest still
     * run, so a failure never leaves another domain's data behind.
     */
    suspend fun discardAccount(did: Did) {
        runCleanups(did).forEach { e -> log.w(e) { "A sign-out cleanup failed" } }
    }

    /**
     * Runs every domain's [AccountCleanup] for [did] in order, as leaving does (auth/leaving): one that fails doesn't stop the rest, but
     * the first failure is thrown once they've all run, so the leave stops at its Discard step and runs it again on resume rather than
     * deleting the athlete's spaces and repo with something of theirs still on the device.
     */
    suspend fun discardAccountOrThrow(did: Did) {
        val failures = runCleanups(did)
        failures.firstOrNull()?.let { first ->
            failures.drop(1).forEach(first::addSuppressed)
            throw first
        }
    }

    /** Runs every cleanup for [did], lowest [AccountCleanup.order] first, and returns what failed. */
    private suspend fun runCleanups(did: Did): List<Throwable> = cleanups.mapNotNull { cleanup ->
        runSuspendCatching { cleanup.signedOut(did) }.exceptionOrNull()
    }

    /** Whether some domain has work for [did] running that leaving must wait for ([AccountCleanup.holdsLeave]). */
    suspend fun holdsLeave(did: Did): Boolean = cleanups.any { it.holdsLeave(did) }

    /** Ends each session the session manager finds expired, the way a sign-out does. Runs for as long as the app does. */
    suspend fun endExpiredSessions() {
        sessionManager.expired.filterNotNull().collect { endSession(expired = it) }
    }

    /**
     * Ends the session: the athlete's chosen sign-out when [expired] is null, else [expired], whose refresh was refused. It runs to the end
     * even if its caller is cancelled: dropping the session drops the session's screens, and with them the scope that called this, while
     * the caches it clears still hold other athletes' non-public data.
     */
    private suspend fun endSession(expired: OAuthSession?, signingInAgain: OAuthSession? = null, forget: Boolean = false) {
        withContext(NonCancellable) { endSessionNow(expired, signingInAgain, forget) }
    }

    private suspend fun endSessionNow(expired: OAuthSession?, signingInAgain: OAuthSession?, forget: Boolean) {
        val ending = sessionManager.session.value?.did
        if (expired == null) {
            // A recording in progress stops, kept on the device for this account's next sign-in. An expiry leaves it running, for the
            // athlete to sign back in to (record/gps-recording).
            recorder.suspendForSignOut()
            // What each domain keeps for the account goes: batch saves, an export, club sessions, recent searches, live segments
            // ([AccountCleanup]). An expiry leaves them, to resume after signing back in.
            sessionManager.session.value?.did?.let { discardAccount(it) }
            // So is when they last opened each club's Discussions (clubs/club-discussions).
            sessionManager.session.value?.did?.let { db.clubDiscussionSeen().clear(it.value) }
            lastEnd.value = signingInAgain?.let { EndedSession(it.did, it.handle, EndedSession.Reason.SignInAgain) }
        } else {
            lastEnd.value = EndedSession(expired.did, expired.handle, EndedSession.Reason.Expired)
        }
        // An expired session's refresh token is already dead, so there's nothing to revoke.
        sessionManager.signOut(revoke = expired == null)
        db.feed().clearAll()
        // HttpCache files authenticated responses under public storage unless they're `Cache-Control: private`.
        http.pluginOrNull(HttpCache)?.clearAllCaches()
        // Only once the session has ended, so failing to forget can't leave anyone signed in.
        if (forget && ending != null) forget(ending)
    }

    /** Stops sign-in offering [did] on this device; a failure is logged, never thrown, since the session has already ended. */
    private suspend fun forget(did: Did) {
        runSuspendCatching { knownAccounts.forget(did) }.onFailure { e -> log.w(e) { "Couldn't forget the account" } }
    }
}
