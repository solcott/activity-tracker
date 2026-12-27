package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.OrgClasses
import io.github.solcott.activitytracker.appview.db.StewardshipApplications
import io.github.solcott.activitytracker.appview.db.StewardshipSubjects
import io.github.solcott.activitytracker.appview.db.Stewardships
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.db.width
import io.github.solcott.activitytracker.appview.decodeStringList
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.Boundary as BoundaryCandidate
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipApplicationRecord
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipState
import io.github.solcott.activitytracker.lexicon.app.GrantRole
import io.github.solcott.activitytracker.lexicon.app.OrganizationClass
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import kotlin.time.Clock
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert

/**
 * An application or grant as the review queue lists it: identifiers, state, times and the club's own text for operators. [club] is the club
 * the queue names it by (the applicant, else the confirmed club); the grant is [org]'s.
 */
data class StewardshipEntry(
    val club: String,
    val handle: String,
    /** The organization's handle as its own domain, while it is one. */
    val domain: String?,
    val organization: Boolean,
    /** The organization the grant is about (clubs/organization-accounts): the account [club] is linked to, else the club. */
    val org: String = club,
    val orgHandle: String = handle,
    /** The organization's kind (`OrganizationKind`), or null when [org] is no organization. */
    val orgKind: String? = null,
    /** Its class and where that comes from, while its domain verifies. */
    val orgClass: OrgClass? = null,
    /** The club acting for [org] now, and the one an operator confirmed, when a grant was decided. */
    val actingClub: String? = null,
    val confirmedClub: String? = null,
    /** The role asked for (`GrantRole`) and, for a land manager, the jurisdiction it names. */
    val role: String = GrantRole.STEWARD,
    val jurisdiction: String? = null,
    /** The approved boundary's name and source, for a land manager. */
    val boundaryName: String? = null,
    val boundarySource: String? = null,
    /** The derived state ([stewardshipStanding]). */
    val state: String,
    val appliedAt: Long?,
    val decidedAt: Long?,
    val decidedBy: String?,
    val domainFailingSince: Long?,
    /** The application's text, written for operators to read (clubs/trail-stewards). */
    val about: String?,
    val relationship: String?,
    val contact: String?,
    val askedSubjects: List<String>,
    val askedArea: StewardBox?,
    val approvedSubjects: List<String>,
    val approvedArea: StewardBox?,
)

/** What an operator's decision did. */
sealed interface StewardshipDecision {
    data object Done : StewardshipDecision

    /** Refused with a short fixed [reason] and a [message] for the operator. */
    data class Refused(val reason: String, val message: String) : StewardshipDecision
}

/**
 * Operators' decisions on stewardships (clubs/trail-stewards, admin/segment-tools): approve (or narrow, approving again with fewer trails
 * or a smaller box), reject and suspend. Operator data like segment pins: each decision records who made it and when, and the admin site
 * audits the action itself.
 */
@Suppress("TooManyFunctions") // One per operator decision, plus the queue's reads.
class StewardshipDecisions(private val db: Database, private val domains: ClubDomains, private val clock: Clock = Clock.System) {
    /** Open applications first (oldest first), then every decided stewardship. */
    suspend fun entries(): List<StewardshipEntry> = db.tx {
        val now = clock.now().toEpochMilliseconds()
        // One entry per organization: an application names its club, a decision its organization and the club it confirmed.
        val applicants = StewardshipApplications.select(StewardshipApplications.clubDid).map { it[StewardshipApplications.clubDid] }
        val actsFor = orgsActedForBy(applicants)
        val decided =
            Stewardships.select(Stewardships.orgDid, Stewardships.clubDid).associate { it[Stewardships.orgDid] to it[Stewardships.clubDid] }
        val byOrg = decided.mapValues { (org, club) -> applicants.firstOrNull { (actsFor[it] ?: it) == org } ?: club }
        val clubs = (byOrg.values + applicants.filter { (actsFor[it] ?: it) !in byOrg }).distinct()
        clubs
            .mapNotNull { entryOf(it, now) }
            .sortedWith(compareBy<StewardshipEntry> { it.state != ClubStewardshipState.WAITING }.thenBy { it.appliedAt ?: Long.MAX_VALUE })
    }

    /** [club]'s entry, or null with neither an application nor a decision. */
    suspend fun entry(club: String): StewardshipEntry? = db.tx { entryOf(club, clock.now().toEpochMilliseconds()) }

    private fun JdbcTransaction.entryOf(club: String, now: Long): StewardshipEntry? {
        val standing = stewardshipStanding(club, now) ?: return null
        val org = standing.org
        val clubRow = Clubs.select(Clubs.handle, Clubs.kind).where { Clubs.did eq club }.singleOrNull()
        val application = StewardshipApplications.selectAll().where { StewardshipApplications.clubDid eq club }.singleOrNull()
        val decision = Stewardships.selectAll().where { Stewardships.orgDid eq org }.singleOrNull()
        val handle = clubRow?.get(Clubs.handle) ?: Handle.INVALID.value
        val identity = orgIdentitiesOf(listOf(org))[org]
        val orgHandle = identity?.handle ?: handle
        return StewardshipEntry(
            club,
            handle = handle,
            domain = domains.of(orgHandle),
            organization = identity != null,
            org = org,
            orgHandle = orgHandle,
            orgKind = identity?.kind,
            orgClass = identity?.let { orgClassesOf(mapOf(org to it.handle), domains)[org] },
            actingClub = actingClubsOf(listOf(org))[org],
            confirmedClub = decision?.get(Stewardships.clubDid),
            role = application?.get(StewardshipApplications.role) ?: standing.role,
            jurisdiction = application?.get(StewardshipApplications.jurisdiction),
            boundaryName = decision?.get(Stewardships.boundaryName),
            boundarySource = decision?.get(Stewardships.boundarySource),
            state = standing.state,
            appliedAt = standing.appliedAt,
            decidedAt = decision?.get(Stewardships.decidedAt),
            decidedBy = decision?.get(Stewardships.decidedBy),
            domainFailingSince = standing.domainFailingSince,
            about = application?.get(StewardshipApplications.about),
            relationship = application?.get(StewardshipApplications.relationship),
            contact = application?.get(StewardshipApplications.contact),
            askedSubjects = application?.let { decodeStringList(it[StewardshipApplications.subjects]) }.orEmpty(),
            askedArea = application?.let(APPLICATION_AREA::of),
            approvedSubjects =
                if (decision == null) emptyList()
                else
                    StewardshipSubjects.select(StewardshipSubjects.subjectUri)
                        .where { StewardshipSubjects.orgDid eq org }
                        .orderBy(StewardshipSubjects.subjectUri to SortOrder.ASC)
                        .map { it[StewardshipSubjects.subjectUri] },
            approvedArea = decision?.let(STEWARDSHIP_AREA::of),
        )
    }

    /**
     * Approves [club]'s application by [operator] for the organization it acts for (clubs/organization-accounts), over [subjects] and
     * [area] (null: as asked; [noArea] approves no box at all), so narrowing is approving again with less; a land manager's [boundary]
     * (GeoJSON, named [boundaryName], from [boundarySource]) narrows its box to the trails it wholly holds, and may stand alone, its own
     * bounding box then being the area. Refused unless [club] acts for an organization whose handle is a verified domain of its own and,
     * for a land manager, whose kind is one, with an application, and every subject a path or segment URI it asked for (an area within the
     * one asked for); and, given [seen] (the application's `indexed_at` the operator read), refused as `changed` when the club has applied
     * again since. An approval already running keeps its start, which decides which steward holds a trail two cover.
     */
    @Suppress("LongParameterList", "CyclomaticComplexMethod", "LongMethod", "ReturnCount") // One refusal per rule.
    suspend fun approve(
        club: String,
        subjects: List<String>?,
        area: StewardBox?,
        operator: String,
        noArea: Boolean = false,
        seen: Long? = null,
        boundary: String? = null,
        boundaryName: String? = null,
        boundarySource: String? = null,
    ): StewardshipDecision = db.tx {
        val now = clock.now().toEpochMilliseconds()
        if (Clubs.select(Clubs.did).where { Clubs.did eq club }.singleOrNull() == null) {
            return@tx StewardshipDecision.Refused("not-found", "No indexed club $club.")
        }
        val org = orgsActedForBy(listOf(club))[club]
        val identity =
            org?.let { orgIdentitiesOf(listOf(it))[it] }
                ?: return@tx StewardshipDecision.Refused("not-organization", "$club isn't an organization club or linked to one.")
        if (actingClubsOf(listOf(identity.did))[identity.did] != club) {
            return@tx StewardshipDecision.Refused("not-linked", "$club doesn't act for ${identity.did}.")
        }
        if (domains.of(identity.handle) == null) {
            return@tx StewardshipDecision.Refused("no-domain", "${identity.did}'s handle isn't a verified domain of its own.")
        }
        val application =
            StewardshipApplications.selectAll().where { StewardshipApplications.clubDid eq club }.singleOrNull()
                ?: return@tx StewardshipDecision.Refused("no-application", "$club has no application.")
        if (seen != null && application[StewardshipApplications.indexedAt] != seen) return@tx changed(club)
        val role = application[StewardshipApplications.role]
        if (role == GrantRole.LAND_MANAGER && identity.kind != OrganizationKind.LAND_MANAGER) {
            return@tx StewardshipDecision.Refused("not-land-manager", "${identity.did} isn't a land manager.")
        }
        if (boundary != null && boundary.length > BoundaryCandidate.MAX_GEOMETRY_LENGTH) {
            return@tx StewardshipDecision.Refused("invalid", "The boundary is over ${BoundaryCandidate.MAX_GEOMETRY_LENGTH} characters.")
        }
        val shape = boundary?.let {
            Boundary.of(it) ?: return@tx StewardshipDecision.Refused("invalid", "The boundary isn't a valid polygon.")
        }
        if (shape != null && role != GrantRole.LAND_MANAGER) {
            return@tx StewardshipDecision.Refused("invalid", "Only a land manager's grant takes a boundary.")
        }
        val asked = decodeStringList(application[StewardshipApplications.subjects]).orEmpty()
        val askedArea = APPLICATION_AREA.of(application)
        val chosen = subjects ?: asked
        val outside = chosen.filter { it !in asked }
        if (outside.isNotEmpty())
            return@tx StewardshipDecision.Refused("not-asked", "Not asked for: ${outside.take(NAMED_OUTSIDE).joinToString()}.")
        if (noArea && area != null) return@tx StewardshipDecision.Refused("invalid", "Give a box or no box, not both.")
        // A land manager's boundary is the operator's pick for the jurisdiction it named, so it sets the box itself.
        val box = shape?.box ?: if (noArea) null else area ?: askedArea
        val outsideAsked = area != null && askedArea?.holds(area) != true
        if (shape == null && outsideAsked) {
            return@tx StewardshipDecision.Refused("not-asked", "The box isn't within the one asked for.")
        }
        if (chosen.isEmpty() && box == null) return@tx StewardshipDecision.Refused("empty", "Approve at least one trail or a box.")
        val previous = Stewardships.selectAll().where { Stewardships.orgDid eq identity.did }.singleOrNull()
        val running = previous?.takeIf { it[Stewardships.state] == ClubStewardshipState.APPROVED && it[Stewardships.role] == role }
        Stewardships.upsert {
            it[orgDid] = identity.did
            it[clubDid] = club
            it[state] = ClubStewardshipState.APPROVED
            it[Stewardships.role] = role
            it[Stewardships.boundary] = boundary.takeIf { shape != null }
            it[Stewardships.boundaryName] = boundaryName?.trim()?.take(Stewardships.boundaryName.width)?.takeIf { shape != null }
            it[Stewardships.boundarySource] = boundarySource?.trim()?.take(Stewardships.boundarySource.width)?.takeIf { shape != null }
            STEWARDSHIP_AREA.set(it, box)
            it[applicationIndexedAt] = application[StewardshipApplications.indexedAt]
            it[decidedAt] = now
            it[decidedBy] = operator
            it[approvedAt] = running?.get(Stewardships.approvedAt) ?: now
            it[domainFailingSince] = null
        }
        replaceSubjects(identity.did, chosen)
        forgetBoundaries(identity.did)
        StewardshipDecision.Done
    }

    /**
     * Confirms the club now acting for the organization [club] names (its applicant or confirmed club's organization) as the one that
     * exercises its approved grant (clubs/organization-accounts "A new club waits for an operator"). Refused unless the grant is approved
     * and a club other than the confirmed one acts for the organization.
     */
    suspend fun confirmClub(org: String, operator: String): StewardshipDecision = db.tx {
        val decision =
            Stewardships.selectAll().where { Stewardships.orgDid eq org }.singleOrNull()
                ?: return@tx StewardshipDecision.Refused("not-found", "$org has no grant.")
        if (decision[Stewardships.state] != ClubStewardshipState.APPROVED) {
            return@tx StewardshipDecision.Refused("not-approved", "$org has no approved grant.")
        }
        val acting = actingClubsOf(listOf(org))[org] ?: return@tx StewardshipDecision.Refused("unlinked", "No club acts for $org now.")
        if (acting == decision[Stewardships.clubDid]) return@tx StewardshipDecision.Refused("unchanged", "$acting is already confirmed.")
        Stewardships.update({ Stewardships.orgDid eq org }) {
            it[clubDid] = acting
            it[decidedAt] = clock.now().toEpochMilliseconds()
            it[decidedBy] = operator
        }
        StewardshipDecision.Done
    }

    /**
     * Sets [org]'s class to [orgClass] by [operator] (clubs/organization-accounts "Operators set organization classes"), or with null
     * clears it, so its domain's own class applies again. Refused for an unknown class or a DID that is no organization.
     */
    suspend fun setOrgClass(org: String, orgClass: String?, operator: String): StewardshipDecision = db.tx {
        if (org !in orgIdentitiesOf(listOf(org))) {
            return@tx StewardshipDecision.Refused("not-organization", "$org isn't an organization.")
        }
        if (orgClass == null) {
            OrgClasses.deleteWhere { did eq org }
            return@tx StewardshipDecision.Done
        }
        if (orgClass !in OrganizationClass.all) return@tx StewardshipDecision.Refused("invalid", "Unknown class $orgClass.")
        OrgClasses.upsert {
            it[did] = org
            it[OrgClasses.orgClass] = orgClass
            it[setBy] = operator
            it[setAt] = clock.now().toEpochMilliseconds()
        }
        StewardshipDecision.Done
    }

    /** Rejects [club]'s application, or ends its stewardship as rejected; a later application reads as waiting again. */
    suspend fun reject(club: String, operator: String, seen: Long? = null): StewardshipDecision =
        end(club, ClubStewardshipState.REJECTED, operator, seen)

    /** Suspends [club]'s approved stewardship: its updates count for nothing until an operator approves it again. */
    suspend fun suspend(club: String, operator: String, seen: Long? = null): StewardshipDecision =
        end(club, ClubStewardshipState.SUSPENDED, operator, seen)

    /**
     * [club]'s decision as [to]; given [seen], refused as `changed` when the application it would decide isn't the one the operator read.
     */
    private suspend fun end(club: String, to: String, operator: String, seen: Long?): StewardshipDecision = db.tx {
        val now = clock.now().toEpochMilliseconds()
        val org = orgsActedForBy(listOf(club))[club] ?: confirmedOrgOf(club) ?: club
        val application =
            StewardshipApplications.select(StewardshipApplications.indexedAt)
                .where { StewardshipApplications.clubDid eq club }
                .singleOrNull()
                ?.get(StewardshipApplications.indexedAt)
        val previous = Stewardships.selectAll().where { Stewardships.orgDid eq org }.singleOrNull()
        if (to == ClubStewardshipState.SUSPENDED && previous?.get(Stewardships.state) != ClubStewardshipState.APPROVED) {
            return@tx StewardshipDecision.Refused("not-approved", "$club has no approved stewardship to suspend.")
        }
        val decided =
            application
                ?: previous?.get(Stewardships.applicationIndexedAt)
                ?: return@tx StewardshipDecision.Refused("no-application", "$club has no application.")
        if (seen != null && decided != seen) return@tx changed(club)
        val role =
            StewardshipApplications.select(StewardshipApplications.role)
                .where { StewardshipApplications.clubDid eq club }
                .singleOrNull()
                ?.get(StewardshipApplications.role)
        Stewardships.upsert {
            it[orgDid] = org
            it[clubDid] = previous?.get(Stewardships.clubDid) ?: club
            it[state] = to
            it[Stewardships.role] = role ?: previous?.get(Stewardships.role) ?: GrantRole.STEWARD
            it[boundary] = null
            it[boundaryName] = null
            it[boundarySource] = null
            STEWARDSHIP_AREA.set(it, null)
            it[applicationIndexedAt] = decided
            it[decidedAt] = now
            it[decidedBy] = operator
            it[approvedAt] = null
            it[domainFailingSince] = previous?.get(Stewardships.domainFailingSince)
        }
        replaceSubjects(org, emptyList())
        forgetBoundaries(org)
        StewardshipDecision.Done
    }

    /** The organization whose grant names [club] as its confirmed club, once [club] no longer acts for it. */
    private fun JdbcTransaction.confirmedOrgOf(club: String): String? =
        Stewardships.select(Stewardships.orgDid).where { Stewardships.clubDid eq club }.firstOrNull()?.get(Stewardships.orgDid)

    private fun changed(club: String) =
        StewardshipDecision.Refused("changed", "$club applied again since this page was loaded: reload it and decide again.")

    private fun JdbcTransaction.replaceSubjects(org: String, subjects: List<String>) {
        StewardshipSubjects.deleteWhere { orgDid eq org }
        StewardshipSubjects.batchInsert(subjects.filter { isTrailSubject(it) }.distinct()) { subject ->
            this[StewardshipSubjects.orgDid] = org
            this[StewardshipSubjects.subjectUri] = subject
        }
    }

    companion object {
        /** The most subjects one approval names, as an application may ask for. */
        val MAX_SUBJECTS = ClubStewardshipApplicationRecord.MAX_SUBJECTS
    }
}

/** How many subjects outside the application a refusal names. */
private const val NAMED_OUTSIDE = 3
