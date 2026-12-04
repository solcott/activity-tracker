package io.github.solcott.activitytracker.appview.ops

import io.github.solcott.activitytracker.lexicon.atproto.ManagedSpace
import io.github.solcott.activitytracker.lexicon.atproto.Space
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
data class RateLimits(val perMinute: Int = 0, val forwardedHops: Int = 0) {
    companion object {
        /** `RATE_LIMIT_PER_MINUTE` (0 turns limiting off; default [DEFAULT_PER_MINUTE]) and `RATE_LIMIT_FORWARDED_HOPS` (default 0). */
        fun fromEnv(env: Map<String, String>): RateLimits =
            RateLimits(
                perMinute = env["RATE_LIMIT_PER_MINUTE"]?.trim()?.toIntOrNull()?.takeIf { it >= 0 } ?: DEFAULT_PER_MINUTE,
                forwardedHops = env["RATE_LIMIT_FORWARDED_HOPS"]?.trim()?.toIntOrNull()?.takeIf { it >= 0 } ?: 0,
            )

        /** Twenty a second, sustained: far above what one person's app sends, so only a flood or a scraper meets it. */
        const val DEFAULT_PER_MINUTE = 1200
    }
}

/**
 * Limits every route by client address under [limits] (dev/rate-limits), except calls that come from services rather than people and would
 * otherwise be limited together: an athlete's PDS asking `checkAccess` for every one of its users, and the space host's
 * `confirmRegistration` and `notifySpaceUpdate`. The probes and the admin site (signed in, a few people) aren't limited either. A limited
 * request is answered `429 RateLimitExceeded` with `Retry-After` (the XRPC error body comes from the status page in `appView`).
 */
fun Application.installRateLimits(limits: RateLimits) {
    if (limits.perMinute <= 0) return
    install(RateLimit) {
        global {
            requestKey { call -> if (exempt(call.request.local.uri)) Exempt else clientAddress(call, limits.forwardedHops) }
            rateLimiter { _, key ->
                if (key == Exempt) RateLimiter.Unlimited else RateLimiter.default(limit = limits.perMinute, refillPeriod = 1.minutes)
            }
        }
    }
}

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
