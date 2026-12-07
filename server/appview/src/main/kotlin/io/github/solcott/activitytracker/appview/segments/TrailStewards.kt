@file:Suppress("TooManyFunctions") // Stewardship, coverage and what stewards say, each read once per view.

package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.api.SegmentPlace
import io.github.solcott.activitytracker.appview.api.boxWithin
import io.github.solcott.activitytracker.appview.api.clubNotTakenDown
import io.github.solcott.activitytracker.appview.api.pathServed
import io.github.solcott.activitytracker.appview.api.servedPathsOf
import io.github.solcott.activitytracker.appview.api.servedTo
import io.github.solcott.activitytracker.appview.db.BoxedLineTable
import io.github.solcott.activitytracker.appview.db.ClubTrailUpdateBlobs
import io.github.solcott.activitytracker.appview.db.ClubTrailUpdateSubjects
import io.github.solcott.activitytracker.appview.db.ClubTrailUpdateTags
import io.github.solcott.activitytracker.appview.db.ClubTrailUpdates
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.Paths
import io.github.solcott.activitytracker.appview.db.Segments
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

/** The collections a stewardship and a trail update may name. */
private val TRAIL_SUBJECTS = setOf(Nsid.FEED_PATH, Nsid.FEED_SEGMENT)

/** Whether [uri] names a path or a segment, which a stewardship and a trail update may name. */
internal fun isTrailSubject(uri: AtUri): Boolean = uri.collection in TRAIL_SUBJECTS && uri.rkey != null

/** [isTrailSubject] for a string, false when it's no AT-URI. */
internal fun isTrailSubject(uri: String): Boolean = runCatching { AtUri(uri) }.getOrNull()?.let(::isTrailSubject) == true

/** An active stewardship: [club], approved since [approvedAt], over the subjects it names and, with one, [area]. */
internal data class ActiveSteward(val club: String, val approvedAt: Long, val area: StewardBox?)

/** [Stewardships] rows that count at [now]: approved, its domain not failing for [STEWARD_DOMAIN_GRACE], its club not taken down. */
private fun stewardshipActive(now: Long): Op<Boolean> =
    (Stewardships.state eq ClubStewardshipState.APPROVED) and
        (Stewardships.domainFailingSince.isNull() or
            (Stewardships.domainFailingSince greater now - STEWARD_DOMAIN_GRACE.inWholeMilliseconds)) and
        clubNotTakenDown(Stewardships.clubDid)

/** Approved stewardships whose domain hasn't failed for [STEWARD_DOMAIN_GRACE], of clubs not taken down. */
internal fun JdbcTransaction.activeStewards(now: Long): List<ActiveSteward> =
    Stewardships.selectAll()
        .where { stewardshipActive(now) }
        .map {
            ActiveSteward(
                it[Stewardships.clubDid],
                approvedAt = it[Stewardships.approvedAt] ?: it[Stewardships.decidedAt],
                area = STEWARDSHIP_AREA.of(it),
            )
        }

/** Which subjects' updates count for a subject: its own, and for a segment those of the trails it lies on. */
private class Coverage(val steward: Map<String, ActiveSteward>, val aliases: Map<String, Set<String>>)

private fun isSegment(uri: String) = AtUri(uri).collection == Nsid.FEED_SEGMENT

/** The boxes of the path and segment [uris]. */
private fun JdbcTransaction.boxesOf(uris: Collection<String>): Map<String, StewardBox> {
    val (segments, paths) = uris.partition(::isSegment)
    return boxesIn(Segments, Segments.uri, segments) + boxesIn(Paths, Paths.uri, paths)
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
 * Each of [subjects] with the subjects whose updates and work days count for it: itself, and for a segment the served trails it lies on
 * ([servedPathsOf]).
 */
internal fun aliasesOf(subjects: Collection<String>): Map<String, Set<String>> {
    val pathsOf = servedPathsOf(subjects.filter(::isSegment))
    return subjects.associateWith { setOf(it) + pathsOf[it].orEmpty() }
}

/**
 * Who looks after each of [subjects] (path and segment URIs): of the active stewardships naming it, naming a trail a segment lies on, or
 * whose area holds it, the one approved first. Subjects no steward covers are left out.
 */
private fun JdbcTransaction.coverageOf(subjects: Collection<String>, now: Long): Coverage {
    val stewards = activeStewards(now)
    if (stewards.isEmpty() || subjects.isEmpty()) return Coverage(emptyMap(), emptyMap())
    val aliases = aliasesOf(subjects)
    val named =
        aliases.values
            .flatten()
            .distinct()
            .inChunks { chunk ->
                StewardshipSubjects.select(StewardshipSubjects.clubDid, StewardshipSubjects.subjectUri)
                    .where {
                        (StewardshipSubjects.subjectUri inList chunk) and (StewardshipSubjects.clubDid inList stewards.map { it.club })
                    }
                    .map { it[StewardshipSubjects.subjectUri] to it[StewardshipSubjects.clubDid] }
            }
            .groupBy({ it.first }, { it.second })
    val boxes = if (stewards.any { it.area != null }) boxesOf(subjects) else emptyMap()
    val order = compareBy<ActiveSteward>({ it.approvedAt }, { it.club })
    val steward =
        subjects
            .mapNotNull { subject ->
                val clubs = aliases.getValue(subject).flatMap { named[it].orEmpty() }.toSet()
                val box = boxes[subject]
                stewards
                    .filter { it.club in clubs || (it.area != null && box != null && it.area.holds(box)) }
                    .minWithOrNull(order)
                    ?.let { subject to it }
            }
            .toMap()
    return Coverage(steward, aliases)
}

/** A live update's status as it applies to a subject. */
internal data class StewardStatusRow(val state: String, val reopensAt: Long?, val setAt: Long, val update: String)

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
)

/**
 * The steward of each of [subjects] and what its live updates say there (segments/trail-updates): an update applies only within its club's
 * stewardship, a segment's steward's updates naming a trail it lies on apply to it too, and of each kind (status, notice, tags) the newest
 * wins, tags only for [STEWARD_TAGS_LEAD]. Every covered subject is listed, with or without an update.
 */
internal fun JdbcTransaction.stewardsOn(subjects: Collection<String>, now: Long): Map<String, StewardOnTrail> =
    sayingsOf(coverageOf(subjects.distinct(), now), now)

/**
 * What [steward]'s own live updates say on each of [subjects], which it looks after, whether or not an earlier steward holds the trail (Our
 * trails, where a club sees its own word): the same choice as [stewardsOn], for this one club.
 */
internal fun JdbcTransaction.stewardSaysOn(steward: ActiveSteward, subjects: Collection<String>, now: Long): Map<String, StewardOnTrail> {
    val distinct = subjects.distinct()
    return sayingsOf(Coverage(distinct.associateWith { steward }, aliasesOf(distinct)), now)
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
                own.firstOrNull { it.status != null },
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
            status =
                withStatus?.let {
                    StewardStatusRow(checkNotNull(it.status), reopensAt = it.reopensAt, setAt = it.indexedAt, update = it.uri)
                },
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
            )
        }

/**
 * Whether [cid] is a photo of a live update [club] posted while its stewardship counts ([activeStewards]), which `/img/club` may serve from
 * its trails space: never once the club is taken down or its stewardship ends.
 */
internal fun JdbcTransaction.isLiveTrailUpdatePhoto(club: String, cid: String, now: Long): Boolean =
    !ClubTrailUpdateBlobs.join(ClubTrailUpdates, JoinType.INNER, ClubTrailUpdateBlobs.updateUri, ClubTrailUpdates.uri)
        .join(Stewardships, JoinType.INNER, ClubTrailUpdates.clubDid, Stewardships.clubDid)
        .select(ClubTrailUpdateBlobs.cid)
        .where {
            (ClubTrailUpdateBlobs.clubDid eq club) and
                (ClubTrailUpdateBlobs.cid eq cid) and
                (ClubTrailUpdates.expiresAt greater now) and
                clubNotTakenDown(ClubTrailUpdateBlobs.clubDid) and
                stewardshipActive(now)
        }
        .limit(1)
        .empty()

/**
 * The paths and segments [steward] looks after that are served to [viewer] (served paths, [pathServed]; segments [SegmentPlace] serves
 * them), for Our trails: the subjects its approval names, and with an area the trails and segments within it, as its coverage counts them;
 * at most [limit], counted after the served filter so served trails aren't cut by unserved ones.
 */
internal fun JdbcTransaction.stewardedSubjects(steward: ActiveSteward, viewer: Did?, limit: Int): List<String> {
    val named =
        StewardshipSubjects.select(StewardshipSubjects.subjectUri)
            .where { StewardshipSubjects.clubDid eq steward.club }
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
    val area = steward.area ?: return named.filter { it in served }.take(limit)
    val inArea =
        Paths.select(Paths.uri).where { boxWithin(Paths, area) and pathServed() }.orderBy(Paths.uri).limit(limit).map { it[Paths.uri] }
    val segmentsInArea =
        Segments.select(Segments.uri)
            .where { boxWithin(Segments, area) and SegmentPlace.servedTo(viewer) }
            .orderBy(Segments.uri)
            .limit(limit)
            .map { it[Segments.uri] }
    return (named.filter { it in served } + inArea + segmentsInArea).distinct().take(limit)
}

/** Where a club's stewardship stands, for its page and Manage club (clubs/trail-stewards). */
internal data class StewardshipStanding(
    val state: String,
    val appliedAt: Long?,
    val decidedAt: Long?,
    val domainFailingSince: Long?,
    /** The active stewardship, while it counts. */
    val active: ActiveSteward?,
)

/**
 * [club]'s stewardship state, or null with neither an application nor a decision: waiting while an application no decision has answered, or
 * one newer than a rejection, is open; approved, lapsing while its domain has failed under [STEWARD_DOMAIN_GRACE], lapsed after; rejected;
 * suspended.
 */
internal fun JdbcTransaction.stewardshipStanding(club: String, now: Long): StewardshipStanding? {
    val application =
        StewardshipApplications.select(StewardshipApplications.indexedAt)
            .where { StewardshipApplications.clubDid eq club }
            .singleOrNull()
            ?.get(StewardshipApplications.indexedAt)
    val decision = Stewardships.selectAll().where { Stewardships.clubDid eq club }.singleOrNull()
    if (decision == null) return application?.let { StewardshipStanding(ClubStewardshipState.WAITING, it, null, null, null) }
    val failing = decision[Stewardships.domainFailingSince]
    val decided = decision[Stewardships.decidedAt]
    val reapplied = application != null && application > decision[Stewardships.applicationIndexedAt]
    val state =
        when (decision[Stewardships.state]) {
            ClubStewardshipState.APPROVED ->
                when {
                    failing == null -> ClubStewardshipState.APPROVED
                    now - failing < STEWARD_DOMAIN_GRACE.inWholeMilliseconds -> ClubStewardshipState.LAPSING
                    else -> ClubStewardshipState.LAPSED
                }
            ClubStewardshipState.REJECTED -> if (reapplied) ClubStewardshipState.WAITING else ClubStewardshipState.REJECTED
            else -> ClubStewardshipState.SUSPENDED
        }
    val active =
        if (state == ClubStewardshipState.APPROVED || state == ClubStewardshipState.LAPSING) {
            ActiveSteward(club, approvedAt = decision[Stewardships.approvedAt] ?: decided, area = STEWARDSHIP_AREA.of(decision))
        } else null
    return StewardshipStanding(
        state,
        appliedAt = application ?: decision[Stewardships.applicationIndexedAt],
        decidedAt = decided.takeIf { state != ClubStewardshipState.WAITING },
        domainFailingSince = failing,
        active = active,
    )
}

/**
 * Records whether [club]'s [handle] (a check's answer; null when it couldn't be reached, which changes nothing) is a domain of its own: a
 * stewardship's failing time starts at the first failing check and clears once it verifies again.
 */
internal fun JdbcTransaction.recordStewardDomain(club: String, handle: String?, domains: ClubDomains, now: Long) {
    if (handle == null) return
    if (domains.of(handle) != null) {
        Stewardships.update({ Stewardships.clubDid eq club }) { it[domainFailingSince] = null }
    } else {
        Stewardships.update({ (Stewardships.clubDid eq club) and Stewardships.domainFailingSince.isNull() }) {
            it[domainFailingSince] = now
        }
    }
}

/** [club]'s own domain as its stored handle shows it, or null. */
internal fun JdbcTransaction.clubDomainOf(club: String, domains: ClubDomains): String? =
    Clubs.select(Clubs.handle).where { Clubs.did eq club }.singleOrNull()?.get(Clubs.handle)?.let(domains::of)
