package io.github.solcott.activitytracker.app.host

import co.touchlab.kermit.Logger
import com.slack.circuit.runtime.presenter.Presenter
import io.github.solcott.activitytracker.app.links.AppLinks
import io.github.solcott.activitytracker.app.links.LinkRequests
import io.github.solcott.activitytracker.app.login.HandleSuggestionSources
import io.github.solcott.activitytracker.app.login.HandleSuggestionsEvent
import io.github.solcott.activitytracker.app.login.LoginEvent
import io.github.solcott.activitytracker.app.login.LoginPresenter
import io.github.solcott.activitytracker.app.login.LoginScreen
import io.github.solcott.activitytracker.app.login.LoginState
import io.github.solcott.activitytracker.app.login.SnapshotSignInAsks
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.oauth.OAuthSessionManager
import io.github.solcott.activitytracker.data.appLoopback
import io.github.solcott.activitytracker.data.auth.AuthBrowser
import io.github.solcott.activitytracker.data.auth.AuthCoordinator
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.auth.AuthStatus
import io.github.solcott.activitytracker.data.auth.BlueskyPublicAppView
import io.github.solcott.activitytracker.data.auth.BlueskySearchSetting
import io.github.solcott.activitytracker.data.auth.HandleCheck
import io.github.solcott.activitytracker.data.auth.InMemorySecretCipher
import io.github.solcott.activitytracker.data.auth.KnownAccounts
import io.github.solcott.activitytracker.data.auth.RoomOAuthStore
import io.github.solcott.activitytracker.data.auth.SignUpHostChecker
import io.github.solcott.activitytracker.data.auth.testAccountCleanups
import io.github.solcott.activitytracker.data.clubs.testClubSessions
import io.github.solcott.activitytracker.data.clubs.testClubSignIns
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.data.export.testDataExports
import io.github.solcott.activitytracker.data.feed.AnonymousAppView
import io.github.solcott.activitytracker.data.importsave.testImportSaves
import io.github.solcott.activitytracker.location.ActivityRecorder
import io.github.solcott.activitytracker.location.FakeLocationTracker
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Clock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest

/**
 * The real sign-in presenter, over a real auth repository, run by the presenter host with no UI (dev/presenter-host): what the iOS shell
 * does. The host's own tests use fake presenters; this holds that a real one, with its retained state, its text field and its coroutines,
 * works the same way there as under Circuit.
 */
class LoginThroughHostTest {
    private val resolved = mutableListOf<String?>()

    /** Held shut so the sign-in stays at "starting" until the test has seen it. */
    private val answer = CompletableDeferred<Unit>()
    private val http =
        HttpClient(
            MockEngine { request ->
                if (request.url.encodedPath.endsWith("/com.atproto.identity.resolveHandle")) {
                    resolved += request.url.parameters["handle"]
                    answer.await()
                }
                respond("", HttpStatusCode.NotFound)
            },
        ) {
            expectSuccess = false
        }
    /** The AppView's typeahead, answering Alice for anything typed; the check finds every handle. */
    private val suggestionsHttp =
        HttpClient(
            MockEngine { request ->
                val path = request.url.encodedPath
                val json = headersOf("Content-Type", "application/json")
                when {
                    path.endsWith("/app.activitytracker.actor.searchActorsTypeahead") ->
                        respond(
                            """{"actors":[{"did":"did:plc:alice","handle":"alice.test","displayName":"Alice"}]}""",
                            HttpStatusCode.OK,
                            json,
                        )
                    path.endsWith("/com.atproto.identity.resolveHandle") -> respond("""{"did":"did:plc:alice"}""", HttpStatusCode.OK, json)
                    else -> respond("", HttpStatusCode.NotFound)
                }
            },
        ) {
            expectSuccess = false
        }
    private val db = inMemoryDatabase()
    private val recorder = ActivityRecorder(FakeLocationTracker(), Clock.System)
    private val config =
        AtprotoConfig(
            plcUrl = "http://localhost:2582",
            handleResolverUrl = "http://localhost:2583",
            appViewUrl = "http://localhost:8081",
            appViewDid = "did:web:localhost%3A8081",
            oauth = OAuthClientConfig.appLoopback("http://127.0.0.1:8080/"),
        )
    private val store = RoomOAuthStore(db, Clock.System, InMemorySecretCipher(), Logger)
    private val manager = OAuthSessionManager(OAuthClient(http, IdentityResolver(http, config), config.oauth), store)
    private val auth =
        AuthRepository(
            manager,
            db,
            http,
            recorder,
            KnownAccounts(db),
            testAccountCleanups(db, testImportSaves(db), testDataExports(db), testClubSessions(db)),
            Logger,
        )
    private val presenter =
        LoginPresenter(
            AuthCoordinator(auth, AuthBrowser {}, setOf(testClubSignIns(db, http, config)), Logger),
            auth,
            recorder,
            SignUpHostChecker(http, OAuthClient(http, IdentityResolver(http, config), config.oauth)),
            LinkRequests(AppLinks(null)),
            SnapshotSignInAsks(),
            HandleSuggestionSources(
                KnownAccounts(db),
                AnonymousAppView(suggestionsHttp, config),
                BlueskyPublicAppView(suggestionsHttp, config, BlueskySearchSetting(db), Logger),
                BlueskySearchSetting(db),
                HandleCheck(IdentityResolver(suggestionsHttp, config)),
            ),
        )

    /** As the app graph's generated factory answers: the sign-in presenter for the sign-in screen, nothing for any other. */
    private val factories = setOf(Presenter.Factory { screen, _, _ -> presenter.takeIf { screen == LoginScreen } })
    private val host = appHostOf(RepositoryHostAuth(auth), factories)

    @Test
    fun aHandleTypedFromOutsideAndSubmitStartsSignIn() = runTest {
        backgroundScope.launch { host.run(HostClock.Immediate) { error("nobody signs in here") } }
        val login = host.root.filterIsInstance<RootState.SignedOut>().first().login
        val first = login.state.filterIsInstance<LoginState>().first()
        assertIs<AuthStatus.Idle>(first.status)

        // What a native field does: sets the text on the state's own field, then sends the event.
        first.handle.setTextAndPlaceCursorAtEnd("Alice.Test")
        first.eventSink(LoginEvent.Submit)

        val starting = login.state.filterIsInstance<LoginState>().first { it.status is AuthStatus.Starting }
        assertEquals(true, starting.busy)
        answer.complete(Unit)
        val failed = login.state.filterIsInstance<LoginState>().first { it.status is AuthStatus.Failed }
        assertEquals(AuthStatus.Stage.FindAccount, assertIs<AuthStatus.Failed>(failed.status).stage)
        assertEquals(listOf<String?>("alice.test"), resolved, "the presenter read the text set from outside the composition")
    }

    @Test
    fun aSuggestionPickedFromOutsideSignsIn() = runTest {
        backgroundScope.launch { host.run(HostClock.Immediate) { error("nobody signs in here") } }
        val login = host.root.filterIsInstance<RootState.SignedOut>().first().login
        val first = login.state.filterIsInstance<LoginState>().first()

        // What a native field does: reports focus, sets the text, and the list's tap sends Pick.
        first.suggestions.eventSink(HandleSuggestionsEvent.Focus(true))
        first.handle.setTextAndPlaceCursorAtEnd("al")
        val suggested = login.state.filterIsInstance<LoginState>().first { it.suggestions.shown && it.suggestions.appView.isNotEmpty() }
        assertEquals("alice.test", suggested.suggestions.appView.single().handle)
        suggested.suggestions.eventSink(HandleSuggestionsEvent.Pick("alice.test"))

        val starting = login.state.filterIsInstance<LoginState>().first { it.status is AuthStatus.Starting }
        assertEquals("alice.test", starting.handle.text.toString())
        answer.complete(Unit)
        login.state.filterIsInstance<LoginState>().first { it.status is AuthStatus.Failed }
        assertEquals(listOf<String?>("alice.test"), resolved)
    }
}
