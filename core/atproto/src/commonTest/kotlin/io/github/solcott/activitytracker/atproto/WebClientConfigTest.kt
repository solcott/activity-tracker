package io.github.solcott.activitytracker.atproto

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Which OAuth client the web app signs in as for its page origin (auth/web-client). */
class WebClientConfigTest {
    private val appView = "https://appview.example"

    @Test
    fun loopbackOriginsAreTheLoopbackClient() {
        for (origin in listOf("http://127.0.0.1:8080", "http://[::1]:8080")) {
            val client = OAuthClientConfig.forWebOrigin(origin, appView)
            assertTrue(client.clientId.startsWith("http://localhost?redirect_uri="), origin)
            assertEquals("$origin/", client.redirectUri)
        }
    }

    @Test
    fun anyOtherOriginIsTheHostedWebClient() {
        val client = OAuthClientConfig.forWebOrigin("https://web-dev.example.com", "$appView/")
        assertEquals("$appView/oauth/web-client-metadata.json", client.clientId)
        assertEquals("https://web-dev.example.com/", client.redirectUri)
        assertEquals(OAuthClientConfig.DEFAULT_SCOPE, client.scope)
    }
}
