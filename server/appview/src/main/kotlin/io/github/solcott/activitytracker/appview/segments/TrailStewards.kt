@file:Suppress("TooManyFunctions") // Stewardship, coverage and what stewards say, each read once per view.

package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.api.SegmentPlace
import io.github.solcott.activitytracker.appview.api.accountInactive
import io.github.solcott.activitytracker.appview.api.boxWithin
import io.github.solcott.activitytracker.appview.api.clubNotTakenDown
import io.github.solcott.activitytracker.appview.api.pathServed
import io.github.solcott.activitytracker.appview.api.servedPathsOf
import io.github.solcott.activitytracker.appview.api.servedTo
import io.github.solcott.activitytracker.appview.boundedCache
import io.github.solcott.activitytracker.appview.db.BoxedLineTable
import io.github.solcott.activitytracker.appview.db.ClubTrailUpdateBlobs
import io.github.solcott.activitytracker.appview.db.ClubTrailUpdateSubjects
import io.github.solcott.activitytracker.appview.db.ClubTrailUpdateTags
import io.github.solcott.activitytracker.appview.db.ClubTrailUpdates
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.Paths
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.db.StewardshipApplications
import io.github.solcott.activitytracker.appview.db.StewardshipSubjects
import io.github.solcott.activitytracker.appview.db.Stewardships
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.db.inChunksToSet
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipState
import io.github.solcott.activitytracker.lexicon.app.GrantRole
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.pointE7
import kotlin.time.Duration.Companion.days
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

// Trail stewards (clubs/trail-stewards, segments/trail-updates): which organization club looks after a trail, and what its live trail
// updates
// say there. A stewardship is an operator's approval (`stewardships`), active while approved and while the club's handle has been a domain
// of its own, or failing to be one for under 7 days. Whether an update applies is decided here, when read, so an approval, a narrowing or a
// lapse needs no reindex.

/** How long a steward's domain may fail to verify before its stewardship lapses. */
internal val STEWARD_DOMAIN_GRACE = 7.days

/** How long a steward's condition tags lead a trail's conditions. */
internal val STEWARD_TAGS_LEAD = 14.days

/**
 * Tells a club's own domain from a handle its host hands out: a verified handle under none of [hostSuffixes] (the handle domains the group
 * host and PDSes serve, `CLUB_HANDLE_DOMAINS`) is the club's own.
 */
class ClubDomains(hostSuffixes: Collection<String>) {
    private val suffixes = hostSuffixes.map { it.trim().lowercase().removePrefix(".") }.filter { it.isNotEmpty() }

    /** [handle] as the club's own domain, or null when it's `handle.invalid` or a host's. */
    fun of(handle: String): String? {
        val lower = handle.lowercase()
        if (lower == Handle.INVALID.value || '.' !in lower) return null
        return lower.takeUnless { h -> suffixes.any { h == it || h.endsWith(".$it") } }
    }

    companion object {
        /** No host domains: every verified handle counts as the club's own (tests). */
        val ANY = ClubDomains(emptyList())
    }
}

/** A box in 1e-7 degrees. */
data class StewardBox(val minLat: Int, val minLng: Int, val maxLat: Int, val maxLng: Int) {
    fun holds(other: StewardBox): Boolean =
        other.minLat >= minLat && other.maxLat <= maxLat && other.minLng >= minLng && other.maxLng <= maxLng

    /** Whether it has an inside: each min below its max. */
    val isSound: Boolean
        get() = minLat < maxLat && minLng < maxLng

    companion object {
        fun of(minLat: Int?, minLng: Int?, maxLat: Int?, maxLng: Int?): StewardBox? =
            listOfNotNull(minLat, minLng, maxLat, maxLng).takeIf { it.size == CORNERS }?.let { (a, b, c, d) -> StewardBox(a, b, c, d) }

        /** A box's four edges, all set or none. */
        private const val CORNERS = 4
    }
}

/** A table's four nullable area columns, all set or none: a stewardship's ([STEWARDSHIP_AREA]) or an application's ([APPLICATION_AREA]). */
internal class AreaColumns(val minLat: Column<Int?>, val minLng: Column<Int?>, val maxLat: Column<Int?>, val maxLng: Column<Int?>) {
    /** [row]'s area, or null when it has none. */
    fun of(row: ResultRow): StewardBox? = StewardBox.of(row[minLat], row[minLng], row[maxLat], row[maxLng])

    /** Writes [box] into a row's area columns, or clears them. */
    fun set(row: UpdateBuilder<*>, box: StewardBox?) {
        row[minLat] = box?.minLat
        row[minLng] = box?.minLng
        row[maxLat] = box?.maxLat
        row[maxLng] = box?.maxLng
    }
}

internal val STEWARDSHIP_AREA =
    AreaColumns(Stewardships.areaMinLat, Stewardships.areaMinLng, Stewardships.areaMaxLat, Stewardships.areaMaxLng)

internal val APPLICATION_AREA =
    AreaColumns(
        StewardshipApplications.areaMinLat,
        StewardshipApplications.areaMinLng,
        StewardshipApplications.areaMaxLat,
        StewardshipApplications.areaMaxLng,
    )

/** The collections a stewardship and a trail update may name: trails, and sites (sites/crags; views serve it on crags only). */
private val TRAIL_SUBJECTS = setOf(Nsid.FEED_PATH, Nsid.FEED_SEGMENT, Nsid.FEED_SITE)

/** Whether [uri] names a path, a segment or a site, which a stewardship and a trail update may name. */
internal fun isTrailSubject(uri: AtUri): Boolean = uri.collection in TRAIL_SUBJECTS && uri.rkey != null

/** [isTrailSubject] for a string, false when it's no AT-URI. */
internal fun isTrailSubject(uri: String): Boolean = runCatching { AtUri(uri) }.getOrNull()?.let(::isTrailSubject) == true

/**
 * An active grant (clubs/trail-stewards, clubs/organization-accounts): [org]'s, exercised by [club], the club confirmed to act for it, as a
 * [role] (`GrantRole`), approved since [approvedAt], over the subjects it names and, with one, [area]; a land manager's [boundary] narrows
 * its area to the trails whose whole line it holds.
 */
internal data class ActiveSteward(
    val org: String,
    val club: String,
    val approvedAt: Long,
    val area: StewardBox?,
    val role: String = GrantRole.STEWARD,
    val boundary: Boundary? = null,
    val boundaryName: String? = null,
) {
    /** Whether its area holds a trail with [box] and [lines]: the box, then for a land manager its boundary, each line whole. */
    fun holds(box: StewardBox?, lines: List<List<GeoPoint>>?): Boolean =
        area != null && box != null && area.holds(box) && (boundary == null || (!lines.isNullOrEmpty() && lines.all(boundary::holds)))
}

/**
 * [Stewardships] rows that count at [now] as far as SQL can tell: approved, its domain not failing for [STEWARD_DOMAIN_GRACE], neither its
 * organization nor its club taken down. [activeStewards] also requires the club to be the one acting for the organization now.
 */
private fun stewardshipActive(now: Long): Op<Boolean> =
    (Stewardships.state eq ClubStewardshipState.APPROVED) and
        (Stewardships.domainFailingSince.isNull() or
            (Stewardships.domainFailingSince greater now - STEWARD_DOMAIN_GRACE.inWholeMilliseconds)) and
        clubNotTakenDown(Stewardships.orgDid) and
        clubNotTakenDown(Stewardships.clubDid) and
        // An organization account no longer active (deactivated, suspended) holds no grant; a club-only one has no actors row.
        not(accountInactive(Stewardships.orgDid))

/**
 * A grant's parsed boundary, by its organization and decision: the GeoJSON (up to 2 MB) is read, parsed and validated once per decision,
 * not on every trail view and trail update photo that asks which grants count. A decision that changes the boundary has a new decided_at.
 */
private val BOUNDARIES = boundedCache<Pair<String, Long>, ParsedBoundary>(maxSize = 256)

private class ParsedBoundary(val boundary: Boundary?)

/**
 * Drops [org]'s parsed boundaries once a decision replaced its grant: a new decision has a new decided_at, unless it falls in the same
 * millisecond as the last (a fixed clock in tests), when the old parse would otherwise still answer. Other processes see the new
 * decided_at.
 */
internal fun forgetBoundaries(org: String) {
    BOUNDARIES.asMap().keys.removeIf { it.first == org }
}

/** [Stewardships]' columns but its boundary, which [boundaryOf] reads only when [BOUNDARIES] lacks it. */
private val GRANT_COLUMNS = Stewardships.columns - Stewardships.boundary

private fun JdbcTransaction.boundaryOf(org: String, decidedAt: Long): Boundary? =
    BOUNDARIES.get(org to decidedAt) {
            val text =
                Stewardships.select(Stewardships.boundary)
                    .where { (Stewardships.orgDid eq org) and (Stewardships.decidedAt eq decidedAt) }
                    .singleOrNull()
                    ?.get(Stewardships.boundary)
            ParsedBoundary(text?.let(Boundary::of))
        }
        .boundary

private fun JdbcTransaction.activeOf(row: ResultRow): ActiveSteward {
    val boundary = boundaryOf(row[Stewardships.orgDid], row[Stewardships.decidedAt])
    return ActiveSteward(
        row[Stewardships.orgDid],
        club = row[Stewardships.clubDid],
        approvedAt = row[Stewardships.approvedAt] ?: row[Stewardships.decidedAt],
        area = STEWARDSHIP_AREA.of(row),
        role = row[Stewardships.role],
        boundary = boundary,
        boundaryName = row[Stewardships.boundaryName],
    )
}

/**
 * Grants that count at [now], of [role] when given: approved, the organization's domain not failing for [STEWARD_DOMAIN_GRACE], neither
 * side taken down, and the club the operator confirmed still the one acting for the organization ([actingClubsOf]): a broken link ends a
 * grant at once, and a newly linked club waits for an operator.
 */
internal fun JdbcTransaction.activeStewards(now: Long, role: String? = null): List<ActiveSteward> {
    val rows =
        Stewardships.select(GRANT_COLUMNS)
            .where { stewardshipActive(now) and (if (role == null) Op.TRUE else Stewardships.role eq role) }
            .map { activeOf(it) }
    val acting = actingClubsOf(rows.map { it.org })
    return rows.filter { acting[it.org] == it.club }
}

/**
 * Which subjects' updates count for a subject: its own, and for a segment those of the trails it lies on. With [limits] (a race organizer's
 * grant window by subject), an update's status applies only inside it too.
 */
private class Coverage(
    val steward: Map<String, ActiveSteward>,
    val aliases: Map<String, Set<String>>,
    val limits: Map<String, LongRange> = emptyMap(),
)

private fun isSegment(uri: String) = AtUri(uri).collection == Nsid.FEED_SEGMENT

private fun isSite(uri: String) = AtUri(uri).collection == Nsid.FEED_SITE

/** The boxes of the path, segment and site [uris]; a site's is its centre. */
private fun JdbcTransaction.boxesOf(uris: Collection<String>): Map<String, StewardBox> {
    val (sites, lines) = uris.partition(::isSite)
    val (segments, paths) = lines.partition(::isSegment)
    return boxesIn(Segments, Segments.uri, segments) +
        boxesIn(Paths, Paths.uri, paths) +
        sitesAt(sites).mapValues { (_, at) -> StewardBox(at.first, at.second, at.first, at.second) }
}

/** The centres of the site [uris] in 1e-7 degrees. */
private fun JdbcTransaction.sitesAt(uris: List<String>): Map<String, Pair<Int, Int>> =
    uris
        .inChunks { chunk ->
            Sites.select(Sites.uri, Sites.latE7, Sites.lngE7)
                .where { Sites.uri inList chunk }
                .map { it[Sites.uri] to (it[Sites.latE7] to it[Sites.lngE7]) }
        }
        .toMap()

/**
 * The lines of the path, segment and site [uris]: a segment's one, a path's pieces, a site's centre as a line of one position; one that
 * doesn't decode is left out.
 */
private fun JdbcTransaction.linesOf(uris: Collection<String>): Map<String, List<List<GeoPoint>>> {
    val (sites, trails) = uris.partition(::isSite)
    val siteLines = sitesAt(sites).map { (uri, at) -> uri to listOf(listOf(pointE7(at.first, at.second))) }
    val (segments, paths) = trails.partition(::isSegment)
    val segmentLines = segments.inChunks { chunk ->
        Segments.select(Segments.uri, Segments.line)
            .where { Segments.uri inList chunk }
            .mapNotNull { row ->
                SegmentGeometry.decodePolyline(row[Segments.line])?.let { row[Segments.uri] to listOf(it) }
            }
    }
    val pathLines = paths.inChunks { chunk ->
        Paths.select(Paths.uri, Paths.lines)
            .where { Paths.uri inList chunk }
            .map { row ->
                row[Paths.uri] to row[Paths.lines].lines().filter { it.isNotBlank() }.mapNotNull(SegmentGeometry::decodePolyline)
            }
    }
    return (segmentLines + pathLines + siteLines).toMap()
}

private fun JdbcTransaction.boxesIn(table: BoxedLineTable, uri: Column<String>, uris: List<String>): Map<String, StewardBox> =
    uris
        .inChunks { chunk ->
            table
                .select(uri, table.minLatE7, table.minLngE7, table.maxLatE7, table.maxLngE7)
                .where { uri inList chunk }
                .map { it[uri] to StewardBox(it[table.minLatE7], it[table.minLngE7], it[table.maxLatE7], it[table.maxLngE7]) }
        }
        .toMap()

/**
 * Which of [stewards] hold each of [candidates] (path and segment URIs) by area ([ActiveSteward.holds]): its box holds the candidate's box,
 * and a land manager's boundary each of its lines whole. Boxes are read only when a steward has an area, lines only when one has a
 * boundary; a candidate none holds is left out.
 */
private fun JdbcTransaction.heldBy(stewards: List<ActiveSteward>, candidates: Collection<String>): Map<String, List<ActiveSteward>> {
    val byArea = stewards.filter { it.area != null }
    if (byArea.isEmpty() || candidates.isEmpty()) return emptyMap()
    val boxes = boxesOf(candidates)
    val lines = if (byArea.any { it.boundary != null }) linesOf(candidates) else emptyMap()
    return candidates
        .associateWith { candidate -> byArea.filter { it.holds(boxes[candidate], lines[candidate]) } }
        .filterValues { it.isNotEmpty() }
}

/**
 * Each of [subjects] with the subjects whose updates and work days count for it: itself, and for a segment the served trails it lies on
 * ([servedPathsOf]).
 */
internal fun aliasesOf(subjects: Collection<String>): Map<String, Set<String>> {
    val pathsOf = servedPathsOf(subjects.filter(::isSegment))
    return subjects.associateWith { setOf(it) + pathsOf[it].orEmpty() }
}

/**
 * Who looks after each of [subjects] (path and segment URIs) as a [role]: of the active grants naming it, naming a trail a segment lies on,
 * or whose area holds it, the one approved first. Subjects no grant of that role covers are left out.
 */
private fun JdbcTransaction.coverageOf(subjects: Collection<String>, now: Long, role: String): Coverage {
    val found = grantsCovering(subjects, now, role)
    val order = compareBy<ActiveSteward>({ it.approvedAt }, { it.org })
    return Coverage(found.covering.mapValues { (_, grants) -> grants.minWith(order) }, found.aliases)
}

/**
 * Every active grant of [role] covering each of [subjects] (path and segment URIs), as [coverageOf] counts coverage (named, naming a trail
 * a segment lies on, or holding it by area), with each subject's aliases; subjects none covers are left out. Who a race's course crosses
 * (`club.getCourseCrossings`, the admin site's course-grant review) reads every one.
 */
internal fun JdbcTransaction.grantsCovering(subjects: Collection<String>, now: Long, role: String): Covering {
    val stewards = activeStewards(now, role)
    if (stewards.isEmpty() || subjects.isEmpty()) return Covering(emptyMap(), emptyMap())
    val aliases = aliasesOf(subjects)
    val named =
        aliases.values
            .flatten()
            .distinct()
            .inChunks { chunk ->
                StewardshipSubjects.select(StewardshipSubjects.orgDid, StewardshipSubjects.subjectUri)
                    .where {
                        (StewardshipSubjects.subjectUri inList chunk) and (StewardshipSubjects.orgDid inList stewards.map { it.org })
                    }
                    .map { it[StewardshipSubjects.subjectUri] to it[StewardshipSubjects.orgDid] }
            }
            .groupBy({ it.first }, { it.second })
    val held = heldBy(stewards, subjects)
    val covering =
        subjects
            .associateWith { subject ->
                val orgs = aliases.getValue(subject).flatMap { named[it].orEmpty() }.toSet()
                val holding = held[subject].orEmpty()
                stewards.filter { it.org in orgs || it in holding }
            }
            .filterValues { it.isNotEmpty() }
    return Covering(covering, aliases)
}

/** The active grants covering each subject ([grantsCovering]), and each subject's aliases. */
internal data class Covering(val covering: Map<String, List<ActiveSteward>>, val aliases: Map<String, Set<String>>)

/**
 * A live update's status as it applies to a subject: with a schedule (its own or a race organizer's grant window), from [startsAt] to
 * [endsAt] when it has an explicit end (or a grant window), which then also serves as its reopening.
 */
internal data class StewardStatusRow(
    val state: String,
    val reopensAt: Long?,
    val setAt: Long,
    val update: String,
    val startsAt: Long? = null,
    val endsAt: Long? = null,
)

/** A live update's notice: its text and photos ([ClubTrailUpdateBlobs] rows in order). */
internal data class StewardNoticeRow(
    val update: String,
    val text: String,
    val photos: List<ResultRow>,
    val postedAt: Long,
    val expiresAt: Long,
)

/** What a subject's steward says there now: each of status, notice and tags from its newest live update holding one. */
internal data class StewardOnTrail(
    val steward: ActiveSteward,
    val status: StewardStatusRow?,
    val notice: StewardNoticeRow?,
    val tags: List<String>,
    val tagsAt: Long?,
    /** When its newest live update for the subject was posted. */
    val updatedAt: Long?,
)

private data class UpdateRow(
    val uri: String,
    val club: String,
    val subject: String,
    val status: String?,
    val reopensAt: Long?,
    val notice: String?,
    val indexedAt: Long,
    val expiresAt: Long,
    val startsAt: Long?,
    val endsAt: Long?,
)

/**
 * The steward of each of [subjects] and what its live updates say there (segments/trail-updates): an update applies only within its club's
 * stewardship, a segment's steward's updates naming a trail it lies on apply to it too, and of each kind (status, notice, tags) the newest
 * wins, tags only for [STEWARD_TAGS_LEAD]. Every covered subject is listed, with or without an update.
 */
internal fun JdbcTransaction.stewardsOn(
    subjects: Collection<String>,
    now: Long,
    role: String = GrantRole.STEWARD,
): Map<String, StewardOnTrail> = sayingsOf(coverageOf(subjects.distinct(), now, role), now)

/**
 * What [steward]'s own live updates say on each of [subjects], which it looks after, whether or not an earlier steward holds the trail (Our
 * trails, where a club sees its own word): the same choice as [stewardsOn], for this one club.
 */
internal fun JdbcTransaction.stewardSaysOn(steward: ActiveSteward, subjects: Collection<String>, now: Long): Map<String, StewardOnTrail> {
    val distinct = subjects.distinct()
    return sayingsOf(Coverage(distinct.associateWith { steward }, aliasesOf(distinct)), now)
}

/**
 * What [stewards]' own live updates naming each subject directly say there (a race organizer's, segments/trail-updates): no path aliases,
 * and each update's status only inside [limits] (its grant window) as well as its own schedule.
 */
internal fun JdbcTransaction.sayingsWithin(
    stewards: Map<String, ActiveSteward>,
    limits: Map<String, LongRange>,
    now: Long,
): Map<String, StewardOnTrail> = sayingsOf(Coverage(stewards, stewards.keys.associateWith { setOf(it) }, limits), now)

/**
 * The status [own] (one club's live updates for a subject, newest first) sets at [now] within [limit] (segments/trail-updates): of those
 * whose status is in effect, a scheduled one leads, newest first within each; with none in effect, the scheduled one starting soonest,
 * served ahead of it with its start.
 */
private fun statusOf(own: List<UpdateRow>, limit: LongRange?, now: Long): StewardStatusRow? {
    val windows = own.filter { it.status != null }.mapNotNull { u -> windowOf(u, limit)?.let { u to it } }
    val (update, window) =
        windows.filter { (_, w) -> now >= w.first && now < w.last }.sortedByDescending { (u, _) -> u.scheduled }.firstOrNull()
            ?: windows
                .filter { (u, w) -> (u.scheduled || limit != null) && w.first > now }
                .minWithOrNull(compareBy<Pair<UpdateRow, LongRange>> { it.second.first }.thenByDescending { it.first.indexedAt })
            ?: return null
    val scheduled = update.scheduled || limit != null
    // Only an explicit end (or a race organizer's grant window) is served as the end and reopening; else the update's own reopensAt.
    val endsAt = window.last.takeIf { update.endsAt != null || limit != null }
    return StewardStatusRow(
        checkNotNull(update.status),
        reopensAt = endsAt ?: update.reopensAt,
        setAt = update.indexedAt,
        update = update.uri,
        startsAt = window.first.takeIf { scheduled },
        endsAt = endsAt,
    )
}

/** Whether [this] update carries its own schedule. */
private val UpdateRow.scheduled: Boolean
    get() = startsAt != null || endsAt != null

/** When [update]'s status applies, from its start to its end (exclusive), within [limit]; null when that leaves nothing. */
private fun windowOf(update: UpdateRow, limit: LongRange?): LongRange? {
    var start = update.startsAt ?: update.indexedAt
    var end = minOf(update.endsAt ?: update.expiresAt, update.expiresAt)
    if (limit != null) {
        start = maxOf(start, limit.first)
        end = minOf(end, limit.last)
    }
    return (start..end).takeIf { end > start }
}

@Suppress("LongMethod") // One query per kind of update, merged per subject.
private fun JdbcTransaction.sayingsOf(coverage: Coverage, now: Long): Map<String, StewardOnTrail> {
    if (coverage.steward.isEmpty()) return emptyMap()
    val clubs = coverage.steward.values.map { it.club }.distinct()
    val uris = coverage.steward.keys.flatMap { coverage.aliases.getValue(it) }.distinct()
    val updates =
        uris
            .inChunks { chunk -> updatesOn(chunk, clubs, now) }
            .sortedWith(compareByDescending<UpdateRow> { it.indexedAt }.thenByDescending { it.uri })
    val updateUris = updates.map { it.uri }.distinct()
    val tags =
        updateUris
            .inChunks { chunk ->
                ClubTrailUpdateTags.select(ClubTrailUpdateTags.updateUri, ClubTrailUpdateTags.tag)
                    .where { ClubTrailUpdateTags.updateUri inList chunk }
                    .map { it[ClubTrailUpdateTags.updateUri] to it[ClubTrailUpdateTags.tag] }
            }
            .groupBy({ it.first }, { it.second })
    val tagsFrom = now - STEWARD_TAGS_LEAD.inWholeMilliseconds
    val chosen =
        coverage.steward.mapValues { (subject, steward) ->
            val own = updates.filter { it.club == steward.club && it.subject in coverage.aliases.getValue(subject) }.distinctBy { it.uri }
            Triple(
                statusOf(own, coverage.limits[subject], now),
                own.firstOrNull { it.notice != null },
                own.firstOrNull { it.indexedAt > tagsFrom && !tags[it.uri].isNullOrEmpty() },
            ) to own.firstOrNull()?.indexedAt
        }
    val noticeUris = chosen.values.mapNotNull { it.first.second?.uri }.distinct()
    val photos =
        noticeUris
            .inChunks { chunk ->
                ClubTrailUpdateBlobs.selectAll()
                    .where { ClubTrailUpdateBlobs.updateUri inList chunk }
                    .orderBy(ClubTrailUpdateBlobs.sortIndex)
                    .toList()
            }
            .groupBy { it[ClubTrailUpdateBlobs.updateUri] }
    return chosen.mapValues { (subject, picked) ->
        val (withStatus, withNotice, withTags) = picked.first
        StewardOnTrail(
            coverage.steward.getValue(subject),
            status = withStatus,
            notice =
                withNotice?.let {
                    StewardNoticeRow(
                        it.uri,
                        text = checkNotNull(it.notice),
                        photos = photos[it.uri].orEmpty(),
                        postedAt = it.indexedAt,
                        expiresAt = it.expiresAt,
                    )
                },
            tags = withTags?.let { tags.getValue(it.uri) }.orEmpty(),
            tagsAt = withTags?.indexedAt,
            updatedAt = picked.second,
        )
    }
}

/** The live updates of [clubs] naming one of [subjects]. */
private fun updatesOn(subjects: List<String>, clubs: List<String>, now: Long): List<UpdateRow> =
    ClubTrailUpdates.join(ClubTrailUpdateSubjects, JoinType.INNER, ClubTrailUpdates.uri, ClubTrailUpdateSubjects.updateUri)
        .select(
            ClubTrailUpdates.uri,
            ClubTrailUpdates.clubDid,
            ClubTrailUpdateSubjects.subjectUri,
            ClubTrailUpdates.status,
            ClubTrailUpdates.reopensAt,
            ClubTrailUpdates.notice,
            ClubTrailUpdates.indexedAt,
            ClubTrailUpdates.expiresAt,
            ClubTrailUpdates.startsAt,
            ClubTrailUpdates.endsAt,
        )
        .where {
            (ClubTrailUpdateSubjects.subjectUri inList subjects) and
                (ClubTrailUpdates.clubDid inList clubs) and
                (ClubTrailUpdates.expiresAt greater now)
        }
        .map {
            UpdateRow(
                it[ClubTrailUpdates.uri],
                club = it[ClubTrailUpdates.clubDid],
                subject = it[ClubTrailUpdateSubjects.subjectUri],
                status = it[ClubTrailUpdates.status],
                reopensAt = it[ClubTrailUpdates.reopensAt],
                notice = it[ClubTrailUpdates.notice],
                indexedAt = it[ClubTrailUpdates.indexedAt],
                expiresAt = it[ClubTrailUpdates.expiresAt],
                startsAt = it[ClubTrailUpdates.startsAt],
                endsAt = it[ClubTrailUpdates.endsAt],
            )
        }

/**
 * Whether [cid] is a photo of a live update [club] posted while its stewardship counts ([activeStewards]), which `/img/club` may serve from
 * its trails space: never once the club is taken down or its stewardship ends.
 */
internal fun JdbcTransaction.isLiveTrailUpdatePhoto(club: String, cid: String, now: Long): Boolean =
    !ClubTrailUpdateBlobs.join(ClubTrailUpdates, JoinType.INNER, ClubTrailUpdateBlobs.updateUri, ClubTrailUpdates.uri)
        .select(ClubTrailUpdateBlobs.cid)
        .where {
            (ClubTrailUpdateBlobs.clubDid eq club) and
                (ClubTrailUpdateBlobs.cid eq cid) and
                (ClubTrailUpdates.expiresAt greater now) and
                clubNotTakenDown(ClubTrailUpdateBlobs.clubDid)
        }
        .limit(1)
        .empty() && activeStewards(now).any { it.club == club }

/**
 * The paths and segments [steward] looks after that are served to [viewer] (served paths, [pathServed]; segments [SegmentPlace] serves
 * them), for Our trails: the subjects its approval names, and with an area the trails and segments within it, as its coverage counts them;
 * at most [limit], counted after the served filter so served trails aren't cut by unserved ones. Named subjects come first, then paths,
 * then segments, each by URI. A land manager's boundary is tested against [page] trails in its box at a time, until [limit] are held.
 */
internal fun JdbcTransaction.stewardedSubjects(steward: ActiveSteward, viewer: Did?, limit: Int, page: Int = HELD_PAGE): List<String> {
    val named =
        StewardshipSubjects.select(StewardshipSubjects.subjectUri)
            .where { StewardshipSubjects.orgDid eq steward.org }
            .map { it[StewardshipSubjects.subjectUri] }
    val (namedSegments, namedPaths) = named.partition(::isSegment)
    val served =
        namedPaths.inChunksToSet { chunk ->
            Paths.select(Paths.uri).where { (Paths.uri inList chunk) and pathServed() }.map { it[Paths.uri] }
        } +
            namedSegments.inChunksToSet { chunk ->
                Segments.select(Segments.uri)
                    .where { (Segments.uri inList chunk) and SegmentPlace.servedTo(viewer) }
                    .map { it[Segments.uri] }
            }
    val subjects = named.filterTo(LinkedHashSet()) { it in served }
    val area = steward.area ?: return subjects.take(limit)
    // A box holds every trail within it; a boundary fewer, so candidates are tested a page at a time until enough are held.
    val size = if (steward.boundary == null) limit else page
    val sources = listOf(Triple(Paths, Paths.uri, pathServed()), Triple(Segments, Segments.uri, SegmentPlace.servedTo(viewer)))
    for ((table, uri, isServed) in sources) {
        var after: String? = null
        while (subjects.size < limit) {
            val candidates =
                table
                    .select(uri)
                    .where { boxWithin(table, area) and isServed and (after?.let { uri greater it } ?: Op.TRUE) }
                    .orderBy(uri)
                    .limit(size)
                    .map { it[uri] }
            val held = if (steward.boundary == null) candidates else heldBy(listOf(steward), candidates).keys
            candidates.filterTo(subjects) { it in held }
            if (candidates.size < size) break
            after = candidates.last()
        }
    }
    return subjects.take(limit)
}

/** How many trails in a land manager's box [stewardedSubjects] tests at a time against its boundary. */
private const val HELD_PAGE = 200

/** Where an organization's grant stands, for its page and Manage club (clubs/trail-stewards, clubs/organization-accounts). */
internal data class StewardshipStanding(
    val state: String,
    val appliedAt: Long?,
    val decidedAt: Long?,
    val domainFailingSince: Long?,
    /** The active grant, while it counts. */
    val active: ActiveSteward?,
    /** The organization it is about: the account a linked club acts for, else the club. */
    val org: String,
    val role: String,
    val boundaryName: String?,
)

/**
 * The grant of the organization [club] acts for (its linked account, else itself), or null with neither an application nor a decision: see
 * [grantStanding]. A club that acts for no organization but is still the confirmed club of another's grant, and hasn't applied since, sees
 * that grant (clubs/trail-stewards: unlinked, "Lapsed: no linked club", or waiting for the new club the organization linked), so its owners
 * and operators still find it.
 */
internal fun JdbcTransaction.stewardshipStanding(club: String, now: Long): StewardshipStanding? {
    val org = orgsActedForBy(listOf(club))[club] ?: formerOrgOf(club) ?: club
    return grantStanding(org, now, applicant = club)
}

/** The organization whose grant still names [club] as its confirmed club, unless [club] has applied since that grant was decided. */
private fun JdbcTransaction.formerOrgOf(club: String): String? =
    Stewardships.select(Stewardships.orgDid, Stewardships.applicationIndexedAt)
        .where { (Stewardships.clubDid eq club) and (Stewardships.orgDid neq club) }
        .firstOrNull()
        ?.takeIf { decision ->
            val applied =
                StewardshipApplications.select(StewardshipApplications.indexedAt)
                    .where { StewardshipApplications.clubDid eq club }
                    .singleOrNull()
                    ?.get(StewardshipApplications.indexedAt)
            applied == null || applied <= decision[Stewardships.applicationIndexedAt]
        }
        ?.get(Stewardships.orgDid)

/**
 * [org]'s grant state, or null with neither an application nor a decision: waiting while an application ([applicant]'s, else that of the
 * club acting for [org]) no decision has answered, or one newer than a rejection, is open; approved, lapsing while its domain has failed
 * under [STEWARD_DOMAIN_GRACE], lapsed after; unlinked while no club acts for it, waiting for a club while another than the confirmed one
 * does; rejected; suspended.
 */
@Suppress("CyclomaticComplexMethod") // One state per rule.
internal fun JdbcTransaction.grantStanding(org: String, now: Long, applicant: String? = null): StewardshipStanding? {
    val acting = actingClubsOf(listOf(org))[org]
    val applicationRow =
        (applicant ?: acting)?.let { club ->
            StewardshipApplications.select(StewardshipApplications.indexedAt, StewardshipApplications.role)
                .where { StewardshipApplications.clubDid eq club }
                .singleOrNull()
        }
    val application = applicationRow?.get(StewardshipApplications.indexedAt)
    val decision = Stewardships.selectAll().where { Stewardships.orgDid eq org }.singleOrNull()
    if (decision == null) {
        return application?.let {
            StewardshipStanding(
                ClubStewardshipState.WAITING,
                it,
                null,
                null,
                null,
                org = org,
                role = applicationRow[StewardshipApplications.role],
                boundaryName = null,
            )
        }
    }
    val failing = decision[Stewardships.domainFailingSince]
    val decided = decision[Stewardships.decidedAt]
    val reapplied = application != null && application > decision[Stewardships.applicationIndexedAt]
    val state =
        when (decision[Stewardships.state]) {
            ClubStewardshipState.APPROVED ->
                when {
                    acting == null -> ClubStewardshipState.UNLINKED
                    acting != decision[Stewardships.clubDid] -> ClubStewardshipState.WAITING_FOR_CLUB
                    failing == null -> ClubStewardshipState.APPROVED
                    now - failing < STEWARD_DOMAIN_GRACE.inWholeMilliseconds -> ClubStewardshipState.LAPSING
                    else -> ClubStewardshipState.LAPSED
                }
            ClubStewardshipState.REJECTED -> if (reapplied) ClubStewardshipState.WAITING else ClubStewardshipState.REJECTED
            else -> ClubStewardshipState.SUSPENDED
        }
    val active = if (state == ClubStewardshipState.APPROVED || state == ClubStewardshipState.LAPSING) activeOf(decision) else null
    return StewardshipStanding(
        state,
        appliedAt = application ?: decision[Stewardships.applicationIndexedAt],
        decidedAt = decided.takeIf { state != ClubStewardshipState.WAITING },
        domainFailingSince = failing,
        active = active,
        org = org,
        role = decision[Stewardships.role],
        boundaryName = decision[Stewardships.boundaryName],
    )
}

/**
 * Records whether organization [org]'s [handle] (a check's answer, for a club or an account; null when it couldn't be reached, which
 * changes nothing) is a domain of its own: a grant's failing time starts at the first failing check and clears once it verifies again.
 */
internal fun JdbcTransaction.recordStewardDomain(org: String, handle: String?, domains: ClubDomains, now: Long) {
    if (handle == null) return
    if (domains.of(handle) != null) {
        Stewardships.update({ Stewardships.orgDid eq org }) { it[domainFailingSince] = null }
    } else {
        Stewardships.update({ (Stewardships.orgDid eq org) and Stewardships.domainFailingSince.isNull() }) {
            it[domainFailingSince] = now
        }
    }
}

/** [club]'s own domain as its stored handle shows it, or null. */
internal fun JdbcTransaction.clubDomainOf(club: String, domains: ClubDomains): String? =
    Clubs.select(Clubs.handle).where { Clubs.did eq club }.singleOrNull()?.get(Clubs.handle)?.let(domains::of)
