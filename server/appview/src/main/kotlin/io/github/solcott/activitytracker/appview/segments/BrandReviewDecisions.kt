package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.BrandReviews
import io.github.solcott.activitytracker.appview.db.NameReservationOwners
import io.github.solcott.activitytracker.appview.db.Organizations
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.identity.IdentityOperations
import io.github.solcott.activitytracker.appview.identity.NameHolder
import io.github.solcott.activitytracker.appview.identity.ReservationOwner
import io.github.solcott.activitytracker.appview.identity.ReservedNames.Companion.reservedNames
import io.github.solcott.activitytracker.appview.index.backfillVouchesOf
import io.github.solcott.activitytracker.appview.index.isOrganization
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import kotlin.time.Clock
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert

/**
 * A declared brand as the review lists it (admin/segment-tools "Operators review brands"): its handle, name and about (public, its own
 * record and profile), whether its handle is a domain of its own that verifies, the handle of whoever holds a reservation of its name, and
 * the decision on record, if any.
 */
data class BrandEntry(
    val did: String,
    val handle: String,
    val name: String?,
    val about: String?,
    /** Its handle as its own domain while it verifies, else null. */
    val domain: String?,
    /** The name of the reservation its name matches that it doesn't own, or null. */
    val reservedName: String?,
    val decision: String?,
    val decidedDomain: String?,
    val decidedBy: String?,
    val decidedAt: Long?,
) {
    /** Whether an operator has decided for the handle it has now. */
    val decidedNow: Boolean
        get() = decision != null && decidedDomain == reviewDomainOf(handle)

    /** Approve is offered only while its domain verifies and its name isn't reserved for another account. */
    val approvable: Boolean
        get() = domain != null && reservedName == null
}

/** What an operator's decision on a brand did: [reservation] is the reservation approving made, if any. */
sealed interface BrandDecisionResult {
    data class Done(val reservation: Long? = null) : BrandDecisionResult

    /** Refused with a short fixed [reason] and a [message] for the operator. */
    data class Refused(val reason: String, val message: String) : BrandDecisionResult
}

/** The decisions an operator writes on a brand. */
object BrandDecision {
    const val APPROVED = "approved"
    const val DECLINED = "declined"
}

/**
 * Operators' decisions on brands (clubs/organization-accounts, admin/segment-tools): approve for the domain the brand verifies now,
 * reserving its name by default, decline, and revoke an approval (written as declined). Operator data; each decision records who made it
 * and when, and the admin site audits the action itself. A decision is refused when the brand's handle changed since the page showed it.
 */
class BrandReviewDecisions(
    private val db: Database,
    private val domains: ClubDomains,
    private val identity: IdentityOperations,
    private val clock: Clock = Clock.System,
) {
    /** Every declared brand, by handle, with what the review needs. */
    suspend fun entries(): List<BrandEntry> = db.tx {
        val reserved = reservedNames(clock)
        Organizations.join(Actors, JoinType.INNER, Organizations.did, Actors.did)
            .join(BrandReviews, JoinType.LEFT, Organizations.did, BrandReviews.did)
            .selectAll()
            .where { Organizations.kind eq OrganizationKind.BRAND }
            .orderBy(Actors.handle to SortOrder.ASC)
            .map { row ->
                val did = row[Organizations.did]
                val handle = row[Actors.handle]
                val name = row[Actors.displayName]
                BrandEntry(
                    did,
                    handle = handle,
                    name = name,
                    about = row[Organizations.about],
                    domain = domains.of(handle),
                    reservedName = reserved.withheld(name, NameHolder(did, handle))?.name,
                    decision = row.getOrNull(BrandReviews.decision),
                    decidedDomain = row.getOrNull(BrandReviews.domain),
                    decidedBy = row.getOrNull(BrandReviews.decidedBy),
                    decidedAt = row.getOrNull(BrandReviews.decidedAt),
                )
            }
    }

    /**
     * Brands waiting for a decision: none on record for the handle they have now. A brand whose handle is a host's (no domain of its own)
     * never reaches the queue; one whose domain doesn't verify does, with Approve unavailable.
     */
    suspend fun waiting(): List<BrandEntry> =
        entries().filter { !it.decidedNow && (it.handle == Handle.INVALID.value || it.domain != null) }

    /** Brands decided for the handle they have now. */
    suspend fun decided(): List<BrandEntry> = entries().filter { it.decidedNow }

    /**
     * Approves [did] for the domain it verifies now, when [seenHandle] is still its handle, its domain verifies and its name isn't reserved
     * for another account. With [reserve], reserves its name owned by its DID and domain, unless it already owns a reservation of it.
     */
    @Suppress("ReturnCount") // One refusal per rule.
    suspend fun approve(did: String, seenHandle: String?, reserve: Boolean, by: Did): BrandDecisionResult {
        val entry = entryOf(did) ?: return notBrand(did)
        stale(entry, seenHandle)?.let {
            return it
        }
        val domain = entry.domain ?: return BrandDecisionResult.Refused("not-verifying", "${entry.handle} isn't a domain that verifies.")
        if (entry.reservedName != null) {
            return BrandDecisionResult.Refused("name-reserved", "The name ${entry.name} is reserved for another account.")
        }
        decide(did, domain, BrandDecision.APPROVED, by)
        val name = entry.name?.trim()?.takeIf { it.isNotEmpty() }
        val owned = name != null && db.tx { reservedNames(clock).match(name) } != null
        val reservation =
            if (reserve && name != null && !owned) {
                identity.reserve(
                    name,
                    variants = emptyList(),
                    owners =
                        listOf(
                            ReservationOwner(NameReservationOwners.KIND_DID, did),
                            ReservationOwner(NameReservationOwners.KIND_DOMAIN, domain),
                        ),
                    notes = "Brand approved for $domain.",
                    by = by,
                )
            } else {
                null
            }
        return BrandDecisionResult.Done(reservation)
    }

    /** Declines [did] for the handle it has now, when [seenHandle] is still its handle. */
    suspend fun decline(did: String, seenHandle: String?, by: Did): BrandDecisionResult {
        val entry = entryOf(did) ?: return notBrand(did)
        return stale(entry, seenHandle)
            ?: run {
                decide(did, reviewDomainOf(entry.handle) ?: Handle.INVALID.value, BrandDecision.DECLINED, by)
                BrandDecisionResult.Done()
            }
    }

    /** Revokes [did]'s approval for the domain it was approved for, leaving any reservation as it is. */
    suspend fun revoke(did: String, seenHandle: String?, by: Did): BrandDecisionResult {
        val entry = entryOf(did) ?: return notBrand(did)
        val domain = entry.decidedDomain?.takeIf { entry.decision == BrandDecision.APPROVED }
        return stale(entry, seenHandle)
            ?: if (domain == null) {
                BrandDecisionResult.Refused("not-approved", "${entry.handle} isn't approved.")
            } else {
                decide(did, domain, BrandDecision.DECLINED, by)
                BrandDecisionResult.Done()
            }
    }

    private suspend fun entryOf(did: String): BrandEntry? = entries().firstOrNull { it.did == did }

    private fun notBrand(did: String) = BrandDecisionResult.Refused("not-brand", "$did doesn't declare itself a brand.")

    private fun stale(entry: BrandEntry, seenHandle: String?): BrandDecisionResult.Refused? =
        BrandDecisionResult.Refused("stale", "${entry.did}'s handle is now ${entry.handle}: review it again.").takeIf {
            seenHandle == null || !seenHandle.equals(entry.handle, ignoreCase = true)
        }

    private suspend fun decide(did: String, domain: String, decision: String, by: Did) = db.tx { write(did, domain, decision, by) }

    /** Writes the decision; a brand it makes count is newly an organization, so its earlier vouches are read again. */
    private fun JdbcTransaction.write(did: String, domain: String, decision: String, by: Did) {
        val now = clock.now().toEpochMilliseconds()
        val wasOrganization = isOrganization(did)
        BrandReviews.upsert {
            it[BrandReviews.did] = did
            it[BrandReviews.domain] = domain
            it[BrandReviews.decision] = decision
            it[decidedBy] = by.value
            it[decidedAt] = now
        }
        if (!wasOrganization && isOrganization(did)) backfillVouchesOf(did, now)
    }
}
