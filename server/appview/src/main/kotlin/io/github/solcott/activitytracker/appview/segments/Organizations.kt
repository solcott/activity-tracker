package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.OrgClasses
import io.github.solcott.activitytracker.appview.db.Organizations
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationClass
import io.github.solcott.activitytracker.lexicon.app.OrganizationClassSource
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.organizationKinds
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

// Organization accounts (clubs/organization-accounts). An organization is a DID: a club whose profile's kind is an organization's, or an
// account with an actor.organization. A club acts for an account only while each names the other; a club-only organization acts for
// itself unless it is linked as another's staff. Everything here is read when a view or a grant needs it, so nothing is reindexed when
// either side of a link changes.

/** An organization's class and where it comes from (`OrganizationClass`, `OrganizationClassSource`). */
data class OrgClass(val value: String, val source: String)

/** The class a registry-gated [domain] carries: `.gov` and `.mil` are Government, `.edu` is Education; any other carries none. */
fun autoClassOf(domain: String): String? =
    when (domain.lowercase().trimEnd('.').substringAfterLast('.')) {
        "gov",
        "mil" -> OrganizationClass.GOVERNMENT
        "edu" -> OrganizationClass.EDUCATION
        else -> null
    }

/** An organization kind for a club's profile kind ([ClubKind.organizationKinds]), or null for a plain club. */
fun orgKindOfClub(kind: String?): String? =
    when {
        kind !in ClubKind.organizationKinds -> null
        kind == ClubKind.LAND_MANAGER -> OrganizationKind.LAND_MANAGER
        kind == ClubKind.LEAGUE -> OrganizationKind.LEAGUE
        kind == ClubKind.TEAM -> OrganizationKind.TEAM
        kind == ClubKind.RACE_ORGANIZER -> OrganizationKind.RACE_ORGANIZER
        else -> OrganizationKind.TRAIL_ORGANIZATION
    }

/** Those of [dids] that are organization clubs: clubs whose profile's kind is one of [ClubKind.organizationKinds]. */
private fun JdbcTransaction.orgClubsAmong(dids: Collection<String>): List<String> =
    dids.distinct().inChunks { chunk ->
        Clubs.select(Clubs.did).where { (Clubs.did inList chunk) and (Clubs.kind inList ClubKind.organizationKinds) }.map { it[Clubs.did] }
    }

/** Both sides of a counted link: the organization account and the club acting for it. */
data class OrgLink(val org: String, val club: String)

/**
 * The counted links among [orgs] (as accounts naming a club) and [clubs] (as clubs naming an account): those whose two sides agree. A brand
 * is never linked, whichever side names the other.
 */
internal fun JdbcTransaction.linksOf(orgs: Collection<String> = emptyList(), clubs: Collection<String> = emptyList()): List<OrgLink> {
    val claimed =
        orgs.distinct().inChunks { chunk ->
            Organizations.select(Organizations.did, Organizations.clubDid)
                .where { Organizations.did inList chunk }
                .mapNotNull { row -> row[Organizations.clubDid]?.let { OrgLink(row[Organizations.did], it) } }
        } +
            clubs.distinct().inChunks { chunk ->
                Clubs.select(Clubs.did, Clubs.orgDid)
                    .where { Clubs.did inList chunk }
                    .mapNotNull { row -> row[Clubs.orgDid]?.let { OrgLink(it, row[Clubs.did]) } }
            }
    val candidates = claimed.distinct()
    if (candidates.isEmpty()) return emptyList()
    val clubSays =
        candidates
            .map { it.club }
            .distinct()
            .inChunks { chunk ->
                Clubs.select(Clubs.did, Clubs.orgDid).where { Clubs.did inList chunk }.map { it[Clubs.did] to it[Clubs.orgDid] }
            }
            .toMap()
    val orgSays =
        candidates
            .map { it.org }
            .distinct()
            .inChunks { chunk ->
                Organizations.select(Organizations.did, Organizations.clubDid)
                    .where { Organizations.did inList chunk }
                    .map { it[Organizations.did] to it[Organizations.clubDid] }
            }
            .toMap()
    val brands = declaredBrandsAmong(candidates.map { it.org })
    return candidates.filter { clubSays[it.club] == it.org && orgSays[it.org] == it.club && it.org !in brands }
}

/**
 * The club acting for each of [orgs] that has one: its linked club, or, for a club-only organization that isn't another's staff, itself. An
 * account with no counted link, and a plain club, have none.
 */
internal fun JdbcTransaction.actingClubsOf(orgs: Collection<String>): Map<String, String> {
    if (orgs.isEmpty()) return emptyMap()
    val linked = linksOf(orgs = orgs).associate { it.org to it.club }
    val clubOrgs = orgClubsAmong(orgs.filter { it !in linked })
    val staff = linksOf(clubs = clubOrgs).map { it.club }.toSet()
    return linked + clubOrgs.filter { it !in staff }.associateWith { it }
}

/** The organization each of [clubs] acts for: the account it is linked to, else itself when it is an organization club. */
internal fun JdbcTransaction.orgsActedForBy(clubs: Collection<String>): Map<String, String> {
    if (clubs.isEmpty()) return emptyMap()
    val linked = linksOf(clubs = clubs).associate { it.club to it.org }
    val own = orgClubsAmong(clubs.filter { it !in linked }).associateWith { it }
    return linked + own
}

/** What an organization is: its kind and its stored, verified handle (a club's or an account's). */
data class OrgIdentity(val did: String, val kind: String, val handle: String)

/**
 * Each of [dids] that is an organization: an account with an `actor.organization`, or an organization club. A brand is one only while it
 * counts ([countedBrands]); until then it is an ordinary account here, and so in every view built from this.
 */
internal fun JdbcTransaction.orgIdentitiesOf(dids: Collection<String>): Map<String, OrgIdentity> {
    if (dids.isEmpty()) return emptyMap()
    val accounts =
        dids
            .distinct()
            .inChunks { chunk ->
                Organizations.join(Actors, JoinType.LEFT, Organizations.did, Actors.did)
                    .select(Organizations.did, Organizations.kind, Actors.handle)
                    .where { Organizations.did inList chunk }
                    .map { OrgIdentity(it[Organizations.did], it[Organizations.kind], it.getOrNull(Actors.handle) ?: Handle.INVALID.value) }
            }
            .associateBy { it.did }
            .let { found ->
                val brands = found.values.filter { it.kind == OrganizationKind.BRAND }.map { it.did }
                val counted = countedBrands(brands)
                found.filterValues { it.kind != OrganizationKind.BRAND || it.did in counted }
            }
    val declared = declaredBrandsAmong(dids)
    val clubs =
        dids
            .filter { it !in accounts && it !in declared }
            .distinct()
            .inChunks { chunk ->
                Clubs.select(Clubs.did, Clubs.kind, Clubs.handle)
                    .where { Clubs.did inList chunk }
                    .mapNotNull { row ->
                        orgKindOfClub(row[Clubs.kind])?.let { OrgIdentity(row[Clubs.did], it, row[Clubs.handle]) }
                    }
            }
            .associateBy { it.did }
    return accounts + clubs
}

/**
 * The class of each of [orgs] (DID to stored handle) whose handle is a domain of its own ([domains]): an operator's when it set one, else
 * the domain's own ([autoClassOf]). One whose domain doesn't verify has none, and neither has a brand.
 */
internal fun JdbcTransaction.orgClassesOf(orgs: Map<String, String>, domains: ClubDomains): Map<String, OrgClass> {
    val brands = declaredBrandsAmong(orgs.keys)
    val verified = orgs.filterKeys { it !in brands }.mapNotNull { (did, handle) -> domains.of(handle)?.let { did to it } }.toMap()
    if (verified.isEmpty()) return emptyMap()
    val set =
        verified.keys
            .toList()
            .inChunks { chunk ->
                OrgClasses.select(OrgClasses.did, OrgClasses.orgClass)
                    .where { OrgClasses.did inList chunk }
                    .map { it[OrgClasses.did] to it[OrgClasses.orgClass] }
            }
            .toMap()
    return verified
        .mapNotNull { (did, domain) ->
            set[did]?.let { did to OrgClass(it, OrganizationClassSource.OPERATOR) }
                ?: autoClassOf(domain)?.let { did to OrgClass(it, OrganizationClassSource.AUTO) }
        }
        .toMap()
}
