package io.github.solcott.activitytracker.data.clubs

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.data.appLoopback
import io.github.solcott.activitytracker.data.auth.InMemorySecretCipher
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.forms.FormDataContent
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.test.runTest

/** Signing in as a club through its host (clubs/club-hosting, design D6, task 6.9). */
class ClubSignInsTest {
    private val club = Did("did:plc:lonepeak")
    private val alice = Did("did:plc:alice")

    /** The `sub` the host's token answers with. */
    private var grantedTo = club.value

    /** The scope each PAR asked for. */
    private val scopes = mutableListOf<String>()

    /** The state each PAR carried, which the redirect brings back. */
    private val states = mutableListOf<String>()

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf(HttpHeaders.ContentType, "application/json")
                when (request.url.host + request.url.encodedPath) {
                    "plc.test/${club.value}" ->
                        respond(
                            """{"id":"${club.value}","alsoKnownAs":["at://lonepeak.clubs.test"],"service":[{"id":"#atproto_pds",""" +
                                """"type":"AtprotoPersonalDataServer","serviceEndpoint":"https://host.test"}]}""",
                            HttpStatusCode.OK,
                            json,
                        )
                    "host.test/.well-known/oauth-protected-resource" ->
                        respond(
                            """{"resource":"https://host.test","authorization_servers":["https://host.test"]}""",
                            HttpStatusCode.OK,
                            json,
                        )
                    "host.test/.well-known/oauth-authorization-server" ->
                        respond(
                            """{"issuer":"https://host.test","authorization_endpoint":"https://host.test/oauth/authorize",""" +
                                """"token_endpoint":"https://host.test/oauth/token",""" +
                                """"pushed_authorization_request_endpoint":"https://host.test/oauth/par"}""",
                            HttpStatusCode.OK,
                            json,
                        )
                    "host.test/oauth/par" -> {
                        scopes += (request.body as FormDataContent).formData["scope"].orEmpty()
                        states += (request.body as FormDataContent).formData["state"].orEmpty()
                        respond("""{"request_uri":"urn:req:1","expires_in":60}""", HttpStatusCode.Created, json)
                    }
                    "host.test/oauth/token" ->
                        respond(
                            """{"access_token":"at1","token_type":"DPoP","refresh_token":"rt1","expires_in":3600,""" +
                                """"scope":"${AppScopes.CLUB_SCOPE}","sub":"$grantedTo"}""",
                            HttpStatusCode.OK,
                            json,
                        )
                    else -> respond("", HttpStatusCode.NotFound)
                }
            },
        ) {
            expectSuccess = false
        }
    private val db = inMemoryDatabase()
    private val sessions = testClubSessions(db)
    private val signIns =
        ClubSignIns(
            db,
            InMemorySecretCipher(),
            OAuthClient(
                http,
                IdentityResolver(http, "http://plc.test", "https://host.test"),
                OAuthClientConfig.appLoopback("http://127.0.0.1/"),
            ),
            sessions,
            Clock.System,
            Logger,
        )

    @Test
    fun theHostsGrantBecomesTheAccountsSessionAsTheClub() = runTest {
        val url = signIns.begin(alice, club)
        assertTrue(url.startsWith("https://host.test/oauth/authorize?"), url)
        assertEquals(listOf(AppScopes.CLUB_SCOPE), scopes, "it asks for the club's scope, not the account's")
        val state = pendingState()
        assertTrue(signIns.owns(state), "the app's redirect handler hands this redirect here")
        assertFalse(signIns.owns("someone-elses-state"))

        signIns.complete(mapOf("code" to "c1", "state" to state, "iss" to "https://host.test"))

        assertEquals(ClubSignInResult.SignedIn(alice, club), signIns.last.value)
        assertEquals(club, assertNotNull(sessions.load(alice, club)).did)
        assertFalse(signIns.owns(state), "a finished sign-in is forgotten")
    }

    @Test
    fun aGrantForAnotherAccountIsRefused() = runTest {
        grantedTo = "did:plc:mallory"
        signIns.begin(alice, club)
        signIns.complete(mapOf("code" to "c1", "state" to pendingState(), "iss" to "https://host.test"))
        assertIs<ClubSignInResult.Failed>(signIns.last.value)
        assertNull(sessions.load(alice, club))
    }

    @Test
    fun aRefusalInTheBrowserEndsAsFailed() = runTest {
        signIns.begin(alice, club)
        signIns.complete(mapOf("error" to "access_denied", "state" to pendingState(), "iss" to "https://host.test"))
        assertIs<ClubSignInResult.Failed>(signIns.last.value)
        assertNull(sessions.load(alice, club))
    }

    @Test
    fun closingTheBrowserEndsItAsCancelledAndForgetsIt() = runTest {
        signIns.browserClosed()
        assertNull(signIns.last.value, "no club sign-in was open")

        signIns.begin(alice, club)
        signIns.browserClosed()
        assertEquals(ClubSignInResult.Cancelled(alice, club), signIns.last.value)
        assertFalse(signIns.owns(pendingState()))
        assertNull(sessions.load(alice, club))
    }

    @Test
    fun comingBackEndsTheWaitButTheRedirectStillSignsIn() = runTest {
        signIns.begin(alice, club)
        val state = pendingState()

        signIns.returnedToApp()
        assertEquals(ClubSignInResult.Cancelled(alice, club), signIns.last.value)

        signIns.complete(mapOf("code" to "c1", "state" to state, "iss" to "https://host.test"))
        assertEquals(ClubSignInResult.SignedIn(alice, club), signIns.last.value)

        signIns.returnedToApp()
        assertEquals(ClubSignInResult.SignedIn(alice, club), signIns.last.value, "it had ended")
    }

    @Test
    fun closingTheBrowserLaterLeavesAFinishedSignIn() = runTest {
        signIns.begin(alice, club)
        signIns.complete(mapOf("code" to "c1", "state" to pendingState(), "iss" to "https://host.test"))
        signIns.browserClosed()
        assertEquals(ClubSignInResult.SignedIn(alice, club), signIns.last.value)
    }

    @Test
    fun anEarlierSignInsRedirectLeavesALaterOneWaiting() = runTest {
        val bob = Did("did:plc:bob")
        signIns.begin(alice, club)
        signIns.begin(bob, club)

        signIns.complete(mapOf("code" to "c1", "state" to states.first(), "iss" to "https://host.test"))
        assertEquals(ClubSignInResult.SignedIn(alice, club), signIns.last.value)

        signIns.returnedToApp()
        assertEquals(ClubSignInResult.Cancelled(bob, club), signIns.last.value, "the later one was still open")
    }

    /** The state of the one sign-in begun, as the redirect would carry it. */
    private fun pendingState(): String = states.single()
}
