@file:Suppress("TooManyFunctions") // A course grant's rows, when it counts, what it holds on the boards and whose updates it carries.

package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.api.IdentityOf
import io.github.solcott.activitytracker.appview.api.eventServed
import io.github.solcott.activitytracker.appview.api.raceOrganizerClubs
import io.github.solcott.activitytracker.appview.api.shownIdentities
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.ClubEventRaceCourse
import io.github.solcott.activitytracker.appview.db.ClubEventRaces
import io.github.solcott.activitytracker.appview.db.ClubEvents
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.CourseBoardHolds
import io.github.solcott.activitytracker.appview.db.CourseGrantRequests
import io.github.solcott.activitytracker.appview.db.CourseGrants
import io.github.solcott.activitytracker.appview.db.OrgClasses
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GrantRole
import io.github.solcott.activitytracker.lexicon.app.OrganizationView
import java.security.MessageDigest
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

// Race course grants (segments/trail-updates, segments/segment-leaderboards, admin/segment-tools). A race's club asks for one with its
// `club.eventDetails#race.courseGrant` (indexed in `index/CourseGrantIndex.kt`); an operator decides it (`CourseGrantDecisions`). Whether a
// grant counts (its race organizer's closures apply) is decided when read ([countingCourseGrants]); what it marks on the boards is stored
// as `course_board_holds`, written only by [refreshCourseHolds], which refreshes `segment_board_efforts.race_tier` with it.

/** A course grant's states (`club.defs#courseGrantView.state`). */
internal object CourseGrantState {
    const val WAITING = "waiting"
    const val APPROVED = "approved"
    const val REJECTED = "rejected"
    const val REVOKED = "revoked"
}

/** How long after its race window's end a course grant still counts: its closures' grace. */
internal val COURSE_GRANT_GRACE = 6.hours

/** How long after its window a rejected or revoked grant is kept before the admin site's upkeep prunes it. */
internal val COURSE_GRANT_KEPT = 30.days

/** When a grant for a window ending at [windowEnd] stops counting. */
internal fun grantEndOf(windowEnd: Long): Long = windowEnd + COURSE_GRANT_GRACE.inWholeMilliseconds

/** A course as stored and decided: its segment URIs in order, hashed (SHA-256, hex). */
internal fun courseHashOf(course: List<String>): String =
    MessageDigest.getInstance("SHA-256").digest(course.joinToString("\n").toByteArray()).joinToString("") { "%02x".format(it) }

/** [event]'s race course as stored, in order. */
internal fun JdbcTransaction.storedCourseOf(event: String): List<String> =
    ClubEventRaceCourse.select(ClubEventRaceCourse.segmentUri)
        .where { ClubEventRaceCourse.eventUri eq event }
        .orderBy(ClubEventRaceCourse.position)
        .map { it[ClubEventRaceCourse.segmentUri] }

/** The race a grant answers, read as it stands now: its club and window, and its course hashed. Null when the event is no race. */
private data class StoredRace(val club: String, val windowStart: Long, val windowEnd: Long, val course: List<String>) {
    val hash: String
        get() = courseHashOf(course)
}

private fun JdbcTransaction.storedRaceOf(event: String): StoredRace? {
    val race = ClubEventRaces.selectAll().where { ClubEventRaces.eventUri eq event }.singleOrNull() ?: return null
    return StoredRace(race[ClubEventRaces.clubDid], race[ClubEventRaces.windowStart], race[ClubEventRaces.windowEnd], storedCourseOf(event))
}

/**
 * Whether [event] is still the race its approved [grant] row was decided for: its race row holds the decided window and course, its event
 * is served and not cancelled ([eventServed]), and its club is a race organizer ([raceOrganizerClubs]). The course and window it was
 * decided for, or null.
 */
@Suppress("ReturnCount") // Each reason it isn't a race any more.
private fun JdbcTransaction.stillTheRace(event: String, grant: ResultRow): StoredRace? {
    val race = storedRaceOf(event) ?: return null
    if (race.club != grant[CourseGrants.clubDid]) return null
    if (race.windowStart != grant[CourseGrants.windowStart] || race.windowEnd != grant[CourseGrants.windowEnd]) return null
    if (race.hash != grant[CourseGrants.courseHash]) return null
    if (ClubEvents.select(ClubEvents.uri).where { (ClubEvents.uri eq event) and eventServed() }.empty()) return null
    if (raceOrganizerClubs(listOf(race.club)).isEmpty()) return null
    return race
}

/**
 * Replaces [event]'s course holds with those due now (one per course segment, over the race window, while its grant is approved and the
 * event is still that race, [stillTheRace]) and refreshes the board rows of efforts on the old and new holds' segments in their windows
 * ([refreshBoardEffortsIn]), so `race_tier` follows. Nothing changes when the holds are the same. Called by course-grant decisions, event
 * and event-details indexing and deletes, and whatever can end a club's being a race organizer.
 */
internal fun JdbcTransaction.refreshCourseHolds(event: String, now: Long = System.currentTimeMillis()) {
    val old =
        CourseBoardHolds.selectAll()
            .where { CourseBoardHolds.eventUri eq event }
            .map {
                BoardSpan(it[CourseBoardHolds.segmentUri], it[CourseBoardHolds.startsAt], it[CourseBoardHolds.endsAt])
            }
    val grant =
        CourseGrants.selectAll()
            .where { (CourseGrants.eventUri eq event) and (CourseGrants.state eq CourseGrantState.APPROVED) }
            .singleOrNull()
    val race = grant?.let { stillTheRace(event, it) }
    val fresh = race?.let { r -> r.course.distinct().map { BoardSpan(it, r.windowStart, r.windowEnd) } }.orEmpty()
    if (old.toSet() == fresh.toSet()) return
    CourseBoardHolds.deleteWhere { eventUri eq event }
    CourseBoardHolds.batchInsert(fresh) { span ->
        this[CourseBoardHolds.eventUri] = event
        this[CourseBoardHolds.segmentUri] = span.segment
        this[CourseBoardHolds.startsAt] = span.from
        this[CourseBoardHolds.endsAt] = span.to
    }
    refreshBoardEffortsIn((old + fresh).distinct(), now)
}

/** [refreshCourseHolds] for every event of [clubs] with a course grant: after a change that can end their being race organizers. */
internal fun JdbcTransaction.refreshCourseHoldsOfClubs(clubs: Collection<String>, now: Long = System.currentTimeMillis()) {
    if (clubs.isEmpty()) return
    clubs
        .distinct()
        .inChunks { chunk ->
            CourseGrants.select(CourseGrants.eventUri).where { CourseGrants.clubDid inList chunk }.map { it[CourseGrants.eventUri] }
        }
        .forEach { refreshCourseHolds(it, now) }
}

/** [event]'s course grant and its request deleted (withdrawn, or the race or event gone), and its holds with them. */
internal fun JdbcTransaction.dropCourseGrant(event: String, now: Long = System.currentTimeMillis()) {
    CourseGrantRequests.deleteWhere { eventUri eq event }
    CourseGrants.deleteWhere { eventUri eq event }
    refreshCourseHolds(event, now)
}

/** Prunes rejected and revoked grants [COURSE_GRANT_KEPT] after their window: the admin site's upkeep. How many it pruned. */
internal suspend fun pruneCourseGrants(db: Database, now: Long): Int = db.tx {
    CourseGrants.deleteWhere {
        (state inList listOf(CourseGrantState.REJECTED, CourseGrantState.REVOKED)) and
            (windowEnd less now - COURSE_GRANT_KEPT.inWholeMilliseconds)
    }
}

/**
 * Those of [orgs] that are verified (clubs/organization-accounts, as for a race organizer's badge): an organization whose handle is a
 * domain of its own ([ClubDomains]), or one with an operator's class (`org_classes`) or a counted outside verification ([shownIdentities]).
 */
internal fun JdbcTransaction.verifiedOrganizations(orgs: Collection<String>, domains: ClubDomains): Set<String> {
    val identities = orgIdentitiesOf(orgs.distinct())
    val byDomain = identities.values.filter { domains.of(it.handle) != null }.map { it.did }.toSet()
    val rest = identities.keys - byDomain
    if (rest.isEmpty()) return byDomain
    val classed =
        rest.toList().inChunks { chunk ->
            OrgClasses.select(OrgClasses.did).where { OrgClasses.did inList chunk }.map { it[OrgClasses.did] }
        }
    val unclassed = rest - classed.toSet()
    val names =
        unclassed.toList().inChunks { chunk ->
            Actors.select(Actors.did, Actors.handle, Actors.displayName)
                .where { Actors.did inList chunk }
                .map {
                    IdentityOf(it[Actors.did], it[Actors.handle], it[Actors.displayName])
                }
        } +
            unclassed.toList().inChunks { chunk ->
                Clubs.select(Clubs.did, Clubs.handle, Clubs.displayName)
                    .where { Clubs.did inList chunk }
                    .map {
                        IdentityOf(it[Clubs.did], it[Clubs.handle], it[Clubs.displayName], club = true)
                    }
            }
    val outside = shownIdentities(names.distinctBy { it.did }).filterValues { it.verifiedBy != null }.keys
    return byDomain + classed + outside
}

/** A course grant that counts now ([countingCourseGrants]): its race's event, organization, club, window and course in order. */
internal data class CountingGrant(
    val event: String,
    val org: String,
    val club: String,
    val windowStart: Long,
    val windowEnd: Long,
    val approvedAt: Long,
    val course: List<String>,
) {
    /** When its closures apply: from the window's start to [COURSE_GRANT_GRACE] after its end. */
    val grantWindow: LongRange
        get() = windowStart..grantEndOf(windowEnd)
}

/**
 * The course grants that count at [now] (segments/trail-updates): approved, now within the window and its grace, the event still the race
 * it was decided for ([stillTheRace]), its organization verified ([verifiedOrganizations]) and the club the operator confirmed still the
 * one acting for it ([actingClubsOf]); a broken link or a domain that stops verifying ends it at once. Of [events] and [club] when given;
 * with [upcoming], also those whose window hasn't started (Our trails lists a held grant's course ahead of the race).
 */
internal fun JdbcTransaction.countingCourseGrants(
    now: Long,
    domains: ClubDomains,
    events: Collection<String>? = null,
    club: String? = null,
    upcoming: Boolean = false,
): List<CountingGrant> {
    val rows =
        CourseGrants.selectAll()
            .where {
                (CourseGrants.state eq CourseGrantState.APPROVED) and
                    (if (upcoming) Op.TRUE else CourseGrants.windowStart lessEq now) and
                    (CourseGrants.windowEnd greater now - COURSE_GRANT_GRACE.inWholeMilliseconds) and
                    (if (events == null) Op.TRUE else CourseGrants.eventUri inList events.distinct()) and
                    (if (club == null) Op.TRUE else CourseGrants.clubDid eq club)
            }
            .toList()
    if (rows.isEmpty()) return emptyList()
    val orgs = rows.map { it[CourseGrants.orgDid] }.distinct()
    val acting = actingClubsOf(orgs)
    val verified = verifiedOrganizations(orgs, domains)
    return rows.mapNotNull { row ->
        val org = row[CourseGrants.orgDid]
        if (org !in verified || acting[org] != row[CourseGrants.clubDid]) return@mapNotNull null
        val event = row[CourseGrants.eventUri]
        val race = stillTheRace(event, row) ?: return@mapNotNull null
        CountingGrant(
            event,
            org = org,
            club = race.club,
            windowStart = race.windowStart,
            windowEnd = race.windowEnd,
            approvedAt = row[CourseGrants.decidedAt] ?: row[CourseGrants.requestedAt],
            course = race.course,
        )
    }
}

/** What a race organizer says on a course segment now: its saying, and the grant it speaks under. */
internal data class RaceOrganizerOnTrail(val on: StewardOnTrail, val grant: CountingGrant)

/**
 * The race organizer of each of [subjects] that has one at [now] (segments/trail-updates): of the counting course grants whose course names
 * it directly (a segment; no path aliases, no box), the one approved first, and what its club's updates naming the segment say there, each
 * status only inside its own schedule and the grant window. Subjects no counting grant covers are left out.
 */
@Suppress("ReturnCount") // No segment, no counting grant, none covering one.
internal fun JdbcTransaction.raceOrganizersOn(
    subjects: Collection<String>,
    now: Long,
    domains: ClubDomains,
): Map<String, RaceOrganizerOnTrail> {
    val segments = subjects.filter { runCatching { AtUri(it).collection }.getOrNull() == Nsid.FEED_SEGMENT }.distinct()
    if (segments.isEmpty()) return emptyMap()
    val grants = countingCourseGrants(now, domains)
    if (grants.isEmpty()) return emptyMap()
    val order = compareBy<CountingGrant>({ it.approvedAt }, { it.event })
    val chosen =
        segments.mapNotNull { segment -> grants.filter { segment in it.course }.minWithOrNull(order)?.let { segment to it } }.toMap()
    if (chosen.isEmpty()) return emptyMap()
    val stewards = chosen.mapValues { (_, grant) ->
        ActiveSteward(grant.org, club = grant.club, approvedAt = grant.approvedAt, area = null, role = GrantRole.RACE_ORGANIZER)
    }
    val said = sayingsWithin(stewards, chosen.mapValues { (_, grant) -> grant.grantWindow }, now)
    return said.mapNotNull { (segment, on) -> chosen[segment]?.let { segment to RaceOrganizerOnTrail(on, it) } }.toMap()
}

/** An organization whose jurisdiction a course crosses, as a [role] (`GrantRole`), and the course [segments] it covers, in order. */
data class Crossing(val org: String, val role: String, val segments: List<String>)

/**
 * Who [course] (segment URIs in order) crosses at [now] (segments/trail-updates): the land managers whose grant covers a course segment
 * ([grantsCovering]) or whose dataset names it on its official status (an organization whose domain verifies, as `officialStatus.org` names
 * it), then the stewards whose stewardship covers one, each with the course segments it covers, in course order. Public: grants and
 * datasets are. `club.getCourseCrossings` and the admin site's course-grant review read it.
 */
internal fun JdbcTransaction.crossingsOf(course: List<String>, now: Long, domains: ClubDomains): List<Crossing> {
    if (course.isEmpty()) return emptyList()
    val landManagers = grantsCovering(course, now, GrantRole.LAND_MANAGER).covering.mapValues { (_, g) -> g.map { it.org } }
    val datasets =
        officialStatusesOf(course, Instant.fromEpochMilliseconds(now)) { dids ->
                orgIdentitiesOf(dids)
                    .filterValues { domains.of(it.handle) != null }
                    .mapValues { (did, it) -> OrganizationView(Did(did), handle = Handle(it.handle), kind = it.kind) }
            }
            .mapNotNull { (uri, status) -> status.org?.did?.value?.let { uri to listOf(it) } }
            .toMap()
    val stewards = grantsCovering(course, now, GrantRole.STEWARD).covering.mapValues { (_, g) -> g.map { it.org } }
    fun byOrg(role: String, covering: List<Map<String, List<String>>>): List<Crossing> =
        covering
            .flatMap { it.values.flatten() }
            .distinct()
            .map { org -> Crossing(org, role, course.filter { segment -> covering.any { org in it[segment].orEmpty() } }) }
    return byOrg(GrantRole.LAND_MANAGER, listOf(landManagers, datasets)) + byOrg(GrantRole.STEWARD, listOf(stewards))
}
