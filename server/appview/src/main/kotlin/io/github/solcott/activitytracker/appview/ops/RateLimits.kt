package io.github.solcott.activitytracker.appview.ops

import io.github.solcott.activitytracker.lexicon.atproto.ManagedSpace
import io.github.solcott.activitytracker.lexicon.atproto.Space
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.plugins.origin
import io.ktor.server.plugins.ratelimit.RateLimit
import io.ktor.server.plugins.ratelimit.RateLimiter
import kotlin.time.Duration.Companion.minutes

/**
 * How many requests each client may make (dev/rate-limits): [perMinute] requests a minute per client address, refilled each minute and
 * allowed in one burst, or no limit at all when it's 0 (the default here, so tests are never limited; `fromEnv` turns it on).
 *
 * The client's address is the connection's peer, unless [forwardedHops] reverse proxies the operator runs sit in front: then it's the
 * address the outermost of them saw, counted from the right of `X-Forwarded-For`, which each proxy appends to. Entries left of that came
 * from the client and could say anything, so they're never read. Only the limiter reads the header; the request's origin is left alone.
 */
data class RateLimits(val perMinute: Int = 0, val forwardedHops: Int = 0, val anonymousPerMinute: Int = 0) {
    companion object {
        /**
         * `RATE_LIMIT_PER_MINUTE` (0 turns limiting off; default [DEFAULT_PER_MINUTE]), `RATE_LIMIT_ANONYMOUS_PER_MINUTE` (queries without
         * a viewer, 0 leaving them under the general limit; default [DEFAULT_ANONYMOUS_PER_MINUTE]) and `RATE_LIMIT_FORWARDED_HOPS`
         * (default 0).
         */
        fun fromEnv(env: Map<String, String>): RateLimits =
            RateLimits(
                perMinute = env.count("RATE_LIMIT_PER_MINUTE") ?: DEFAULT_PER_MINUTE,
                forwardedHops = env.count("RATE_LIMIT_FORWARDED_HOPS") ?: 0,
                anonymousPerMinute = env.count("RATE_LIMIT_ANONYMOUS_PER_MINUTE") ?: DEFAULT_ANONYMOUS_PER_MINUTE,
            )

        private fun Map<String, String>.count(name: String): Int? = this[name]?.trim()?.toIntOrNull()?.takeIf { it >= 0 }

        /** Twenty a second, sustained: far above what one person's app sends, so only a flood or a scraper meets it. */
        const val DEFAULT_PER_MINUTE = 1200

        /**
         * Two a second for queries without a viewer (feed/signed-out-pages): a visitor reading a shared page sends a handful, so only bulk
         * reading of Public data meets it.
         */
        const val DEFAULT_ANONYMOUS_PER_MINUTE = 120
    }
}

/**
 * Limits every route by client address under [limits] (dev/rate-limits), except calls that come from services rather than people and would
 * otherwise be limited together: an athlete's PDS asking `checkAccess` for every one of its users, and the space host's
 * `confirmRegistration` and `notifySpaceUpdate`. The probes and the admin site (signed in, a few people) aren't limited either. Queries
 * without a viewer (`GET /xrpc/…` with no `Authorization`) count apart, against [RateLimits.anonymousPerMinute], whatever their `Origin`,
 * the web app's included; with that 0 they count with the rest. Link preview pages and images count apart too, at the general limit. A
 * limited request is answered `429 RateLimitExceeded` with `Retry-After` (the XRPC error body comes from the status page in `appView`).
 */
fun Application.installRateLimits(limits: RateLimits) {
    if (limits.perMinute <= 0 && limits.anonymousPerMinute <= 0) return
    install(RateLimit) {
        global {
            requestKey { call ->
                when {
                    exempt(call.request.local.uri) -> Exempt
                    limits.anonymousPerMinute > 0 && anonymousQuery(call) -> Anonymous(clientAddress(call, limits.forwardedHops))
                    limits.perMinute > 0 && previewRequest(call) -> Preview(clientAddress(call, limits.forwardedHops))
                    limits.perMinute > 0 -> clientAddress(call, limits.forwardedHops)
                    else -> Exempt
                }
            }
            rateLimiter { _, key ->
                when (key) {
                    Exempt -> RateLimiter.Unlimited
                    is Anonymous -> RateLimiter.default(limit = limits.anonymousPerMinute, refillPeriod = 1.minutes)
                    // Sized as the public image routes are, the general limit, but apart from it (feed/link-previews).
                    is Preview -> RateLimiter.default(limit = limits.perMinute, refillPeriod = 1.minutes)
                    else -> RateLimiter.default(limit = limits.perMinute, refillPeriod = 1.minutes)
                }
            }
        }
    }
}

/** A client address's link preview pages and images, counted apart so a crawler's burst can't use up its XRPC calls. */
private data class Preview(val address: String)

/** A link preview page (`/profile/…`, `/segment/…`, `/trail/…`) or image (`/preview/…`; feed/link-previews). */
internal fun previewRequest(call: ApplicationCall): Boolean {
    val path = call.request.local.uri.substringBefore('?')
    return call.request.local.method == HttpMethod.Get && PREVIEW_PREFIXES.any(path::startsWith)
}

private val PREVIEW_PREFIXES = listOf("/profile/", "/segment/", "/trail/", "/preview/")

/** A client address's queries without a viewer, counted apart from its other requests. */
private data class Anonymous(val address: String)

/** A query (`GET /xrpc/…`) carrying no service auth: from a visitor who isn't signed in, or anything reading as one. */
internal fun anonymousQuery(call: ApplicationCall): Boolean =
    call.request.local.method == HttpMethod.Get &&
        call.request.local.uri.startsWith("/xrpc/") &&
        call.request.headers[HttpHeaders.Authorization] == null

/** The key every exempt call shares, given no limit. */
private object Exempt

/** The client's address as [hops] trusted proxies report it; the connection's peer with none, or with fewer entries than proxies. */
internal fun clientAddress(call: ApplicationCall, hops: Int): String {
    val peer = call.request.origin.remoteAddress
    if (hops == 0) return peer
    val forwarded = call.request.headers.getAll("X-Forwarded-For").orEmpty().flatMap { it.split(',') }.map { it.trim() }
    return forwarded.getOrNull(forwarded.size - hops)?.takeIf { it.isNotEmpty() } ?: peer
}

internal fun exempt(uri: String): Boolean {
    val path = uri.substringBefore('?')
    return path == "/admin" || path.startsWith("/admin/") || path in EXEMPT_PATHS
}

private val EXEMPT_PATHS =
    setOf(
        "/xrpc/_health",
        "/xrpc/_ready",
        "/xrpc/${ManagedSpace.CheckAccess.method.nsid}",
        "/xrpc/${Space.ConfirmRegistration.method.nsid}",
        "/xrpc/${Space.NotifySpaceUpdate.method.nsid}",
    )
