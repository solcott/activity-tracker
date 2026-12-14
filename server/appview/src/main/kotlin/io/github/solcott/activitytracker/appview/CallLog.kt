package io.github.solcott.activitytracker.appview

import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import org.slf4j.LoggerFactory

/** The logger every served call is logged to. */
internal const val CALL_LOG = "appview.calls"

/**
 * Logs each call's status, method and path, never its query string: queries carry what a client asks about, such as a site search's box
 * around where an athlete is (sites/venues), which no log may keep.
 */
internal fun Application.installCallLogging() {
    install(CallLogging) {
        logger = LoggerFactory.getLogger(CALL_LOG)
        format { call -> "${call.response.status() ?: "Unhandled"}: ${call.request.httpMethod.value} - ${call.request.path()}" }
    }
}
