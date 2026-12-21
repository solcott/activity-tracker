package io.github.solcott.activitytracker.data.auth

import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.data.appLoopback
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

/** auth/handle-typeahead (design D6): only a lookup that answered "no account" is Missing. */
class HandleCheckTest {
    private val json = headersOf("Content-Type", "application/json")

    private fun check(network: MockRequestHandler): HandleCheck {
        val http = HttpClient(MockEngine(network)) { expectSuccess = false }
        val config =
            AtprotoConfig(
                plcUrl = "http://localhost:2582",
                handleResolverUrl = "http://localhost:2583",
                appViewUrl = "http://localhost:8081",
                appViewDid = "did:web:localhost%3A8081",
                oauth = OAuthClientConfig.appLoopback("http://127.0.0.1:8080/"),
            )
        return HandleCheck(IdentityResolver(http, config))
    }

    @Test
    fun aHandleThatResolvesIsFound() = runTest {
        val check = check { respond("""{"did":"did:plc:alice"}""", HttpStatusCode.OK, json) }
        assertEquals(HandleCheck.Result.Found, check.check("@Alice.Test "))
    }

    @Test
    fun aHandleTheResolverDoesntKnowIsMissing() = runTest {
        val check = check { request ->
            if (request.url.encodedPath.endsWith("/com.atproto.identity.resolveHandle")) {
                respond("""{"error":"InvalidRequest","message":"Unable to resolve handle"}""", HttpStatusCode.BadRequest, json)
            } else {
                respond("", HttpStatusCode.NotFound)
            }
        }
        assertEquals(HandleCheck.Result.Missing, check.check("nobody.test"))
    }

    @Test
    fun aDeviceThatCantAskIsNeverToldMissing() = runTest {
        val check = check { throw IOException("offline") }
        assertEquals(HandleCheck.Result.Unknown, check.check("alice.test"))
    }

    @Test
    fun onlyAFullLookingHandleIsWorthChecking() {
        assertTrue(HandleCheck.looksLikeHandle("alice.test"))
        assertTrue(HandleCheck.looksLikeHandle("@alice.bsky.social"))
        assertFalse(HandleCheck.looksLikeHandle("alice"))
        assertFalse(HandleCheck.looksLikeHandle("alice."))
        assertFalse(HandleCheck.looksLikeHandle("alice test.com"))
        assertFalse(HandleCheck.looksLikeHandle("did:plc:alice.x"))
    }
}
