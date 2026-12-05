package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.XrpcError
import io.github.solcott.activitytracker.appview.api.respondXrpcError
import io.github.solcott.activitytracker.appview.auth.AuthException
import io.github.solcott.activitytracker.appview.moderation.OzoneClient
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.header
import org.slf4j.LoggerFactory

/** XRPC error bodies for the rate limiter's 429 and for exceptions a route doesn't map itself. */
internal fun Application.installStatusPages() {
    install(StatusPages) {
        // The rate limiter answers a bare 429 (dev/rate-limits); XRPC clients read the error from the body. It answers before routing
        // reaches the CORS route in `appView`, so the 429 carries that policy's headers here, or a web client couldn't read it at all
        // (dev/cross-origin-access). `/admin` is never limited, so this never reaches it.
        status(HttpStatusCode.TooManyRequests) { call, status ->
            if (call.request.headers[HttpHeaders.Origin] != null) {
                call.response.header(HttpHeaders.AccessControlAllowOrigin, "*")
                call.response.header(HttpHeaders.AccessControlExposeHeaders, HttpHeaders.RetryAfter)
            }
            call.respondXrpcError(status.value, "RateLimitExceeded", "Too many requests; retry after the Retry-After seconds")
        }
        exception<XrpcError> { call, e -> call.respondXrpcError(e.status, e.error, e.message) }
        // The moderator routes refuse rather than serve when the labeler can't be asked.
        exception<OzoneClient.LabelerUnavailable> { call, e ->
            LoggerFactory.getLogger("AppView").warn("Labeler unavailable: {}", e.message)
            call.respondXrpcError(HttpStatusCode.ServiceUnavailable.value, "LabelerUnavailable", "The labeler can't be reached")
        }
        exception<AuthException> { call, e ->
            call.respondXrpcError(HttpStatusCode.Unauthorized.value, "AuthenticationRequired", e.message)
        }
        exception<Throwable> { call, e ->
            LoggerFactory.getLogger("AppView").error("Unhandled error", e)
            call.respondXrpcError(HttpStatusCode.InternalServerError.value, "InternalServerError", null)
        }
    }
}
