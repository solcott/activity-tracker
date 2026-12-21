@file:OptIn(ExperimentalCoroutinesApi::class)

package io.github.solcott.activitytracker.data.auth

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.crypto.DpopKey
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.oauth.OAuthSession
import io.github.solcott.activitytracker.atproto.oauth.OAuthSessionManager
import io.github.solcott.activitytracker.atproto.oauth.PendingAuthorization
import io.github.solcott.activitytracker.atproto.oauth.SessionExpiredException
import io.github.solcott.activitytracker.data.appLoopback
import io.github.solcott.activitytracker.data.clubs.testClubSessions
import io.github.solcott.activitytracker.data.db.DataExportEntity
import io.github.solcott.activitytracker.data.db.FeedItemEntity
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.data.export.InMemoryExportFiles
import io.github.solcott.activitytracker.data.export.testDataExports
import io.github.solcott.activitytracker.data.importsave.testImportSaves
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.location.ActivityRecorder
import io.github.solcott.activitytracker.location.FakeLocationTracker
import io.github.solcott.activitytracker.location.RecordingState
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

class AuthRepositoryTest {
    private val did = "did:plc:alice"
    private val requests = mutableListOf<HttpRequestData>()
    private var tokenAnswer: Pair<HttpStatusCode, String> =
        HttpStatusCode.BadRequest to """{"error":"invalid_grant","error_description":"revoked"}"""
    private val routes =
        mapOf(
            "/oauth/token" to { tokenAnswer },
            "/oauth/revoke" to { HttpStatusCode.OK to "{}" },
            "/$did" to
                {
                    HttpStatusCode.OK to
                        """{"id":"$did","alsoKnownAs":["at://alice.test"],
                   "service":[{"id":"#atproto_pds","type":"AtprotoPersonalDataServer","serviceEndpoint":"https://pds.test"}]}"""
                },
            "/xrpc/com.atproto.identity.resolveHandle" to { HttpStatusCode.OK to """{"did":"$did"}""" },
            "/.well-known/oauth-protected-resource" to
                {
                    HttpStatusCode.OK to """{"resource":"https://pds.test","authorization_servers":["https://pds.test"]}"""
                },
            "/.well-known/oauth-authorization-server" to
                {
                    HttpStatusCode.OK to
                        """{"issuer":"https://pds.test","authorization_endpoint":"https://pds.test/oauth/authorize",
                   "token_endpoint":"https://pds.test/oauth/token","pushed_authorization_request_endpoint":"https://pds.test/oauth/par"}"""
                },
        )
    private val http =
        HttpClient(
            MockEngine { request ->
                requests += request
                val (status, body) = routes[request.url.encodedPath]?.invoke() ?: (HttpStatusCode.NotFound to "")
                respond(body, status, headersOf("Content-Type", "application/json"))
            },
        ) {
            expectSuccess = false
        }
    private val db = inMemoryDatabase()
    private val store = RoomOAuthStore(db, Clock.System, InMemorySecretCipher(), Logger)
    private val manager =
        OAuthSessionManager(
            OAuthClient(
                http,
                IdentityResolver(http, "http://plc.test", "https://pds.test"),
                OAuthClientConfig.appLoopback("http://127.0.0.1:8080/"),
            ),
            store,
        )

    private fun TestScope.recorder() =
        ActivityRecorder(FakeLocationTracker(), Clock.System, dispatcher = StandardTestDispatcher(testScheduler))

    private suspend fun signedIn(): OAuthSession {
        val session =
            OAuthSession(
                did = Did(did),
                handle = Handle("alice.test"),
                pdsUrl = "https://pds.test",
                issuer = "https://pds.test",
                tokenEndpoint = "https://pds.test/oauth/token",
                revocationEndpoint = "https://pds.test/oauth/revoke",
                accessToken = "at1",
                refreshToken = "rt1",
                expiresAt = null,
                scope = "atproto",
                dpopKey = DpopKey.generate().serialize(),
            )
        store.saveSession(session)
        manager.restore()
        db.feed().upsert(listOf(FeedItemEntity("timeline", "at://did:plc:bob/app.activitytracker.feed.activity/1", 0, "{}")))
        return session
    }

    private val revocations
        get() = requests.count { it.url.encodedPath == "/oauth/revoke" }

    @Test
    fun anExpiredSessionIsClearedLikeASignOutButKeepsRecording() = runTest {
        signedIn()
        val recorder = recorder()
        val auth =
            AuthRepository(
                manager,
                db,
                http,
                recorder,
                KnownAccounts(db),
                testAccountCleanups(db, testImportSaves(db), testDataExports(db), testClubSessions(db)),
                Logger,
            )
        backgroundScope.launch { auth.endExpiredSessions() }
        recorder.start(did)
        advanceUntilIdle()

        assertFailsWith<SessionExpiredException> { manager.freshSession(forceRefresh = true) }
        auth.session.first { it == null }
        // The session drops before the caches are cleared, on Room's own threads: wait for the clear, not the next read.
        db.feed().observe("timeline").first { it.isEmpty() }

        assertNull(store.loadSession())
        assertEquals(EndedSession(Did(did), Handle("alice.test"), EndedSession.Reason.Expired), auth.lastEnd.value)
        assertEquals(0, revocations)
        assertNull(manager.expired.value)
        advanceUntilIdle()
        assertEquals(RecordingState.Status.Recording, recorder.state.value.status)
    }

    @Test
    fun aChosenSignOutRunsEveryCleanupInOrderPastOneThatFails() = runTest {
        signedIn()
        val ran = mutableListOf<String>()
        fun cleanup(name: String, at: Int, fails: Boolean = false) =
            object : AccountCleanup {
                override val order = at

                override suspend fun signedOut(did: Did) {
                    ran += name
                    if (fails) error("$name failed")
                }
            }
        val cleanups = setOf(cleanup("exports", 2), cleanup("saves", 1, fails = true), cleanup("searches", 3))
        val auth = AuthRepository(manager, db, http, recorder(), KnownAccounts(db), cleanups, Logger)

        auth.signOut()

        assertEquals(listOf("saves", "exports", "searches"), ran)
        assertNull(auth.session.value, "the session still ends")
    }

    @Test
    fun leavingRunsEveryCleanupThenThrowsTheFirstFailure() = runTest {
        signedIn()
        val ran = mutableListOf<String>()
        fun cleanup(name: String, at: Int, fails: Boolean = false) =
            object : AccountCleanup {
                override val order = at

                override suspend fun signedOut(did: Did) {
                    ran += name
                    if (fails) error("$name failed")
                }
            }
        val cleanups = setOf(cleanup("exports", 2, fails = true), cleanup("saves", 1, fails = true), cleanup("searches", 3))
        val auth = AuthRepository(manager, db, http, recorder(), KnownAccounts(db), cleanups, Logger)

        val thrown = assertFailsWith<IllegalStateException> { auth.discardAccountOrThrow(Did(did)) }

        assertEquals(listOf("saves", "exports", "searches"), ran, "a failure doesn't stop the rest")
        assertEquals("saves failed", thrown.message)
        assertEquals(listOf("exports failed"), thrown.suppressed.map { it.message })
    }

    @Test
    fun aChosenSignOutDeletesTheAccountsDataExport() = runTest {
        signedIn()
        val files = InMemoryExportFiles()
        val exports = testDataExports(db, files)
        db.dataExports().insert(DataExportEntity("3kexport", did, "alice.test", "pds.test", createdAt = 0))
        files.write("3kexport", "README.txt", "readme".encodeToByteArray())
        val auth =
            AuthRepository(
                manager,
                db,
                http,
                recorder(),
                KnownAccounts(db),
                testAccountCleanups(db, testImportSaves(db), exports, testClubSessions(db)),
                Logger,
            )

        auth.signOut()

        assertNull(db.dataExports().exportOf(did))
        assertEquals(emptyList(), files.list("3kexport"), "its staged files go too")
    }

    @Test
    fun aChosenSignOutStopsTheRecordingAndRevokes() = runTest {
        signedIn()
        val recorder = recorder()
        val auth =
            AuthRepository(
                manager,
                db,
                http,
                recorder,
                KnownAccounts(db),
                testAccountCleanups(db, testImportSaves(db), testDataExports(db), testClubSessions(db)),
                Logger,
            )
        recorder.start(did)
        advanceUntilIdle()

        auth.signOut()

        assertNull(auth.session.value)
        assertEquals(1, revocations)
        assertNull(auth.lastEnd.value)
        assertEquals(RecordingState.Status.Idle, recorder.state.value.status)
        assertEquals(emptyList(), db.feed().byUri("at://did:plc:bob/app.activitytracker.feed.activity/1"))
    }

    @Test
    fun signingInAgainEndsTheSessionAsASignOutDoesButKeepsTheAccount() = runTest {
        signedIn()
        val recorder = recorder()
        val auth =
            AuthRepository(
                manager,
                db,
                http,
                recorder,
                KnownAccounts(db),
                testAccountCleanups(db, testImportSaves(db), testDataExports(db), testClubSessions(db)),
                Logger,
            )
        recorder.start(did)
        advanceUntilIdle()

        auth.signInAgain()

        assertNull(auth.session.value)
        assertNull(store.loadSession())
        assertEquals(1, revocations)
        assertEquals(EndedSession(Did(did), Handle("alice.test"), EndedSession.Reason.SignInAgain), auth.lastEnd.value)
        assertEquals(RecordingState.Status.Idle, recorder.state.value.status)
        assertEquals(emptyList(), db.feed().byUri("at://did:plc:bob/app.activitytracker.feed.activity/1"))
    }

    @Test
    fun aChosenSignOutForgetsAnEarlierSignInAgain() = runTest {
        signedIn()
        val auth =
            AuthRepository(
                manager,
                db,
                http,
                recorder(),
                KnownAccounts(db),
                testAccountCleanups(db, testImportSaves(db), testDataExports(db), testClubSessions(db)),
                Logger,
            )
        auth.signInAgain()
        signedIn()

        auth.signOut()

        assertNull(auth.lastEnd.value)
    }

    @Test
    fun aCompletedSignInClearsTheExpiryAndRemembersTheAccount() = runTest {
        signedIn()
        val known = KnownAccounts(db)
        val auth =
            AuthRepository(
                manager,
                db,
                http,
                recorder(),
                known,
                testAccountCleanups(db, testImportSaves(db), testDataExports(db), testClubSessions(db)),
                Logger,
            )
        backgroundScope.launch { auth.endExpiredSessions() }
        assertFailsWith<SessionExpiredException> { manager.freshSession(forceRefresh = true) }
        auth.lastEnd.first { it != null }
        auth.session.first { it == null }

        val key = DpopKey.generate()
        store.savePending(
            PendingAuthorization(
                state = "s1",
                pkceVerifier = "v",
                dpopKey = key.serialize(),
                issuer = "https://pds.test",
                tokenEndpoint = "https://pds.test/oauth/token",
                expectedDid = Did(did),
            ),
        )
        tokenAnswer =
            HttpStatusCode.OK to
                """{"access_token":"at2","token_type":"DPoP","refresh_token":"rt2","expires_in":3600,"scope":"atproto","sub":"$did"}"""
        auth.completeSignIn(mapOf("code" to "c", "state" to "s1", "iss" to "https://pds.test"))

        assertNull(auth.lastEnd.value)
        assertEquals("at2", auth.session.value?.accessToken)
        assertEquals(listOf(Did(did)), known.accounts.first().map { it.did }, "sign-in offers the account next time")
    }

    private fun TestScope.withKnown(known: KnownAccounts) =
        AuthRepository(
            manager,
            db,
            http,
            recorder(),
            known,
            testAccountCleanups(db, testImportSaves(db), testDataExports(db), testClubSessions(db)),
            Logger,
        )

    @Test
    fun aChosenSignOutKeepsTheAccountOffered() = runTest {
        signedIn()
        val known = KnownAccounts(db)
        known.remember(Did(did), Handle("alice.test"))
        val auth = withKnown(known)

        auth.signOut()

        assertNull(auth.session.value)
        assertEquals(listOf(Did(did)), known.accounts.first().map { it.did })
    }

    @Test
    fun signingOutAndForgettingDropsTheAccountOnceTheSessionHasEnded() = runTest {
        signedIn()
        val known = KnownAccounts(db)
        known.remember(Did(did), Handle("alice.test"))
        known.remember(Did("did:plc:bob"), Handle("bob.test"))
        val auth = withKnown(known)

        auth.signOut(forget = true)

        assertNull(auth.session.value)
        assertNull(store.loadSession())
        assertEquals(listOf(Did("did:plc:bob")), known.accounts.first().map { it.did }, "only the account signed out of is forgotten")
    }

    @Test
    fun leavingForgetsTheAccount() = runTest {
        signedIn()
        val known = KnownAccounts(db)
        known.remember(Did(did), Handle("alice.test"))
        val auth = withKnown(known)

        auth.left()

        assertEquals(emptyList(), known.accounts.first())
    }
}
