package io.github.solcott.activitytracker.data.clubs

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.oauth.OAuthException
import io.github.solcott.activitytracker.atproto.oauth.OAuthSession
import io.github.solcott.activitytracker.atproto.oauth.PendingAuthorization
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.auth.AuthBrowser
import io.github.solcott.activitytracker.data.auth.PENDING_SIGN_IN_FOR
import io.github.solcott.activitytracker.data.auth.SecretCipher
import io.github.solcott.activitytracker.data.auth.SignInRedirect
import io.github.solcott.activitytracker.data.auth.decryptOrNull
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.KeyValueEntity
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.serialization.Serializable

/** How the latest sign-in as a club ended, for the page that started it. */
sealed interface ClubSignInResult {
    val account: Did
    val club: Did

    /** The club's host granted a session, now kept in [GroupSessionStore]. */
    data class SignedIn(override val account: Did, override val club: Did) : ClubSignInResult

    /** The host refused, the browser came back with an error, or the grant was for another account. */
    data class Failed(override val account: Did, override val club: Did, val cause: Throwable) : ClubSignInResult

    /**
     * The athlete closed the browser, or came back to the app, before the host answered: nothing went wrong, and they may start again. One
     * who only came back may still finish in the browser, which then ends as [SignedIn] or [Failed].
     */
    data class Cancelled(override val account: Did, override val club: Did) : ClubSignInResult
}

/**
 * Signing in as a club through its host's OAuth (clubs/club-hosting, design D6), for owners, admins and moderators who didn't create it on
 * this device: the host signs the athlete in through their own PDS and grants a session for the club's account within their roles.
 *
 * The browser comes back to the app's one redirect URI, so [AuthCoordinator][io.github.solcott.activitytracker.data.auth.AuthCoordinator]
 * asks [owns] first and hands a club's redirect here rather than to the account's own sign-in. Each pending sign-in is kept encrypted in
 * the database under its `state`, so a web page reload or an Android process death on the way back still finds it.
 */
@SingleIn(AppScope::class)
@ContributesIntoSet(AppScope::class)
@Inject
class ClubSignIns(
    private val db: AppDatabase,
    private val cipher: SecretCipher,
    private val oauth: OAuthClient,
    private val sessions: GroupSessionStore,
    private val clock: Clock,
    logger: Logger,
) : SignInRedirect {
    private val log = logger.withTag("ClubSignIns")

    /** The latest sign-in as a club to end, until the next one starts. */
    val last: StateFlow<ClubSignInResult?>
        field = MutableStateFlow<ClubSignInResult?>(null)

    /** The sign-in the browser was last opened for in this process, until it ends. */
    private var open: Pending? = null

    /** Starts signing [account] in as [club]: the authorization URL to open in the browser. */
    suspend fun begin(account: Did, club: Did): String {
        last.value = null
        val request = oauth.forGroups.startAuthorization(club.value, AppScopes.CLUB_SCOPE)
        val pending = Pending(account, club, request.pending, clock.now().toEpochMilliseconds())
        db.keyValue()
            .put(KeyValueEntity(keyOf(request.pending.state), cipher.encrypt(AtJson.encodeToString(Pending.serializer(), pending))))
        open = pending
        return request.authorizeUrl
    }

    /** Whether the redirect carrying [state] is a club sign-in started here. */
    override suspend fun owns(state: String?): Boolean = state != null && db.keyValue().get(keyOf(state)) != null

    /**
     * Completes the club sign-in [callback] belongs to: the session goes to [GroupSessionStore] for the account that started it, once it is
     * for the club asked for. Ends in [last] either way.
     */
    override suspend fun complete(callback: Map<String, String>) {
        val pending = callback["state"]?.let { load(it) } ?: return
        db.keyValue().delete(keyOf(pending.authorization.state))
        // An earlier sign-in, finished in a tab left open, leaves a later one waiting.
        if (open?.authorization?.state == pending.authorization.state) open = null
        if (clock.now().toEpochMilliseconds() - pending.startedAt > PENDING_SIGN_IN_FOR.inWholeMilliseconds) {
            last.value = ClubSignInResult.Failed(pending.account, pending.club, OAuthException("The club sign-in took too long"))
            return
        }
        runSuspendCatching {
            val session = oauth.forGroups.completeAuthorization(pending.authorization, callback)
            if (session.did != pending.club) throw OAuthException("Signed in as ${session.did}, not ${pending.club}")
            sessions.save(pending.account, pending.club, session)
        }
            .onSuccess { last.value = ClubSignInResult.SignedIn(pending.account, pending.club) }
            .onFailure {
                log.w(it) { "Signing in as the club failed" }
                last.value = ClubSignInResult.Failed(pending.account, pending.club, it)
            }
    }

    /** Forgets the club sign-in the closed browser was open for, ending it in [last] as cancelled. */
    override suspend fun browserClosed() {
        val pending = open ?: return
        open = null
        last.value = ClubSignInResult.Cancelled(pending.account, pending.club)
        db.keyValue().delete(keyOf(pending.authorization.state))
    }

    /** Ends the open club sign-in in [last] as cancelled, still kept for its redirect. */
    override fun returnedToApp() {
        open?.let { last.value = ClubSignInResult.Cancelled(it.account, it.club) }
    }

    private suspend fun load(state: String): Pending? {
        val stored = db.keyValue().get(keyOf(state)) ?: return null
        val pending = cipher.decryptOrNull(stored, log, "club sign-in") { AtJson.decodeFromString(Pending.serializer(), it) }
        if (pending == null) db.keyValue().delete(keyOf(state))
        return pending
    }

    @Serializable private data class Pending(val account: Did, val club: Did, val authorization: PendingAuthorization, val startedAt: Long)

    private companion object {
        fun keyOf(state: String) = "club_sign_in.$state"
    }
}

/**
 * The signed-in athlete's side of [ClubSignIns]: starting a sign-in as a club in the browser, and how theirs ended. Manage club and Invite
 * people offer it when this device holds no session as the club.
 */
@SingleIn(SessionScope::class)
@Inject
class ClubSignIn(private val account: OAuthSession, private val signIns: ClubSignIns, private val browser: AuthBrowser) {
    /** Opens the club's host's sign-in in the browser; its redirect comes back through the app's own. */
    suspend fun start(club: Did) {
        browser.open(signIns.begin(account.did, club))
    }

    /** How this account's sign-ins as [club] end, the latest first if one has. */
    fun results(club: Did): Flow<ClubSignInResult> = signIns.last.filterNotNull().filter { it.account == account.did && it.club == club }
}
