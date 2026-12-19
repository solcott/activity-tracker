package io.github.solcott.activitytracker.app

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.app.login.CreateAccountEvent
import io.github.solcott.activitytracker.app.login.Expiry
import io.github.solcott.activitytracker.app.login.LoginEvent
import io.github.solcott.activitytracker.app.login.LoginNotice
import io.github.solcott.activitytracker.app.login.LoginPresenter
import io.github.solcott.activitytracker.app.login.SharedPage
import io.github.solcott.activitytracker.app.login.SignInAsk
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.login.SnapshotSignInAsks
import io.github.solcott.activitytracker.app.login.WaitingLinks
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.crypto.DpopKey
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.oauth.OAuthSession
import io.github.solcott.activitytracker.atproto.oauth.OAuthSessionManager
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.appLoopback
import io.github.solcott.activitytracker.data.auth.AuthBrowser
import io.github.solcott.activitytracker.data.auth.AuthCoordinator
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.auth.AuthStatus
import io.github.solcott.activitytracker.data.auth.EndedSession
import io.github.solcott.activitytracker.data.auth.HostCheck
import io.github.solcott.activitytracker.data.auth.InMemorySecretCipher
import io.github.solcott.activitytracker.data.auth.PrivateData
import io.github.solcott.activitytracker.data.auth.RoomOAuthStore
import io.github.solcott.activitytracker.data.auth.SignUpHostChecker
import io.github.solcott.activitytracker.data.auth.SignUpMethod
import io.github.solcott.activitytracker.data.auth.testAccountCleanups
import io.github.solcott.activitytracker.data.clubs.testClubSessions
import io.github.solcott.activitytracker.data.clubs.testClubSignIns
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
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
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

class LoginPresenterTest {
    private val opened = mutableListOf<String>()
    private val resolvedHandles = mutableListOf<String?>()
    private val metadataRequests = mutableListOf<String>()

    /** Sign-ups started: each asks the host's protected-resource metadata once; the host checks' requests are counted out. */
    private var checkRequests = 0

    private fun signUpStarts() = metadataRequests.size - checkRequests

    // Every network call fails: handle resolution can't succeed, and a refresh is refused.
    private val http =
        HttpClient(
            MockEngine { request ->
                if (request.url.encodedPath == "/.well-known/oauth-protected-resource") metadataRequests += request.url.host
                if (request.url.encodedPath.endsWith("/com.atproto.identity.resolveHandle")) {
                    resolvedHandles += request.url.parameters["handle"]
                }
                if (request.url.encodedPath == "/oauth/token") {
                    respond("""{"error":"invalid_grant"}""", HttpStatusCode.BadRequest, headersOf("Content-Type", "application/json"))
                } else {
                    respond("", HttpStatusCode.NotFound)
                }
            },
        ) {
            expectSuccess = false
        }
    private val db = inMemoryDatabase()
    private val store = RoomOAuthStore(db, Clock.System, InMemorySecretCipher(), Logger)
    private val recorder = ActivityRecorder(FakeLocationTracker(), Clock.System)
    private lateinit var manager: OAuthSessionManager
    private lateinit var auth: AuthRepository

    /** The link waiting for sign-in, as `LinkRequests` names it: snapshot state the test sets. */
    private val waiting =
        object : WaitingLinks {
            override var shared: SharedPage? by mutableStateOf(null)
        }

    /** What the shared page under the front page asked for: snapshot state the test sets. */
    private val asks = SnapshotSignInAsks()

    private fun presenter(): LoginPresenter {
        val config =
            AtprotoConfig(
                plcUrl = "http://localhost:2582",
                handleResolverUrl = "http://localhost:2583",
                appViewUrl = "http://localhost:8081",
                appViewDid = "did:web:localhost%3A8081",
                oauth = OAuthClientConfig.appLoopback("http://127.0.0.1:8080/"),
            )
        manager = OAuthSessionManager(OAuthClient(http, IdentityResolver(http, config), config.oauth), store)
        auth =
            AuthRepository(
                manager,
                db,
                http,
                recorder,
                testAccountCleanups(db, testImportSaves(db), testDataExports(db), testClubSessions(db)),
                Logger,
            )
        val oauth = OAuthClient(http, IdentityResolver(http, config), config.oauth)
        return LoginPresenter(
            AuthCoordinator(auth, AuthBrowser { opened += it }, setOf(testClubSignIns(db, http, config)), Logger),
            auth,
            recorder,
            SignUpHostChecker(http, oauth),
            waiting,
            asks,
        )
    }

    /** Alice was signed in, and her refresh was refused. */
    private suspend fun TestScope.aliceExpired() {
        store.saveSession(
            OAuthSession(
                did = Did(ALICE),
                handle = Handle("alice.test"),
                pdsUrl = "http://localhost:2583",
                issuer = "http://localhost:2583",
                tokenEndpoint = "http://localhost:2583/oauth/token",
                accessToken = "at1",
                refreshToken = "rt1",
                expiresAt = null,
                scope = "atproto",
                dpopKey = DpopKey.generate().serialize(),
            ),
        )
        manager.restore()
        backgroundScope.launch { auth.endExpiredSessions() }
        runSuspendCatching { manager.freshSession(forceRefresh = true) }
        auth.lastEnd.first { it != null }
    }

    @Test
    fun afterAnExpiryTheHandleIsFilledIn() = runTest {
        val presenter = presenter()
        aliceExpired()
        presenter.test {
            val state = awaitItem()
            assertEquals(Expiry(recording = false), state.expired)
            assertEquals("alice.test", state.handle.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theExpiryMessageFollowsTheRecording() = runTest {
        val presenter = presenter()
        recorder.start(ALICE)
        recorder.state.first { it.status == RecordingState.Status.Recording }
        aliceExpired()
        presenter.test {
            assertEquals(Expiry(recording = true), awaitItem().expired)
            recorder.discard()
            var state = awaitItem()
            while (state.expired?.recording != false) state = awaitItem()
            assertEquals(Expiry(recording = false), state.expired)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aChosenSignOutShowsNoExpiry() = runTest {
        val presenter = presenter()
        aliceExpired()
        auth.signOut()
        presenter.test {
            val state = awaitItem()
            assertNull(state.expired)
            assertEquals("", state.handle.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSharedActivityWaitingShowsItsNotice() = runTest {
        val presenter = presenter()
        waiting.shared = SharedPage.Activity
        presenter.test {
            assertEquals(LoginNotice.Shared(SharedPage.Activity), awaitItem().notice)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun whatTheSharedPageAskedForHeadsTheNoticeAndTheLinkStillWaits() = runTest {
        val presenter = presenter()
        waiting.shared = SharedPage.Activity
        asks.ask = SignInAsk(SignInReason.Like)
        presenter.test {
            val state = awaitItem()
            assertEquals(LoginNotice.Shared(SharedPage.Activity, SignInReason.Like), state.notice)
            assertNull(state.createAccount)
            assertEquals(SharedPage.Activity, waiting.shared)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun createAnAccountFromTheSharedPageOpensSignInsOwn() = runTest {
        val presenter = presenter()
        waiting.shared = SharedPage.Post
        asks.ask = SignInAsk(SignInReason.MoreFrom("Alice"), createAccount = true)
        presenter.test {
            awaitUntil { it.createAccount != null }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theSharedPagesCreateAnAccountOpensItOnlyOnce() = runTest {
        waiting.shared = SharedPage.Post
        asks.ask = SignInAsk(SignInReason.MoreFrom("Alice"), createAccount = true)
        presenter().test {
            awaitUntil { it.createAccount != null }
            cancelAndIgnoreRemainingEvents()
        }
        // The ask is used: the reason still heads the notice, but a later front page opens on sign-in itself.
        assertEquals(SignInAsk(SignInReason.MoreFrom("Alice")), asks.ask)
        presenter().test {
            val state = awaitItem()
            assertNull(state.createAccount)
            assertEquals(LoginNotice.Shared(SharedPage.Post, SignInReason.MoreFrom("Alice")), state.notice)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anExpiryWinsOverAWaitingLink() = runTest {
        val presenter = presenter()
        aliceExpired()
        waiting.shared = SharedPage.Activity
        presenter.test {
            val state = awaitItem()
            assertEquals(SharedPage.Activity, state.shared)
            assertEquals(LoginNotice.Expired(recording = false), state.notice)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theNoticeGoesOnceTheLinkOpens() = runTest {
        val presenter = presenter()
        waiting.shared = SharedPage.Club
        presenter.test {
            assertEquals(LoginNotice.Shared(SharedPage.Club), awaitItem().notice)
            // Signing in opens the link, which clears it.
            waiting.shared = null
            awaitUntil { it.notice == null }
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Alice was signed in, and chose Sign in again on the Account page. */
    private suspend fun aliceSignsInAgain() {
        store.saveSession(
            OAuthSession(
                did = Did(ALICE),
                handle = Handle("alice.test"),
                pdsUrl = "http://localhost:2583",
                issuer = "http://localhost:2583",
                tokenEndpoint = "http://localhost:2583/oauth/token",
                accessToken = "at1",
                refreshToken = "rt1",
                expiresAt = null,
                scope = "atproto",
                dpopKey = DpopKey.generate().serialize(),
            ),
        )
        manager.restore()
        auth.signInAgain()
    }

    @Test
    fun signingInAgainFillsInTheHandleAndSaysWhy() = runTest {
        val presenter = presenter()
        aliceSignsInAgain()
        presenter.test {
            val state = awaitItem()
            assertTrue(state.signingInAgain)
            assertNull(state.expired)
            assertEquals("alice.test", state.handle.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aCancelledSignInKeepsTheHandleAfterSigningInAgain() = runTest {
        val presenter = presenter()
        aliceSignsInAgain()
        presenter.test {
            val state = awaitItem()
            state.eventSink(LoginEvent.Cancel)
            testScheduler.runCurrent()
            // Cancelling leaves the account the login screen fills in, so the field keeps its handle.
            assertEquals(EndedSession.Reason.SignInAgain, auth.lastEnd.value?.reason)
            assertEquals("alice.test", state.handle.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Alice was signed in, and left Activity Tracker (auth/leaving). */
    private suspend fun aliceLeaves() {
        store.saveSession(
            OAuthSession(
                did = Did(ALICE),
                handle = Handle("alice.test"),
                pdsUrl = "http://localhost:2583",
                issuer = "http://localhost:2583",
                tokenEndpoint = "http://localhost:2583/oauth/token",
                accessToken = "at1",
                refreshToken = "rt1",
                expiresAt = null,
                scope = "atproto",
                dpopKey = DpopKey.generate().serialize(),
            ),
        )
        manager.restore()
        auth.left()
    }

    @Test
    fun afterLeavingTheLoginScreenSaysSoAndFillsNothingIn() = runTest {
        val presenter = presenter()
        aliceLeaves()
        presenter.test {
            val state = awaitItem()
            assertEquals("alice.test", state.leftHandle)
            assertNull(state.expired)
            assertEquals(false, state.signingInAgain)
            assertEquals("", state.handle.text.toString(), "signing in again starts the account afresh")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun signingInAgainShowsNoLeftNote() = runTest {
        val presenter = presenter()
        aliceSignsInAgain()
        presenter.test {
            assertNull(awaitItem().leftHandle)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun unresolvableHandleSurfacesError() = runTest {
        presenter().test {
            val initial = awaitItem()
            assertEquals("", initial.handle.text.toString())
            // Surrounding spaces are trimmed on submit.
            initial.handle.setTextAndPlaceCursorAtEnd(" nobody.test ")
            initial.eventSink(LoginEvent.Submit)

            var state = awaitItem()
            while (state.status !is AuthStatus.Failed) state = awaitItem()
            assertIs<AuthStatus.Failed>(state.status)
            assertTrue(opened.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun submitLowercasesHandle() = runTest {
        presenter().test {
            val initial = awaitItem()
            initial.handle.setTextAndPlaceCursorAtEnd("Nobody.Test")
            initial.eventSink(LoginEvent.Submit)

            var state = awaitItem()
            while (state.status !is AuthStatus.Failed) state = awaitItem()
            assertEquals(AuthStatus.Failed(AuthStatus.Stage.FindAccount), state.status)
            assertEquals(listOf<String?>("nobody.test"), resolvedHandles)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun createAnAccountOpensAndChecksEachListedHost() = runTest {
        presenter().test {
            awaitItem().eventSink(LoginEvent.CreateAccount)
            var state = awaitItem()
            while (state.createAccount?.hosts?.all { it.check != null } != true) state = awaitItem()
            // Every request here fails, so each host couldn't be checked, and stays usable.
            val row = state.createAccount!!.hosts.first()
            assertEquals(HostCheck(PrivateData.Unchecked, SignUpMethod.Unchecked), row.check)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aBadAddressIsRefusedAndOpensNothing() = runTest {
        presenter().test {
            awaitItem().eventSink(LoginEvent.CreateAccount)
            var state = awaitItem()
            while (state.createAccount == null) state = awaitItem()
            state.createAccount!!.address.setTextAndPlaceCursorAtEnd("hello")
            state.createAccount!!.eventSink(CreateAccountEvent.CheckAddress)
            while (state.createAccount?.addressRefused != true) state = awaitItem()
            assertNull(state.createAccount!!.typed)
            assertTrue(opened.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aTypedHostIsCheckedLikeAListedOne() = runTest {
        presenter().test {
            awaitItem().eventSink(LoginEvent.CreateAccount)
            var state = awaitItem()
            while (state.createAccount == null) state = awaitItem()
            state.createAccount!!.address.setTextAndPlaceCursorAtEnd("pds.example.com")
            state.createAccount!!.eventSink(CreateAccountEvent.CheckAddress)
            while (state.createAccount?.typed?.check == null) state = awaitItem()
            assertEquals("https://pds.example.com", state.createAccount!!.typed!!.host.url)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aDoubleTapStartsOneSignUp() = runTest {
        presenter().test {
            awaitItem().eventSink(LoginEvent.CreateAccount)
            var state = awaitItem()
            while (state.createAccount?.hosts?.all { it.check != null } != true) state = awaitItem()
            checkRequests = metadataRequests.size
            val host = state.createAccount!!.hosts.first().host
            state.createAccount!!.eventSink(CreateAccountEvent.SignUp(host))
            state.createAccount!!.eventSink(CreateAccountEvent.SignUp(host))
            while (state.status !is AuthStatus.SignUpPageOpened) state = awaitItem()
            // The host's server can't be reached, so the one sign-up opens its page; a second would have asked again.
            assertEquals(1, signUpStarts())
            assertEquals(listOf(host.signUpPage), opened)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun closingTheSheetReturnsToSignIn() = runTest {
        presenter().test {
            awaitItem().eventSink(LoginEvent.CreateAccount)
            var state = awaitItem()
            while (state.createAccount == null) state = awaitItem()
            state.createAccount!!.eventSink(CreateAccountEvent.Close)
            while (state.createAccount != null) state = awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private companion object {
        const val ALICE = "did:plc:alice"
    }
}
