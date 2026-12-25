package io.github.solcott.activitytracker.data.auth

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.oauth.OAuthSessionManager
import io.github.solcott.activitytracker.data.appLoopback
import io.github.solcott.activitytracker.data.clubs.testClubSessions
import io.github.solcott.activitytracker.data.clubs.testClubSignIns
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.data.export.testDataExports
import io.github.solcott.activitytracker.data.importsave.testImportSaves
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.location.ActivityRecorder
import io.github.solcott.activitytracker.location.FakeLocationTracker
import io.github.solcott.dataresult.DataError
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

class AuthCoordinatorTest {
    private val opened = mutableListOf<String>()

    /** The `state` the last PAR request sent, which the redirect brings back. */
    private var parState: String? = null

    private fun coordinator(redirects: Set<SignInRedirect>? = null, network: MockRequestHandler): AuthCoordinator {
        val http = HttpClient(MockEngine(network)) { expectSuccess = false }
        val config =
            AtprotoConfig(
                plcUrl = "http://localhost:2582",
                handleResolverUrl = "http://localhost:2583",
                appViewUrl = "http://localhost:8081",
                appViewDid = "did:web:localhost%3A8081",
                oauth = OAuthClientConfig.appLoopback("http://127.0.0.1:8080/"),
            )
        val db = inMemoryDatabase()
        val manager =
            OAuthSessionManager(
                OAuthClient(http, IdentityResolver(http, config), config.oauth),
                RoomOAuthStore(db, Clock.System, InMemorySecretCipher(), Logger),
            )
        return AuthCoordinator(
            AuthRepository(
                manager,
                db,
                http,
                ActivityRecorder(FakeLocationTracker(), Clock.System),
                KnownAccounts(db),
                testAccountCleanups(db, testImportSaves(db), testDataExports(db), testClubSessions(db)),
                Logger,
            ),
            AuthBrowser { opened += it },
            redirects ?: setOf(testClubSignIns(db, http, config)),
            Logger,
        )
    }

    @Test
    fun anUnknownHandleFindsNoAccount() = runTest {
        val coordinator = coordinator {
            respond(
                """{"error":"InvalidRequest","message":"Unable to resolve handle"}""",
                HttpStatusCode.BadRequest,
                headersOf("Content-Type", "application/json"),
            )
        }
        coordinator.signIn("nobody.test")
        assertEquals(AuthStatus.Failed(AuthStatus.Stage.FindAccount), coordinator.status.value)
    }

    @Test
    fun offlineFailsToStartWithANetworkReason() = runTest {
        val coordinator = coordinator { throw IOException("offline") }
        coordinator.signIn("alice.test")
        assertEquals(AuthStatus.Failed(AuthStatus.Stage.Start, DataError.Network), coordinator.status.value)
    }

    /**
     * A host at `pds.test` whose server lists [prompts]; its token names [sub], whose PDS is [subPds]. With [parRefusal] its PAR endpoint
     * answers 400 `invalid_scope` with that description.
     */
    private fun signUpHost(
        prompts: String,
        sub: String = "did:plc:newbie",
        subPds: String = "https://pds.test",
        parRefusal: String? = null,
    ): MockRequestHandler = signUpHost@{ request ->
        val json = headersOf("Content-Type", "application/json")
        when (request.url.host + request.url.encodedPath) {
            "pds.test/.well-known/oauth-protected-resource" -> {
                respond("""{"resource":"https://pds.test","authorization_servers":["https://pds.test"]}""", headers = json)
            }

            "pds.test/.well-known/oauth-authorization-server" -> {
                respond(
                    """{"issuer":"https://pds.test","authorization_endpoint":"https://pds.test/oauth/authorize",
                    "token_endpoint":"https://pds.test/oauth/token","pushed_authorization_request_endpoint":"https://pds.test/oauth/par",
                    "prompt_values_supported":[$prompts]}""",
                    headers = json,
                )
            }

            "pds.test/oauth/par" -> {
                if (parRefusal != null) {
                    return@signUpHost respond(
                        """{"error":"invalid_scope","error_description":"$parRefusal"}""",
                        HttpStatusCode.BadRequest,
                        headers = json,
                    )
                }
                parState = parseRedirectParams("?" + (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString())["state"]
                respond("""{"request_uri":"urn:req:1","expires_in":60}""", headers = json)
            }

            "pds.test/oauth/token" -> {
                respond(
                    """{"access_token":"at1","token_type":"DPoP","refresh_token":"rt1","scope":"atproto","sub":"$sub"}""",
                    headers = json,
                )
            }

            "localhost/$sub" -> {
                respond(
                    """{"id":"$sub","alsoKnownAs":["at://newbie.pds.test"],
                    "service":[{"id":"#atproto_pds","type":"AtprotoPersonalDataServer","serviceEndpoint":"$subPds"}]}""",
                    headers = json,
                )
            }

            "other.test/.well-known/oauth-protected-resource" -> {
                respond("""{"resource":"https://other.test","authorization_servers":["https://other.test"]}""", headers = json)
            }

            "other.test/.well-known/oauth-authorization-server" -> {
                respond(
                    """{"issuer":"https://other.test","authorization_endpoint":"https://other.test/oauth/authorize",
                    "token_endpoint":"https://other.test/oauth/token",
                    "pushed_authorization_request_endpoint":"https://other.test/oauth/par"}""",
                    headers = json,
                )
            }

            else -> {
                respond("not found", HttpStatusCode.NotFound)
            }
        }
    }

    @Test
    fun signingUpOpensTheHostsAuthorizationPage() = runTest {
        val coordinator = coordinator(network = signUpHost(""""login","create""""))
        coordinator.signUp("https://pds.test", "https://pds.test/signup")
        assertEquals(AuthStatus.WaitingForBrowser, coordinator.status.value)
        assertTrue(opened.single().startsWith("https://pds.test/oauth/authorize?"))
    }

    @Test
    fun aHostWithoutCreateOpensItsSignUpPage() = runTest {
        val coordinator = coordinator(network = signUpHost(""""login","consent""""))
        coordinator.signUp("https://pds.test", "https://pds.test/signup")
        assertEquals(AuthStatus.SignUpPageOpened, coordinator.status.value)
        assertEquals(listOf("https://pds.test/signup"), opened)
    }

    @Test
    fun aHostWhoseServerCantBeReachedOpensItsSignUpPage() = runTest {
        val coordinator = coordinator { throw IOException("offline") }
        coordinator.signUp("https://pds.test", "https://pds.test/signup")
        assertEquals(AuthStatus.SignUpPageOpened, coordinator.status.value)
        assertEquals(listOf("https://pds.test/signup"), opened)
    }

    @Test
    fun aCancelledSignUpFailsAsItselfNotAsUnfinished() = runTest {
        val coordinator = coordinator(network = signUpHost(""""create""""))
        coordinator.signUp("https://pds.test", "https://pds.test/signup")
        coordinator.handleRedirect(mapOf("error" to "access_denied", "state" to checkNotNull(parState), "iss" to "https://pds.test"))
        val failed = assertIs<AuthStatus.Failed>(coordinator.status.value)
        assertEquals(AuthStatus.Stage.Complete, failed.stage)
    }

    @Test
    fun aServerThatCantLoadThePermissionSetSaysSoNamingItself() = runTest {
        val refusal = "Unable to resolve permission set ${Nsid.AUTH_ATHLETE}"
        val coordinator = coordinator(network = signUpHost(""""create"""", parRefusal = refusal))
        coordinator.signUp("https://pds.test", "https://pds.test/signup")
        assertEquals(AuthStatus.Failed(AuthStatus.Stage.LoadPermissions, host = "pds.test"), coordinator.status.value)
        assertTrue(opened.isEmpty(), "nothing is retried with wider scopes")
    }

    @Test
    fun aRefusedPermissionSetOnTheWayBackSaysSoToo() = runTest {
        val coordinator = coordinator(network = signUpHost(""""create""""))
        coordinator.signUp("https://pds.test", "https://pds.test/signup")
        coordinator.handleRedirect(
            mapOf(
                "error" to "invalid_scope",
                "error_description" to "Could not load ${Nsid.AUTH_ATHLETE}",
                "state" to checkNotNull(parState),
                "iss" to "https://pds.test",
            ),
        )
        assertEquals(AuthStatus.Failed(AuthStatus.Stage.LoadPermissions, host = "pds.test"), coordinator.status.value)
    }

    @Test
    fun anInvalidScopeNamingNoSetOfOursIsAnOrdinaryFailure() = runTest {
        val refusal = "Unable to retrieve space declarations"
        val coordinator = coordinator(network = signUpHost(""""create"""", parRefusal = refusal))
        coordinator.signUp("https://pds.test", "https://pds.test/signup")
        assertEquals(AuthStatus.Stage.Start, assertIs<AuthStatus.Failed>(coordinator.status.value).stage)
    }

    @Test
    fun aSignUpWhoseAccountIsOnAnotherServerIsRefused() = runTest {
        val coordinator = coordinator(network = signUpHost(""""create"""", subPds = "https://other.test"))
        coordinator.signUp("https://pds.test", "https://pds.test/signup")
        coordinator.handleRedirect(mapOf("code" to "c1", "state" to checkNotNull(parState), "iss" to "https://pds.test"))
        assertEquals(AuthStatus.Failed(AuthStatus.Stage.FinishSignUp), coordinator.status.value)
    }

    @Test
    fun aRedirectSaysSignInIsFinishingBeforeItFirstWaits() = runTest {
        val asked = CompletableDeferred<Unit>()
        val waiting =
            object : SignInRedirect {
                override suspend fun owns(state: String?): Boolean {
                    asked.await()
                    return false
                }

                override suspend fun complete(callback: Map<String, String>) = Unit
            }
        val coordinator = coordinator(setOf(waiting)) { respond("", HttpStatusCode.BadRequest) }

        // Started undispatched, as the web starts it, so a page drawn straight after says it's signing in (ui/web-shell).
        val redirect = launch(start = CoroutineStart.UNDISPATCHED) { coordinator.handleRedirect(mapOf("state" to "s", "code" to "c")) }

        assertEquals(AuthStatus.Completing, coordinator.status.value)
        asked.complete(Unit)
        redirect.join()
    }

    @Test
    fun aRedirectAnotherDomainOwnsGoesToItAndLeavesTheAccountsStatus() = runTest {
        val completed = mutableListOf<Map<String, String>>()
        val club =
            object : SignInRedirect {
                override suspend fun owns(state: String?) = state == "club-state"

                override suspend fun complete(callback: Map<String, String>) {
                    completed += callback
                }
            }
        val coordinator = coordinator(setOf(club)) { error("the account's own sign-in reached the network") }
        val callback = mapOf("state" to "club-state", "code" to "c0de")

        coordinator.handleRedirect(callback)

        assertEquals(listOf(callback), completed)
        assertEquals(AuthStatus.Idle, coordinator.status.value)
    }

    @Test
    fun aClosedBrowserEndsEverySignInThatWaitedOnIt() = runTest {
        var closed = 0
        val club =
            object : SignInRedirect {
                override suspend fun owns(state: String?) = false

                override suspend fun complete(callback: Map<String, String>) = Unit

                override suspend fun browserClosed() {
                    closed++
                }
            }
        val coordinator = coordinator(setOf(club)) { respond("", HttpStatusCode.BadRequest) }
        coordinator.signIn("alice.test")

        coordinator.browserClosed()

        assertEquals(1, closed)
        assertEquals(AuthStatus.Idle, coordinator.status.value)
    }

    @Test
    fun comingBackStopsTheWaitExceptWhenARedirectBroughtTheAppBack() = runTest {
        var returned = 0
        val completing = CompletableDeferred<Unit>()
        val club =
            object : SignInRedirect {
                override suspend fun owns(state: String?) = state == "club"

                override suspend fun complete(callback: Map<String, String>) = completing.await()

                override fun returnedToApp() {
                    returned++
                }
            }
        val coordinator = coordinator(setOf(club)) { respond("", HttpStatusCode.BadRequest) }

        coordinator.returnedToApp()
        assertEquals(1, returned)

        val redirect = launch(start = CoroutineStart.UNDISPATCHED) { coordinator.handleRedirect(mapOf("state" to "club")) }
        coordinator.returnedToApp()
        assertEquals(1, returned, "the redirect is still being completed")

        completing.complete(Unit)
        redirect.join()
        coordinator.returnedToApp()
        assertEquals(2, returned)
    }

    @Test
    fun parsesRedirectQuery() {
        val params = parseRedirectParams("app.activitytracker:/oauth/callback?code=abc&state=s%2B1&iss=http%3A%2F%2Flocalhost%3A2583")
        assertEquals(
            mapOf("code" to "abc", "state" to "s+1", "iss" to "http://localhost:2583"),
            params,
        )
    }

    @Test
    fun aMalformedEscapeInTheRedirectIsKeptAsWritten() {
        assertEquals(mapOf("x" to "%", "state" to "a%2", "code" to "c d"), parseRedirectParams("app://cb?x=%&state=a%2&code=c%20d"))
        assertEquals(mapOf("x" to "%zz-1"), parseRedirectParams("app://cb?x=%zz-1"))
        // The value's good escapes still decode around a bad one.
        assertEquals(mapOf("state" to "abc+def%zz"), parseRedirectParams("app://cb?state=abc%2Bdef%zz"))
    }
}
