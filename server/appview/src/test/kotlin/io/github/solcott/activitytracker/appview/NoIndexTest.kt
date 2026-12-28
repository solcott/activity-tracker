package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.auth.ServiceAuthVerifier
import io.ktor.client.request.get
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.Rule

/** Nothing the AppView serves is for search engines (feed/signed-out-pages): every path, a refused one too, says `noindex`. */
class NoIndexTest {
    @get:Rule val h2 = TestH2()
    private val config = AppViewConfig.fromEnv(emptyMap())
    private val verifier = ServiceAuthVerifier(config.serviceDid, keys = { null })

    @Test
    fun everyResponseAsksNotToBeIndexed() = testApplication {
        application { appView(config, h2.db, verifier) }
        for (path in listOf("/.well-known/did.json", "/xrpc/_health", "/profile/alice.test/activity/3kride", "/xrpc/app.nothing.here")) {
            assertEquals("noindex", client.get(path).headers[ROBOTS_HEADER], path)
        }
    }
}
