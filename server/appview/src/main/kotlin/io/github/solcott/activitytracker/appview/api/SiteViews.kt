@file:Suppress("TooManyFunctions") // The site routes and their dive-named aliases, and the filters and views they share.

package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.auth.AuthException
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityCrags
import io.github.solcott.activitytracker.appview.db.ActivityTierRow
import io.github.solcott.activitytracker.appview.db.Routes
import io.github.solcott.activitytracker.appview.db.SegmentTracks
import io.github.solcott.activitytracker.appview.db.SiteVisits
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.db.excludedFromLeaderboards
import io.github.solcott.activitytracker.appview.db.hidesFromLeaderboards
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.db.inWindow
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.LIVE_STATUSES
import io.github.solcott.activitytracker.appview.index.REPORTED_KINDS
import io.github.solcott.activitytracker.appview.index.SiteKinds
import io.github.solcott.activitytracker.appview.index.VisitRule
import io.github.solcott.activitytracker.appview.index.mayReportSite
import io.github.solcott.activitytracker.appview.index.movedSiteUri
import io.github.solcott.activitytracker.appview.index.resolveHandoff
import io.github.solcott.activitytracker.appview.index.siteDuplicatesOf
import io.github.solcott.activitytracker.appview.index.storedSiteRecord
import io.github.solcott.activitytracker.appview.index.validPositionE7
import io.github.solcott.activitytracker.appview.segments.SegmentNameRules
import io.github.solcott.activitytracker.appview.segments.closureStatusOf
import io.github.solcott.activitytracker.appview.segments.isImporter
import io.github.solcott.activitytracker.appview.segments.mayPropose
import io.github.solcott.activitytracker.appview.segments.requireImporter
import io.github.solcott.activitytracker.appview.segments.ridersAmong
import io.github.solcott.activitytracker.appview.todayUtc
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityCragView
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.CheckDiveSite
import io.github.solcott.activitytracker.lexicon.app.CheckDiveSites
import io.github.solcott.activitytracker.lexicon.app.CheckSite
import io.github.solcott.activitytracker.lexicon.app.CheckSites
import io.github.solcott.activitytracker.lexicon.app.DiveSiteConditions
import io.github.solcott.activitytracker.lexicon.app.DiveSiteMonth
import io.github.solcott.activitytracker.lexicon.app.DiveSiteRegularEntry
import io.github.solcott.activitytracker.lexicon.app.DiveSiteView
import io.github.solcott.activitytracker.lexicon.app.DiveSiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.DiveSiteViewerState
import io.github.solcott.activitytracker.lexicon.app.GetActivityCrags
import io.github.solcott.activitytracker.lexicon.app.GetActivityVenues
import io.github.solcott.activitytracker.lexicon.app.GetDiveSite
import io.github.solcott.activitytracker.lexicon.app.GetDiveSiteConditions
import io.github.solcott.activitytracker.lexicon.app.GetDiveSiteRegulars
import io.github.solcott.activitytracker.lexicon.app.GetSite
import io.github.solcott.activitytracker.lexicon.app.GetSiteConditions
import io.github.solcott.activitytracker.lexicon.app.GetSiteRegulars
import io.github.solcott.activitytracker.lexicon.app.GetSiteReports
import io.github.solcott.activitytracker.lexicon.app.GrantRole
import io.github.solcott.activitytracker.lexicon.app.MAX_DIVES
import io.github.solcott.activitytracker.lexicon.app.Paging
import io.github.solcott.activitytracker.lexicon.app.RegularsPeriod
import io.github.solcott.activitytracker.lexicon.app.SearchDiveSiteNames
import io.github.solcott.activitytracker.lexicon.app.SearchDiveSites
import io.github.solcott.activitytracker.lexicon.app.SearchSegments
import io.github.solcott.activitytracker.lexicon.app.SearchSiteNames
import io.github.solcott.activitytracker.lexicon.app.SearchSites
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidateCheck
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SiteClimbing
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteReach
import io.github.solcott.activitytracker.lexicon.app.SiteRegularEntry
import io.github.solcott.activitytracker.lexicon.app.SiteVenue
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteViewerState
import io.github.solcott.activitytracker.lexicon.app.SiteViewerVisits
import io.github.solcott.activitytracker.lexicon.app.SiteVisitCounts
import io.github.solcott.activitytracker.lexicon.app.SiteWater
import io.github.solcott.activitytracker.lexicon.app.VenueSport
import io.github.solcott.activitytracker.lexicon.app.asDiveSite
import io.github.solcott.activitytracker.lexicon.app.isWater
import io.github.solcott.activitytracker.lexicon.app.showsElevation
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.medianOfLongs
import io.github.solcott.activitytracker.location.pointE7
import kotlin.time.Clock
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.count
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.core.max
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * Sites of every kind (sites/site-records, sites/site-kinds) and what the AppView derives from the visits to them: a dive site's conditions
 * (sites/site-conditions) and Regulars (sites/site-regulars). The dive-named queries are aliases released apps still call, serving sites of
 * kind dive as dive site views. A site is public, but an account that isn't served, or a taken-down site record, hides it
 * ([Place.servedTo]). A visit is served only to viewers admitted to its stored visibility and to its activity's row ([visitsVisibleTo]),
 * and a visit's conditions only to those also admitted to its Dive tier, so nothing here reveals a dive the viewer couldn't otherwise see.
 */
@Suppress("LongParameterList") // Its config.
class SiteViews(
    private val db: Database,
    private val avatars: AvatarUrls,
    private val clock: Clock = Clock.System,
    /** The segment importer's account, the only caller of [checkImported] and whose allowance is always whole. */
    private val segmentImporter: Did? = null,
    private val names: SegmentNameRules = SegmentNameRules(),
    /** Links to crag report photos (sites/crags), through the media redirect. */
    private val media: MediaUrls = MediaUrls(""),
    private val stewards: TrailStewardViews? = null,
) {
    /** A site whatever its status, with its names and the viewer's naming flags. `NotFound` when it isn't served or of an unknown kind. */
    @Suppress("CyclomaticComplexMethod") // What each kind adds, read in line.
    suspend fun site(viewer: Did?, params: GetSite.Params): GetSite.Output = db.tx {
        // A moved dive site's old URI finds its feed.site (sites/site-moves), a handed-off site's its successor (sites/site-handoffs).
        val asked = movedSiteUri(params.uri.value)
        val uri = asked.takeIf(::siteIndexed) ?: resolveHandoff(asked, ::siteIndexed) ?: asked
        val row =
            Sites.selectAll().where { (Sites.uri eq uri) and SitePlace.servedTo(viewer) and knownKinds() }.firstOrNull() ?: throw notFound()
        // Summits, passes and crags keep a visit log and counts (sites/summits, sites/crags).
        val crag = row[Sites.kind] == SiteKind.CRAG
        // Water spots keep the same log, counts and reports (sites/water-spots).
        val spot = SiteKind.isWater(row[Sites.kind])
        // Venues too, with their sports (sites/venues).
        val venue = row[Sites.kind] == SiteKind.VENUE
        val logged = SiteKind.showsElevation(row[Sites.kind]) || crag || spot || venue
        val active = row[Sites.status] == SegmentStatus.ACTIVE
        val state = viewer?.let { viewerState(uri, it, logged = logged, reported = crag || spot) }
        GetSite.Output(
            siteViews(listOf(row), avatars)
                .single()
                .copy(
                    nameHistory = nameHistory(viewer, uri, avatars),
                    nameProposals = nameProposals(viewer, uri, avatars),
                    viewer = state,
                    visitCounts = if (logged && active) visitCounts(viewer, uri) else null,
                    venueSports = if (venue && active) venueSports(viewer, uri) else null,
                )
                .let { if (crag) withCrag(it, row, viewer) else it }
                .let { if (spot) withSpot(it, row, viewer) else it },
        )
    }

    /** What [viewer] may do at the site [uri], and their visits when the site keeps a visit log ([logged]). */
    private fun JdbcTransaction.viewerState(uri: String, viewer: Did, logged: Boolean, reported: Boolean): SiteViewerState {
        val now = clock.now().toEpochMilliseconds()
        return SiteViewerState(
            canProposeName = mayPropose(uri, viewer.value, now, names),
            canVoteOnNames = ridersAmong(uri, listOf(viewer.value)).isNotEmpty(),
            visits = if (logged) viewerVisits(uri, viewer) else null,
            canReport = if (reported) mayReportSite(uri, viewer.value, now) else null,
        )
    }

    /** [view] with a crag's conditions, closure, stewards and land manager (sites/crags). */
    private fun JdbcTransaction.withCrag(view: SiteView, row: ResultRow, viewer: Did?): SiteView {
        val uri = row[Sites.uri]
        return view.copy(
            cragConditions = cragConditionsOf(uri, viewer, clock.now().toEpochMilliseconds(), avatars, media),
            officialStatus = closureOf(row),
            stewardship = stewards?.run { stewardshipsOf(listOf(uri)) }?.get(uri),
            landManager = stewards?.run { stewardshipsOf(listOf(uri), GrantRole.LAND_MANAGER) }?.get(uri),
        )
    }

    /** [view] with a water spot's conditions and official advisory or closure (sites/water-spots). */
    private fun JdbcTransaction.withSpot(view: SiteView, row: ResultRow, viewer: Did?): SiteView =
        view.copy(
            spotConditions = spotConditionsOf(row[Sites.uri], viewer, clock.now().toEpochMilliseconds(), avatars, media),
            officialStatus = closureOf(row),
        )

    /** What the closure layers say of an imported crag or water spot now (sites/crags, sites/water-spots); an athlete's takes none. */
    private fun JdbcTransaction.closureOf(row: ResultRow) =
        if (!segmentImporter.isImporter(row[Sites.authorDid])) null
        else
            closureStatusOf(row[Sites.kind], GeoPoint(row[Sites.latE7] / E7, row[Sites.lngE7] / E7), clock.now()) { dids ->
                stewards?.run { verifiedOrgViews(dids) }.orEmpty()
            }

    /**
     * A crag's or water spot's reports [viewer] is listed, newest first (sites/crags, sites/water-spots). `NotFound` when the site isn't
     * served.
     */
    suspend fun siteReports(viewer: Did?, params: GetSiteReports.Params): GetSiteReports.Output = db.tx {
        val site = movedSiteUri(params.site.value)
        val served = (Sites.uri eq site) and SitePlace.servedTo(viewer) and knownKinds() and (Sites.kind inList REPORTED_KINDS)
        if (Sites.select(Sites.uri).where { served }.empty()) throw notFound()
        val page = siteReportPage(site, viewer, Paging.clamp(params.limit), params.cursor)
        GetSiteReports.Output(siteReportViews(page.rows, clock.now().toEpochMilliseconds(), avatars, media), cursor = page.cursor)
    }

    /**
     * The venues [params]' activity's athlete may pick in its Venue strip (sites/venues): the live venues they have a visit at, at any
     * tier, that admit its sport, most sessions first, and the venue its usable track starts in. To the activity's athlete alone:
     * `NotFound` for anyone else or an activity not indexed.
     */
    suspend fun activityVenues(viewer: Did?, params: GetActivityVenues.Params): GetActivityVenues.Output = db.tx {
        val caller = viewer ?: throw AuthException("Sign in to see an activity's venues")
        val activity = params.activity
        val row = Activities.selectAll().where { Activities.uri eq activity.value }.firstOrNull()
        if (activity.authority != caller.value || row == null) throw notFound("Activity not found")
        val start = trackStartVenue(activity.value, caller)
        GetActivityVenues.Output(
            yours = activityVenueViews(yourVenues(row, caller), avatars),
            trackStart = start?.let { siteViews(listOf(it), avatars).single() },
        )
    }

    /**
     * The live crags within 2 km of [params]' activity's usable segment track, nearest first, each with its distance and whether the dwell
     * rule chose it (sites/crags): to the activity's athlete alone, empty with no track. `NotFound` for anyone else or an activity not
     * indexed.
     */
    suspend fun activityCrags(viewer: Did?, params: GetActivityCrags.Params): GetActivityCrags.Output = db.tx {
        val caller = viewer ?: throw AuthException("Sign in to see an activity's crags")
        val activity = params.activity
        val indexed = !Activities.select(Activities.uri).where { Activities.uri eq activity.value }.empty()
        if (activity.authority != caller.value || !indexed) throw notFound("Activity not found")
        val rows =
            ActivityCrags.join(Sites, JoinType.INNER, ActivityCrags.siteUri, Sites.uri)
                .selectAll()
                .where {
                    (ActivityCrags.activityUri eq activity.value) and
                        (Sites.status inList LIVE_STATUSES) and
                        (Sites.kind eq SiteKind.CRAG) and
                        SitePlace.servedTo(viewer) and
                        knownKinds()
                }
                .orderBy(ActivityCrags.distanceM to SortOrder.ASC, ActivityCrags.siteUri to SortOrder.ASC)
                .limit(MAX_ACTIVITY_CRAGS)
                .toList()
        val views = siteViews(rows, avatars)
        GetActivityCrags.Output(
            rows.zip(views) { row, view ->
                ActivityCragView(site = view, distance = row[ActivityCrags.distanceM], chosen = row[ActivityCrags.chosen])
            },
        )
    }

    /**
     * A summit's or pass's visits that [viewer] may see, counted as its Regulars board counts them (sites/summits): every one, this
     * calendar year's, and distinct athletes.
     */
    private fun JdbcTransaction.visitCounts(viewer: Did?, site: String): SiteVisitCounts {
        val year = checkNotNull(regularsWindow(RegularsPeriod.THIS_YEAR).since) { "this year's board has a first day" }
        val counted = regularVisits(viewer, site, since = null, until = null, following = false)
        fun count(extra: Op<Boolean>? = null) =
            regularsRows().select(SiteVisits.activityUri).where { extra?.let { counted and it } ?: counted }.count().toInt()
        val athletes = regularsRows().select(SiteVisits.authorDid).where { counted }.withDistinct().count().toInt()
        return SiteVisitCounts(visits = count(), thisYear = count(SiteVisits.startedOn greaterEq year), athletes = athletes)
    }

    /**
     * A venue's sports with the visits [viewer] may see, counted as its Regulars board counts them, most first, then by sport
     * (sites/venues, `siteView.venueSports`).
     */
    private fun JdbcTransaction.venueSports(viewer: Did?, site: String): List<VenueSport> {
        val counted = regularVisits(viewer, site, since = null, until = null, following = false)
        val visits = SiteVisits.activityUri.count()
        return regularsRows()
            .select(Activities.sport, visits)
            .where { counted }
            .groupBy(Activities.sport)
            .map { VenueSport(sport = it[Activities.sport], visits = it[visits].toInt()) }
            .sortedWith(compareByDescending<VenueSport> { it.visits }.thenBy { it.sport })
            .take(MAX_VENUE_SPORTS)
    }

    /** [viewer]'s own summit log at [site]: every visit of theirs, which they may always see; null without one. */
    private fun JdbcTransaction.viewerVisits(site: String, viewer: Did): SiteViewerVisits? {
        val dates =
            SiteVisits.select(SiteVisits.startedOn)
                .where { (SiteVisits.siteUri eq site) and (SiteVisits.authorDid eq viewer.value) }
                .map { it[SiteVisits.startedOn] }
                .sorted()
        if (dates.isEmpty()) return null
        val year = checkNotNull(regularsWindow(RegularsPeriod.THIS_YEAR).since) { "this year's board has a first day" }
        return SiteViewerVisits(
            count = dates.size,
            firstOn = dates.first(),
            latestOn = dates.last(),
            firstThisYearOn = dates.firstOrNull { it >= year },
        )
    }

    /** [site] for a released app: a site of kind dive only, as a dive site view. */
    suspend fun diveSite(viewer: Did?, params: GetDiveSite.Params): GetDiveSite.Output {
        val site = site(viewer, GetSite.Params(params.uri)).site
        return GetDiveSite.Output(site.asDiveSiteView() ?: throw notFound())
    }

    /**
     * Sites of [SearchSites.Params.kinds] (every known kind when none are given; unknown ones are ignored) whose centre lies in a box of at
     * most [SearchSegments.MAX_SPAN_E7] a side, oldest indexed first: active ones, and proposed ones the viewer created or visited.
     */
    suspend fun search(viewer: Did?, params: SearchSites.Params): SearchSites.Output {
        requireSearchBox(params.minLat, params.minLng, params.maxLat, params.maxLng)
        val limit = Paging.clamp(params.limit)
        val kinds = kindsOf(params.kinds)
        return db.tx {
            val rows =
                Sites.selectAll()
                    .where {
                        SitePlace.shownInSearch(viewer) and
                            (Sites.kind inList kinds) and
                            pointInBox(
                                Sites.latE7,
                                Sites.lngE7,
                                SearchBox(params.minLat, params.minLng, params.maxLat, params.maxLng),
                            ) and
                            venueFacilitiesFilter(kinds, params.facilities) and
                            keysetAfter(Sites.indexedAt, Sites.uri, params.cursor)
                    }
                    .orderBy(Sites.indexedAt to SortOrder.ASC, Sites.uri to SortOrder.ASC)
                    .limit(limit)
                    .toList()
            val next = nextCursor(rows, limit) { cursorOf(it[Sites.indexedAt], it[Sites.uri]) }
            SearchSites.Output(siteViews(rows, avatars), cursor = next)
        }
    }

    /** [search] for a released app: dive sites only. */
    suspend fun searchDive(viewer: Did?, params: SearchDiveSites.Params): SearchDiveSites.Output {
        val found =
            search(
                viewer,
                SearchSites.Params(
                    minLat = params.minLat,
                    minLng = params.minLng,
                    maxLat = params.maxLat,
                    maxLng = params.maxLng,
                    kinds = listOf(SiteKind.DIVE),
                    limit = params.limit,
                    cursor = params.cursor,
                ),
            )
        return SearchDiveSites.Output(found.sites.mapNotNull { it.asDiveSiteView() }, cursor = found.cursor)
    }

    /**
     * Sites of the kinds asked for whose current name contains the query, ignoring case: the whole name, then its start, then a word's
     * start, then anywhere, then nearest the centre or by name, paged by offset (sites/site-records). The same sites [search] serves; with
     * a box, only those whose centre is in it.
     */
    suspend fun searchNames(viewer: Did?, params: SearchSiteNames.Params): SearchSiteNames.Output {
        val box = nameSearchBox(params.minLat, params.minLng, params.maxLat, params.maxLng)
        val near = nameSearchCentre(params.nearLat, params.nearLng)
        val q = params.q.trim().take(SearchSiteNames.MAX_Q_LENGTH).lowercase()
        if (q.isEmpty()) return SearchSiteNames.Output(emptyList())
        val limit = Paging.clamp(params.limit)
        val offset = offsetOf(params.cursor)
        val kinds = kindsOf(params.kinds)
        return db.tx {
            val name = Sites.currentName.lowerCase()
            val match = NameMatch(q)
            val rank = nameRank(name, q, match)
            val inBox = box?.let { pointInBox(Sites.latE7, Sites.lngE7, it) } ?: Op.TRUE
            // Within a match, nearest the centre first, or by name without one.
            val within: Expression<*> =
                near?.let { (lat, lng) -> BoxDistance(lat, lng, Sites.latE7, Sites.latE7, Sites.lngE7, Sites.lngE7) } ?: name
            val rows =
                Sites.selectAll()
                    .where {
                        SitePlace.shownInSearch(viewer) and
                            (Sites.kind inList kinds) and
                            (name like match.anywhere) and
                            inBox and
                            venueFacilitiesFilter(kinds, params.facilities)
                    }
                    .orderBy(rank to SortOrder.ASC, within to SortOrder.ASC, Sites.uri to SortOrder.ASC)
                    .limit(limit)
                    .offset(offset.toLong())
                    .toList()
            SearchSiteNames.Output(siteViews(rows, avatars), cursor = nextOffset(offset, limit, rows.size))
        }
    }

    /** [searchNames] for a released app: dive sites only. */
    suspend fun searchDiveNames(viewer: Did?, params: SearchDiveSiteNames.Params): SearchDiveSiteNames.Output {
        val found =
            searchNames(
                viewer,
                SearchSiteNames.Params(
                    q = params.q,
                    minLat = params.minLat,
                    minLng = params.minLng,
                    maxLat = params.maxLat,
                    maxLng = params.maxLng,
                    nearLat = params.nearLat,
                    nearLng = params.nearLng,
                    kinds = listOf(SiteKind.DIVE),
                    limit = params.limit,
                    cursor = params.cursor,
                ),
            )
        return SearchDiveSiteNames.Output(found.sites.mapNotNull { it.asDiveSiteView() }, cursor = found.cursor)
    }

    /**
     * [viewer]'s check of a centre before publishing it as a site of [CheckSite.Input.kind]: the live sites of that kind it would
     * duplicate, earliest first, and how many more new sites they may create today (always all of them for the segment importer).
     * `InvalidRequest` for a position off the globe or a kind this AppView doesn't know, or one athletes may not create.
     */
    suspend fun check(viewer: Did, input: CheckSite.Input): CheckSite.Output {
        if (!validPositionE7(input.lat, input.lng)) invalidRequest("The position is off the globe")
        val kind = SiteKinds.of(input.kind) ?: invalidRequest("Unknown site kind ${input.kind}")
        if (!kind.athletesCreate && !segmentImporter.isImporter(viewer)) invalidRequest("Athletes can't create ${input.kind} sites")
        val now = clock.now().toEpochMilliseconds()
        return db.tx {
            val uris = siteDuplicatesOf(pointE7(input.lat, input.lng), kind.kind)
            val rows = servedSites(viewer, uris)
            val remaining = remainingCreations(SitePlace, viewer, segmentImporter, now)
            CheckSite.Output(siteViews(uris.mapNotNull { rows[it] }, avatars), remaining = remaining)
        }
    }

    /** [check] for a released app: a dive site. */
    suspend fun checkDive(viewer: Did, input: CheckDiveSite.Input): CheckDiveSite.Output {
        val checked = check(viewer, CheckSite.Input(kind = SiteKind.DIVE, lat = input.lat, lng = input.lng))
        return CheckDiveSite.Output(checked.duplicates.mapNotNull { it.asDiveSiteView() }, remaining = checked.remaining)
    }

    /**
     * The segment importer's check of up to [SegmentCandidates.MAX_BATCH] extracted sites of one kind (sites/site-import), in the order
     * given: the live sites of that kind served to it that each duplicates. Writes nothing. `NotImporter` for anyone else.
     */
    suspend fun checkImported(caller: Did, input: CheckSites.Input): CheckSites.Output {
        segmentImporter.requireImporter(caller, "check sites")
        val kind = SiteKinds.of(input.kind) ?: invalidRequest("Unknown site kind ${input.kind}")
        if (input.sites.size > SegmentCandidates.MAX_BATCH)
            invalidRequest("At most ${SegmentCandidates.MAX_BATCH} sites per call, not ${input.sites.size}")
        for (site in input.sites) {
            if (!SegmentCandidates.ID_PATTERN.matches(site.id)) invalidRequest("An id must be 1 to 64 of a-z, 0-9 and -")
            if (!validPositionE7(site.lat, site.lng)) invalidRequest("Site ${site.id} is off the globe")
        }
        return db.tx {
            CheckSites.Output(
                input.sites.map { site ->
                    val uris = siteDuplicatesOf(pointE7(site.lat, site.lng), kind.kind)
                    val served = servedSites(caller, uris).keys
                    SegmentCandidateCheck(site.id, duplicates = uris.filter { it in served }.map(::AtUri))
                },
            )
        }
    }

    /** [checkImported] for an importer from before sites had kinds: dive sites. */
    suspend fun checkImportedDive(caller: Did, input: CheckDiveSites.Input): CheckDiveSites.Output =
        CheckDiveSites.Output(checkImported(caller, CheckSites.Input(kind = SiteKind.DIVE, sites = input.sites)).sites)

    /**
     * A dive site's conditions over at most [GetSiteConditions.MAX_DIVES] of the newest visits [viewer] may see whose Dive tier admits them
     * too; none when there are no such visits, or the site is of another kind, whose visits carry no conditions. `NotFound` when the site
     * isn't served.
     */
    suspend fun conditions(viewer: Did?, params: GetSiteConditions.Params): GetSiteConditions.Output = db.tx {
        val site = movedSiteUri(params.site.value)
        requireServedPlace(SitePlace, viewer, site)
        val rows =
            visitsWithActivities()
                .join(Sites, JoinType.INNER, SiteVisits.siteUri, Sites.uri)
                .select(SiteVisits.startedOn, SiteVisits.minTemperature, SiteVisits.visibilityCm, SiteVisits.maxDepthCm)
                .where {
                    (SiteVisits.siteUri eq site) and
                        (Sites.kind eq SiteKind.DIVE) and
                        visitsVisibleTo(viewer) and
                        DiveTierOfVisits.rowsVisibleTo(viewer)
                }
                .orderBy(SiteVisits.startedOn to SortOrder.DESC, SiteVisits.activityUri to SortOrder.DESC)
                .limit(GetSiteConditions.MAX_DIVES)
                .map {
                    DiveConditions(
                        it[SiteVisits.startedOn],
                        it[SiteVisits.minTemperature],
                        it[SiteVisits.visibilityCm],
                        it[SiteVisits.maxDepthCm],
                    )
                }
        GetSiteConditions.Output(conditionsOf(rows))
    }

    /** [conditions] under the dive-named query, for a site of kind dive only. */
    suspend fun diveConditions(viewer: Did?, params: GetDiveSiteConditions.Params): GetDiveSiteConditions.Output =
        db.diveOnly(params.site) {
            GetDiveSiteConditions.Output(conditions(viewer, GetSiteConditions.Params(params.site)).conditions)
        }

    /**
     * A site's Regulars board: athletes by how many of their visits to it [viewer] may see in the window, most first, then by the date each
     * count was reached, earliest first; leaving out athletes who hide from leaderboards and activities excluded on their segment track.
     * Only an active site has entries. Pages and ranks as every [CountBoard] does.
     */
    suspend fun regulars(viewer: Did?, params: GetSiteRegulars.Params): GetSiteRegulars.Output {
        val (since, until) = regularsWindow(params.period)
        val following = followingScope(viewer, params.scope)
        return db.tx {
            val site = movedSiteUri(params.site.value)
            if (requireServedPlace(SitePlace, viewer, site) != SegmentStatus.ACTIVE) return@tx GetSiteRegulars.Output(emptyList())
            val board = regularVisits(viewer, site, since, until, following, params.sport)
            val page = regularsBoard.page(board, params.cursor, Paging.clamp(params.limit))
            val own = viewer?.let { regularsBoard.entryOf(board, it.value) }
            GetSiteRegulars.Output(
                regularEntries(page.entries),
                viewer = own?.let { regularEntries(listOf(it)).single() },
                cursor = page.next,
            )
        }
    }

    /** [regulars] under the dive-named query, for a site of kind dive only. */
    suspend fun diveRegulars(viewer: Did?, params: GetDiveSiteRegulars.Params): GetDiveSiteRegulars.Output =
        db.diveOnly(params.site) {
            val board =
                regulars(
                    viewer,
                    GetSiteRegulars.Params(
                        site = params.site,
                        period = params.period,
                        scope = params.scope,
                        limit = params.limit,
                        cursor = params.cursor,
                    ),
                )
            GetDiveSiteRegulars.Output(
                board.entries.map { it.asDiveEntry() },
                viewer = board.viewer?.asDiveEntry(),
                cursor = board.cursor,
            )
        }

    /** [period]'s first local date and the first after it (each null when unbounded); `InvalidRequest` when unknown. */
    private fun regularsWindow(period: String?): DateWindow {
        val chosen = period ?: RegularsPeriod.ALL_TIME
        if (chosen !in RegularsPeriod.all) invalidRequest("Unknown period $chosen")
        return boardWindow(chosen, clock.todayUtc())
    }

    /**
     * The visits a Regulars board counts: those of athletes who don't hide from boards, off excluded tracks, and of [sport] only when one
     * is given (sites/site-regulars; an unknown sport matches nothing). A crag or venue picked on an activity with no track (sites/crags,
     * sites/venues) has no track to exclude it, so it counts.
     */
    @Suppress("LongParameterList") // The board's site, window and scope, as the Regulars query takes them.
    private fun regularVisits(
        viewer: Did?,
        site: String,
        since: String?,
        until: String?,
        following: Boolean,
        sport: String? = null,
    ): Op<Boolean> {
        return (SiteVisits.siteUri eq site) and
            (sport?.let { Activities.sport eq it } ?: Op.TRUE) and
            visitsVisibleTo(viewer) and
            not(hidesFromLeaderboards(SiteVisits.authorDid)) and
            (SegmentTracks.uri.isNull() or not(excludedFromLeaderboards())) and
            inWindow(SiteVisits.startedOn, since, until) and
            followedOrOwn(SiteVisits.authorDid, viewer, following)
    }

    /** The rows a Regulars board counts over: visits with their activity and segment track, when it has one (a picked site may not). */
    private fun regularsRows() = visitsWithActivities().join(SegmentTracks, JoinType.LEFT, SiteVisits.trackUri, SegmentTracks.uri)

    /** The Regulars board: each athlete's [VISITS] on a segment track, reached on their [REACHED] date. */
    private val regularsBoard =
        CountBoard(
            ::regularsRows,
            SiteVisits.authorDid,
            VISITS,
            REACHED,
        )

    /** [SiteRegularEntry]s for [entries], with their athletes' profiles. */
    private fun JdbcTransaction.regularEntries(entries: List<CountEntry>): List<SiteRegularEntry> {
        val athletes = basicProfiles(entries.map { it.athlete }, avatars)
        return entries.map {
            SiteRegularEntry(
                rank = it.rank,
                athlete = athletes[it.athlete] ?: unknownProfile(it.athlete),
                visits = it.count.toInt(),
                reachedOn = it.reached,
            )
        }
    }

    private fun JdbcTransaction.servedSites(viewer: Did?, uris: List<String>): Map<String, ResultRow> =
        if (uris.isEmpty()) emptyMap()
        else Sites.selectAll().where { (Sites.uri inList uris) and SitePlace.servedTo(viewer) }.associateBy { it[Sites.uri] }

    private fun SiteRegularEntry.asDiveEntry() =
        DiveSiteRegularEntry(rank = rank, athlete = athlete, visits = visits, reachedOn = reachedOn)

    private companion object {
        val VISITS = SiteVisits.activityUri.count()
        val REACHED = SiteVisits.startedOn.max()
    }
}

/** One visit's conditions, as [conditionsOf] reads them. */
internal data class DiveConditions(val startedOn: String, val minTemperature: Long?, val visibility: Long?, val maxDepth: Long?)

/**
 * The conditions over [dives]: the lowest, median and highest temperature, the median visibility, the median and greatest depth, each from
 * the dives that record it, and the median temperature and visibility of each calendar month with dives. Null without dives.
 */
internal fun conditionsOf(dives: List<DiveConditions>): DiveSiteConditions? {
    if (dives.isEmpty()) return null
    val temperatures = dives.mapNotNull { it.minTemperature }
    val depths = dives.mapNotNull { it.maxDepth }
    val months =
        dives
            .groupBy { it.startedOn.substring(MONTH_START, MONTH_END).toInt() }
            .toSortedMap()
            .map { (month, its) ->
                DiveSiteMonth(
                    month = month,
                    dives = its.size,
                    medianTemperature = medianOfLongs(its.mapNotNull { it.minTemperature }),
                    medianVisibility = medianOfLongs(its.mapNotNull { it.visibility }),
                )
            }
    return DiveSiteConditions(
        dives = dives.size,
        minTemperature = temperatures.minOrNull(),
        medianTemperature = medianOfLongs(temperatures),
        maxTemperature = temperatures.maxOrNull(),
        medianVisibility = medianOfLongs(dives.mapNotNull { it.visibility }),
        medianMaxDepth = medianOfLongs(depths),
        maxDepth = depths.maxOrNull(),
        months = months,
        latestOn = dives.maxOf { it.startedOn },
    )
}

private const val MONTH_START = 5
private const val MONTH_END = 7

/** Visits joined to their activity. */
internal fun visitsWithActivities() = SiteVisits.join(Activities, JoinType.INNER, SiteVisits.activityUri, Activities.uri)

/** Visits over [visitsWithActivities] that [viewer] may see ([Place.usesVisibleTo]). */
internal fun visitsVisibleTo(viewer: Did?): Op<Boolean> = SitePlace.usesVisibleTo(viewer)

/** [SiteVisits] at their Dive category's tier ([SiteVisits.diveTier]), which the conditions copied from each dive are served at. */
private object DiveTierOfVisits : ActivityTierRow {
    override val visibility = SiteVisits.diveTier
    override val authorDid = SiteVisits.authorDid
    override val activityUri = SiteVisits.activityUri
}

/**
 * The sites an activity visited that the viewer may see the visits to: the one its entry visited ([VisitRule.ENTRY]) or the crag it was at
 * or surf spot ([VisitRule.DWELL], sites/crags, sites/water-spots), `activityView.site` with a surf spot's time [inside], and the summits
 * and passes it reached in order ([VisitRule.APPROACH], `activityView.sitesReached`, sites/summits).
 */
internal data class VisitedSites(val entry: SiteViewBasic?, val reached: List<SiteReach>, val inside: Long? = null)

/** Each of [activities]' visited sites ([VisitedSites]) that [viewer] may see the visits to. */
internal fun JdbcTransaction.sitesOf(activities: List<String>, viewer: Did?): Map<String, VisitedSites> {
    if (activities.isEmpty()) return emptyMap()
    val visits =
        visitsWithActivities()
            .join(Sites, JoinType.INNER, SiteVisits.siteUri, Sites.uri)
            .select(
                SiteVisits.activityUri,
                SiteVisits.reachedS,
                SiteVisits.insideS,
                Sites.uri,
                Sites.kind,
                Sites.currentName,
                Sites.status,
                Sites.elevationM,
                Sites.record,
            )
            .where { (SiteVisits.activityUri inList activities) and visitsVisibleTo(viewer) }
            .toList()
    val routes = activeRoutesOf(visits.filter { it[Sites.kind] == SiteKind.CRAG }.map { it[Sites.uri] }.distinct())
    return visits
        .groupBy { it[SiteVisits.activityUri] }
        .mapValues { (_, rows) ->
            // A visit to a site of a kind this build doesn't know is served as neither.
            val rule = { row: ResultRow -> SiteKinds.of(row[Sites.kind])?.rule }
            val reached = rows.filter { rule(it) == VisitRule.APPROACH }
            // At most one of a dive's entry and a climb's crag (sites/crags); a venue picked (sites/venues) comes first.
            val entry = rows.filter { rule(it) == VisitRule.ENTRY || rule(it) == VisitRule.DWELL || rule(it) == VisitRule.PICK }
            val first = entry.minWithOrNull(compareBy({ rule(it) != VisitRule.PICK }, { it[Sites.uri] }))
            VisitedSites(
                entry =
                    first?.let { it.siteViewBasic(climbingOf(it), waterOf(it), venue = venueOf(it), activeRoutes = routes[it[Sites.uri]]) },
                inside = first?.get(SiteVisits.insideS),
                reached =
                    reached.sortedWith(compareBy({ it[SiteVisits.reachedS] ?: 0 }, { it[Sites.uri] })).take(MAX_SITES_REACHED).map {
                        SiteReach(
                            it.siteViewBasic(),
                            reachedAfter = (it[SiteVisits.reachedS] ?: 0L).toInt(),
                            elevation = it[Sites.elevationM],
                        )
                    },
            )
        }
}

/** The most sports `siteView.venueSports` lists: its lexicon's maxLength. */
private const val MAX_VENUE_SPORTS = 32

/** The most crags `getActivityCrags` lists: its lexicon's maxLength. */
private const val MAX_ACTIVITY_CRAGS = 50

/** The most summits and passes an activity view lists, the first reached: the lexicon's `activityView.sitesReached` maxLength. */
private const val MAX_SITES_REACHED = 50

/**
 * A site row as a brief view, with a crag's [climbing] and [activeRoutes] (sites/crags), a water spot's [water] (sites/water-spots) or a
 * venue's [venue] (sites/venues).
 */
internal fun ResultRow.siteViewBasic(
    climbing: SiteClimbing? = null,
    water: SiteWater? = null,
    venue: SiteVenue? = null,
    activeRoutes: Int? = null,
): SiteViewBasic =
    SiteViewBasic(
        uri = AtUri(this[Sites.uri]),
        kind = this[Sites.kind],
        name = this[Sites.currentName],
        status = this[Sites.status],
        climbing = climbing,
        water = water,
        venue = venue,
        activeRoutes = activeRoutes,
    )

/** A site row's water details, read from its [Sites.record], only for a surf or swim spot (sites/water-spots). */
internal fun waterOf(row: ResultRow): SiteWater? =
    if (SiteKind.isWater(row[Sites.kind])) storedSiteRecord(row[Sites.record]).water else null

/** A site row's climbing, read from its [Sites.record], only for a crag. */
internal fun climbingOf(row: ResultRow): SiteClimbing? =
    if (row[Sites.kind] == SiteKind.CRAG) storedSiteRecord(row[Sites.record]).climbing else null

/**
 * A brief site view as the deprecated dive-site brief view released apps read (`activityView.diveSite`, a proposal's `diveSite`): only for
 * a site of kind dive.
 */
internal fun SiteViewBasic.asDiveSiteBasic(): DiveSiteViewBasic? =
    if (kind == SiteKind.DIVE) DiveSiteViewBasic(uri, name = name, status = status) else null

/** [view] with the [site] its activity visited, and the same site as the dive-named `diveSite` released apps read. */
internal fun ActivityView.withSite(sites: VisitedSites?): ActivityView =
    copy(
        site = sites?.entry,
        siteInside = sites?.inside?.toInt(),
        diveSite = sites?.entry?.asDiveSiteBasic(),
        sitesReached = sites?.reached?.takeIf { it.isNotEmpty() },
    )

/**
 * A page of the activity rows of [site]'s visits [viewer] may see, of [sport] only when one is given (sites/site-regulars; an unknown sport
 * matches nothing), newest first, keyed on (started_at, uri).
 */
internal fun JdbcTransaction.siteVisitRows(
    viewer: Did?,
    site: String,
    limit: Int,
    cursor: String?,
    sport: String? = null,
): List<ResultRow> =
    visitsWithActivities()
        .selectAll()
        .where {
            (SiteVisits.siteUri eq site) and
                (sport?.let { Activities.sport eq it } ?: Op.TRUE) and
                visitsVisibleTo(viewer) and
                keysetBefore(Activities.startedAt, Activities.uri, cursor)
        }
        .orderBy(Activities.startedAt to SortOrder.DESC, Activities.uri to SortOrder.DESC)
        .limit(limit)
        .toList()

internal fun JdbcTransaction.siteViews(rows: List<ResultRow>, avatars: AvatarUrls): List<SiteView> {
    val creators = basicProfiles(rows.map { it[Sites.authorDid] }, avatars)
    val routes = activeRoutesOf(rows.filter { it[Sites.kind] == SiteKind.CRAG }.map { it[Sites.uri] })
    return rows.map {
        val author = it[Sites.authorDid]
        SiteView(
            uri = AtUri(it[Sites.uri]),
            cid = Cid(it[Sites.cid]),
            creator = creators[author] ?: unknownProfile(author),
            kind = it[Sites.kind],
            record = storedSiteRecord(it[Sites.record]),
            status = it[Sites.status],
            duplicateOf = it[Sites.duplicateOf]?.let(::AtUri),
            name = it[Sites.currentName],
            activeRoutes = routes[it[Sites.uri]],
        )
    }
}

/**
 * How many active routes name each of [crags] (climbing/route-records, `siteView.activeRoutes`), counting only routes served to everyone; a
 * crag with none is left out. Routes are public, so the count is the same for every viewer.
 */
internal fun JdbcTransaction.activeRoutesOf(crags: List<String>): Map<String, Int> {
    if (crags.isEmpty()) return emptyMap()
    val count = Routes.uri.count()
    return crags
        .inChunks { chunk ->
            Routes.select(Routes.cragUri, count)
                .where {
                    (Routes.cragUri inList chunk) and
                        (Routes.status eq SegmentStatus.ACTIVE) and
                        servedToAll(Routes.authorDid, Routes.uri, Routes.cid)
                }
                .groupBy(Routes.cragUri)
                .map { it[Routes.cragUri] to it[count].toInt() }
        }
        .toMap()
}

/** A site view as the dive site view released apps read: only for a site of kind dive. */
internal fun SiteView.asDiveSiteView(): DiveSiteView? =
    if (kind != SiteKind.DIVE) null
    else
        DiveSiteView(
            uri = uri,
            cid = cid,
            creator = creator,
            record = record.asDiveSite(),
            status = status,
            duplicateOf = duplicateOf,
            name = name,
            nameHistory = nameHistory,
            nameProposals = nameProposals,
            viewer = viewer?.let { DiveSiteViewerState(canProposeName = it.canProposeName, canVoteOnNames = it.canVoteOnNames) },
        )

/**
 * [answer] for a dive-named alias of a query about the site at [site]: `NotFound` first when it's indexed (or the site it moved to is) of
 * any kind but dive ([requireDiveKind]), since the dive-named queries answer for dive sites only (sites/site-moves).
 */
internal suspend fun <T> Database.diveOnly(site: AtUri, answer: suspend () -> T): T {
    tx { requireDiveKind(site.value) }
    return answer()
}

/**
 * `NotFound` for a site indexed at [uri] (or the site it moved to) of any kind but dive: the dive-named queries answer for dive sites only
 * (sites/site-moves). A site that isn't indexed is left to the query's own check.
 */
private fun JdbcTransaction.requireDiveKind(uri: String) {
    val kind = Sites.select(Sites.kind).where { Sites.uri eq movedSiteUri(uri) }.firstOrNull()?.get(Sites.kind)
    if (kind != null && kind != SiteKind.DIVE) throw notFound()
}

/** The known kinds among [kinds], every known kind when none are given; empty when every one given is unknown. */
private fun kindsOf(kinds: List<String>?): List<String> =
    if (kinds.isNullOrEmpty()) SiteKinds.kinds else kinds.filter { it in SiteKinds.kinds }.distinct()

/** Sites of a kind this AppView knows: a site of any other kind isn't served (sites/site-kinds). */
private fun knownKinds(): Op<Boolean> = Sites.kind inList SiteKinds.kinds

private fun notFound() = notFound("Site not found")

/** Whether a site is indexed at [uri], whatever its status or labels. */
private fun JdbcTransaction.siteIndexed(uri: String): Boolean = Sites.select(Sites.uri).where { Sites.uri eq uri }.any()

private const val E7 = 1e7
