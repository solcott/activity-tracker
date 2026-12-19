package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.feed.AnonymousAppView
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetComments
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/** feed/signed-out-pages: the anonymous read path never sends credentials, and answers `NotFound` as null. */
class AnonymousAppViewTest {
    private val did = Did("did:plc:alice")
    private val uri = AtUri.of(did, Nsid.FEED_ACTIVITY, "3kride")
    private val requests = mutableListOf<HttpRequestData>()

    /** What the AppView answers: the activity, `NotFound`, or a server error. */
    private var answer = "found"

    private val view =
        ActivityView(
            uri = uri,
            cid = Cid("bafyride"),
            author = ProfileViewBasic(did = did, handle = Handle("alice.test")),
            record =
                ActivityRecord(
                    "ride",
                    startedAt = Instant.parse("2026-03-05T08:00:00Z"),
                    elapsedTime = 1800,
                    createdAt = Instant.parse("2026-03-05T09:00:00Z"),
                ),
            likeCount = 2,
            commentCount = 1,
            indexedAt = Instant.parse("2026-03-05T09:00:00Z"),
        )

    private val http =
        HttpClient(
            MockEngine { request ->
                requests += request
                val json = headersOf(HttpHeaders.ContentType, "application/json")
                when (answer) {
                    "found" ->
                        when (request.url.encodedPath) {
                            "/xrpc/${GetActivity.NSID}" ->
                                respond(AtJson.encodeToString(GetActivity.Output.serializer(), GetActivity.Output(view)), headers = json)
                            "/xrpc/${GetComments.NSID}" ->
                                respond(
                                    AtJson.encodeToString(GetComments.Output.serializer(), GetComments.Output(uri, comments = emptyList())),
                                    headers = json,
                                )
                            else -> respond("""{"error":"NotFound","message":"no"}""", HttpStatusCode.BadRequest, json)
                        }
                    "missing" -> respond("""{"error":"NotFound","message":"no"}""", HttpStatusCode.BadRequest, json)
                    else -> respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                }
            },
        )

    private val appView =
        AnonymousAppView(
            http,
            AtprotoConfig(
                "http://plc.test",
                null,
                "http://appview.test",
                "did:web:appview.test",
                OAuthClientConfig.appLoopback("http://127.0.0.1/"),
            ),
        )

    @Test
    fun readsCarryNoCredentials() = runTest {
        assertEquals(uri, appView.activity(uri)?.uri)
        appView.streams(uri)
        appView.comments(uri)
        appView.post(AtUri.of(did, Nsid.FEED_POST, "3kpost"))
        assertEquals(4, requests.size)
        requests.forEach { request ->
            assertEquals("appview.test", request.url.host)
            assertNull(request.headers[HttpHeaders.Authorization], "${request.url} carried Authorization")
            assertTrue(request.headers.names().none { it.equals("DPoP", ignoreCase = true) }, "${request.url} carried DPoP")
        }
    }

    @Test
    fun notFoundIsNull() = runTest {
        answer = "missing"
        assertNull(appView.activity(uri))
        assertNull(appView.streams(uri))
        assertNull(appView.comments(uri))
        assertNull(appView.post(AtUri.of(did, Nsid.FEED_POST, "3kpost")))
    }

    @Test
    fun otherFailuresThrow() = runTest {
        answer = "broken"
        assertFailsWith<XrpcException> { appView.activity(uri) }
    }
}
