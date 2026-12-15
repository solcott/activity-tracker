package io.github.solcott.activitytracker.appview.identity

import com.github.benmanes.caffeine.cache.Cache
import io.github.solcott.activitytracker.appview.boundedCache
import io.github.solcott.activitytracker.appview.db.TrustedVerifierKinds
import io.github.solcott.activitytracker.appview.db.TrustedVerifiers
import io.github.solcott.activitytracker.appview.segments.Boundary
import io.github.solcott.activitytracker.appview.segments.ClubDomains
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * A trusted verifier whose vouches count (clubs/delegated-verification): the kinds they may cover, its region, and how many levels down
 * they may delegate (0 or 1), with its place in the operator's order and the name the operator gave it.
 */
data class VouchTrust(
    val did: String,
    val name: String,
    val position: Int,
    val kinds: Set<String>,
    val depth: Int,
    val regionName: String?,
    val region: Boundary?,
) {
    /** Whether it has a region, even one whose stored GeoJSON no longer reads: then nothing lies in it. */
    val regional: Boolean
        get() = regionName != null

    /** Whether a subject at [where] lies in its region: anywhere when it has none; never with no location under one. */
    fun admits(where: io.github.solcott.activitytracker.location.GeoPoint?): Boolean =
        !regional || (where != null && region?.holds(where) == true)
}

/**
 * The trusted verifiers whose vouches count, by DID, and the host domains a root's handle must not be under: cached per database for
 * [ReservedNames.REFRESH] and dropped on each operator change ([invalidate]), so parsing a region's boundary isn't paid per view.
 */
object VouchTrusts {
    private val cache: Cache<Database, Map<String, VouchTrust>> =
        boundedCache(ReservedNames.MAX_DATABASES, ttl = ReservedNames.REFRESH, weakKeys = true)
    private val hostDomains: Cache<Database, ClubDomains> = boundedCache(ReservedNames.MAX_DATABASES, weakKeys = true)

    /** Sets the host domains [db]'s AppView serves under, which a root verifier's own domain must not be (its `ClubDomains`). */
    fun register(db: Database, domains: ClubDomains) {
        hostDomains.put(db, domains)
    }

    /** The host domains registered for this transaction's database; [ClubDomains.ANY] when none were. */
    fun JdbcTransaction.domains(): ClubDomains = hostDomains.getIfPresent(db) ?: ClubDomains.ANY

    /** This database's vouching trusts: loaded at first use, again after [invalidate] and at most [ReservedNames.REFRESH] after. */
    fun JdbcTransaction.loadedTrusts(): Map<String, VouchTrust> = cache.get(db) { load() }

    /** Drops [db]'s copy, so the next read loads the trusts again. */
    fun invalidate(db: Database) {
        cache.invalidate(db)
    }

    private fun JdbcTransaction.load(): Map<String, VouchTrust> {
        val kinds = TrustedVerifierKinds.selectAll().groupBy({ it[TrustedVerifierKinds.did] }) { it[TrustedVerifierKinds.kind] }
        return TrustedVerifiers.select(
                TrustedVerifiers.did,
                TrustedVerifiers.shownName,
                TrustedVerifiers.position,
                TrustedVerifiers.vouchDepth,
                TrustedVerifiers.vouchBoundary,
                TrustedVerifiers.vouchBoundaryName,
            )
            .where { TrustedVerifiers.vouchDepth.isNotNull() }
            .orderBy(TrustedVerifiers.position to SortOrder.ASC)
            .associate { row ->
                val did = row[TrustedVerifiers.did]
                did to
                    VouchTrust(
                        did = did,
                        name = row[TrustedVerifiers.shownName],
                        position = row[TrustedVerifiers.position],
                        kinds = kinds[did].orEmpty().toSet(),
                        depth = row[TrustedVerifiers.vouchDepth] ?: 0,
                        regionName = row[TrustedVerifiers.vouchBoundaryName]?.takeIf { row[TrustedVerifiers.vouchBoundary] != null },
                        region = row[TrustedVerifiers.vouchBoundary]?.let(Boundary::of),
                    )
            }
    }
}
