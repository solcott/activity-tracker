package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.auth.ServiceAuthVerifier
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.options
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Any origin may call the public API, never with credentials, and never the admin site (dev/cross-origin-access). */
class CrossOriginTest {
    private val h2 = TestH2()
    private val verifier = ServiceAuthVerifier(AppViewConfig.fromEnv(emptyMap()).serviceDid, keys = { null })

    @AfterTest fun close() = h2.close()

    private fun config(vararg env: Pair<String, String>) = AppViewConfig.fromEnv(mapOf(*env))

    private suspend fun HttpClient.fromElsewhere(path: String): HttpResponse = get(path) { header(HttpHeaders.Origin, ORIGIN) }

    private suspend fun HttpClient.preflight(path: String, method: String, headers: String? = null): HttpResponse =
        options(path) {
            header(HttpHeaders.Origin, ORIGIN)
            header(HttpHeaders.AccessControlRequestMethod, method)
            headers?.let { header(HttpHeaders.AccessControlRequestHeaders, it) }
        }

    @Test
    fun aPageOnAnyOriginMayReadThePublicApi() = testApplication {
        application { appView(config(), h2.db, verifier) }
        val response = client.fromElsewhere("/.well-known/did.json")
        assertEquals(HttpStatusCode.OK, response.status)
        assertNotNull(response.headers[HttpHeaders.AccessControlAllowOrigin])
        assertNotEquals("true", response.headers[HttpHeaders.AccessControlAllowCredentials])
    }

    @Test
    fun aSignedInPostIsAllowedAndCachedButNeverWithCredentials() = testApplication {
        application { appView(config(), h2.db, verifier) }
        val response = client.preflight("/xrpc/app.activitytracker.feed.getTimeline", "POST", "authorization,content-type")
        assertEquals(HttpStatusCode.OK, response.status)
        assertNotNull(response.headers[HttpHeaders.AccessControlAllowOrigin])
        val methods = response.headers[HttpHeaders.AccessControlAllowMethods].orEmpty()
        assertTrue("POST" in methods, methods)
        val allowed = response.headers[HttpHeaders.AccessControlAllowHeaders].orEmpty().lowercase()
        assertTrue("authorization" in allowed && "content-type" in allowed, allowed)
        assertNotEquals("true", response.headers[HttpHeaders.AccessControlAllowCredentials])
        val maxAge = response.headers[HttpHeaders.AccessControlMaxAge]?.toIntOrNull()
        assertTrue(maxAge != null && maxAge >= MIN_MAX_AGE, "max age $maxAge")
    }

    @Test
    fun aMethodClientsNeverUseIsRefused() = testApplication {
        application { appView(config(), h2.db, verifier) }
        val response = client.preflight("/xrpc/app.activitytracker.feed.getTimeline", "DELETE")
        assertNull(response.headers[HttpHeaders.AccessControlAllowOrigin])
    }

    @Test
    fun aRateLimitedPageCanReadHowLongToWait() = testApplication {
        application { appView(config("RATE_LIMIT_PER_MINUTE" to "1"), h2.db, verifier) }
        client.fromElsewhere("/.well-known/did.json")
        val limited = client.fromElsewhere("/.well-known/did.json")
        assertEquals(HttpStatusCode.TooManyRequests, limited.status)
        assertNotNull(limited.headers[HttpHeaders.AccessControlAllowOrigin], "a 429 the page can't read at all")
        val exposed = limited.headers[HttpHeaders.AccessControlExposeHeaders].orEmpty().lowercase()
        assertTrue("retry-after" in exposed, exposed)
    }

    @Test
    fun aPageOnAnyOriginMayReadAnActivitysPreview() = testApplication {
        // The web app reads the card for a Bluesky post from the preview page, cross-origin (feed/bluesky-cross-post).
        application { appView(config(), h2.db, verifier) }
        val response = client.fromElsewhere("/profile/did:plc:alice/activity/3kabcdefghi22")
        assertEquals(HttpStatusCode.OK, response.status)
        assertNotNull(response.headers[HttpHeaders.AccessControlAllowOrigin])
        assertNotEquals("true", response.headers[HttpHeaders.AccessControlAllowCredentials])
    }

    @Test
    fun theAdminSiteGetsNoCrossOriginAccess() = testApplication {
        application { appView(config(), h2.db, verifier) }
        assertNull(client.fromElsewhere("/admin").headers[HttpHeaders.AccessControlAllowOrigin])
        assertNull(client.preflight("/admin", "GET").headers[HttpHeaders.AccessControlAllowOrigin])
    }

    private companion object {
        const val ORIGIN = "https://other-client.example"
        const val MIN_MAX_AGE = 600
    }
}
