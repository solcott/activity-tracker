package io.github.solcott.activitytracker.appview

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger as LogbackLogger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import io.github.solcott.activitytracker.lexicon.app.SearchSites
import io.ktor.client.request.get
import io.ktor.server.testing.testApplication
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.slf4j.LoggerFactory

/** The call log keeps no query string, so no site search's box around an athlete is logged (sites/venues). */
class CallLogTest : SiteTestBase() {
    private val logback = LoggerFactory.getLogger(CALL_LOG) as LogbackLogger
    private val appender = ListAppender<ILoggingEvent>().apply { start() }

    init {
        logback.level = Level.TRACE
        logback.addAppender(appender)
    }

    @AfterTest
    fun detach() {
        logback.detachAppender(appender)
    }

    @Test
    fun aSiteSearchIsLoggedWithoutItsBox() = testApplication {
        application { appView(config, db, verifier) }
        client.get("/xrpc/${SearchSites.NSID}?minLat=407000000&minLng=-1119000000&maxLat=408000000&maxLng=-1118000000&kinds=venue")
        val lines = appender.list.map { it.formattedMessage }
        assertTrue(lines.any { "/xrpc/${SearchSites.NSID}" in it }, "the call is logged: $lines")
        assertFalse(lines.any { "?" in it || "407000000" in it }, "no query string is logged: $lines")
    }
}
