package io.github.solcott.activitytracker.data.auth

import co.touchlab.kermit.ExperimentalKermitApi
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.TestLogWriter
import co.touchlab.kermit.loggerConfigInit
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.data.appLoopback
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.BskyActorSuggestion
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

/** auth/handle-typeahead: Bluesky's search is asked only while the device's setting is on, and never fails sign-in's list. */
@OptIn(ExperimentalKermitApi::class)
class BlueskyPublicAppViewTest {
    private val db = inMemoryDatabase()
    private val setting = BlueskySearchSetting(db)
    private val requests = mutableListOf<Url>()

    private fun appView(network: MockRequestHandler): BlueskyPublicAppView {
        val http =
            HttpClient(
                MockEngine { request ->
                    requests += request.url
                    network(request)
                },
            ) {
                expectSuccess = false
            }
        val config =
            AtprotoConfig(
                plcUrl = "http://localhost:2582",
                handleResolverUrl = null,
                appViewUrl = "http://localhost:8081",
                appViewDid = "did:web:localhost%3A8081",
                oauth = OAuthClientConfig.appLoopback("http://127.0.0.1:8080/"),
                bskyPublicAppViewUrl = "https://bsky.mock",
            )
        return BlueskyPublicAppView(http, config, setting, Logger(loggerConfigInit(TestLogWriter(Severity.Verbose))))
    }

    private val answers: MockRequestHandler = {
        respond(
            """{"actors":[{"did":"did:plc:abc","handle":"alice.bsky.social","displayName":"Alice","viewer":{"muted":false}}]}""",
            headers = headersOf("Content-Type", "application/json"),
        )
    }

    @Test
    fun asksNothingWhileOff() = runTest {
        assertEquals(BlueskySuggestions.Off, appView(answers).suggest("ali"))
        assertTrue(requests.isEmpty())
    }

    @Test
    fun asksBlueskyWhenOn() = runTest {
        setting.set(true)
        val result = appView(answers).suggest("ali")
        assertEquals(
            BlueskySuggestions.Found(listOf(BskyActorSuggestion(Did("did:plc:abc"), Handle("alice.bsky.social"), displayName = "Alice"))),
            result,
        )
        val url = requests.single()
        assertEquals("bsky.mock", url.host)
        assertEquals("/xrpc/app.bsky.actor.searchActorsTypeahead", url.encodedPath)
        assertEquals("ali", url.parameters["q"])
        assertEquals("8", url.parameters["limit"])

        setting.set(false)
        assertEquals(BlueskySuggestions.Off, appView(answers).suggest("ali"))
        assertEquals(1, requests.size, "turned off, nothing more is sent")
    }

    @Test
    fun aRateLimitOrNoConnectionIsUnavailable() = runTest {
        setting.set(true)
        val limited = appView { respond("""{"error":"RateLimitExceeded"}""", HttpStatusCode.TooManyRequests) }
        assertEquals(BlueskySuggestions.Unavailable, limited.suggest("ali"))
        val unreachable = appView { throw IOException("unreachable") }
        assertEquals(BlueskySuggestions.Unavailable, unreachable.suggest("ali"))
    }
}
