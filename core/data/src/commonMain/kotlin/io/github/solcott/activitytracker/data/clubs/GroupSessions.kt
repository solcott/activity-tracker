package io.github.solcott.activitytracker.data.clubs

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.oauth.OAuthException
import io.github.solcott.activitytracker.atproto.oauth.OAuthSession
import io.github.solcott.activitytracker.atproto.oauth.OAuthSessionManager
import io.github.solcott.activitytracker.atproto.oauth.OAuthStore
import io.github.solcott.activitytracker.atproto.oauth.PendingAuthorization
import io.github.solcott.activitytracker.atproto.oauth.SessionExpiredException
import io.github.solcott.activitytracker.atproto.space.OwnSpaces
import io.github.solcott.activitytracker.atproto.xrpc.XrpcClient
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.auth.SecretCipher
import io.github.solcott.activitytracker.data.auth.decryptOrNull
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.KeyValueEntity
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.atgrp.ListJoinRequests
import io.ktor.client.HttpClient
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

/**
 * Each account's sessions as the clubs it administers (clubs/club-hosting, design D6), kept encrypted with [cipher] like the account's own
 * session: tokens and DPoP keys. One record per account maps club DID to session, so signing out drops them all at once ([signedOut]). A
 * record that can't be decrypted reads as none: the admin signs in to the club again.
 */
@SingleIn(AppScope::class)
@Inject
class GroupSessionStore(private val db: AppDatabase, private val cipher: SecretCipher, logger: Logger) {
    private val log = logger.withTag("GroupSessionStore")
    private val mutex = Mutex()

    suspend fun load(account: Did, club: Did): OAuthSession? = mutex.withLock { read(account)[club.value] }

    suspend fun save(account: Did, club: Did, session: OAuthSession) = mutex.withLock {
        write(account, read(account) + (club.value to session))
    }

    suspend fun delete(account: Did, club: Did) = mutex.withLock { write(account, read(account) - club.value) }

    /** The clubs [account] holds a session for. */
    suspend fun clubs(account: Did): Set<Did> = mutex.withLock { read(account).keys.mapTo(mutableSetOf(), ::Did) }

    /** [account] signed out: every club session of theirs goes. */
    suspend fun signedOut(account: Did) = mutex.withLock { db.keyValue().delete(keyOf(account)) }

    private suspend fun read(account: Did): Map<String, OAuthSession> {
        val stored = db.keyValue().get(keyOf(account)) ?: return emptyMap()
        return cipher.decryptOrNull(stored, log, "club sessions") { AtJson.decodeFromString(SESSIONS, it) }.orEmpty()
    }

    private suspend fun write(account: Did, sessions: Map<String, OAuthSession>) {
        if (sessions.isEmpty()) db.keyValue().delete(keyOf(account))
        else db.keyValue().put(KeyValueEntity(keyOf(account), cipher.encrypt(AtJson.encodeToString(SESSIONS, sessions))))
    }

    private companion object {
        val SESSIONS = MapSerializer(String.serializer(), OAuthSession.serializer())

        fun keyOf(account: Did) = "club_sessions.${account.value}"
    }
}

/**
 * The host refused the club session ([GroupSessions.call]): it was dropped, and Manage club is no longer offered until signing in again.
 */
class GroupSessionRefusedException(val club: Did, cause: Throwable? = null) :
    Exception("The club's host refused the session for $club", cause)

/**
 * The signed-in athlete's sessions as clubs, for writes made as the club (design D6): roles, memberships, rules, about, config and the club
 * profile. Each is an ordinary DPoP-bound grant from the club's host, refreshed by its own [OAuthSessionManager]: from `provisionGroup` at
 * creation, or signing in to the club's account through its host ([save]). A session the host refuses is dropped ([call]).
 */
@SingleIn(SessionScope::class)
@Inject
class GroupSessions(
    private val account: OAuthSession,
    private val store: GroupSessionStore,
    private val oauth: OAuthClient,
    private val http: HttpClient,
    private val clock: Clock,
    private val logger: Logger,
) {
    private val log = logger.withTag("GroupSessions")
    private val mutex = Mutex()
    private val managers = mutableMapOf<Did, OAuthSessionManager>()

    /** The clubs the athlete holds a session as. */
    suspend fun clubs(): Set<Did> = store.clubs(account.did)

    /** Whether the athlete holds a session for [club], so the app offers Manage club without signing in to it. */
    suspend fun has(club: Did): Boolean = store.load(account.did, club) != null

    /** The scope [club]'s host granted the held session, or null when the athlete holds none: what it may do as the club. */
    suspend fun scope(club: Did): String? = store.load(account.did, club)?.scope

    /** Keeps [session], a grant for [club]'s account, replacing any held before. */
    suspend fun save(club: Did, session: OAuthSession) {
        require(session.did == club) { "A session for ${session.did}, not $club" }
        mutex.withLock {
            store.save(account.did, club, session)
            managers.remove(club)
        }
    }

    /**
     * Runs [block] with a client acting as [club] at its host. A refresh the host refuses, an answer saying the token no longer holds, or a
     * `403` for a session that has lost every role acting as the club, drops the session and throws [GroupSessionRefusedException]; any
     * other failure is thrown as it is.
     */
    suspend fun <T> call(club: Did, block: suspend (XrpcClient) -> T): T {
        val (manager, session) = held(club)
        val client = XrpcClient(http, session.pdsUrl, manager.pdsAuthenticator)
        return try {
            block(client)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            throw when (e) {
                is CancellationException -> e
                is XrpcException if e.status == FORBIDDEN -> steppedDownOr(club, client, e)
                is OAuthException,
                is XrpcException -> refusedOr(club, e)
                else -> {
                    // It never reached the host as an answer; say what, since the page only says the action failed.
                    log.w(e) { "A call as $club failed before the host answered" }
                    e
                }
            }
        }
    }

    /** [club]'s session and its manager, or [GroupSessionRefusedException] when the athlete holds none. */
    private suspend fun held(club: Did): Pair<OAuthSessionManager, OAuthSession> {
        val manager = managerOf(club) ?: throw GroupSessionRefusedException(club)
        return manager to (manager.restore() ?: throw GroupSessionRefusedException(club))
    }

    /** [e], or, when it says the host no longer takes the session (a refused refresh, a revoked token), the session dropped and why. */
    private suspend fun refusedOr(club: Did, e: Exception): Exception {
        val refused = e is SessionExpiredException || (e is XrpcException && e.error in REFUSED)
        if (!refused) return e
        drop(club, revoke = false)
        return GroupSessionRefusedException(club, e)
    }

    /**
     * [e], a `403`, or, when the session no longer holds any role acting as [club] (clubs/club-hosting "The app drops a group session it
     * can no longer use"), the session dropped and revoked, and why. A `403` alone may refuse one action a lesser role can't take, so it
     * asks the host for what every role acting as the club may do, its join requests: refused that too, the session acts as nothing.
     */
    private suspend fun steppedDownOr(club: Did, client: XrpcClient, e: XrpcException): Exception {
        val actsAsClub =
            try {
                client.query(ListJoinRequests.method, ListJoinRequests.Params(limit = 1))
                true
            } catch (probe: XrpcException) {
                probe.status != FORBIDDEN
            } catch (probe: CancellationException) {
                throw probe
            } catch (@Suppress("TooGenericExceptionCaught") probe: Exception) {
                log.w(probe) { "Couldn't tell whether the session as $club still acts as it; keeping it" }
                true
            }
        if (actsAsClub) return e
        drop(club)
        return GroupSessionRefusedException(club, e)
    }

    /** Drops [club]'s session: after stepping down or a hand-over, revoking it at the host too, which a refused one needs no longer. */
    suspend fun drop(club: Did, revoke: Boolean = true) {
        val manager = mutex.withLock { managers.remove(club) } ?: managerFor(club)
        if (revoke) {
            try {
                manager.restore()
                manager.signOut(revoke = true)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                log.w(e) { "Revoking the club session failed; dropping it anyway" }
            }
        }
        store.delete(account.did, club)
    }

    /**
     * The manager for [club]'s held session. A sign-in as the club ([ClubSignIns]) saves its session straight to [store], so a manager
     * still holding another one is replaced rather than carrying on with the old tokens (or refreshing them over the new session).
     */
    private suspend fun managerOf(club: Did): OAuthSessionManager? {
        val stored = store.load(account.did, club) ?: return null
        return mutex.withLock {
            managers[club]?.takeIf { it.session.value.let { held -> held == null || held == stored } }
                ?: managerFor(club).also { managers[club] = it }
        }
    }

    private fun managerFor(club: Did) = OAuthSessionManager(oauth, ClubOAuthStore(club), clock, logger)

    /**
     * [OAuthSessionManager]'s store for one club's session, inside [store]. Pending sign-ins aren't kept here: club sign-in has its own.
     */
    private inner class ClubOAuthStore(private val club: Did) : OAuthStore {
        override suspend fun loadSession(): OAuthSession? = store.load(account.did, club)

        override suspend fun saveSession(session: OAuthSession) = store.save(account.did, club, session)

        override suspend fun clearSession() = store.delete(account.did, club)

        override suspend fun savePending(pending: PendingAuthorization) = Unit

        override suspend fun loadPending(state: String): PendingAuthorization? = null

        override suspend fun clearPending(state: String) = Unit
    }

    private companion object {
        /**
         * What a host answers a token that no longer holds (a revoked grant); `Forbidden` refuses one action only, and keeps the session.
         */
        val REFUSED = setOf("InvalidToken")

        const val FORBIDDEN = 403
    }
}

/** Runs [block] with [club]'s own spaces and records, through the athlete's session as it ([GroupSessions.call]). */
internal suspend fun <T> GroupSessions.asClub(club: Did, block: suspend (OwnSpaces) -> T): T = call(club) { block(OwnSpaces(club, it)) }
