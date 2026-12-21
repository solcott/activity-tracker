package io.github.solcott.activitytracker.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.app.login.HandleSuggestionSources
import io.github.solcott.activitytracker.app.login.LoginPresenter
import io.github.solcott.activitytracker.app.login.SharedPage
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
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ActorSuggestion
import io.github.solcott.activitytracker.lexicon.app.SearchActorsTypeahead
import io.github.solcott.activitytracker.location.ActivityRecorder
import io.github.solcott.activitytracker.location.FakeLocationTracker
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope

/** The fixture both sign-in presenter suites share: a mock PDS, AppView and Bluesky, and the presenter over them. */
open class LoginPresenterTestBase {
    protected val opened = mutableListOf<String>()
    protected val resolvedHandles = mutableListOf<String?>()
    protected val metadataRequests = mutableListOf<String>()

    /** Sign-ups started: each asks the host's protected-resource metadata once; the host checks' requests are counted out. */
    protected var checkRequests = 0

    protected fun signUpStarts() = metadataRequests.size - checkRequests

    // Every network call fails: handle resolution can't succeed, and a refresh is refused.
    protected val http =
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
    protected val db = inMemoryDatabase()
    protected val store = RoomOAuthStore(db, Clock.System, InMemorySecretCipher(), Logger)
    protected val recorder = ActivityRecorder(FakeLocationTracker(), Clock.System)
    protected lateinit var manager: OAuthSessionManager
    protected lateinit var auth: AuthRepository

    /** The link waiting for sign-in, as `LinkRequests` names it: snapshot state the test sets. */
    protected val waiting = SnapshotWaitingLinks()

    protected class SnapshotWaitingLinks : WaitingLinks {
        override var shared: SharedPage? by mutableStateOf(null)
    }

    /** One step later each time asked, so accounts remembered one after another sort newest first. */
    protected val steppingClock =
        object : Clock {
            private var now = Instant.fromEpochMilliseconds(1_000_000)

            override fun now(): Instant = now.also { now += 1.seconds }
        }
    protected val known = KnownAccounts(db, steppingClock)
    protected val bluesky = BlueskySearchSetting(db)

    /** What the AppView's typeahead answers, by what's typed; nothing listed answers no one. */
    protected val appViewActors = mutableMapOf<String, List<ActorSuggestion>>()
    protected val appViewQueries = mutableListOf<String>()
    protected val blueskyQueries = mutableListOf<String>()
    protected val checkedHandles = mutableListOf<String>()

    /** Held shut while set, so the AppView's typeahead hasn't answered. */
    protected var appViewGate: CompletableDeferred<Unit>? = null
    protected var appViewFails = false

    /** Handles the check is told have no account; any other has one. */
    protected val missingHandles = mutableSetOf<String>()

    // The suggestions' sources apart from sign-in's, so a check never counts as a sign-in's lookup.
    protected val sourcesHttp =
        HttpClient(
            MockEngine { request ->
                val path = request.url.encodedPath
                when {
                    path.endsWith("/app.activitytracker.actor.searchActorsTypeahead") -> {
                        val q = request.url.parameters["q"].orEmpty()
                        appViewQueries += q
                        appViewGate?.await()
                        if (appViewFails) {
                            respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                        } else {
                            val output = SearchActorsTypeahead.Output(appViewActors[q].orEmpty())
                            respond(AtJson.encodeToString(SearchActorsTypeahead.Output.serializer(), output), HttpStatusCode.OK, json)
                        }
                    }

                    path.endsWith("/app.bsky.actor.searchActorsTypeahead") -> {
                        blueskyQueries += request.url.parameters["q"].orEmpty()
                        respond(
                            """{"actors":[{"did":"$CAROL","handle":"carol.bsky.social","displayName":"Carol"}]}""",
                            HttpStatusCode.OK,
                            json,
                        )
                    }

                    path.endsWith("/com.atproto.identity.resolveHandle") -> {
                        val handle = request.url.parameters["handle"].orEmpty()
                        checkedHandles += handle
                        if (handle in missingHandles) {
                            respond("""{"error":"InvalidRequest","message":"Unable to resolve handle"}""", HttpStatusCode.BadRequest, json)
                        } else {
                            respond("""{"did":"did:plc:found"}""", HttpStatusCode.OK, json)
                        }
                    }

                    else -> respond("", HttpStatusCode.NotFound)
                }
            },
        ) {
            expectSuccess = false
        }

    /** What the shared page under the front page asked for: snapshot state the test sets. */
    protected val asks = SnapshotSignInAsks()

    protected fun presenter(): LoginPresenter {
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
                KnownAccounts(db),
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
            HandleSuggestionSources(
                known,
                AnonymousAppView(sourcesHttp, config),
                BlueskyPublicAppView(sourcesHttp, config, bluesky, Logger),
                bluesky,
                HandleCheck(IdentityResolver(sourcesHttp, config)),
            ),
        )
    }

    /** Alice was signed in, and her refresh was refused. */
    protected suspend fun TestScope.aliceExpired() {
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

    protected fun suggestion(did: String, handle: String) = ActorSuggestion(Did(did), handle = Handle(handle))

    companion object {
        const val ALICE = "did:plc:alice"
        const val BOB = "did:plc:bob"
        const val ALAN = "did:plc:alan"
        const val CAROL = "did:plc:carol"
        val json = headersOf("Content-Type", "application/json")
    }
}
