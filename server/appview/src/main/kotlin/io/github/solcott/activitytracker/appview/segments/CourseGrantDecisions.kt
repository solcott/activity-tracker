package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.api.raceOrganizerClubs
import io.github.solcott.activitytracker.appview.db.ClubEvents
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.CourseGrantRequests
import io.github.solcott.activitytracker.appview.db.CourseGrants
import io.github.solcott.activitytracker.appview.db.Organizations
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.StewardshipApplications
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.lexicon.community.of
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.time.Clock
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/** A course segment as the review lists it: its URI, name and line, in course order. */
data class CourseGrantSegment(val uri: String, val name: String?, val line: List<GeoPoint>)

/** An organization the course crosses, as the review names it: its handle, role, contact, and the course segments it covers. */
data class CourseCrossingEntry(val org: String, val handle: String, val role: String, val contact: String?, val segments: List<String>)

/**
 * A course grant as the review lists it (admin/segment-tools "Operators review course grants"): identifiers, state, times, the race and the
 * request's text, written for operators.
 */
data class CourseGrantEntry(
    val event: String,
    val raceName: String,
    val club: String,
    val clubHandle: String,
    /** The race organizer: the organization the club acts for (clubs/organization-accounts). */
    val org: String,
    val orgHandle: String,
    /** Its handle as a domain of its own, while it is one. */
    val domain: String?,
    val orgClass: OrgClass?,
    /** Verified as a race organizer must be ([verifiedOrganizations]). */
    val verified: Boolean,
    /** The club acting for [org] now. */
    val actingClub: String?,
    val state: String,
    val requestedAt: Long,
    val windowStart: Long,
    val windowEnd: Long,
    val decidedAt: Long?,
    val decidedBy: String?,
    /** The request's own text: who to contact, and how it has its land managers' permission. */
    val contact: String?,
    val about: String?,
    /** When the request was last indexed: what a decision passes as `seen`. */
    val seen: Long?,
    val course: List<CourseGrantSegment>,
    /** Who the course crosses: land managers first, then stewards. */
    val crossings: List<CourseCrossingEntry>,
)

/**
 * Operators' decisions on course grants (segments/trail-updates, admin/segment-tools): approve and reject while waiting, revoke while
 * approved. Each is refused when the request was indexed again since the page loaded ([seen], `course_grant_requests.indexed_at`) and once
 * the grant window has ended (nothing left to grant); approving also needs the event still a race of a race organizer, not cancelled, its
 * organization verified and its club still the one acting for it. Each records who decided and when; the admin site audits the action, and
 * each approval or revocation refreshes the race's holds on the boards ([refreshCourseHolds]).
 */
class CourseGrantDecisions(
    private val db: Database,
    private val domains: ClubDomains,
    private val clock: Clock = Clock.System,
) {
    /** Grants whose grant window hasn't ended: waiting ones first, oldest request first, then decided ones by when they were decided. */
    suspend fun entries(): List<CourseGrantEntry> = db.tx {
        val now = clock.now().toEpochMilliseconds()
        CourseGrants.selectAll()
            .where { CourseGrants.windowEnd greater now - COURSE_GRANT_GRACE.inWholeMilliseconds }
            .toList()
            .map { entryOf(it, now) }
            .sortedWith(
                compareBy<CourseGrantEntry> { it.state != CourseGrantState.WAITING }
                    .thenBy { if (it.state == CourseGrantState.WAITING) it.requestedAt else -(it.decidedAt ?: 0) },
            )
    }

    /** [event]'s grant, or null with none. */
    suspend fun entry(event: String): CourseGrantEntry? = db.tx {
        CourseGrants.selectAll()
            .where { CourseGrants.eventUri eq event }
            .singleOrNull()
            ?.let { entryOf(it, clock.now().toEpochMilliseconds()) }
    }

    /** How many grants wait for a decision, their window not ended: the Stewards page's tile. */
    suspend fun waiting(): Int = entries().count { it.state == CourseGrantState.WAITING }

    private fun JdbcTransaction.entryOf(row: ResultRow, now: Long): CourseGrantEntry {
        val event = row[CourseGrants.eventUri]
        val club = row[CourseGrants.clubDid]
        val org = row[CourseGrants.orgDid]
        val identity = orgIdentitiesOf(listOf(org))[org]
        val clubHandle = Clubs.select(Clubs.handle).where { Clubs.did eq club }.singleOrNull()?.get(Clubs.handle) ?: Handle.INVALID.value
        val orgHandle = identity?.handle ?: clubHandle
        val request = CourseGrantRequests.selectAll().where { CourseGrantRequests.eventUri eq event }.singleOrNull()
        val course = storedCourseOf(event)
        val lines =
            course
                .distinct()
                .inChunks { chunk ->
                    Segments.select(Segments.uri, Segments.currentName, Segments.line)
                        .where { Segments.uri inList chunk }
                        .map {
                            it[Segments.uri] to (it[Segments.currentName] to SegmentGeometry.decodePolyline(it[Segments.line]).orEmpty())
                        }
                }
                .toMap()
        val crossed = crossingsOf(course.distinct(), now, domains)
        val contacts = contactsOf(crossed.map { it.org })
        val handles = orgIdentitiesOf(crossed.map { it.org })
        return CourseGrantEntry(
            event,
            raceName = ClubEvents.select(ClubEvents.name).where { ClubEvents.uri eq event }.singleOrNull()?.get(ClubEvents.name).orEmpty(),
            club = club,
            clubHandle = clubHandle,
            org = org,
            orgHandle = orgHandle,
            domain = domains.of(orgHandle),
            orgClass = identity?.let { orgClassesOf(mapOf(org to it.handle), domains)[org] },
            verified = org in verifiedOrganizations(listOf(org), domains),
            actingClub = actingClubsOf(listOf(org))[org],
            state = row[CourseGrants.state],
            requestedAt = row[CourseGrants.requestedAt],
            windowStart = row[CourseGrants.windowStart],
            windowEnd = row[CourseGrants.windowEnd],
            decidedAt = row[CourseGrants.decidedAt],
            decidedBy = row[CourseGrants.decidedBy],
            contact = request?.get(CourseGrantRequests.contact),
            about = request?.get(CourseGrantRequests.about),
            seen = request?.get(CourseGrantRequests.indexedAt),
            course = course.map { uri -> CourseGrantSegment(uri, lines[uri]?.first, lines[uri]?.second.orEmpty()) },
            crossings =
                crossed.map {
                    CourseCrossingEntry(it.org, handles[it.org]?.handle ?: it.org, it.role, contacts[it.org], it.segments)
                },
        )
    }

    /** Each of [orgs]' contact: its organization record's, else its acting club's stewardship application's. */
    private fun JdbcTransaction.contactsOf(orgs: List<String>): Map<String, String> {
        if (orgs.isEmpty()) return emptyMap()
        val own =
            Organizations.select(Organizations.did, Organizations.contact)
                .where { Organizations.did inList orgs }
                .mapNotNull { row ->
                    row[Organizations.contact]?.let { row[Organizations.did] to it }
                }
                .toMap()
        val acting = actingClubsOf(orgs.filter { it !in own })
        val applied =
            if (acting.isEmpty()) emptyMap()
            else
                StewardshipApplications.select(StewardshipApplications.clubDid, StewardshipApplications.contact)
                    .where { StewardshipApplications.clubDid inList acting.values }
                    .associate { it[StewardshipApplications.clubDid] to it[StewardshipApplications.contact] }
        return own + acting.mapNotNull { (org, club) -> applied[club]?.let { org to it } }
    }

    /** Approves [event]'s waiting grant by [operator]: the course and window as asked. */
    suspend fun approve(event: String, operator: String, seen: Long?): StewardshipDecision =
        decide(event, operator, seen, CourseGrantState.WAITING, CourseGrantState.APPROVED)

    /** Rejects [event]'s waiting grant. */
    suspend fun reject(event: String, operator: String, seen: Long?): StewardshipDecision =
        decide(event, operator, seen, CourseGrantState.WAITING, CourseGrantState.REJECTED)

    /** Revokes [event]'s approved grant: its closures stop applying and its race efforts are unmarked at once. */
    suspend fun revoke(event: String, operator: String, seen: Long?): StewardshipDecision =
        decide(event, operator, seen, CourseGrantState.APPROVED, CourseGrantState.REVOKED)

    @Suppress("LongParameterList", "ReturnCount", "CyclomaticComplexMethod") // One refusal per rule.
    private suspend fun decide(event: String, operator: String, seen: Long?, from: String, to: String): StewardshipDecision = db.tx {
        val now = clock.now().toEpochMilliseconds()
        val row =
            CourseGrants.selectAll().where { CourseGrants.eventUri eq event }.singleOrNull()
                ?: return@tx StewardshipDecision.Refused("not-found", "No course grant for $event.")
        val indexed =
            CourseGrantRequests.select(CourseGrantRequests.indexedAt).where { CourseGrantRequests.eventUri eq event }.singleOrNull()
        if (seen != null && indexed?.get(CourseGrantRequests.indexedAt) != seen) {
            return@tx StewardshipDecision.Refused("changed", "The request changed since this page loaded. Reload it and decide again.")
        }
        if (row[CourseGrants.state] != from) {
            return@tx StewardshipDecision.Refused("state", "The grant is ${row[CourseGrants.state]}, not $from.")
        }
        if (grantEndOf(row[CourseGrants.windowEnd]) <= now) {
            return@tx StewardshipDecision.Refused("ended", "The grant window has ended: there is nothing left to grant.")
        }
        if (to == CourseGrantState.APPROVED)
            approvable(event, row)?.let {
                return@tx it
            }
        CourseGrants.update({ CourseGrants.eventUri eq event }) {
            it[state] = to
            it[decidedAt] = now
            it[decidedBy] = operator
        }
        refreshCourseHolds(event, now)
        StewardshipDecision.Done
    }

    /** Why [event]'s grant [row] can't be approved now, or null when it can. */
    @Suppress("ReturnCount") // One refusal per rule.
    private fun JdbcTransaction.approvable(event: String, row: ResultRow): StewardshipDecision.Refused? {
        val club = row[CourseGrants.clubDid]
        val org = row[CourseGrants.orgDid]
        val eventRow = ClubEvents.select(ClubEvents.cid, ClubEvents.status).where { ClubEvents.uri eq event }.singleOrNull()
        if (eventRow?.get(ClubEvents.cid) == null) return StewardshipDecision.Refused("not-race", "The race's event isn't indexed.")
        if (CalendarEventStatus.of(eventRow[ClubEvents.status]) == CalendarEventStatus.CANCELLED) {
            return StewardshipDecision.Refused("cancelled", "The race is cancelled.")
        }
        if (raceOrganizerClubs(listOf(club)).isEmpty()) return StewardshipDecision.Refused("not-race", "$club isn't a race organizer.")
        if (org !in verifiedOrganizations(listOf(org), domains)) {
            return StewardshipDecision.Refused("not-verified", "$org isn't verified: no domain of its own, class or outside verification.")
        }
        if (actingClubsOf(listOf(org))[org] != club) return StewardshipDecision.Refused("not-linked", "$club doesn't act for $org.")
        return null
    }
}
