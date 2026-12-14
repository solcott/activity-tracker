package io.github.solcott.activitytracker.appview.auth

import io.github.solcott.activitytracker.appview.boundedCache
import io.github.solcott.activitytracker.atproto.identity.IdentityRateLimitedException
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.identity.isResolvableDid
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import java.util.Base64
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Verifies inter-service auth JWTs: issued by the user's PDS via `getServiceAuth` (direct calls), attached by the PDS when proxying
 * (`atproto-proxy`), or sent by a space authority's PDS to the managing app. Returns the issuing account's DID. Tokens must be addressed to
 * one of [audiences]: keep each purpose in its own verifier, so a token minted for one can't be replayed on another's routes.
 */
class ServiceAuthVerifier
private constructor(
    private val audiences: Set<String>,
    private val keys: suspend (Did) -> String?,
    /** [keys] past any cache, for the one retry after a signature fails (a rotated key). */
    private val freshKeys: suspend (Did) -> String?,
    private val clock: Clock,
    private val caches: KeyCaches,
) {
    constructor(
        audiences: Set<String>,
        keys: suspend (Did) -> String?,
        clock: Clock = Clock.System,
        freshKeys: suspend (Did) -> String? = keys,
    ) : this(audiences, keys, freshKeys, clock, KeyCaches(clock))

    /** The AppView's own routes: tokens addressed to [serviceDid] or one of [extraAudiences]. */
    constructor(
        serviceDid: String,
        keys: suspend (Did) -> String?,
        clock: Clock = Clock.System,
        extraAudiences: Set<String> = emptySet(),
        freshKeys: suspend (Did) -> String? = keys,
    ) : this(appViewAudiences(serviceDid, extraAudiences), keys, clock, freshKeys)

    /**
     * Keys from [resolver]'s documents, always fetched afresh ([IdentityResolver.refreshDid]): this verifier caches each key itself, so a
     * rotated key stops verifying within [KEY_TTL] rather than [KEY_TTL] plus however old the resolver's cached document was.
     */
    constructor(
        serviceDid: String,
        resolver: IdentityResolver,
        extraAudiences: Set<String> = emptySet(),
    ) : this(serviceDid, { did -> resolver.refreshDid(did).signingKey }, extraAudiences = extraAudiences)

    /**
     * Keys by account, each reused for [KEY_TTL] after it was looked up, so a rotated key stops verifying soon after; DIDs whose key
     * couldn't be looked up, refused for [FAILED_TTL] without another lookup; and DIDs whose key was fetched afresh after a failed
     * signature, which aren't again for [REFETCH_INTERVAL], so tokens with bad signatures can't each send a lookup to the PLC directory.
     * Anyone can make DIDs (did:web on a wildcard domain), so all three are bounded. Verifiers made by [forAudiences] share them.
     */
    private class KeyCaches(clock: Clock) {
        val keys = boundedCache<Did, SigningKey>(MAX_CACHED_KEYS, KEY_TTL, clock)
        val failed = boundedCache<Did, Unit>(MAX_CACHED_KEYS, FAILED_TTL, clock)
        val refetched = boundedCache<Did, Unit>(MAX_CACHED_KEYS, REFETCH_INTERVAL, clock)
    }

    /** A verifier with the same keys, clock and caches that accepts only [audiences]. */
    fun forAudiences(audiences: Set<String>) = ServiceAuthVerifier(audiences, keys, freshKeys, clock, caches)

    /**
     * Forgets [did]'s key, after an `#identity` event says its document changed, and lets the next bad signature fetch it afresh at once:
     * tokens with bad signatures someone sent for [did] just before can't keep its rotated key from verifying until [REFETCH_INTERVAL]
     * ends.
     */
    fun forget(did: Did) {
        caches.keys.invalidate(did)
        caches.failed.invalidate(did)
        caches.refetched.invalidate(did)
    }

    suspend fun verify(token: String, nsid: String): Did {
        val parts = token.split('.')
        if (parts.size != JWT_PARTS) throw AuthException("Malformed JWT")
        val (header, payload) = parts.take(2).map(::decodeJson)
        val did = issuer(payload, nsid)
        val signature = runCatching { Base64.getUrlDecoder().decode(parts[2]) }.getOrElse { throw AuthException("Bad signature") }
        verifySigned(did, header.string("alg"), "${parts[0]}.${parts[1]}".toByteArray(), signature)
        return did
    }

    /** Checks the claims and returns the issuing account. */
    private fun issuer(payload: JsonObject, nsid: String): Did {
        val iss = payload.string("iss")
        val did = iss?.let { runCatching { Did(it.substringBefore('#')) }.getOrNull() }?.takeIf { isResolvableDid(it.value) }
        val exp = payload["exp"]?.jsonPrimitive?.longOrNull
        val lxm = payload.string("lxm")
        val failure =
            when {
                iss == null -> "Missing iss"
                did == null -> "Bad iss"
                payload.string("aud") !in audiences -> "Wrong audience"
                exp == null -> "Missing exp"
                exp < clock.now().epochSeconds -> "Token expired"
                // A PDS issues service tokens for at most an hour; a longer one would outlive a revoked key or session.
                exp - clock.now().epochSeconds > MAX_LIFETIME.inWholeSeconds -> "Token lifetime too long"
                lxm != nsid -> "Token not valid for $nsid"
                else -> return did
            }
        throw AuthException(failure)
    }

    private suspend fun verifySigned(did: Did, alg: String?, data: ByteArray, signature: ByteArray) {
        // Retry once with a freshly resolved key in case the account rotated its signing key, at most once per DID per REFETCH_INTERVAL.
        for (fresh in listOf(false, true)) {
            if (fresh && caches.refetched.getIfPresent(did) != null) break
            val key = signingKey(did, fresh)
            if (alg == key.curve.jwtAlg && key.verifies(data, signature)) return
            if (fresh && alg != key.curve.jwtAlg) throw AuthException("Algorithm $alg does not match key")
        }
        throw AuthException("Invalid signature")
    }

    /**
     * [did]'s key, from the cache unless [fresh]. A DID whose lookup failed recently is refused without another lookup; one refused only
     * because the PLC directory asked to slow down (a 429) isn't, so it verifies again as soon as that pause ends.
     */
    private suspend fun signingKey(did: Did, fresh: Boolean): SigningKey {
        if (!fresh)
            caches.keys.getIfPresent(did)?.let {
                return it
            }
        if (caches.failed.getIfPresent(did) != null) throw AuthException("No signing key for $did")
        if (fresh) caches.refetched.put(did, Unit)
        val lookup = runSuspendCatching { (if (fresh) freshKeys else keys)(did)?.let(Multikey::decode) }
        val key = lookup.getOrNull()
        if (key == null) {
            // Only the PLC directory's pause is shared and bounded (`PlcPacing`); a did:web host that answers 429 is just a failed lookup.
            val paused = lookup.exceptionOrNull() is IdentityRateLimitedException && did.method == "plc"
            if (!paused) caches.failed.put(did, Unit)
            throw AuthException("No signing key for $did")
        }
        caches.failed.invalidate(did)
        caches.keys.put(did, key)
        return key
    }

    private fun decodeJson(segment: String): JsonObject = runCatching {
        AtJson.parseToJsonElement(Base64.getUrlDecoder().decode(segment).decodeToString()).jsonObject
    }
        .getOrElse { throw AuthException("Malformed JWT") }

    private fun JsonObject.string(key: String) = this[key]?.jsonPrimitive?.content

    companion object {
        /** Each of [serviceDid] and [extraAudiences], bare or with the `#activity_appview` service fragment. */
        fun appViewAudiences(serviceDid: String, extraAudiences: Set<String> = emptySet()): Set<String> =
            (extraAudiences + serviceDid).flatMap { listOf(it, "$it#activity_appview") }.toSet()

        private const val JWT_PARTS = 3
        private const val MAX_CACHED_KEYS = 10_000L
        private val KEY_TTL = 10.minutes
        private val FAILED_TTL = 5.minutes
        private val REFETCH_INTERVAL = 1.minutes
        private val MAX_LIFETIME = 1.hours
    }
}

class AuthException(message: String) : Exception(message)
