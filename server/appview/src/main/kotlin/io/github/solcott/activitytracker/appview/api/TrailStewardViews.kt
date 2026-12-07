package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.ClubEvents
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.ClubRsvps
import io.github.solcott.activitytracker.appview.db.ClubTrailUpdateBlobs
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.PathSegments
import io.github.solcott.activitytracker.appview.db.Paths
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.TrailReports
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.decodeStringList
import io.github.solcott.activitytracker.appview.segments.ClubDomains
import io.github.solcott.activitytracker.appview.segments.StewardNoticeRow
import io.github.solcott.activitytracker.appview.segments.StewardOnTrail
import io.github.solcott.activitytracker.appview.segments.officialStatusesOf
import io.github.solcott.activitytracker.appview.segments.stewardSaysOn
import io.github.solcott.activitytracker.appview.segments.stewardedSubjects
import io.github.solcott.activitytracker.appview.segments.stewardsOn
import io.github.solcott.activitytracker.appview.segments.stewardshipStanding
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.AspectRatio
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipView
import io.github.solcott.activitytracker.lexicon.app.ClubTrailKind
import io.github.solcott.activitytracker.lexicon.app.ClubTrailView
import io.github.solcott.activitytracker.lexicon.app.GetClubTrails
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.StewardStatus
import io.github.solcott.activitytracker.lexicon.app.TrailClubView
import io.github.solcott.activitytracker.lexicon.app.TrailNoticeView
import io.github.solcott.activitytracker.lexicon.app.TrailStewardship
import io.github.solcott.activitytracker.lexicon.app.TrailWorkdayView
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import io.github.solcott.activitytracker.lexicon.community.of
import io.ktor.http.HttpStatusCode
import kotlin.time.Clock
import kotlin.time.Instant
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

/**
 * Trail stewards on trails and clubs (clubs/trail-stewards, segments/trail-updates): the steward of a path or segment and what it says
 * there, the next work day on a trail, a club's stewardship standing and its Our trails list. All of it is public; only a work day is shown
 * as its club's events are.
 */
class TrailStewardViews(
    private val db: Database,
    private val images: ClubImageUrls,
    private val domains: ClubDomains,
    private val clock: Clock = Clock.System,
) {
    /** [handle] as a club's own domain while it's one ([ClubDomains]), for the domain badge. */
    fun domainOf(handle: String): Handle? = domains.of(handle)?.let(::Handle)

    /** The clubs [dids] as trails name them: a Private club by its handle alone, with its domain while that verifies. */
    internal fun JdbcTransaction.trailClubViews(dids: Collection<String>): Map<String, TrailClubView> {
        if (dids.isEmpty()) return emptyMap()
        return Clubs.select(Clubs.did, Clubs.handle, Clubs.displayName, Clubs.avatarCid, Clubs.metaPublic)
            .where { Clubs.did inList dids.distinct() }
            .associate { row ->
                val did = row[Clubs.did]
                val public = row[Clubs.metaPublic]
                did to
                    TrailClubView(
                        Did(did),
                        handle = Handle(row[Clubs.handle]),
                        displayName = (if (public) row[Clubs.displayName] else null) ?: row[Clubs.handle],
                        avatar = row[Clubs.avatarCid]?.takeIf { public }?.let { images.url(did, it) },
                        domain = domains.of(row[Clubs.handle])?.let(::Handle),
                    )
            }
    }

    /**
     * The club each of the trail report [rows] is shown from (segments/trail-updates "Not a steward"): the club it names, only while its
     * author is a confirmed member holding owner, admin or steward there, checked now; keyed by report URI.
     */
    internal fun JdbcTransaction.reportClubsOf(rows: List<ResultRow>): Map<String, TrailClubView> {
        val named = rows.mapNotNull { row ->
            row[TrailReports.clubDid]?.let { Triple(row[TrailReports.uri], it, row[TrailReports.authorDid]) }
        }
        if (named.isEmpty()) return emptyMap()
        val posters =
            ClubMembers.select(ClubMembers.clubDid, ClubMembers.memberDid, ClubMembers.roles)
                .where {
                    (ClubMembers.clubDid inList named.map { it.second }.distinct()) and
                        (ClubMembers.memberDid inList named.map { it.third }.distinct()) and
                        confirmedMember()
                }
                .filter { row -> decodeStringList(row[ClubMembers.roles]).orEmpty().any { it in ClubRole.TRAIL_POSTERS } }
                .map { it[ClubMembers.clubDid] to it[ClubMembers.memberDid] }
                .toSet()
        // Only an organization not taken down is shown as a report's club (segments/trail-reports).
        val organizations =
            Clubs.select(Clubs.did)
                .where {
                    (Clubs.did inList posters.map { it.first }.distinct()) and
                        (Clubs.kind eq ClubKind.ORGANIZATION) and
                        clubNotTakenDown(Clubs.did)
                }
                .map { it[Clubs.did] }
                .toSet()
        val shown = named.filter { (_, club, author) -> club to author in posters && club in organizations }
        val clubs = trailClubViews(shown.map { it.second })
        return shown.mapNotNull { (uri, club, _) -> clubs[club]?.let { uri to it } }.toMap()
    }

    /** The steward of each of [subjects] that has one, with its live status, notice and tags there. */
    internal fun JdbcTransaction.stewardshipsOf(subjects: Collection<String>): Map<String, TrailStewardship> {
        val stewards = stewardsOn(subjects, clock.now().toEpochMilliseconds())
        val clubs = trailClubViews(stewards.values.map { it.steward.club })
        return stewards
            .mapNotNull { (subject, on) ->
                val club = clubs[on.steward.club] ?: return@mapNotNull null
                subject to
                    TrailStewardship(
                        club,
                        status = statusOf(on),
                        notice = on.notice?.let(::noticeOf),
                        tags = on.tags,
                        tagsAt = on.tagsAt?.let(Instant::fromEpochMilliseconds),
                    )
            }
            .toMap()
    }

    private fun statusOf(on: StewardOnTrail): StewardStatus? =
        on.status?.let {
            StewardStatus(
                it.state,
                setAt = Instant.fromEpochMilliseconds(it.setAt),
                update = AtUri(it.update),
                reopensAt = it.reopensAt?.let(Instant::fromEpochMilliseconds),
            )
        }

    private fun noticeOf(notice: StewardNoticeRow): TrailNoticeView =
        TrailNoticeView(
            AtUri(notice.update),
            text = notice.text,
            images =
                notice.photos.map { row ->
                    val width = row[ClubTrailUpdateBlobs.width]
                    val height = row[ClubTrailUpdateBlobs.height]
                    ActivityMediaView.Image(
                        fullsize = images.url(row[ClubTrailUpdateBlobs.clubDid], row[ClubTrailUpdateBlobs.cid]),
                        alt = row[ClubTrailUpdateBlobs.alt],
                        aspectRatio = if (width != null && height != null) AspectRatio(width, height = height) else null,
                    )
                },
            postedAt = Instant.fromEpochMilliseconds(notice.postedAt),
            expiresAt = Instant.fromEpochMilliseconds(notice.expiresAt),
        )

    /**
     * The next work day on each of [subjects] (segments/trail-updates "Work days show on their trails"): the soonest `workday` event, not
     * cancelled, taken down or started, whose route is the subject or a trail a segment lies on, of a club whose events [viewer] may see,
     * with its Going count as the event's own view counts it.
     */
    @Suppress("ReturnCount")
    internal fun JdbcTransaction.workdaysOf(subjects: Collection<String>, viewer: Did?): Map<String, TrailWorkdayView> {
        if (subjects.isEmpty()) return emptyMap()
        val now = clock.now().toEpochMilliseconds()
        val segments = subjects.filter { AtUri(it).collection == Nsid.FEED_SEGMENT }
        val pathsOf =
            if (segments.isEmpty()) emptyMap()
            else
                PathSegments.select(PathSegments.segmentUri, PathSegments.pathUri)
                    .where { PathSegments.segmentUri inList segments }
                    .groupBy({ it[PathSegments.segmentUri] }, { it[PathSegments.pathUri] })
        val routes = subjects.associateWith { setOf(it) + pathsOf[it].orEmpty() }
        val events =
            ClubEvents.select(
                    ClubEvents.uri,
                    ClubEvents.clubDid,
                    ClubEvents.rkey,
                    ClubEvents.name,
                    ClubEvents.startsAt,
                    ClubEvents.timeZone,
                    ClubEvents.routeUri,
                    ClubEvents.status,
                    ClubEvents.cap,
                )
                .where {
                    (ClubEvents.kind eq ClubEventKind.WORKDAY) and
                        (ClubEvents.routeUri inList routes.values.flatten().distinct()) and
                        (ClubEvents.startsAt greater now) and
                        eventNotTakenDown()
                }
                .orderBy(ClubEvents.startsAt to SortOrder.ASC, ClubEvents.uri to SortOrder.ASC)
                .filter { CalendarEventStatus.of(it[ClubEvents.status]) != CalendarEventStatus.CANCELLED }
        if (events.isEmpty()) return emptyMap()
        val shown =
            events
                .map { it[ClubEvents.clubDid] }
                .distinct()
                .filter { club -> clubShownTo(club, viewer)?.let { eventAudience(it, viewer) } != null }
                .toSet()
        val visible = events.filter { it[ClubEvents.clubDid] in shown }
        val clubs = trailClubViews(shown)
        return subjects
            .mapNotNull { subject ->
                val event = visible.firstOrNull { it[ClubEvents.routeUri] in routes.getValue(subject) } ?: return@mapNotNull null
                val club = event[ClubEvents.clubDid]
                subject to
                    TrailWorkdayView(
                        AtUri(event[ClubEvents.uri]),
                        club = clubs[club] ?: return@mapNotNull null,
                        name = event[ClubEvents.name].orEmpty(),
                        startsAt = Instant.fromEpochMilliseconds(checkNotNull(event[ClubEvents.startsAt])),
                        timeZone = event[ClubEvents.timeZone] ?: "UTC",
                        goingCount = goingCount(club, event[ClubEvents.rkey], event[ClubEvents.cap], viewer),
                    )
            }
            .toMap()
    }

    /** Confirmed members Going to [club]'s event [rkey] within its [cap], in the order each first said Going, less blocks and takedowns. */
    private fun JdbcTransaction.goingCount(club: String, rkey: String, cap: Int?, viewer: Did?): Int {
        val going =
            ClubRsvps.select(ClubRsvps.authorDid, ClubRsvps.status, ClubRsvps.firstGoingAt)
                .where {
                    (ClubRsvps.clubDid eq club) and
                        (ClubRsvps.eventRkey eq rkey) and
                        confirmedMemberOf(org.jetbrains.exposed.v1.core.stringParam(club), ClubRsvps.authorDid)
                }
                .filter { it[ClubRsvps.status] == CalendarRsvpStatus.GOING }
                .sortedWith(compareBy({ it[ClubRsvps.firstGoingAt] ?: Long.MAX_VALUE }, { it[ClubRsvps.authorDid] }))
                .map { it[ClubRsvps.authorDid] }
        val within = if (cap == null) going else going.take(cap)
        val hidden = takenDownAccounts(club) + (viewer?.let { blockedAmong(it.value, within) }.orEmpty())
        return within.count { it !in hidden || it == viewer?.value }
    }

    /** [club]'s stewardship as its page and Manage club show it (clubs/trail-stewards), or null with none. */
    internal fun JdbcTransaction.stewardshipViewOf(club: String): ClubStewardshipView? {
        val standing = stewardshipStanding(club, clock.now().toEpochMilliseconds()) ?: return null
        return ClubStewardshipView(
            standing.state,
            trailCount = standing.active?.let { stewardedSubjects(it, MAX_TRAILS).size },
            appliedAt = standing.appliedAt?.let(Instant::fromEpochMilliseconds),
            decidedAt = standing.decidedAt?.let(Instant::fromEpochMilliseconds),
            domainFailingSince = standing.domainFailingSince?.let(Instant::fromEpochMilliseconds),
        )
    }

    /**
     * `club.getClubTrails`: every trail and segment an active steward looks after, served to [viewer], each with its official status and
     * what the club says there; closed first, then by name. `NotFound` for a club the viewer can't find, `NotSteward` without an active
     * stewardship.
     */
    suspend fun clubTrails(viewer: Did?, params: GetClubTrails.Params): GetClubTrails.Output = db.tx {
        val club = params.club.value
        clubShownTo(club, viewer) ?: throw XrpcError(HttpStatusCode.BadRequest.value, GetClubTrails.NOT_FOUND, "No such club: $club")
        val active =
            stewardshipStanding(club, clock.now().toEpochMilliseconds())?.active
                ?: throw XrpcError(HttpStatusCode.BadRequest.value, GetClubTrails.NOT_STEWARD, "This club looks after no trails")
        val subjects = stewardedSubjects(active, MAX_TRAILS)
        val (segmentUris, pathUris) = subjects.partition { AtUri(it).collection == Nsid.FEED_SEGMENT }
        val names = mutableMapOf<String, Triple<String, String, String>>()
        if (pathUris.isNotEmpty()) {
            Paths.select(Paths.uri, Paths.cid, Paths.name)
                .where { (Paths.uri inList pathUris) and pathServed() }
                .forEach { names[it[Paths.uri]] = Triple(ClubTrailKind.PATH, it[Paths.name], it[Paths.cid]) }
        }
        if (segmentUris.isNotEmpty()) {
            Segments.select(Segments.uri, Segments.cid, Segments.currentName)
                .where { (Segments.uri inList segmentUris) and SegmentPlace.servedTo(viewer) }
                .forEach { names[it[Segments.uri]] = Triple(ClubTrailKind.SEGMENT, it[Segments.currentName], it[Segments.cid]) }
        }
        val listed = subjects.filter { it in names }
        val official = officialStatusesOf(listed, clock.now())
        // This club's own word, even where another steward approved earlier holds the trail and the trail's pages show that one's.
        val said = stewardSaysOn(active, listed, clock.now().toEpochMilliseconds())
        val trails = listed.map { uri ->
            val (kind, name, cid) = names.getValue(uri)
            val on = said[uri]
            ClubTrailView(
                AtUri(uri),
                kind = kind,
                name = name,
                cid = Cid(cid).takeIf { kind == ClubTrailKind.SEGMENT },
                officialStatus = official[uri],
                status = on?.let(::statusOf),
                notice = on?.notice?.let(::noticeOf),
                tags = on?.tags.orEmpty(),
                updatedAt = on?.updatedAt?.let(Instant::fromEpochMilliseconds),
            )
        }
        GetClubTrails.Output(
            trails.sortedWith(
                compareByDescending<ClubTrailView> {
                        it.status?.state == OfficialTrailState.CLOSED || it.officialStatus?.state == OfficialTrailState.CLOSED
                    }
                    .thenBy { it.name.lowercase() },
            ),
        )
    }

    companion object {
        /** The most trails Our trails lists (`club.getClubTrails#output.trails`). */
        const val MAX_TRAILS = 2000
    }
}
