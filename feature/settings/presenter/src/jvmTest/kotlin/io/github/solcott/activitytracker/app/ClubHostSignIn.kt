package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.atproto.crypto.DpopKey
import io.github.solcott.activitytracker.atproto.oauth.OAuthSession
import io.github.solcott.activitytracker.data.auth.AuthBrowser
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.ClubSignIns
import io.github.solcott.activitytracker.data.clubs.GroupSessionStore
import io.github.solcott.activitytracker.data.clubs.testClubConfig
import io.github.solcott.activitytracker.data.clubs.testClubSignIns
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.forms.FormDataContent
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.CompletableDeferred

/** A club's host at `host.test` whose sign-in as [club] by [account] finishes when a test says, granting [grants] whatever was asked. */
class ClubHostSignIn(private val account: Did, club: Did, grants: String) {
    private val asked = CompletableDeferred<String>()
    private val opened = CompletableDeferred<Unit>()
    private lateinit var signIns: ClubSignIns

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf(HttpHeaders.ContentType, "application/json")
                when (request.url.host + request.url.encodedPath) {
                    "plc.test/${club.value}" ->
                        respond(
                            """{"id":"${club.value}","alsoKnownAs":["at://lonepeak.clubs.test"],"service":[{"id":"#atproto_pds",""" +
                                """"type":"AtprotoPersonalDataServer","serviceEndpoint":"https://host.test"}]}""",
                            headers = json,
                        )
                    "host.test/.well-known/oauth-protected-resource" ->
                        respond("""{"resource":"https://host.test","authorization_servers":["https://host.test"]}""", headers = json)
                    "host.test/.well-known/oauth-authorization-server" ->
                        respond(
                            """{"issuer":"https://host.test","authorization_endpoint":"https://host.test/oauth/authorize",""" +
                                """"token_endpoint":"https://host.test/oauth/token",""" +
                                """"pushed_authorization_request_endpoint":"https://host.test/oauth/par"}""",
                            headers = json,
                        )
                    "host.test/oauth/par" -> {
                        asked.complete((request.body as FormDataContent).formData["state"].orEmpty())
                        respond("""{"request_uri":"urn:req:1","expires_in":60}""", HttpStatusCode.Created, json)
                    }
                    "host.test/oauth/token" ->
                        respond(
                            """{"access_token":"at1","token_type":"DPoP","refresh_token":"rt1","expires_in":3600,""" +
                                """"scope":"$grants","sub":"${club.value}"}""",
                            headers = json,
                        )
                    else -> respond("", HttpStatusCode.NotFound)
                }
            },
        ) {
            expectSuccess = false
        }

    /** The sign-in a presenter is given, keeping the club's session in [sessions]. */
    suspend fun signIn(sessions: GroupSessionStore): ClubSignIn {
        signIns = testClubSignIns(inMemoryDatabase(), http, testClubConfig(), sessions)
        return ClubSignIn(accountSession(), signIns, AuthBrowser { opened.complete(Unit) })
    }

    private suspend fun accountSession() =
        OAuthSession(
            did = account,
            handle = Handle("alice.test"),
            pdsUrl = "http://pds.test",
            issuer = "http://pds.test",
            tokenEndpoint = "http://pds.test/oauth/token",
            accessToken = "at",
            refreshToken = "rt",
            expiresAt = Clock.System.now() + 1.hours,
            scope = "atproto",
            dpopKey = DpopKey.generate().serialize(),
        )

    /** The browser comes back signed in, once it was opened. */
    suspend fun finish() {
        opened.await()
        signIns.complete(mapOf("code" to "c1", "state" to asked.await(), "iss" to "https://host.test"))
    }

    /** The athlete comes back to the app with the browser still open, as Android and desktop see it. */
    suspend fun comeBack() {
        opened.await()
        signIns.returnedToApp()
    }

    /** The host refuses the sign-in, once the browser was opened. */
    suspend fun refuse() {
        opened.await()
        signIns.complete(mapOf("error" to "access_denied", "state" to asked.await(), "iss" to "https://host.test"))
    }

    /** The athlete closes the browser before signing in, once it was opened, as iOS reports. */
    suspend fun close() {
        opened.await()
        signIns.browserClosed()
    }
}
