package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.auth.ServiceAuthVerifier
import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.h2.jdbcx.JdbcDataSource
import org.jetbrains.exposed.v1.jdbc.Database

/** ui/privacy-page: the AppView's public privacy page, readable signed out, with no scripts and no cookies. */
class PrivacyPageTest {
    private val db: Database =
        JdbcDataSource().run {
            setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
            DatabaseFactory.migrate(this)
            Database.connect(this)
        }
    private val verifier = ServiceAuthVerifier("did:web:localhost%3A8081", keys = { null })

    @Test
    fun aSignedOutVisitorGetsThePageAndNoCookies() = testApplication {
        application { appView(AppViewConfig.fromEnv(emptyMap()), db, verifier) }

        val page = client.get("/privacy")
        assertEquals(HttpStatusCode.OK, page.status)
        assertEquals(true, page.contentType()?.match(ContentType.Text.Html))
        assertNull(page.headers[HttpHeaders.SetCookie], "the page sets no cookies")
        val html = page.bodyAsText()
        for (section in
            listOf(
                "What we keep",
                "Public records and private spaces",
                "Who sees what",
                "What the AppView works out",
                "Taking your data with you, or leaving",
            )) {
            assertContains(html, section)
        }
        assertFalse("<script" in html, "no scripts")
        val csp = page.headers["Content-Security-Policy"].orEmpty()
        assertTrue("default-src 'none'" in csp && "script-src" !in csp, "the CSP allows nothing but its stylesheet: $csp")

        val css = client.get("/privacy/privacy.css")
        assertEquals(HttpStatusCode.OK, css.status)
        assertEquals(true, css.contentType()?.match(ContentType.Text.CSS))
        assertNull(css.headers[HttpHeaders.SetCookie])
    }
}
