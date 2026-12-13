package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.ClubEvents
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.ClubTrailUpdateBlobs
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.Organizations
import io.github.solcott.activitytracker.appview.db.Paths
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.TrailReports
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.segments.ClubDomains
import io.github.solcott.activitytracker.appview.segments.StewardNoticeRow
import io.github.solcott.activitytracker.appview.segments.StewardOnTrail
import io.github.solcott.activitytracker.appview.segments.aliasesOf
import io.github.solcott.activitytracker.appview.segments.brandReviewOf
import io.github.solcott.activitytracker.appview.segments.grantStanding
import io.github.solcott.activitytracker.appview.segments.linksOf
import io.github.solcott.activitytracker.appview.segments.officialStatusesOf
import io.github.solcott.activitytracker.appview.segments.orgsActedForBy
import io.github.solcott.activitytracker.appview.segments.stewardSaysOn
import io.github.solcott.activitytracker.appview.segments.stewardedSubjects
import io.github.solcott.activitytracker.appview.segments.stewardsOn
import io.github.solcott.activitytracker.appview.segments.stewardshipStanding
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipView
import io.github.solcott.activitytracker.lexicon.app.ClubTrailKind
import io.github.solcott.activitytracker.lexicon.app.ClubTrailView
import io.github.solcott.activitytracker.lexicon.app.GetClubTrails
import io.github.solcott.activitytracker.lexicon.app.GrantRole
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.OrganizationGrant
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationProfile
import io.github.solcott.activitytracker.lexicon.app.OrganizationView
import io.github.solcott.activitytracker.lexicon.app.StewardStatus
import io.github.solcott.activitytracker.lexicon.app.TrailClubView
import io.github.solcott.activitytracker.lexicon.app.TrailNoticeView
import io.github.solcott.activitytracker.lexicon.app.TrailStewardship
import io.github.solcott.activitytracker.lexicon.app.TrailWorkdayView
import io.ktor.http.HttpStatusCode
import kotlin.time.Clock
import kotlin.time.Instant
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * Trail stewards on trails and clubs (clubs/trail-stewards, segments/trail-updates): the steward of a path or segment and what it says
 * there, the next work day on a trail, a club's stewardship standing and its Our trails list. All of it is public; only a work day is shown
 * as its club's events are.
 */
@Suppress("TooManyFunctions") // Each view of a trail's or an organization's stewards.
class TrailStewardViews(
    private val db: Database,
    private val images: ClubImageUrls,
    private val domains: ClubDomains,
    private val clock: Clock = Clock.System,
    private val avatars: AvatarUrls = AvatarUrls(""),
) {
    /**
     * Each of [dids] that is an organization whose domain verifies, as `officialStatus.org` names it (clubs/organization-accounts): one
     * whose domain fails is named nowhere, so a mapping can't lend a status to an account that hasn't proven its domain.
     */
    internal fun JdbcTransaction.verifiedOrgViews(dids: Collection<String>): Map<String, OrganizationView> =
        organizationViewsOf(dids, domains, avatars, images).filterValues { it.domain != null }

    /**
     * [did]'s organization side on its profile (clubs/organization-accounts), or null when it declared none: its kind and text, its domain
     * and class while the domain verifies, its linked club while the link counts both ways, its grant while it counts, and, to [viewer]
     * alone when it is [did], the club its record names that doesn't name it back.
     */
    internal fun JdbcTransaction.organizationProfileOf(did: String, viewer: Did?): OrganizationProfile? {
        val row = Organizations.selectAll().where { Organizations.did eq did }.singleOrNull() ?: return null
        val view = organizationViewsOf(listOf(did), domains, avatars, images)[did]
        return if (row[Organizations.kind] == OrganizationKind.BRAND) brandProfileOf(did, row, view, viewer)
        else trailProfileOf(did, row, view, viewer)
    }

    /** A non-brand organization's side: its kind and text, its domain and class, its linked club, its grant, its claimed club. */
    private fun JdbcTransaction.trailProfileOf(did: String, row: ResultRow, view: OrganizationView?, viewer: Did?): OrganizationProfile {
        val club = linksOf(orgs = listOf(did)).singleOrNull()?.club
        val now = clock.now().toEpochMilliseconds()
        val grant =
            grantStanding(did, now)?.active?.let { active ->
                OrganizationGrant(
                    active.role,
                    trailCount = stewardedSubjects(active, viewer = null, MAX_TRAILS).size,
                    boundaryName = active.boundaryName,
                )
            }
        return OrganizationProfile(
            row[Organizations.kind],
            about = row[Organizations.about],
            contact = row[Organizations.contact],
            domain = view?.domain,
            organizationClass = view?.organizationClass,
            classSource = view?.classSource,
            club = club?.let { trailClubViews(listOf(it))[it] },
            clubClaimed = row[Organizations.clubDid]?.takeIf { club == null && viewer?.value == did }?.let(::Did),
            grant = grant,
        )
    }

    /**
     * Brand [did]'s organization side: as any organization's while it counts (its view is served, [orgIdentitiesOf]), with no club, grant
     * or class; to anyone else none until then. To [viewer] alone when it is [did], always, with its review status ([brandReviewOf]).
     */
    private fun JdbcTransaction.brandProfileOf(did: String, row: ResultRow, view: OrganizationView?, viewer: Did?): OrganizationProfile? {
        val own = viewer?.value == did
        if (view == null && !own) return null
        val review =
            if (own) {
                val handle = Actors.select(Actors.handle).where { Actors.did eq did }.singleOrNull()?.get(Actors.handle)
                brandReviewOf(did, handle ?: Handle.INVALID.value, domains)
            } else {
                null
            }
        return OrganizationProfile(
            OrganizationKind.BRAND,
            about = row[Organizations.about],
            contact = row[Organizations.contact],
            domain = view?.domain,
            brandReview = review,
        )
    }

    /**
     * Club [did]'s organization fields (clubs/organization-accounts): its class, when it is an organization club whose domain verifies, and
     * the account it acts for as staff, while the link counts both ways.
     */
    internal fun JdbcTransaction.clubOrganizationOf(did: String): ClubOrganization {
        val staffOf = linksOf(clubs = listOf(did)).singleOrNull()?.org
        val views = organizationViewsOf(listOfNotNull(did, staffOf), domains, avatars, images)
        return ClubOrganization(asOrg = views[did], staffOf = staffOf?.let(views::get))
    }

    /** [handle] as a club's own domain while it's one ([ClubDomains]), for the domain badge. */
    fun domainOf(handle: String): Handle? = domains.of(handle)?.let(::Handle)

    /**
     * The clubs [dids] as trails name them, as a signed-out reader sees them: a Private club by its handle alone, with its domain while
     * that verifies. No viewer's blocks apply: a trail's steward, like its official status, is a public fact about the trail, the same to
     * everyone.
     */
    internal fun JdbcTransaction.trailClubViews(dids: Collection<String>): Map<String, TrailClubView> {
        val rows =
            dids.distinct().inChunks { chunk ->
                Clubs.select(Clubs.did, Clubs.handle, Clubs.displayName, Clubs.avatarCid, Clubs.metaPublic, Clubs.kind)
                    .where { Clubs.did inList chunk }
                    .toList()
            }
        // The organization each acts for (clubs/organization-accounts): a linked account is named on the view, a club-only one is itself.
        val actsFor = orgsActedForBy(rows.map { it[Clubs.did] })
        val linked = actsFor.filter { (club, org) -> club != org }
        val orgs = organizationViewsOf(linked.values + rows.map { it[Clubs.did] }, domains, avatars, images)
        val shown = shownIdentities(rows.map { clubIdentityOf(it, seen = it[Clubs.metaPublic]) })
        return rows.associate { row ->
            val did = row[Clubs.did]
            // A reserved name it doesn't own shows as its handle (identity/reserved-names): displayName is required here.
            val reserved = shown[did]?.nameReserved
            did to
                TrailClubView(
                    Did(did),
                    handle = Handle(row[Clubs.handle]),
                    displayName =
                        if (reserved == NameReserved.NAME) row[Clubs.handle] else clubNameShown(row, seen = row[Clubs.metaPublic]),
                    nameReserved = reserved,
                    avatar = images.clubImageOf(row, row[Clubs.avatarCid]),
                    domain = domains.of(row[Clubs.handle])?.let(::Handle),
                    organizationClass = orgs[did]?.organizationClass,
                    org = linked[did]?.let(orgs::get),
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
                .filter { row -> rolesOf(row).any { it in ClubRole.TRAIL_POSTERS } }
                .map { it[ClubMembers.clubDid] to it[ClubMembers.memberDid] }
                .toSet()
        // Only a club acting for an organization, not taken down, is shown as a report's club (segments/trail-reports): an organization
        // club,
        // or the club an organization account counts as linked to its staff, as clients offer posting as either ([orgsActedForBy]).
        val acting = orgsActedForBy(posters.map { it.first }.distinct()).keys
        val organizations =
            acting
                .toList()
                .inChunks { chunk ->
                    Clubs.select(Clubs.did).where { (Clubs.did inList chunk) and clubNotTakenDown(Clubs.did) }.map { it[Clubs.did] }
                }
                .toSet()
        val shown = named.filter { (_, club, author) -> club to author in posters && club in organizations }
        val clubs = trailClubViews(shown.map { it.second })
        return shown.mapNotNull { (uri, club, _) -> clubs[club]?.let { uri to it } }.toMap()
    }

    /**
     * The steward of each of [subjects] that has one (or, with [role] land manager, the land manager whose jurisdiction holds it), with its
     * live status, notice and tags there.
     */
    internal fun JdbcTransaction.stewardshipsOf(
        subjects: Collection<String>,
        role: String = GrantRole.STEWARD,
    ): Map<String, TrailStewardship> {
        val stewards = stewardsOn(subjects, clock.now().toEpochMilliseconds(), role)
        val clubs = trailClubViews(stewards.values.map { it.steward.club })
        return stewards
            .mapNotNull { (subject, on) ->
                val club = clubs[on.steward.club] ?: return@mapNotNull null
                subject to
                    TrailStewardship(
                        club,
                        role = on.steward.role,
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
            images = notice.photos.map { photoImageOf(it, ClubTrailUpdateBlobs, images::url) },
            postedAt = Instant.fromEpochMilliseconds(notice.postedAt),
            expiresAt = Instant.fromEpochMilliseconds(notice.expiresAt),
        )

    /**
     * The next work day on each of [subjects] (segments/trail-updates "Work days show on their trails"): the soonest `workday` event,
     * served ([eventServed]) and not started, whose route is the subject or a served trail a segment lies on ([aliasesOf]), of a club whose
     * events [viewer] may see, with its Going count as the event's own view counts it ([shownGoing]).
     */
    @Suppress("ReturnCount") // No subjects, no work days, a club not shown.
    internal fun JdbcTransaction.workdaysOf(subjects: Collection<String>, viewer: Did?): Map<String, TrailWorkdayView> {
        if (subjects.isEmpty()) return emptyMap()
        val routes = aliasesOf(subjects)
        val events = upcomingWorkdays(routes.values.flatten().distinct(), clock.now().toEpochMilliseconds())
        if (events.isEmpty()) return emptyMap()
        val shown =
            events
                .map { it[ClubEvents.clubDid] }
                .distinct()
                .filter { club -> shownClubRow(club, viewer)?.let { eventAudience(it, viewer) } != null }
                .toSet()
        val visible = events.filter { it[ClubEvents.clubDid] in shown }
        val next =
            subjects
                .mapNotNull { subject ->
                    visible.firstOrNull { it[ClubEvents.routeUri] in routes.getValue(subject) }?.let { subject to it }
                }
                .toMap()
        val going = goingCounts(next.values, viewer)
        val clubs = trailClubViews(shown)
        return next
            .mapNotNull { (subject, event) ->
                val club = event[ClubEvents.clubDid]
                subject to
                    TrailWorkdayView(
                        AtUri(event[ClubEvents.uri]),
                        club = clubs[club] ?: return@mapNotNull null,
                        name = event[ClubEvents.name].orEmpty(),
                        startsAt = Instant.fromEpochMilliseconds(checkNotNull(event[ClubEvents.startsAt])),
                        timeZone = event[ClubEvents.timeZone] ?: "UTC",
                        goingCount = going[club to event[ClubEvents.rkey]] ?: 0,
                    )
            }
            .toMap()
    }

    /** Served `workday` events on one of [routes] that start after [now], soonest first. */
    private fun upcomingWorkdays(routes: List<String>, now: Long): List<ResultRow> =
        routes
            .inChunks { chunk ->
                ClubEvents.select(
                        ClubEvents.uri,
                        ClubEvents.clubDid,
                        ClubEvents.rkey,
                        ClubEvents.name,
                        ClubEvents.startsAt,
                        ClubEvents.timeZone,
                        ClubEvents.routeUri,
                        ClubEvents.cap,
                    )
                    .where {
                        (ClubEvents.kind eq ClubEventKind.WORKDAY) and
                            (ClubEvents.routeUri inList chunk) and
                            (ClubEvents.startsAt greater now) and
                            eventServed()
                    }
                    .toList()
            }
            .sortedWith(compareBy({ it[ClubEvents.startsAt] }, { it[ClubEvents.uri] }))

    /** Each of the event [rows]' Going count as [viewer] is shown it ([shownGoing]), one answers query per club; keyed by club and rkey. */
    private fun JdbcTransaction.goingCounts(rows: Collection<ResultRow>, viewer: Did?): Map<Pair<String, String>, Int> =
        rows
            .distinctBy { it[ClubEvents.uri] }
            .groupBy { it[ClubEvents.clubDid] }
            .flatMap { (club, events) ->
                val caps = events.associate { it[ClubEvents.rkey] to it[ClubEvents.cap] }
                shownGoing(club, answersOf(club, caps.keys), caps, viewer).map { (rkey, answers) -> (club to rkey) to answers.size }
            }
            .toMap()

    /** [club]'s stewardship as its page and Manage club show it (clubs/trail-stewards), or null with none. */
    internal fun JdbcTransaction.stewardshipViewOf(club: String): ClubStewardshipView? {
        val standing = stewardshipStanding(club, clock.now().toEpochMilliseconds()) ?: return null
        return ClubStewardshipView(
            standing.state,
            role = standing.role,
            boundaryName = standing.boundaryName,
            // Counted as everyone sees them: served trails only.
            trailCount = standing.active?.let { stewardedSubjects(it, viewer = null, MAX_TRAILS).size },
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
        shownClubRow(club, viewer) ?: throw XrpcError(HttpStatusCode.BadRequest.value, GetClubTrails.NOT_FOUND, "No such club: $club")
        val active =
            stewardshipStanding(club, clock.now().toEpochMilliseconds())?.active
                ?: throw XrpcError(HttpStatusCode.BadRequest.value, GetClubTrails.NOT_STEWARD, "This club looks after no trails")
        // Served to the viewer before the limit, so a trail taken down never crowds out one that's served.
        val subjects = stewardedSubjects(active, viewer, MAX_TRAILS)
        val (segmentUris, pathUris) = subjects.partition { AtUri(it).collection == Nsid.FEED_SEGMENT }
        val names =
            pathUris
                .inChunks { chunk ->
                    Paths.select(Paths.uri, Paths.cid, Paths.name)
                        .where { Paths.uri inList chunk }
                        .map { it[Paths.uri] to Triple(ClubTrailKind.PATH, it[Paths.name], it[Paths.cid]) }
                }
                .toMap() +
                segmentUris
                    .inChunks { chunk ->
                        Segments.select(Segments.uri, Segments.cid, Segments.currentName)
                            .where { Segments.uri inList chunk }
                            .map { it[Segments.uri] to Triple(ClubTrailKind.SEGMENT, it[Segments.currentName], it[Segments.cid]) }
                    }
                    .toMap()
        val listed = subjects.filter { it in names }
        val official = officialStatusesOf(listed, clock.now()) { verifiedOrgViews(it) }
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

/** A club's organization side (clubs/organization-accounts): itself as an organization, and the account it acts for as staff. */
internal data class ClubOrganization(val asOrg: OrganizationView?, val staffOf: OrganizationView?)
