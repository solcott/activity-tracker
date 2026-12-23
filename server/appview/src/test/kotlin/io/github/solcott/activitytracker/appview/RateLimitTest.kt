package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.auth.ServiceAuthVerifier
import io.github.solcott.activitytracker.appview.ops.RateLimits
import io.github.solcott.activitytracker.lexicon.app.GetProfile
import io.github.solcott.activitytracker.lexicon.atproto.ManagedSpace
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Requests are limited per client address (dev/rate-limits), except services' callbacks, the probes and the admin site. */
class RateLimitTest {
    private val h2 = TestH2()
    private val verifier = ServiceAuthVerifier(AppViewConfig.fromEnv(emptyMap()).serviceDid, keys = { null })

    @AfterTest fun close() = h2.close()

    private fun config(vararg env: Pair<String, String>) = AppViewConfig.fromEnv(mapOf(*env))

    private suspend fun HttpClient.didDoc(forwardedFor: String? = null) =
        get("/.well-known/did.json") { forwardedFor?.let { header("X-Forwarded-For", it) } }

    @Test
    fun onByDefaultFromTheEnvironmentAndOffWhenZero() {
        assertEquals(RateLimits.DEFAULT_PER_MINUTE, config().rateLimits.perMinute)
        assertEquals(0, config("RATE_LIMIT_PER_MINUTE" to "0").rateLimits.perMinute)
        assertEquals(RateLimits.DEFAULT_PER_MINUTE, config("RATE_LIMIT_PER_MINUTE" to "lots").rateLimits.perMinute)
    }

    @Test
    fun aClientPastItsLimitGetsAnXrpcErrorWithRetryAfter() = testApplication {
        application { appView(config("RATE_LIMIT_PER_MINUTE" to "3"), h2.db, verifier) }
        repeat(3) { assertEquals(HttpStatusCode.OK, client.didDoc().status) }
        val limited = client.didDoc()
        assertEquals(HttpStatusCode.TooManyRequests, limited.status)
        assertTrue(""""error":"RateLimitExceeded"""" in limited.bodyAsText(), limited.bodyAsText())
        assertNotNull(limited.headers[HttpHeaders.RetryAfter])
    }

    @Test
    fun servicesCallbacksAndProbesAreNeverLimited() = testApplication {
        application { appView(config("RATE_LIMIT_PER_MINUTE" to "1"), h2.db, verifier) }
        client.didDoc()
        assertEquals(HttpStatusCode.TooManyRequests, client.didDoc().status)
        repeat(5) {
            assertEquals(HttpStatusCode.OK, client.get("/xrpc/_health").status)
            // Unauthenticated, so refused, but by its own check rather than the limiter.
            val access = client.get("/xrpc/${ManagedSpace.CheckAccess.method.nsid}")
            assertNotEquals(HttpStatusCode.TooManyRequests, access.status)
        }
    }

    @Test
    fun behindAProxyEachClientHasItsOwnLimitAndCantSpoofAnother() = testApplication {
        application { appView(config("RATE_LIMIT_PER_MINUTE" to "1", "RATE_LIMIT_FORWARDED_HOPS" to "1"), h2.db, verifier) }
        assertEquals(HttpStatusCode.OK, client.didDoc("203.0.113.7").status)
        assertEquals(HttpStatusCode.OK, client.didDoc("198.51.100.9").status, "another client, through the same proxy")
        // What a client writes left of its own address is ignored: the proxy appended the real one.
        assertEquals(HttpStatusCode.TooManyRequests, client.didDoc("192.0.2.1, 203.0.113.7").status)
    }

    // ---------------------------------------------------------------- Link previews (feed/link-previews)

    @Test
    fun previewsHaveTheirOwnBucketAtTheGeneralLimit() = testApplication {
        application { appView(config("RATE_LIMIT_PER_MINUTE" to "2", "RATE_LIMIT_ANONYMOUS_PER_MINUTE" to "0"), h2.db, verifier) }
        assertEquals(HttpStatusCode.OK, client.get("/profile/nobody.test").status)
        assertEquals(HttpStatusCode.OK, client.get("/preview/site.png").status)
        val limited = client.get("/segment/did:plc:nobody/3kx")
        assertEquals(HttpStatusCode.TooManyRequests, limited.status)
        assertNotNull(limited.headers[HttpHeaders.RetryAfter])
        // A crawler's burst leaves the same address its other calls.
        repeat(2) { assertEquals(HttpStatusCode.OK, client.didDoc().status) }
    }

    @Test
    fun trailPreviewsCountWithTheOtherPreviews() = testApplication {
        application { appView(config("RATE_LIMIT_PER_MINUTE" to "1", "RATE_LIMIT_ANONYMOUS_PER_MINUTE" to "0"), h2.db, verifier) }
        client.get("/trail/did:plc:nobody/3kx")
        assertEquals(HttpStatusCode.TooManyRequests, client.get("/trail/did:plc:nobody/3kx").status)
        assertEquals(HttpStatusCode.OK, client.didDoc().status)
    }

    @Test
    fun behindFlyTheClientIsTheSecondAddressFromTheRight() = testApplication {
        application { appView(config("RATE_LIMIT_PER_MINUTE" to "1", "RATE_LIMIT_FORWARDED_HOPS" to "2"), h2.db, verifier) }
        // Fly appends the client's address, then the app's own.
        assertEquals(HttpStatusCode.OK, client.didDoc("203.0.113.7, 66.241.124.1").status)
        assertEquals(HttpStatusCode.OK, client.didDoc("198.51.100.9, 66.241.124.1").status)
        assertEquals(HttpStatusCode.TooManyRequests, client.didDoc("192.0.2.1, 203.0.113.7, 66.241.124.1").status)
    }

    // ---------------------------------------------------------------- Queries without a viewer (feed/signed-out-pages)

    private suspend fun HttpClient.profileQuery(signedIn: Boolean = false, origin: String? = null) =
        get("/xrpc/${GetProfile.method.nsid}?actor=did:plc:nobody") {
            if (signedIn) header(HttpHeaders.Authorization, "Bearer not-checked-before-the-limiter")
            origin?.let { header(HttpHeaders.Origin, it) }
        }

    @Test
    fun queriesWithoutAViewerHaveTheirOwnLimitFromTheEnvironment() {
        assertEquals(RateLimits.DEFAULT_ANONYMOUS_PER_MINUTE, config().rateLimits.anonymousPerMinute)
        assertEquals(120, RateLimits.DEFAULT_ANONYMOUS_PER_MINUTE)
        assertEquals(0, config("RATE_LIMIT_ANONYMOUS_PER_MINUTE" to "0").rateLimits.anonymousPerMinute)
        assertEquals(0, RateLimits().anonymousPerMinute, "off in AppViewConfig's default, so tests aren't limited")
    }

    @Test
    fun aQueryWithoutAViewerPastItsLimitIsAnsweredLikeAnyLimitWhileSignedInOnesAreServed() = testApplication {
        application { appView(config("RATE_LIMIT_ANONYMOUS_PER_MINUTE" to "3"), h2.db, verifier) }
        repeat(3) { assertNotEquals(HttpStatusCode.TooManyRequests, client.profileQuery(origin = WEB).status) }
        val limited = client.profileQuery(origin = WEB)
        assertEquals(HttpStatusCode.TooManyRequests, limited.status, "the web app's own origin isn't exempt")
        assertTrue(""""error":"RateLimitExceeded"""" in limited.bodyAsText(), limited.bodyAsText())
        assertNotNull(limited.headers[HttpHeaders.RetryAfter])
        assertEquals("*", limited.headers[HttpHeaders.AccessControlAllowOrigin], "the 429 carries CORS headers")

        repeat(5) { assertNotEquals(HttpStatusCode.TooManyRequests, client.profileQuery(signedIn = true).status, "counted apart") }
        assertEquals(HttpStatusCode.OK, client.didDoc().status, "and so is everything else")
    }

    @Test
    fun withTheLimitOffQueriesWithoutAViewerCountWithTheRest() = testApplication {
        application { appView(config("RATE_LIMIT_PER_MINUTE" to "2", "RATE_LIMIT_ANONYMOUS_PER_MINUTE" to "0"), h2.db, verifier) }
        client.profileQuery()
        client.didDoc()
        assertEquals(HttpStatusCode.TooManyRequests, client.profileQuery().status)
    }

    private companion object {
        const val WEB = "https://web.example"
    }
}
