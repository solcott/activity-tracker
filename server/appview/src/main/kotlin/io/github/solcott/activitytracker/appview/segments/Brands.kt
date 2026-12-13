package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.BrandReviews
import io.github.solcott.activitytracker.appview.db.Organizations
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.BrandReview
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

// Brand accounts (clubs/organization-accounts). An account declaring the kind brand counts as one only while an operator approved it for
// the handle it verifies now (`brand_reviews`, operator data): read when a view needs it, so a domain that stops verifying hides the brand
// at once and its return needs no new review, while a new domain is undecided. An uncounted brand has no organization side to anyone but
// itself. A brand never has a class, a counted club link or a grant.

/** A brand's verified handle as the domain a review decides for, or null when it has none ([Handle.INVALID]). */
internal fun reviewDomainOf(handle: String): String? = handle.lowercase().takeUnless { it == Handle.INVALID.value }

/** Those of [dids] that declare the kind brand, counted or not. */
internal fun JdbcTransaction.declaredBrandsAmong(dids: Collection<String>): Set<String> =
    dids
        .distinct()
        .inChunks { chunk ->
            Organizations.select(Organizations.did)
                .where { (Organizations.did inList chunk) and (Organizations.kind eq OrganizationKind.BRAND) }
                .map { it[Organizations.did] }
        }
        .toSet()

/**
 * Those of [dids] that are counted brands: kind brand, approved, and approved for the handle they verify now (lowercased; `handle.invalid`
 * never matches). Every reader that serves an organization side goes through [orgIdentitiesOf], which keeps only these of the brands.
 */
internal fun JdbcTransaction.countedBrands(dids: Collection<String>): Set<String> =
    dids
        .distinct()
        .inChunks { chunk ->
            Organizations.join(Actors, JoinType.INNER, Organizations.did, Actors.did)
                .join(BrandReviews, JoinType.INNER, Organizations.did, BrandReviews.did)
                .select(Organizations.did, Actors.handle, BrandReviews.domain)
                .where {
                    (Organizations.did inList chunk) and
                        (Organizations.kind eq OrganizationKind.BRAND) and
                        (BrandReviews.decision eq BrandDecision.APPROVED)
                }
                .filter { reviewDomainOf(it[Actors.handle]) == it[BrandReviews.domain] }
                .map { it[Organizations.did] }
        }
        .toSet()

/**
 * [did]'s review status as a brand, for its own account alone (`organizationProfile.brandReview`): the decision made for the handle it
 * verifies now, as [countedBrands] reads it; else waiting for a domain while its handle isn't a domain of its own ([domains]), or waiting
 * for review.
 */
internal fun JdbcTransaction.brandReviewOf(did: String, handle: String, domains: ClubDomains): String {
    val row = BrandReviews.selectAll().where { BrandReviews.did eq did }.singleOrNull()
    return when {
        row != null && row[BrandReviews.domain] == reviewDomainOf(handle) ->
            if (row[BrandReviews.decision] == BrandDecision.APPROVED) BrandReview.APPROVED else BrandReview.DECLINED
        domains.of(handle) == null -> BrandReview.WAITING_FOR_DOMAIN
        else -> BrandReview.WAITING_FOR_REVIEW
    }
}
