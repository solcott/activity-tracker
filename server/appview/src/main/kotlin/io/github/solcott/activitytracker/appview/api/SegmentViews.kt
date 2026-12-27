@file:Suppress("TooManyFunctions") // A segment's views: the page, its efforts and boards, and a track's sessions beside them.

package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.CourseBoardHolds
import io.github.solcott.activitytracker.appview.db.LeaderboardBrackets
import io.github.solcott.activitytracker.appview.db.OfficialMediaColumns
import io.github.solcott.activitytracker.appview.db.PathSectionMedia
import io.github.solcott.activitytracker.appview.db.PathSectionSegments
import io.github.solcott.activitytracker.appview.db.PathSegments
import io.github.solcott.activitytracker.appview.db.Paths
import io.github.solcott.activitytracker.appview.db.SegmentBoardEfforts
import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.TrailReports
import io.github.solcott.activitytracker.appview.db.excludedFromLeaderboards
import io.github.solcott.activitytracker.appview.db.hidesFromLeaderboards
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.db.inWindow
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.DAILY_SEGMENT_LIMIT
import io.github.solcott.activitytracker.appview.index.PathCredits
import io.github.solcott.activitytracker.appview.index.duplicatesOf
import io.github.solcott.activitytracker.appview.index.groupKey
import io.github.solcott.activitytracker.appview.index.lastEffortAt
import io.github.solcott.activitytracker.appview.index.mayReport
import io.github.solcott.activitytracker.appview.index.resolveHandoff
import io.github.solcott.activitytracker.appview.index.validKind
import io.github.solcott.activitytracker.appview.index.validLine
import io.github.solcott.activitytracker.appview.index.validPositionE7
import io.github.solcott.activitytracker.appview.segments.MarkedPass
import io.github.solcott.activitytracker.appview.segments.PersonalMarks
import io.github.solcott.activitytracker.appview.segments.RANK_MS_OF_EFFORT
import io.github.solcott.activitytracker.appview.segments.SegmentMatcher
import io.github.solcott.activitytracker.appview.segments.SegmentNameRules
import io.github.solcott.activitytracker.appview.segments.Tracks
import io.github.solcott.activitytracker.appview.segments.TrailDetailRules
import io.github.solcott.activitytracker.appview.segments.boardRowsVisibleTo
import io.github.solcott.activitytracker.appview.segments.closedDetailsFor
import io.github.solcott.activitytracker.appview.segments.communityOf
import io.github.solcott.activitytracker.appview.segments.confirmationsOf
import io.github.solcott.activitytracker.appview.segments.effectiveTrail
import io.github.solcott.activitytracker.appview.segments.effortSources
import io.github.solcott.activitytracker.appview.segments.effortsOnSince
import io.github.solcott.activitytracker.appview.segments.isImporter
import io.github.solcott.activitytracker.appview.segments.isRegular
import io.github.solcott.activitytracker.appview.segments.knownRaceEffort
import io.github.solcott.activitytracker.appview.segments.mayPropose
import io.github.solcott.activitytracker.appview.segments.notKnownRaceEffort
import io.github.solcott.activitytracker.appview.segments.officialStatusesOf
import io.github.solcott.activitytracker.appview.segments.plausibleEffort
import io.github.solcott.activitytracker.appview.segments.proposerDays
import io.github.solcott.activitytracker.appview.segments.rankableEffort
import io.github.solcott.activitytracker.appview.segments.ridersAmong
import io.github.solcott.activitytracker.appview.segments.servedElevation
import io.github.solcott.activitytracker.appview.segments.suggestable
import io.github.solcott.activitytracker.appview.segments.terrainProfile
import io.github.solcott.activitytracker.appview.segments.visibleEfforts
import io.github.solcott.activitytracker.appview.todayUtc
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.AspectRatio
import io.github.solcott.activitytracker.lexicon.app.BoardPeriod
import io.github.solcott.activitytracker.lexicon.app.CheckSegment
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.ElevationProfile
import io.github.solcott.activitytracker.lexicon.app.GetActivitySegments
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetPathConditions
import io.github.solcott.activitytracker.lexicon.app.GetPaths
import io.github.solcott.activitytracker.lexicon.app.GetSegment
import io.github.solcott.activitytracker.lexicon.app.GetSegmentEfforts
import io.github.solcott.activitytracker.lexicon.app.GetSegmentLeaderboard
import io.github.solcott.activitytracker.lexicon.app.GetSegmentMayors
import io.github.solcott.activitytracker.lexicon.app.GetTrailPhotos
import io.github.solcott.activitytracker.lexicon.app.GetTrailReports
import io.github.solcott.activitytracker.lexicon.app.GrantRole
import io.github.solcott.activitytracker.lexicon.app.LeaderboardAgeGroup
import io.github.solcott.activitytracker.lexicon.app.LeaderboardEntry
import io.github.solcott.activitytracker.lexicon.app.LeaderboardGender
import io.github.solcott.activitytracker.lexicon.app.LeaderboardPeriod
import io.github.solcott.activitytracker.lexicon.app.LeaderboardWeightClass
import io.github.solcott.activitytracker.lexicon.app.MayorEntry
import io.github.solcott.activitytracker.lexicon.app.MayorPeriod
import io.github.solcott.activitytracker.lexicon.app.NotRanked
import io.github.solcott.activitytracker.lexicon.app.OfficialPhotoView
import io.github.solcott.activitytracker.lexicon.app.OfficialTextView
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.Paging
import io.github.solcott.activitytracker.lexicon.app.PathOneWay
import io.github.solcott.activitytracker.lexicon.app.PathView
import io.github.solcott.activitytracker.lexicon.app.SearchPathNames
import io.github.solcott.activitytracker.lexicon.app.SearchSegmentNames
import io.github.solcott.activitytracker.lexicon.app.SearchSegments
import io.github.solcott.activitytracker.lexicon.app.SegmentBoard
import io.github.solcott.activitytracker.lexicon.app.SegmentClimbs
import io.github.solcott.activitytracker.lexicon.app.SegmentElevationSource
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SegmentTracks
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.SegmentViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentViewerState
import io.github.solcott.activitytracker.lexicon.app.TrackView
import io.github.solcott.activitytracker.lexicon.app.TrailCondition
import io.github.solcott.activitytracker.lexicon.app.TrailConditions
import io.github.solcott.activitytracker.lexicon.app.TrailStewardship
import io.github.solcott.activitytracker.lexicon.app.closed
import io.github.solcott.activitytracker.lexicon.app.current
import io.github.solcott.activitytracker.lexicon.app.downhillOnly
import io.github.solcott.activitytracker.lexicon.app.isRanked
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.app.ranked
import io.github.solcott.activitytracker.lexicon.app.unranked
import io.github.solcott.activitytracker.location.E7_PER_DEGREE
import io.github.solcott.activitytracker.location.SegmentClimb
import io.github.solcott.activitytracker.location.SegmentDirection
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.SegmentHeading
import io.github.solcott.activitytracker.location.e7ToDegrees
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.time.Clock
import kotlin.time.Instant
import org.jetbrains.exposed.v1.core.Case
import org.jetbrains.exposed.v1.core.Coalesce
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.CustomFunction
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.ExpressionWithColumnType
import org.jetbrains.exposed.v1.core.IntegerColumnType
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.LongColumnType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.QueryBuilder
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.VarCharColumnType
import org.jetbrains.exposed.v1.core.alias
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.compoundOr
import org.jetbrains.exposed.v1.core.count
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.exists
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.intLiteral
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.longLiteral
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.core.max
import org.jetbrains.exposed.v1.core.min
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.notInList
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.rank
import org.jetbrains.exposed.v1.core.stringLiteral
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.Query
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * Segments (segments/segment-records) and the efforts on them (segments/segment-efforts). A segment is public, but an account that isn't
 * served, or a taken-down segment record, hides it ([served]). An effort is served only to viewers admitted to its stored visibility, and
 * only while they may also see its activity's row ([visibleTo] on both), so an activity narrowed or taken down hides its efforts at once.
 * Whether an effort is the athlete's best is judged among the efforts the same viewer may see. Search lists active segments, and proposed
 * ones only to their creator and their riders; every view carries the status the AppView derived.
 */
// The eight segment routes, and the filters and views they share (name search uses them too); its config.
@Suppress("TooManyFunctions", "LongParameterList", "LargeClass")
class SegmentViews(
    private val db: Database,
    private val avatars: AvatarUrls,
    private val clock: Clock = Clock.System,
    /** The segment importer's account, whose allowance is always the whole [DAILY_SEGMENT_LIMIT]. */
    private val segmentImporter: Did? = null,
    /** How many candidate segments [search] reads at a time, whatever page size the caller asks for. */
    private val searchBatch: Int = Paging.MAX_LIMIT,
    /** How many batches one [search] reads at most, so a request's work is bounded however many segments lie near its box. */
    private val searchBatches: Int = SEARCH_BATCHES,
    /** Who may propose segment names (segments/segment-names), for the viewer's flag. */
    private val names: SegmentNameRules = SegmentNameRules(),
    /** Who may suggest trail details (segments/trail-detail-suggestions), for the viewer's flags. */
    private val trailDetails: TrailDetailRules = TrailDetailRules(),
    /**
     * How many distinct athletes' efforts with elevation a segment without terrain elevation needs to serve them
     * (`SEGMENT_ACTIVE_ATHLETES`).
     */
    private val activeAthletes: Int = SegmentMatcher.DEFAULT_ACTIVE_ATHLETES,
    /** Links to trail report photos (segments/trail-reports), through the media redirect. */
    private val media: MediaUrls = MediaUrls(""),
    /** Trail stewards and work days on trails (segments/trail-updates); none without one. */
    private val stewards: TrailStewardViews? = null,
) {
    suspend fun segment(viewer: Did?, params: GetSegment.Params): GetSegment.Output = db.tx {
        // A handed-off segment's old URI serves its successor (segments/segment-handoffs).
        val uri = params.uri.value.takeIf(::segmentIndexed) ?: resolveHandoff(params.uri.value, ::segmentIndexed) ?: params.uri.value
        val row =
            Segments.selectAll().where { (Segments.uri eq uri) and SegmentPlace.servedTo(viewer) }.firstOrNull()
                ?: throw notFound("Segment not found")
        // Only the fastest the viewer may see is read, however often they've ridden it.
        val best = viewer?.let { own ->
            effortViews(
                    viewer,
                    (SegmentEfforts.segmentUri eq uri) and (SegmentEfforts.authorDid eq own.value),
                    order = listOf(SegmentEfforts.elapsedS to SortOrder.ASC, SegmentEfforts.id to SortOrder.ASC),
                    limit = 1,
                )
                .singleOrNull()
        }
        val now = clock.now().toEpochMilliseconds()
        val state = viewer?.let {
            val rider = ridersAmong(uri, listOf(it.value)).isNotEmpty()
            // Facts about the viewer's rides that several flags ask, each read at most once.
            val days = lazy { proposerDays(uri, it.value) }
            val lastEffort = lazy { lastEffortAt(uri, it.value, now) }
            SegmentViewerState(
                best = best,
                canProposeName = mayPropose(uri, it.value, now, names) { days.value },
                canVoteOnNames = rider,
                // The same rules the indexer applies to a suggestion (segments/trail-detail-suggestions).
                canSuggestTrailDetails = suggestable(uri) && isRegular(uri, it.value, trailDetails) { days.value },
                closedTrailDetails = closedDetailsFor(uri, it.value, now, trailDetails),
                canVoteOnTrailDetails = rider,
                recentEffort = hasEffortSince(uri, it, clock.todayUtc().minusDays(RECENT_EFFORT_DAYS - 1).toString()),
                // The same rules the indexer applies to a report (segments/trail-reports).
                canReportConditions = mayReport(uri, it.value, now) { lastEffort.value },
                lastEffortAt = lastEffort.value?.let(Instant::fromEpochMilliseconds),
            )
        }
        val base = views(listOf(row), viewer, withPhotos = true).single()
        // How riders see each detail: counts, a month, a doubt and the viewer's own, never who (segments/trail-detail-suggestions).
        val confirmations = confirmationsOf(uri, base.trail, viewer, now)
        val view =
            base.copy(
                nameHistory = nameHistory(viewer, uri, avatars),
                nameProposals = nameProposals(viewer, uri, avatars),
                trailDetails =
                    base.trailDetails.map { info ->
                        confirmations[info.detail]?.let {
                            info.copy(
                                confirmations = it.confirmations,
                                confirmedMonth = it.confirmedMonth,
                                mayHaveChanged = it.mayHaveChanged,
                                viewerConfirmation = it.viewerConfirmation,
                            )
                        } ?: info
                    },
                trailSuggestions = trailSuggestions(viewer, uri, avatars),
                viewer = state,
            )
        // The profile is the terrain's, so it's served only beside terrain elevation (segments/segment-elevation).
        val profile =
            terrainProfile(row)
                ?.takeIf { view.elevationSource == SegmentElevationSource.TERRAIN }
                ?.let { ElevationProfile(it, maxGrade = row[Segments.terrainMaxGrade]) }
        GetSegment.Output(view, elevationProfile = profile, groupMembers = groupMembers(viewer, row))
    }

    /**
     * The other segments of [row]'s segment group (segments/segment-groups) that a search would list to [viewer], earliest indexed first;
     * none for a lift.
     */
    private fun JdbcTransaction.groupMembers(viewer: Did?, row: ResultRow): List<GetSegment.GroupMember> {
        if (row[Segments.kind] == SegmentKind.LIFT) return emptyList()
        val uri = row[Segments.uri]
        val group = row[Segments.groupUri] ?: uri
        return Segments.select(Segments.uri, Segments.sport, Segments.kind, Segments.currentName, Segments.line)
            .where {
                ((Segments.groupUri eq group) or (Segments.groupUri.isNull() and (Segments.uri eq group))) and
                    (Segments.uri neq uri) and
                    (Segments.kind neq SegmentKind.LIFT) and
                    SegmentPlace.shownInSearch(viewer)
            }
            .orderBy(Segments.firstIndexedAt to SortOrder.ASC, Segments.uri to SortOrder.ASC)
            .limit(MAX_ROUTE_MEMBERS)
            .map {
                GetSegment.GroupMember(
                    uri = AtUri(it[Segments.uri]),
                    sport = it[Segments.sport],
                    kind = it[Segments.kind],
                    name = it[Segments.currentName],
                    line = it[Segments.line],
                )
            }
    }

    /**
     * Segments in a box of at most [SearchSegments.MAX_SPAN_E7] a side whose line has a point in it, oldest indexed first: active ones, and
     * proposed ones the viewer created or has an effort on. It reads at most [searchBatches] batches of [searchBatch] candidates, so a page
     * may hold fewer than the limit, or none, with a cursor to carry on from; only a page without one ends the search.
     */
    suspend fun search(viewer: Did?, params: SearchSegments.Params): SearchSegments.Output {
        val minLat = params.minLat
        val minLng = params.minLng
        val maxLat = params.maxLat
        val maxLng = params.maxLng
        requireSearchBox(minLat, minLng, maxLat, maxLng)
        val box = SearchBox(minLat, minLng, maxLat, maxLng)
        val limit = Paging.clamp(params.limit)
        return db.tx {
            val found = mutableListOf<ResultRow>()
            var cursor = params.cursor
            var exhausted = false
            var batches = 0
            // Served, listed and in the box's cells: what a page may hold, before each line is checked against the box.
            val inArea = SegmentPlace.shownInSearch(viewer) and sportIn(sportsOf(params.sport, params.sports)) and segmentsNear(box)
            fun crossesBox(row: ResultRow) = crosses(row[Segments.line], minLat, minLng, maxLat, maxLng)
            // Cells and the stored box only narrow it down: each candidate's line is checked against the box, a batch at a time.
            while (found.size < limit && !exhausted && batches < searchBatches) {
                batches++
                val page =
                    Segments.selectAll()
                        .where { inArea and keysetAfter(Segments.indexedAt, Segments.uri, cursor) }
                        .orderBy(Segments.indexedAt to SortOrder.ASC, Segments.uri to SortOrder.ASC)
                        .limit(searchBatch)
                        .toList()
                exhausted = page.size < searchBatch
                page.lastOrNull()?.let { cursor = cursorOf(it[Segments.indexedAt], it[Segments.uri]) }
                found += page.filter(::crossesBox)
            }
            val shown = found.take(limit)
            val next =
                when {
                    found.size > limit -> shown.last().let { cursorOf(it[Segments.indexedAt], it[Segments.uri]) }
                    exhausted -> null
                    else -> cursor
                }
            SearchSegments.Output(views(shown + groupMatesOf(shown, inArea).filter(::crossesBox), viewer), cursor = next)
        }
    }

    /**
     * The other segments [filter] admits in the segment groups of [rows] (segments/segment-groups), first indexed first, so a page never
     * splits a segment group: an older client shows them as segments, and a later page repeating one is harmless since clients keep each
     * URI once.
     */
    private fun groupMatesOf(rows: List<ResultRow>, filter: Op<Boolean>): List<ResultRow> {
        if (rows.isEmpty()) return emptyList()
        val groups = rows.map { it[Segments.groupUri] ?: it[Segments.uri] }.distinct()
        val held = rows.mapTo(mutableSetOf()) { it[Segments.uri] }
        return Segments.selectAll()
            .where { filter and inGroups(groups) }
            .orderBy(Segments.firstIndexedAt to SortOrder.ASC, Segments.uri to SortOrder.ASC)
            .filterNot { it[Segments.uri] in held }
    }

    /** Segments in one of [groups], counting a segment with no segment group yet as its own. */
    private fun inGroups(groups: List<String>): Op<Boolean> =
        (Segments.groupUri inList groups) or (Segments.groupUri.isNull() and (Segments.uri inList groups))

    /**
     * Segments whose current name contains the query (segments/segment-records): the ones [search] would list to [viewer], never lifts, by
     * segment group (segments/segment-groups). Segment groups are ranked by their best-matching member (the whole name, a prefix, a word's
     * prefix, anywhere), then nearest the given centre, measured to each segment's box, or by name without one, and paged by segment group:
     * a page holds every member of its segment groups the search would list, matching or not, next to each other. With a box, only segments
     * whose line has a point in it, so a page may be short with a cursor to carry on from.
     */
    @Suppress("LongMethod") // One ranked, grouped query and the members of its page.
    suspend fun searchNames(viewer: Did?, params: SearchSegmentNames.Params): SearchSegmentNames.Output {
        val box = nameSearchBox(params.minLat, params.minLng, params.maxLat, params.maxLng)
        val near = nameSearchCentre(params.nearLat, params.nearLng)
        val q = params.q.trim().take(SearchSegmentNames.MAX_Q_LENGTH).lowercase()
        if (q.isEmpty()) return SearchSegmentNames.Output(emptyList())
        val limit = Paging.clamp(params.limit)
        val offset = offsetOf(params.cursor)
        return db.tx {
            val name = Segments.currentName.lowerCase()
            val match = NameMatch(q)
            val rank = nameRank(name, q, match)
            val listed = nameListed(viewer, sportsOf(params.sport, params.sports), box)
            // Within a match, nearest the centre first, or by name without one; each segment group by its best member.
            val bestRank = CustomFunction("MIN", IntegerColumnType(), rank)
            val within: Expression<*> =
                near?.let { (lat, lng) ->
                    CustomFunction(
                        "MIN",
                        LongColumnType(),
                        BoxDistance(lat, lng, Segments.minLatE7, Segments.maxLatE7, Segments.minLngE7, Segments.maxLngE7),
                    )
                } ?: CustomFunction("MIN", VarCharColumnType(), name)
            val groups =
                Segments.select(groupKey, bestRank, within)
                    .where { listed and nameHolds(name, q, match) }
                    .groupBy(groupKey)
                    .orderBy(bestRank to SortOrder.ASC, within to SortOrder.ASC, groupKey to SortOrder.ASC)
                    .limit(limit)
                    .offset(offset.toLong())
                    .map { it[groupKey] }
            val members =
                if (groups.isEmpty()) emptyList()
                else
                    Segments.selectAll()
                        .where { listed and inGroups(groups) }
                        .orderBy(Segments.firstIndexedAt to SortOrder.ASC, Segments.uri to SortOrder.ASC)
                        .toList()
            val place = groups.withIndex().associate { (i, group) -> group to i }
            val ordered = members.sortedBy { place.getValue(it[Segments.groupUri] ?: it[Segments.uri]) }
            val shown = box?.let { b -> ordered.filter { crosses(it[Segments.line], b.minLat, b.minLng, b.maxLat, b.maxLng) } } ?: ordered
            SearchSegmentNames.Output(views(shown, viewer), cursor = nextOffset(offset, limit, groups.size))
        }
    }

    /** A segment's trail reports [viewer] is listed, newest first (segments/trail-reports). */
    suspend fun trailReports(viewer: Did?, params: GetTrailReports.Params): GetTrailReports.Output = db.tx {
        val segment = params.segment.value
        requireServedPlace(SegmentPlace, viewer, segment)
        val limit = Paging.clamp(params.limit)
        val rows =
            TrailReports.selectAll()
                .where {
                    (TrailReports.segmentUri eq segment) and
                        reportsListedTo(viewer) and
                        keysetBefore(TrailReports.indexedAt, TrailReports.uri, params.cursor)
                }
                .orderBy(TrailReports.indexedAt to SortOrder.DESC, TrailReports.uri to SortOrder.DESC)
                .limit(limit)
                .toList()
        GetTrailReports.Output(
            trailReportViews(rows, viewer, clock.now().toEpochMilliseconds(), avatars, media, stewards),
            cursor = nextCursor(rows, limit) { cursorOf(it[TrailReports.indexedAt], it[TrailReports.uri]) },
        )
    }

    /** The photos of one segment's reports, or of those on every segment a trail lists to [viewer] (segments/trail-reports). */
    suspend fun trailPhotos(viewer: Did?, params: GetTrailPhotos.Params): GetTrailPhotos.Output = db.tx {
        val segment = params.segment
        val path = params.path
        val where =
            when {
                segment != null && path == null ->
                    TrailReports.segmentUri eq segment.value.also { requireServedPlace(SegmentPlace, viewer, it) }
                path != null && segment == null -> TrailReports.segmentUri inList listedOnPath(viewer, path.value)
                else -> invalidRequest("Give exactly one of segment and path")
            }
        val photos = trailPhotos(where, viewer, Paging.clamp(params.limit), params.cursor, avatars, media)
        // A trail's official photo leads its first page, never a segment's (segments/path-media).
        if (path != null && params.cursor == null) photos.copy(official = officialPhotoOfPath(path.value)) else photos
    }

    /** A trail's conditions rolled up from the segments it lists to [viewer] (segments/trail-reports). */
    suspend fun pathConditions(viewer: Did?, params: GetPathConditions.Params): GetPathConditions.Output = db.tx {
        val path = params.path.value
        val listed = listedOnPath(viewer, path)
        val names =
            if (listed.isEmpty()) emptyMap()
            else
                Segments.select(Segments.uri, Segments.currentName)
                    .where { Segments.uri inList listed }
                    .associate { it[Segments.uri] to it[Segments.currentName] }
        val conditions =
            conditionsOf(listed, viewer, clock.now().toEpochMilliseconds(), avatars, media, withPhotos = false, stewards = stewards)
        val official = officialStatusesOf(listed, clock.now()) { dids -> stewards?.run { verifiedOrgViews(dids) }.orEmpty() }
        val stewardships = stewards?.run { stewardshipsOf(listed) }.orEmpty()
        val landManagers = stewards?.run { stewardshipsOf(listed, GrantRole.LAND_MANAGER) }.orEmpty()
        // An officially closed segment is listed even with no current reports (segments/official-trail-status), as is one its steward
        // says something of (segments/trail-updates).
        val shown = listed.filter { uri ->
            (conditions[uri]?.riders ?: 0) > 0 ||
                official[uri]?.closed == true ||
                saysSomething(stewardships[uri]) ||
                saysSomething(landManagers[uri])
        }
        val segments =
            shown
                .map { uri ->
                    GetPathConditions.SegmentConditions(
                        AtUri(uri),
                        name = names[uri].orEmpty(),
                        conditions = conditions[uri]?.takeIf { it.riders > 0 } ?: NO_CONDITIONS,
                        officialStatus = official[uri],
                        stewardship = stewardships[uri],
                        landManager = landManagers[uri],
                    )
                }
                .sortedWith(
                    compareByDescending<GetPathConditions.SegmentConditions> {
                            it.officialStatus?.closed == true || it.stewardship?.status?.state == OfficialTrailState.CLOSED
                        }
                        .thenByDescending { it.conditions.lead == TrailCondition.CLOSED }
                        .thenByDescending { it.conditions.latestAt },
                )
        val onPath = if (listed.isEmpty()) Op.FALSE else TrailReports.segmentUri inList listed
        GetPathConditions.Output(
            segments = segments,
            segmentCount = listed.size,
            // The trail's official photo counts among its photos (segments/path-media), as the viewer opened from the trail's photos shows
            // them. Section photos don't: one leads the viewer only when it's opened from its section.
            photoCount = photoCount(onPath, viewer) + if (officialPhotoOfPath(path) != null) 1 else 0,
            photos = trailPhotos(onPath, viewer, PATH_PHOTOS, null, avatars, media).photos,
        )
    }

    /** The segments [path] lists to [viewer], as [path] (the Trail page) does; `NotFound` for a path that isn't indexed. */
    private fun JdbcTransaction.listedOnPath(viewer: Did?, path: String): List<String> {
        if (Paths.select(Paths.uri).where { (Paths.uri eq path) and pathServed() }.empty()) throw notFound("Path not found")
        return Segments.join(PathSegments, JoinType.INNER, Segments.uri, PathSegments.segmentUri)
            .select(Segments.uri)
            .where { (PathSegments.pathUri eq path) and onPathListed(viewer) }
            .map { it[Segments.uri] }
    }

    /**
     * A trail or road and every run segment on it search would list to [viewer] (segments/segment-paths), with its terrain profile and the
     * stretch of each of those along it (segments/path-profile); `NotFound` when not indexed.
     */
    suspend fun path(viewer: Did?, params: GetPath.Params): GetPath.Output = db.tx {
        val row =
            Paths.selectAll().where { (Paths.uri eq params.uri.value) and pathServed() }.firstOrNull() ?: throw notFound("Path not found")
        val segments =
            Segments.join(PathSegments, JoinType.INNER, Segments.uri, PathSegments.segmentUri)
                .select(Segments.columns)
                .where { (PathSegments.pathUri eq params.uri.value) and onPathListed(viewer) }
                .orderBy(Segments.firstIndexedAt to SortOrder.ASC, Segments.uri to SortOrder.ASC)
                .toList()
        val views = views(segments, viewer)
        val profile =
            pathProfile(params.uri.value, row[Paths.lines], segments.map { ListedLine(AtUri(it[Segments.uri]), it[Segments.line]) })
        val leaders =
            leadersOf(
                viewer,
                segments.filter {
                    val track = trackViewOf(it[Segments.kind], it[Segments.trackType], it[Segments.distanceM])
                    SegmentSportGroup.isRanked(it[Segments.sport], it[Segments.kind], track) && it[Segments.status] == SegmentStatus.ACTIVE
                },
            )
        GetPath.Output(
            pathViews(viewer, listOf(row), rapids = true).single(),
            segments = views,
            sections = sectionsOf(params.uri, views.map { it.uri }),
            profile = profile,
            leaders = leaders,
        )
    }

    /**
     * Each of [segments]' default leaderboard, all time and everyone, as [leaderboard] serves it with no filters: its type, first entry and
     * [viewer]'s own (segments/segment-leaderboards); a segment with no entries is left out. [segments] are active runs already served.
     * Every segment is read at once: one grouped query for each athlete's best per segment and type (which also picks each board as
     * [boardsOf] does), one for the efforts shown, then their views and profiles, so a long trail costs no more round trips than a short
     * one. Ranks are counted from the same bests, as [entries] counts them.
     */
    private fun JdbcTransaction.leadersOf(viewer: Did?, segments: List<ResultRow>): List<GetPath.SegmentLeader> {
        val uris = segments.map { it[Segments.uri] }
        if (uris.isEmpty()) return emptyList()
        // What boardOf picks for every segment and type at once, all time and everyone.
        val visible = (SegmentBoardEfforts.segmentUri inList uris) and boardRows(viewer)
        val picks = pathBests(visible).groupBy { it.board.segment }.mapNotNull { (_, rows) -> boardPick(viewer, rows) }
        val wanted =
            picks.flatMap { pick -> listOfNotNull(pick.board to pick.leader.first, pick.own?.let { pick.board to it.first }) }.toSet()
        val chosen = chosenEfforts(visible, wanted)
        val efforts = effortViews(viewer, SegmentEfforts.id inList chosen.values.distinct()).associateBy(::effortId)
        val profiles = basicProfiles(wanted.map { it.second }.distinct(), avatars)
        fun entry(board: BoardKey, athlete: String, rank: Int): LeaderboardEntry? =
            chosen[board to athlete]?.let(efforts::get)?.let {
                LeaderboardEntry(rank, athlete = profiles[athlete] ?: unknownProfile(athlete), effort = it)
            }
        val byUri = picks.associateBy { it.board.segment }
        return uris.mapNotNull { uri ->
            val pick = byUri[uri] ?: return@mapNotNull null
            val leader = entry(pick.board, pick.leader.first, 1) ?: return@mapNotNull null
            val own = pick.own?.let { (me, _, rank) -> entry(pick.board, me, rank) }
            GetPath.SegmentLeader(AtUri(uri), board = pick.board.type, leader = leader, viewer = own)
        }
    }

    /** Each athlete's best and effort count on [visible] efforts, per segment, board type and sport: one grouped query for every board. */
    private fun pathBests(visible: Op<Boolean>): List<PathBest> {
        val count = SegmentBoardEfforts.id.count()
        return rankedEfforts()
            .select(SegmentBoardEfforts.segmentUri, SegmentBoardEfforts.board, SegmentBoardEfforts.authorDid, BOARD_BEST, count)
            .where { visible }
            .groupBy(SegmentBoardEfforts.segmentUri, SegmentBoardEfforts.board, SegmentBoardEfforts.authorDid)
            .mapNotNull { r -> r[BOARD_BEST]?.let { best -> PathBest(boardKeyOf(r), r[SegmentBoardEfforts.authorDid], best, r[count]) } }
            .filter { it.board.type in SegmentBoard.all }
    }

    /**
     * One segment's board from its [rows] ([pathBests]): the busiest type, ties by token, as [boardsOf] serves it, its leader, and
     * [viewer]'s own best with its rank as [entries] counts it; null when it has none.
     */
    private fun boardPick(viewer: Did?, rows: List<PathBest>): BoardPick? {
        val served =
            rows
                .groupBy { it.board }
                .mapValues { (_, r) -> r.sumOf { it.efforts } }
                .entries
                .sortedWith(compareByDescending<Map.Entry<BoardKey, Long>> { it.value }.thenBy { it.key.type })
                .firstOrNull()
                ?.key ?: return null
        // Each athlete's best on that board: an e-bike board takes every sport, so an athlete may have several rows.
        val athletes = rows.filter { it.board == served }.groupBy { it.athlete }.mapValues { (_, r) -> r.minOf { it.best } }
        val leader = athletes.entries.minWith(compareBy({ it.value }, { it.key }))
        val own = viewer?.value?.let { me -> athletes[me]?.let { best -> Triple(me, best, athletes.values.count { it < best } + 1) } }
        return BoardPick(served, leader.key to leader.value, own)
    }

    /** For each of [wanted] (a board and an athlete), the effort shown: the earliest of their fastest on it, as [entries] chooses it. */
    private fun chosenEfforts(visible: Op<Boolean>, wanted: Set<Pair<BoardKey, String>>): Map<Pair<BoardKey, String>, String> {
        if (wanted.isEmpty()) return emptyMap()
        return rankedEfforts()
            .select(
                SegmentBoardEfforts.id,
                SegmentBoardEfforts.segmentUri,
                SegmentBoardEfforts.board,
                SegmentBoardEfforts.authorDid,
                SegmentBoardEfforts.rankMs,
                SegmentBoardEfforts.startedOn,
            )
            .where { visible and (SegmentBoardEfforts.authorDid inList wanted.map { it.second }.distinct()) }
            .groupBy { r -> boardKeyOf(r) to r[SegmentBoardEfforts.authorDid] }
            .filterKeys { it in wanted }
            .mapValues { (_, rows) -> earliestFastest(rows) }
    }

    /** The board a board effort row counts on: its segment and [SegmentBoard] type. */
    private fun boardKeyOf(r: ResultRow) = BoardKey(r[SegmentBoardEfforts.segmentUri], r[SegmentBoardEfforts.board])

    /** The board [effort], of an activity of [sport], counts on: its segment, and [SegmentBoard.E_BIKE] or [sport]. */
    private fun boardKeyOf(effort: EffortView, sport: String) =
        BoardKey(effort.segment.uri.value, if (effort.eBike == true) SegmentBoard.E_BIKE else sport)

    /** Of one athlete's board effort [rows], the ID of the effort shown: the earliest of their fastest, ties by ID. */
    private fun earliestFastest(rows: List<ResultRow>): String =
        rows
            .minWith(
                compareBy({ it[SegmentBoardEfforts.rankMs] }, { it[SegmentBoardEfforts.startedOn] }, { it[SegmentBoardEfforts.id] }),
            )[SegmentBoardEfforts.id]

    /** One segment's board: the segment and its [SegmentBoard] type. */
    private data class BoardKey(val segment: String, val type: String)

    /** An [athlete]'s [best] time and how many [efforts] on a [board], from one sport's rows. */
    private data class PathBest(val board: BoardKey, val athlete: String, val best: Long, val efforts: Long)

    /** A segment's served [board], its [leader] (athlete and best), and the viewer's [own] athlete, best and rank. */
    private data class BoardPick(val board: BoardKey, val leader: Pair<String, Long>, val own: Triple<String, Long, Int>?)

    /**
     * [path]'s sections holding any of [listed], in its record's order, each with only those, in [listed]'s order (segments/segment-paths):
     * sections only narrow what the viewer already gets.
     */
    private fun JdbcTransaction.sectionsOf(path: AtUri, listed: List<AtUri>): List<GetPath.SectionView> {
        if (listed.isEmpty()) return emptyList()
        // Only the listed segments' rows, so a family of thousands of section keys costs no more than the segments the viewer gets.
        val bySegment =
            listed
                .map { it.value }
                .inChunks { chunk ->
                    PathSectionSegments.selectAll()
                        .where { (PathSectionSegments.pathUri eq path.value) and (PathSectionSegments.segmentUri inList chunk) }
                        .map {
                            it[PathSectionSegments.segmentUri] to
                                (it[PathSectionSegments.sectionOrder] to it[PathSectionSegments.sectionName])
                        }
                }
                .toMap()
        val media =
            PathSectionMedia.selectAll().where { PathSectionMedia.pathUri eq path.value }.associateBy { it[PathSectionMedia.sectionOrder] }
        return listed
            .mapNotNull { uri -> bySegment[uri.value]?.let { it to uri } }
            .groupBy({ it.first }, { it.second })
            .entries
            .sortedBy { (section, _) -> section.first }
            .map { (section, uris) ->
                val row = media[section.first]
                GetPath.SectionView(
                    section.second,
                    segments = uris,
                    description = row?.let { officialTextOf(PathSectionMedia.media, it) },
                    photo = row?.let { officialPhotoOf(PathSectionMedia.media, PathSectionMedia.authorDid, it) },
                )
            }
    }

    /** The views of up to [GetPaths.MAX_URIS] paths, in the order asked, leaving out those not indexed. */
    suspend fun paths(viewer: Did?, params: GetPaths.Params): GetPaths.Output {
        if (params.uris.size > GetPaths.MAX_URIS) invalidRequest("At most ${GetPaths.MAX_URIS} paths, not ${params.uris.size}")
        val asked = params.uris.map { it.value }.distinct()
        return db.tx {
            val rows = Paths.selectAll().where { (Paths.uri inList asked) and pathServed() }.associateBy { it[Paths.uri] }
            GetPaths.Output(pathViews(viewer, asked.mapNotNull { rows[it] }))
        }
    }

    /**
     * Trails and roads, and segment groups on none, found by name (segments/segment-paths). A path counts when its own name matches and it
     * has a segment the search lists, or when one of the segments it lists matches; a matching segment on no path brings its segment group.
     * Each result takes its best match (the whole name, a prefix, a word's prefix, anywhere), then its nearest box to the centre, else its
     * name; results page by offset. Matches are read best first, a batch at a time, only until the page and one more result are found
     * ([bestHits]), so an early page never ranks every match.
     */
    @Suppress("LongMethod", "CyclomaticComplexMethod") // Two kinds of match, merged and ranked, then each result's view.
    suspend fun searchPathNames(viewer: Did?, params: SearchPathNames.Params): SearchPathNames.Output {
        val box = nameSearchBox(params.minLat, params.minLng, params.maxLat, params.maxLng)
        val near = nameSearchCentre(params.nearLat, params.nearLng)
        val q = params.q.trim().take(SearchPathNames.MAX_Q_LENGTH).lowercase()
        if (q.isEmpty()) return SearchPathNames.Output(emptyList())
        val limit = Paging.clamp(params.limit).coerceAtMost(SearchPathNames.MAX_LIMIT)
        val offset = offsetOf(params.cursor)
        return db.tx {
            val match = NameMatch(q)
            val listed = nameListed(viewer, sportsOf(params.sport, params.sports), box)
            val need = offset + limit + 1
            val segmentRows =
                RankedRows(nameTiers(Segments.currentName.lowerCase(), q, match)) { named, size, skip ->
                    Segments.select(
                            Segments.uri,
                            groupKey,
                            Segments.currentName,
                            Segments.minLatE7,
                            Segments.maxLatE7,
                            Segments.minLngE7,
                            Segments.maxLngE7,
                        )
                        .where { listed and named }
                        // Best first, so the cap keeps the matches a page shows, in an order every page reads alike.
                        .orderByBestMatches(
                            Segments.currentName,
                            q,
                            match,
                            near,
                            Segments.minLatE7,
                            Segments.maxLatE7,
                            Segments.minLngE7,
                            Segments.maxLngE7,
                            Segments.uri,
                        )
                        .limit(size)
                        .offset(skip)
                        .toList()
                }
            val segmentHits =
                bestHits(need) { size, skip ->
                    val segments = segmentRows.read(size, skip)
                    val onPaths = servedPathsOf(segments.map { it[Segments.uri] })
                    segments
                        .flatMap { row ->
                            val name = row[Segments.currentName].lowercase()
                            val rank = rankOf(name, q)
                            val away =
                                near?.let {
                                    boxDistance(
                                        it,
                                        row[Segments.minLatE7],
                                        row[Segments.maxLatE7],
                                        row[Segments.minLngE7],
                                        row[Segments.maxLngE7],
                                    )
                                } ?: 0L
                            val paths = onPaths[row[Segments.uri]].orEmpty()
                            if (paths.isEmpty()) listOf(NameHit(row[groupKey], path = false, rank, away, name))
                            else paths.map { NameHit(it, path = true, rank, away, name) }
                        }
                        .let { NameBatch(it, segments.size) }
                }
            val pathHits =
                bestHits(need) { size, skip ->
                    val named =
                        Paths.select(Paths.uri, Paths.name, Paths.minLatE7, Paths.maxLatE7, Paths.minLngE7, Paths.maxLngE7)
                            .where { (Paths.name.lowerCase() like match.anywhere) and pathServed() }
                            .orderByBestMatches(
                                Paths.name,
                                q,
                                match,
                                near,
                                Paths.minLatE7,
                                Paths.maxLatE7,
                                Paths.minLngE7,
                                Paths.maxLngE7,
                                Paths.uri,
                            )
                            .limit(size)
                            .offset(skip)
                            .toList()
                    val withListed =
                        if (named.isEmpty()) emptySet()
                        else
                            Segments.join(PathSegments, JoinType.INNER, Segments.uri, PathSegments.segmentUri)
                                .select(PathSegments.pathUri)
                                .where { (PathSegments.pathUri inList named.map { it[Paths.uri] }) and listed }
                                .withDistinct()
                                .mapTo(mutableSetOf()) { it[PathSegments.pathUri] }
                    named
                        .filter { it[Paths.uri] in withListed }
                        .map { row ->
                            val away =
                                near?.let {
                                    boxDistance(it, row[Paths.minLatE7], row[Paths.maxLatE7], row[Paths.minLngE7], row[Paths.maxLngE7])
                                } ?: 0L
                            val name = row[Paths.name].lowercase()
                            NameHit(row[Paths.uri], path = true, rankOf(name, q), away, name)
                        }
                        .let { NameBatch(it, named.size) }
                }
            val ranked =
                (segmentHits + pathHits)
                    .groupBy { it.path to it.key }
                    .values
                    .map { same -> same.minWith(NAME_HIT_ORDER) }
                    .sortedWith(NAME_HIT_ORDER.thenBy { it.key })
            val (page, cursor) = offsetPageAt(ranked, offset, limit)
            val pathRows = Paths.selectAll().where { (Paths.uri inList page.filter { it.path }.map { it.key }) and pathServed() }.toList()
            val pathViews = pathViews(viewer, pathRows).associateBy { it.uri.value }
            val groupKeys = page.filterNot { it.path }.map { it.key }
            val members =
                if (groupKeys.isEmpty()) emptyMap()
                else
                    Segments.selectAll()
                        .where { listed and inGroups(groupKeys) }
                        .orderBy(Segments.firstIndexedAt to SortOrder.ASC, Segments.uri to SortOrder.ASC)
                        .filter { row -> box == null || crosses(row[Segments.line], box.minLat, box.minLng, box.maxLat, box.maxLng) }
                        .groupBy { it[Segments.groupUri] ?: it[Segments.uri] }
            // Every group's members in one go: a view reads a dozen tables, and an @ asks this as it is typed (feed/mentions).
            val memberViews = views(members.values.flatten(), viewer).associateBy { it.uri.value }
            val results = page.mapNotNull { hit ->
                if (hit.path) pathViews[hit.key]?.let { SearchPathNames.Result(path = it) }
                else members[hit.key]?.let { group -> SearchPathNames.Result(group = group.mapNotNull { memberViews[it[Segments.uri]] }) }
            }
            SearchPathNames.Output(results, cursor = cursor)
        }
    }

    /** Run segments that name search lists to [viewer]: served, unhidden, listed, of [sports] when given, and with a point in [box]. */
    private fun nameListed(viewer: Did?, sports: Set<String>?, box: SearchBox?): Op<Boolean> {
        val inBox = box?.let(::segmentsNear) ?: Op.TRUE
        return onPathListed(viewer) and sportIn(sports) and inBox
    }

    /** The sport groups a search asks for: [sports] when given, else [sport], else null for every group. */
    private fun sportsOf(sport: String?, sports: List<String>?): Set<String>? =
        sports?.takeIf { it.isNotEmpty() }?.take(SegmentSportGroup.all.size)?.toSet() ?: sport?.let(::setOf)

    /** Segments of one of [sports], or every segment when null. */
    private fun sportIn(sports: Set<String>?): Op<Boolean> =
        when {
            sports == null -> Op.TRUE
            sports.size == 1 -> Segments.sport eq sports.first()
            else -> Segments.sport inList sports
        }

    /**
     * [rows] of [Paths] as [viewer] sees them: what the segments on each that search lists to them cover, and a river's gauge and flow (the
     * same for everyone), with its rapids counted when [rapids] (`getPath` alone).
     */
    internal fun JdbcTransaction.pathViews(viewer: Did?, rows: List<ResultRow>, rapids: Boolean = false): List<PathView> {
        if (rows.isEmpty()) return emptyList()
        val covered =
            Segments.join(PathSegments, JoinType.INNER, Segments.uri, PathSegments.segmentUri)
                .select(PathSegments.pathUri, Segments.uri, Segments.sport, groupKey, Segments.authorDid, Segments.distanceM)
                .where { (PathSegments.pathUri inList rows.map { it[Paths.uri] }) and onPathListed(viewer) }
                .groupBy { it[PathSegments.pathUri] }
        val oneWays = oneWaysOf(covered)
        val official =
            officialStatusesOf(rows.map { it[Paths.uri] }, clock.now()) { dids -> stewards?.run { verifiedOrgViews(dids) }.orEmpty() }
        val stewardships = stewards?.run { stewardshipsOf(rows.map { it[Paths.uri] }) }.orEmpty()
        val landManagers = stewards?.run { stewardshipsOf(rows.map { it[Paths.uri] }, GrantRole.LAND_MANAGER) }.orEmpty()
        val workdays = stewards?.run { workdaysOf(rows.map { it[Paths.uri] }, viewer) }.orEmpty()
        val rivers = riverViewsOf(rows, clock.now(), rapids)
        return rows.map { row ->
            val on = covered[row[Paths.uri]].orEmpty()
            PathView(
                uri = AtUri(row[Paths.uri]),
                cid = Cid(row[Paths.cid]),
                kind = row[Paths.kind],
                name = row[Paths.name],
                lines = row[Paths.lines].split('\n'),
                lengthMeters = row[Paths.lengthM],
                source = row[Paths.dataSource],
                license = row[Paths.license],
                attribution = row[Paths.attribution],
                credits = PathCredits.decoded(row[Paths.credits]).ifEmpty { null },
                sports = SegmentSportGroup.all.filter { sport -> on.any { it[Segments.sport] == sport } },
                groupCount = on.map { it[groupKey] }.distinct().size,
                oneWays = oneWays[row[Paths.uri]].orEmpty(),
                // Stored cleaned, and cleaned again so a tightened rule needs no reindex (segments/trail-attributes).
                trail = TrailAttributesSanitizer.decoded(row[Paths.trail]),
                officialStatus = official[row[Paths.uri]],
                description = officialTextOf(Paths.media, row),
                photo = officialPhotoOf(Paths.media, Paths.authorDid, row),
                stewardship = stewardships[row[Paths.uri]],
                landManager = landManagers[row[Paths.uri]],
                nextWorkday = workdays[row[Paths.uri]],
                river = rivers[row[Paths.uri]],
            )
        }
    }

    /** A path's or section's official description in [columns] of [row] (segments/path-media); null for none. */
    private fun officialTextOf(columns: OfficialMediaColumns, row: ResultRow): OfficialTextView? =
        columns.textOf(row)?.let { OfficialTextView(it.text, attribution = it.attribution, license = it.license) }

    /**
     * A path's or section's official photo in [columns] of [row], of the importer [author]'s, linked through the media redirect
     * (segments/path-media); null for none.
     */
    private fun officialPhotoOf(columns: OfficialMediaColumns, author: Column<String>, row: ResultRow): OfficialPhotoView? =
        columns.photoOf(row)?.let { photo ->
            val image =
                ActivityMediaView.Image(
                    fullsize = media.url(row[author], photo.cid),
                    alt = photo.alt,
                    aspectRatio =
                        if (photo.width != null && photo.height != null) AspectRatio(photo.width, height = photo.height) else null,
                )
            OfficialPhotoView(image, attribution = photo.attribution, license = photo.license)
        }

    /** [path]'s official photo (segments/path-media); null for none or a path that isn't indexed. */
    private fun JdbcTransaction.officialPhotoOfPath(path: String): OfficialPhotoView? =
        Paths.selectAll()
            .where { (Paths.uri eq path) and pathServed() }
            .firstOrNull()
            ?.let { officialPhotoOf(Paths.media, Paths.authorDid, it) }

    /**
     * For each path in [covered] (its segments, by path URI), the sport groups other than alpine and sled (which always go down) whose
     * segments on it are all served one-way, each with its way (segments/segment-paths): its longest such segment's direction, by its
     * served climb, else its served elevation, else its heading or turn. Only the importer's segments may be one-way, so only theirs are
     * read in full, in one query.
     */
    private fun JdbcTransaction.oneWaysOf(covered: Map<String, List<ResultRow>>): Map<String, List<PathOneWay>> {
        val bySport = covered.mapValues { (_, on) ->
            SegmentSportGroup.all
                .filter { it !in SegmentSportGroup.downhillOnly }
                .associateWith { sport -> on.filter { it[Segments.sport] == sport } }
                .filterValues { rows -> rows.isNotEmpty() && rows.all { byImporter(it[Segments.authorDid]) } }
        }
        val uris = bySport.values.flatMap { sports -> sports.values.flatten().map { it[Segments.uri] } }.distinct()
        if (uris.isEmpty()) return emptyMap()
        val full =
            uris.inChunks { chunk -> Segments.selectAll().where { Segments.uri inList chunk }.toList() }.associateBy { it[Segments.uri] }
        val records = full.mapValues { (_, row) -> AtJson.decodeFromString(SegmentRecord.serializer(), row[Segments.record]) }
        return bySport.mapValues { (_, sports) ->
            sports.mapNotNull { (sport, rows) ->
                val held = rows.mapNotNull { full[it[Segments.uri]] }
                if (held.size != rows.size || !held.all { records.getValue(it[Segments.uri]).oneWay == true }) return@mapNotNull null
                val row = held.sortedBy { it[Segments.uri] }.maxBy { it[Segments.distanceM] }
                val points = SegmentGeometry.decodePolyline(row[Segments.line])?.takeIf { it.size >= 2 } ?: return@mapNotNull null
                val climb =
                    SegmentClimb.ofWord(SegmentClimbs.of(records.getValue(row[Segments.uri]).climb))
                        ?: servedElevation(row, activeAthletes)?.let { SegmentClimb.of(it.gain, it.loss, row[Segments.distanceM]) }
                PathOneWay(sport, direction = SegmentDirection.of(SegmentHeading.of(points), climb).word)
            }
        }
    }

    /**
     * The efforts on an activity the viewer may see, in the order they began; `NotFound` when they may not see the activity. The athlete's
     * entry on the viewer's all-time board carries its rank when it's in the top 10, and the athlete's own efforts on active segments say
     * why they aren't ranked (segments/segment-efforts).
     */
    suspend fun activitySegments(viewer: Did?, params: GetActivitySegments.Params): GetActivitySegments.Output = db.tx {
        val author = requireVisibleActivity(params.activity.value, viewer)
        val efforts = marked(viewer, author, effortViews(viewer, SegmentEfforts.activityUri eq params.activity.value))
        val sport = Activities.select(Activities.sport).where { Activities.uri eq params.activity.value }.first()[Activities.sport]
        val own = viewer != null && author == viewer.value
        val reasons = if (own) notRankedReasons(params.activity.value) else emptyMap()
        // Only an active run or ranked track has boards, and only the fastest of this activity's efforts on a board can be the athlete's
        // entry on it, so the rest skip the board queries.
        fun ranked(effort: EffortView) =
            SegmentStatus.of(effort.segment.status) == SegmentStatus.ACTIVE &&
                SegmentSportGroup.isRanked(effort.segment.sport, effort.segment.kind, effort.segment.track)
        val candidates =
            efforts.filter(::ranked).groupBy { it.segment.uri to it.eBike }.values.mapNotNull { onBoard -> onBoard.minByOrNull(::rankMsOf) }
        val ranks = topRanks(viewer, params.activity.authority, candidates, sport)
        GetActivitySegments.Output(
            efforts.map { effort ->
                effort.copy(
                    rank = ranks[effortId(effort)],
                    notRanked = reasons[effortId(effort)].takeIf { ranked(effort) },
                )
            },
        )
    }

    /**
     * One athlete's efforts on a segment the viewer may see, fastest first: on a ranked track by best lap, on any other track newest first
     * (segments/lap-tracks); `NotFound` when the segment isn't served.
     */
    suspend fun segmentEfforts(viewer: Did?, params: GetSegmentEfforts.Params): GetSegmentEfforts.Output = db.tx {
        requireServedPlace(SegmentPlace, viewer, params.segment.value)
        val athlete = resolveShownActor(viewer, params.actor) ?: return@tx GetSegmentEfforts.Output(emptyList())
        val limit = Paging.clamp(params.limit)
        val track =
            Segments.select(Segments.kind, Segments.trackType, Segments.distanceM)
                .where { Segments.uri eq params.segment.value }
                .firstOrNull()
                ?.let { trackViewOf(it[Segments.kind], it[Segments.trackType], it[Segments.distanceM]) }
        if (track != null) return@tx trackSessions(viewer, params, athlete, limit, track.ranked)
        val efforts =
            effortViews(
                viewer,
                (SegmentEfforts.segmentUri eq params.segment.value) and
                    (SegmentEfforts.authorDid eq athlete) and
                    keysetAfter(SegmentEfforts.elapsedS, SegmentEfforts.id, params.cursor),
                order = listOf(SegmentEfforts.elapsedS to SortOrder.ASC, SegmentEfforts.id to SortOrder.ASC),
                limit = limit,
            )
        val next = nextCursor(efforts, limit) { cursorOf(it.elapsed, effortId(it)) }
        GetSegmentEfforts.Output(marked(viewer, athlete, efforts), cursor = next)
    }

    /** [segmentEfforts] on a track: by best lap, fastest first, when [ranked]; else newest first. */
    private fun JdbcTransaction.trackSessions(
        viewer: Did?,
        params: GetSegmentEfforts.Params,
        athlete: String,
        limit: Int,
        ranked: Boolean,
    ): GetSegmentEfforts.Output {
        val mine = (SegmentEfforts.segmentUri eq params.segment.value) and (SegmentEfforts.authorDid eq athlete)
        if (ranked) {
            val lap = Coalesce(SegmentEfforts.bestLapMs, longLiteral(Long.MAX_VALUE))
            val efforts =
                effortViews(
                    viewer,
                    mine and keysetAfter(lap, SegmentEfforts.id, params.cursor),
                    order = listOf(lap to SortOrder.ASC, SegmentEfforts.id to SortOrder.ASC),
                    limit = limit,
                )
            return GetSegmentEfforts.Output(
                marked(viewer, athlete, efforts),
                cursor = nextCursor(efforts, limit) { cursorOf(it.bestLapMs?.toLong() ?: Long.MAX_VALUE, effortId(it)) },
            )
        }
        val efforts =
            effortViews(
                viewer,
                mine and keysetBefore(SegmentEfforts.startedAt, SegmentEfforts.id, params.cursor),
                order = listOf(SegmentEfforts.startedAt to SortOrder.DESC, SegmentEfforts.id to SortOrder.DESC),
                limit = limit,
            )
        val next =
            nextCursor(efforts, limit) { last ->
                val startedAt =
                    SegmentEfforts.select(SegmentEfforts.startedAt)
                        .where { SegmentEfforts.id eq effortId(last) }
                        .first()[SegmentEfforts.startedAt]
                cursorOf(startedAt, effortId(last))
            }
        return GetSegmentEfforts.Output(efforts, cursor = next)
    }

    /**
     * A segment's leaderboard (segments/segment-leaderboards): each athlete's fastest [rankable] effort the viewer may see, fastest first,
     * with competition ranks over the whole board, and the viewer's own entry. Pages by a keyset on (best, athlete); the page, its ranks
     * and the viewer's entry come from one pass over the board ([placesOn]).
     */
    suspend fun leaderboard(viewer: Did?, params: GetSegmentLeaderboard.Params): GetSegmentLeaderboard.Output {
        val (window, following) = filtersOf(viewer, params)
        val requested = requestedBoard(params.board)
        val brackets = bracketsOf(params.ageGroup, params.weightClass, params.gender)
        // Race efforts hidden (segments/segment-leaderboards): every board read drops those the viewer may know as race efforts.
        val races =
            when (params.raceEfforts) {
                null,
                RACE_EFFORTS_SHOWN -> Op.TRUE
                RACE_EFFORTS_HIDDEN -> notKnownRaceEffort(viewer)
                else -> invalidRequest("Unknown raceEfforts ${params.raceEfforts}")
            }
        return db.tx {
            if (requireServedPlace(SegmentPlace, viewer, params.segment.value) != SegmentStatus.ACTIVE)
                return@tx GetSegmentLeaderboard.Output(emptyList(), board = requested, boards = listOfNotNull(requested))
            val raced = raced(params.segment.value).takeIf { it }
            val (served, boards) = boardsOf(viewer, params.segment.value, requested, races)
            if (served == null) return@tx GetSegmentLeaderboard.Output(emptyList(), raced = raced)
            val board = boardOf(viewer, params.segment.value, served, window.since, following, window.until) and brackets and races
            val limit = Paging.clamp(params.limit)
            val (page, own) = placesOn(board, params.cursor, limit, viewer?.value)
            val shown = entries(viewer, board, (page + listOfNotNull(own)).distinctBy { it.athlete })
            val entries = page.mapNotNull { shown[it.athlete] }.sortedWith(compareBy({ it.rank }, { it.effort.startedOn }))
            val next = nextCursor(page, limit) { cursorOf(it.best, it.athlete) }
            GetSegmentLeaderboard.Output(
                entries,
                viewer = own?.let { shown[it.athlete] },
                cursor = next,
                board = served,
                boards = boards,
                raced = raced,
            )
        }
    }

    /** Whether [segment] has been on a granted race's course (`course_board_holds`, past or present): its leaderboard offers the chip. */
    private fun JdbcTransaction.raced(segment: String): Boolean =
        !CourseBoardHolds.select(CourseBoardHolds.segmentUri).where { CourseBoardHolds.segmentUri eq segment }.limit(1).empty()

    /**
     * A segment's Mayors board (segments/segment-mayors): athletes by how many of their efforts a leaderboard of the same filters could
     * rank in [GetSegmentMayors.Params.period]'s window, most first, then by the date each count was reached ([REACHED], their latest
     * counted effort), earliest first, then by when it was reached that day, so the board has one Mayor and no shared ranks.
     */
    suspend fun mayors(viewer: Did?, params: GetSegmentMayors.Params): GetSegmentMayors.Output {
        val period = params.period ?: MayorPeriod.LAST_90_DAYS
        if (period !in MayorPeriod.all) invalidRequest("Unknown period $period")
        val (since, until) = boardWindow(period, clock.todayUtc())
        val following = followingScope(viewer, params.scope)
        val requested = requestedBoard(params.board)
        val brackets = bracketsOf(params.ageGroup, params.weightClass, params.gender)
        return db.tx {
            if (requireServedPlace(SegmentPlace, viewer, params.segment.value) != SegmentStatus.ACTIVE)
                return@tx GetSegmentMayors.Output(emptyList(), board = requested, boards = listOfNotNull(requested))
            val (served, boards) = boardsOf(viewer, params.segment.value, requested)
            if (served == null) return@tx GetSegmentMayors.Output(emptyList())
            val board = boardOf(viewer, params.segment.value, served, since, following, until) and brackets
            val page = mayorBoard.page(board, params.cursor, Paging.clamp(params.limit))
            val own = viewer?.let { mayorBoard.entryOf(board, it.value) }
            GetSegmentMayors.Output(
                mayorEntries(page.entries),
                viewer = own?.let { mayorEntries(listOf(it)).single() },
                cursor = page.next,
                board = served,
                boards = boards,
            )
        }
    }

    /**
     * [viewer]'s check of a line before publishing it (segments/segment-records): the live segments of its sport it would duplicate,
     * earliest first, as indexing would judge them, and how many more new segments [viewer] may create today (always all of them for the
     * segment importer). `InvalidRequest` for a line indexing would drop.
     */
    suspend fun check(viewer: Did, input: CheckSegment.Input): CheckSegment.Output {
        // An athlete's check is always for a run, so a motor segment, which must be a track, is refused (segments/lap-tracks).
        val line = runCatching {
            validKind(input.sport, SegmentKind.RUN, fromImporter = false)
            validLine(input.sport, input.line)
        }
            .getOrElse { invalidRequest(it.message ?: "Invalid line") }
        val now = clock.now().toEpochMilliseconds()
        return db.tx {
            // An athlete's check is always for a run: lifts come only from the importer (segments/segment-lifts).
            val uris = duplicatesOf(input.sport, SegmentKind.RUN, line)
            val rows =
                Segments.selectAll().where { (Segments.uri inList uris) and SegmentPlace.servedTo(viewer) }.associateBy { it[Segments.uri] }
            val remaining = remainingCreations(SegmentPlace, viewer, segmentImporter, now)
            CheckSegment.Output(views(uris.mapNotNull { rows[it] }, viewer), remaining = remaining)
        }
    }

    /** Efforts matching [where] that [viewer] may see, each with whether it's its athlete's best on its segment among those. */
    private fun JdbcTransaction.effortViews(
        viewer: Did?,
        where: Op<Boolean>,
        order: List<Pair<Expression<*>, SortOrder>> =
            listOf(SegmentEfforts.startOffsetS to SortOrder.ASC, SegmentEfforts.id to SortOrder.ASC),
        limit: Int? = null,
    ): List<EffortView> {
        val rows =
            visibleEfforts()
                .select(
                    SegmentEfforts.columns +
                        listOf(
                            Segments.uri,
                            Segments.currentName,
                            Segments.sport,
                            Segments.kind,
                            Segments.trackType,
                            Segments.distanceM,
                            Segments.status,
                        ),
                )
                .where { where and SegmentPlace.usesVisibleTo(viewer) }
                .apply { order.forEach { (expression, direction) -> orderBy(expression, direction) } }
                .let { if (limit != null) it.limit(limit) else it }
                .toList()
        // Each athlete's best on each segment, among the efforts the viewer may see: one grouped query over the rows' athletes and
        // segments, of which only the pairs the rows hold are read.
        val bests =
            if (rows.isEmpty()) emptyMap()
            else
                visibleEfforts()
                    .select(SegmentEfforts.authorDid, SegmentEfforts.segmentUri, BEST, BEST_LAP)
                    .where {
                        (SegmentEfforts.authorDid inList rows.map { it[SegmentEfforts.authorDid] }.distinct()) and
                            (SegmentEfforts.segmentUri inList rows.map { it[SegmentEfforts.segmentUri] }.distinct()) and
                            SegmentPlace.usesVisibleTo(viewer)
                    }
                    .groupBy(SegmentEfforts.authorDid, SegmentEfforts.segmentUri)
                    .associate { (it[SegmentEfforts.authorDid] to it[SegmentEfforts.segmentUri]) to (it[BEST] to it[BEST_LAP]) }
        return rows.map {
            val elapsed = it[SegmentEfforts.elapsedS]
            val segment = it.segmentViewBasic()
            val track = segment.track
            val best = bests[it[SegmentEfforts.authorDid] to it[SegmentEfforts.segmentUri]]
            val bestLap = it[SegmentEfforts.bestLapMs]
            EffortView(
                segment = segment,
                activity = AtUri(it[SegmentEfforts.activityUri]),
                startOffset = it[SegmentEfforts.startOffsetS],
                elapsed = elapsed,
                startedOn = it[SegmentEfforts.startedOn],
                eBike = it[SegmentEfforts.eBike].takeIf { e -> e },
                // A lift, snowmobile ride or unranked track is never anyone's fastest (segments/segment-lifts,
                // segments/segment-leaderboards, segments/lap-tracks); a ranked track's fastest is by best lap.
                best =
                    when {
                        !SegmentSportGroup.isRanked(it[Segments.sport], it[Segments.kind], track) -> false
                        track != null -> bestLap != null && best?.second == bestLap
                        else -> best?.first == elapsed
                    }.takeIf { b -> b },
                lapCount = it[SegmentEfforts.lapCount].takeIf { track != null },
                // A short track's GPS lap never leaves the AppView, to anyone (segments/lap-tracks).
                bestLapMs = bestLap?.toInt()?.takeIf { track != null && SegmentTracks.showsBestLap(track.type, track.ranked) },
            )
        }
    }

    /**
     * [efforts], all [author]'s and all ones [viewer] may see, each with what it was to them on its day ([PersonalMarks],
     * segments/personal-marks). Marks are judged over every effort the athlete may see of their own, Only me ones included, so everyone is
     * served the same mark; the time a PR gained would give away the time it beat, so it's served only to a viewer who may see an effort
     * that held it.
     */
    private fun JdbcTransaction.marked(viewer: Did?, author: String, efforts: List<EffortView>): List<EffortView> {
        val segments =
            efforts.map { it.segment }.filter { SegmentSportGroup.isRanked(it.sport, it.kind, it.track) }.map { it.uri.value }.distinct()
        if (segments.isEmpty()) return efforts
        val plausible = plausibleEffort()
        val passes =
            visibleEfforts()
                .select(
                    SegmentEfforts.id,
                    SegmentEfforts.segmentUri,
                    SegmentEfforts.activityUri,
                    Activities.startedAt,
                    SegmentEfforts.startOffsetS,
                    SegmentEfforts.eBike,
                    RANK_MS_OF_EFFORT,
                    plausible,
                )
                .where {
                    (SegmentEfforts.authorDid eq author) and
                        (SegmentEfforts.segmentUri inList segments) and
                        SegmentPlace.usesVisibleTo(Did(author))
                }
                .map {
                    MarkedPass(
                        it[SegmentEfforts.id],
                        segment = it[SegmentEfforts.segmentUri],
                        activity = it[SegmentEfforts.activityUri],
                        startedAt = it[Activities.startedAt],
                        offset = it[SegmentEfforts.startOffsetS],
                        eBike = it[SegmentEfforts.eBike],
                        timeMs = it[RANK_MS_OF_EFFORT].takeIf { _ -> it[plausible] },
                    )
                }
        val marks = PersonalMarks.of(passes)
        val served = efforts.mapNotNull { marks[effortId(it)] }
        val held = served.flatMap { it.gain?.held.orEmpty() }.distinct()
        val seen =
            if (viewer?.value == author) held.toSet()
            else
                held
                    .inChunks { chunk ->
                        visibleEfforts()
                            .select(SegmentEfforts.id)
                            .where { (SegmentEfforts.id inList chunk) and SegmentPlace.usesVisibleTo(viewer) }
                            .map { it[SegmentEfforts.id] }
                    }
                    .toSet()
        return efforts.map { effort ->
            val mark = marks[effortId(effort)] ?: return@map effort
            val gain = mark.gain?.takeIf { beaten -> beaten.held.any(seen::contains) }
            effort.copy(personalMark = mark.mark, gainMs = gain?.ms?.toInt())
        }
    }

    /**
     * The efforts boards rank, joined to their segment: `segment_board_efforts` (dev/appview-read-path), which holds only efforts
     * [rankableEffort] allows, each with its board type, its narrowest tier and until when it is withheld (`segments/BoardEfforts.kt`).
     */
    private fun rankedEfforts() = SegmentBoardEfforts.join(Segments, JoinType.INNER, SegmentBoardEfforts.segmentUri, Segments.uri)

    /**
     * Board efforts [viewer] may see ([boardRowsVisibleTo]) on a segment served to them that is [rankable]: over [rankedEfforts], what
     * [SegmentPlace.usesVisibleTo] and the rank rule admit over the efforts' own tables. Every board read starts from it.
     */
    private fun boardRows(viewer: Did?): Op<Boolean> = boardRowsVisibleTo(viewer) and SegmentPlace.servedTo(viewer) and rankable()

    /**
     * Efforts a leaderboard ranks, over [rankedEfforts]: on an active segment that isn't a lift or of an unranked group (snowmobile). The
     * table holds only efforts from an activity that isn't excluded, by an athlete who doesn't hide from leaderboards, and no faster than
     * the segment's sport group allows ([rankableEffort]), kept current by their writers, so none needs a rematch.
     */
    private fun rankable(): Op<Boolean> =
        (Segments.status eq SegmentStatus.ACTIVE) and
            (((Segments.kind inList SegmentKind.ranked) and (Segments.sport notInList SegmentSportGroup.unranked)) or Tracks.rankedSql())

    /**
     * The efforts on [segment]'s [board] (a [SegmentBoard] type) that [viewer] may see and that are [rankable], from [since] and before
     * [until] (each a `YYYY-MM-DD`) when given.
     */
    @Suppress("LongParameterList") // The board's filters.
    private fun boardOf(
        viewer: Did?,
        segment: String,
        board: String,
        since: String?,
        following: Boolean,
        until: String? = null,
    ): Op<Boolean> {
        return (SegmentBoardEfforts.segmentUri eq segment) and
            boardType(board) and
            boardRows(viewer) and
            inWindow(SegmentBoardEfforts.startedOn, since, until) and
            followedOrOwn(SegmentBoardEfforts.authorDid, viewer, following)
    }

    /** Board efforts of [board]'s type (a [SegmentBoard] type): e-bike ones on the e-bike board, else others of its sport. */
    private fun boardType(board: String): Op<Boolean> = SegmentBoardEfforts.board eq board

    /**
     * The board to serve on [segment] and the types to list: [requested], or else the listed type with the most efforts; and the types
     * [viewer] may see [rankable] efforts of over all time, most first, ties by token, with [requested] added when it has none. The served
     * board is null only when nothing was requested and nothing is listed.
     */
    private fun JdbcTransaction.boardsOf(
        viewer: Did?,
        segment: String,
        requested: String?,
        races: Op<Boolean> = Op.TRUE,
    ): Pair<String?, List<String>> {
        val count = SegmentBoardEfforts.id.count()
        // Planned for its own parameters, as [placesOn]' board: its generic plan took 3 times as long (docs/perf, problem 3).
        val counts = customPlanned {
            rankedEfforts()
                .select(SegmentBoardEfforts.board, count)
                .where { (SegmentBoardEfforts.segmentUri eq segment) and boardRows(viewer) and races }
                .groupBy(SegmentBoardEfforts.board)
                .map { it[SegmentBoardEfforts.board] to it[count] }
        }
        val listed =
            counts
                .filter { (type, _) -> type in SegmentBoard.all }
                .groupBy({ it.first }, { it.second })
                .mapValues { (_, counts) -> counts.sum() }
                .entries
                .sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
                .map { it.key }
        val boards = if (requested == null || requested in listed) listed else listed + requested
        return (requested ?: listed.firstOrNull()) to boards
    }

    /** [board] (a [SegmentBoard] type, or null for the default); `InvalidRequest` when unknown. */
    private fun requestedBoard(board: String?): String? {
        if (board != null && board !in SegmentBoard.all) invalidRequest("Unknown board $board")
        return board
    }

    /**
     * One pass over [board]: each athlete's best with its competition rank over the whole board (`RANK()` over the grouped bests, so ranks
     * need no counts of the athletes ahead), read as the page of [limit] after [cursor] in (best, athlete) order, and [me]'s own place
     * wherever it falls. Both come from one statement: its rows are [me]'s first, when on the board, then the page's, so the page still
     * holds [limit] rows when [me] is among them.
     */
    private fun JdbcTransaction.placesOn(board: Op<Boolean>, cursor: String?, limit: Int, me: String?): Pair<List<Place>, Place?> {
        val ranked =
            rankedEfforts()
                .select(SegmentBoardEfforts.authorDid, BEST_TIME, PLACE)
                .where { board }
                .groupBy(SegmentBoardEfforts.authorDid)
                .alias("board")
        val athlete = ranked[SegmentBoardEfforts.authorDid]
        val best = ranked[BEST_TIME]
        val place = ranked[PLACE]
        val after = havingAfter(best, athlete, cursor)
        val own = me?.let { athlete eq it } ?: Op.FALSE
        val ownFirst = Case().When(own, intLiteral(0)).Else(intLiteral(1))
        val rows = customPlanned {
            ranked
                .select(athlete, best, place)
                .where { after or own }
                .orderBy(ownFirst to SortOrder.ASC, best to SortOrder.ASC, athlete to SortOrder.ASC)
                .limit(limit + 1)
                .mapNotNull { row -> row[best]?.let { Place(row[athlete], it, row[place].toInt()) } }
        }
        val mine = rows.firstOrNull()?.takeIf { it.athlete == me }
        val page = rows.filter { it.athlete != me || isAfter(it, cursor) }.sortedWith(compareBy({ it.best }, { it.athlete })).take(limit)
        return page to mine
    }

    /** Whether [place] comes after [cursor] in (best, athlete) order: on the page it starts. */
    private fun isAfter(place: Place, cursor: String?): Boolean {
        val (sort, key) = cursor?.let(::parseCursor) ?: return true
        return place.best > sort || (place.best == sort && place.athlete > key)
    }

    /**
     * Entries for [places], by athlete: each with its rank, and the athlete's effort the earliest of their fastest. Its efforts are read at
     * once, whatever [places]' size.
     */
    private fun JdbcTransaction.entries(viewer: Did?, board: Op<Boolean>, places: List<Place>): Map<String, LeaderboardEntry> {
        if (places.isEmpty()) return emptyMap()
        val chosen =
            rankedEfforts()
                .select(
                    SegmentBoardEfforts.id,
                    SegmentBoardEfforts.authorDid,
                    SegmentBoardEfforts.rankMs,
                    SegmentBoardEfforts.startedOn,
                )
                .where { board and (SegmentBoardEfforts.authorDid inList places.map { it.athlete }) }
                .groupBy { it[SegmentBoardEfforts.authorDid] }
                .mapValues { (_, rows) -> earliestFastest(rows) }
        val efforts = effortViews(viewer, SegmentEfforts.id inList chosen.values).associateBy(::effortId)
        val athletes = basicProfiles(places.map { it.athlete }, avatars)
        // Marked only where the viewer may know it as a race effort, naming no race (segments/segment-leaderboards).
        val races =
            if (chosen.isEmpty()) emptySet()
            else
                SegmentBoardEfforts.select(SegmentBoardEfforts.id)
                    .where { (SegmentBoardEfforts.id inList chosen.values) and knownRaceEffort(viewer) }
                    .mapTo(mutableSetOf()) { it[SegmentBoardEfforts.id] }
        return places
            .mapNotNull { (did, _, rank) ->
                val id = chosen[did]
                val effort = id?.let(efforts::get) ?: return@mapNotNull null
                did to
                    LeaderboardEntry(
                        rank,
                        athlete = athletes[did] ?: unknownProfile(did),
                        effort = effort,
                        race = true.takeIf { id in races },
                    )
            }
            .toMap()
    }

    /**
     * The ranks of [candidates] (efforts of [author]'s activity of [sport], at most one per segment and e-bike or not) by effort ID: each
     * one's rank on its segment's all-time, everyone board of its own type (the activity's [sport], or [SegmentBoard.E_BIKE]) as [viewer]
     * sees it, when it is [author]'s entry there (their fastest [rankable] effort the viewer may see, which needn't be their PR: a faster
     * one may be excluded) and in the top [TOP_RANKS]. Two statements whatever the count: which candidates are on their boards, and
     * [author]'s best and `RANK()` on every board at once, partitioned by segment and type.
     */
    private fun JdbcTransaction.topRanks(viewer: Did?, author: String, candidates: List<EffortView>, sport: String): Map<String, Int> {
        if (candidates.isEmpty()) return emptyMap()
        val visible = boardRows(viewer)
        // A candidate is on its own board exactly when it is visible and rankable: its segment and type are its board's.
        val onBoards =
            rankedEfforts()
                .select(SegmentBoardEfforts.id)
                .where { (SegmentBoardEfforts.id inList candidates.map(::effortId)) and visible }
                .mapTo(mutableSetOf()) { it[SegmentBoardEfforts.id] }
        val listed = candidates.filter { effortId(it) in onBoards }
        val places = placesOnBoards(listed, visible, author, sport)
        return listed
            .mapNotNull { effort ->
                val (best, place) = places[boardKeyOf(effort, sport)] ?: return@mapNotNull null
                (effortId(effort) to place.toInt()).takeIf { best == rankMsOf(effort) && place <= TOP_RANKS }
            }
            .toMap()
    }

    /** What [effort]'s board row ranks by: a ranked track's best lap down to the tenth, else its elapsed seconds in milliseconds. */
    private fun rankMsOf(effort: EffortView): Long =
        effort.bestLapMs?.takeIf { effort.segment.track != null }?.let { it.toLong() / MS_PER_TENTH * MS_PER_TENTH }
            ?: (effort.elapsed * MS_PER_SECOND)

    /**
     * [author]'s best and `RANK()` on the board of each of [efforts] (of an activity of [sport]) over the [visible] efforts, by board: one
     * statement for every board.
     */
    private fun JdbcTransaction.placesOnBoards(
        efforts: List<EffortView>,
        visible: Op<Boolean>,
        author: String,
        sport: String,
    ): Map<BoardKey, Pair<Long?, Long>> {
        if (efforts.isEmpty()) return emptyMap()
        val boards =
            efforts
                .map { boardKeyOf(it, sport) }
                .distinct()
                .map { (SegmentBoardEfforts.segmentUri eq it.segment) and boardType(it.type) }
                .compoundOr()
        val ranked =
            rankedEfforts()
                .select(SegmentBoardEfforts.segmentUri, SegmentBoardEfforts.board, SegmentBoardEfforts.authorDid, BEST_TIME, BOARD_PLACE)
                .where { boards and visible }
                .groupBy(SegmentBoardEfforts.segmentUri, SegmentBoardEfforts.board, SegmentBoardEfforts.authorDid)
                .alias("boards")
        return customPlanned {
            ranked
                .select(ranked[SegmentBoardEfforts.segmentUri], ranked[SegmentBoardEfforts.board], ranked[BEST_TIME], ranked[BOARD_PLACE])
                .where { ranked[SegmentBoardEfforts.authorDid] eq author }
                .associate {
                    BoardKey(it[ranked[SegmentBoardEfforts.segmentUri]], it[ranked[SegmentBoardEfforts.board]]) to
                        (it[ranked[BEST_TIME]] to it[ranked[BOARD_PLACE]])
                }
        }
    }

    /**
     * Why leaderboards don't rank each of [activity]'s efforts that they don't, by effort ID, for its own athlete only: the first of
     * [rankableEffort]'s Ops each fails, read in SQL, so the reasons can't drift from the boards.
     */
    private fun JdbcTransaction.notRankedReasons(activity: String): Map<String, String> {
        val reason =
            Case()
                .When(hidesFromLeaderboards(SegmentEfforts.authorDid), stringLiteral(NotRanked.HIDDEN))
                .When(excludedFromLeaderboards(), stringLiteral(NotRanked.EXCLUDED))
                .Else(stringLiteral(NotRanked.IMPLAUSIBLE))
        return effortSources()
            .select(SegmentEfforts.id, reason)
            .where { (SegmentEfforts.activityUri eq activity) and not(rankableEffort()) }
            .associate { it[SegmentEfforts.id] to it[reason] }
    }

    /**
     * The Mayors board over [rankedEfforts]: each athlete's [EFFORTS], reached on their [REACHED] date, equal ones ordered by when the
     * count was reached ([REACHED_AT]) and then by their first counted effort ([FIRST_AT]), so no two share a rank
     * (segments/segment-mayors).
     */
    private val mayorBoard = CountBoard(::rankedEfforts, SegmentBoardEfforts.authorDid, EFFORTS, REACHED, listOf(REACHED_AT, FIRST_AT))

    /** [MayorEntry]s for [entries], with their athletes' profiles. */
    private fun JdbcTransaction.mayorEntries(entries: List<CountEntry>): List<MayorEntry> {
        val athletes = basicProfiles(entries.map { it.athlete }, avatars)
        return entries.map {
            MayorEntry(
                it.rank,
                athlete = athletes[it.athlete] ?: unknownProfile(it.athlete),
                efforts = it.count.toInt(),
                reachedOn = it.reached,
            )
        }
    }

    /**
     * [params]' period window ([boardWindow]) and whether it asks for the following scope; `InvalidRequest` for an unknown period or scope,
     * or the following scope without a [viewer].
     */
    private fun filtersOf(viewer: Did?, params: GetSegmentLeaderboard.Params): Pair<DateWindow, Boolean> {
        val period = LeaderboardPeriod.current(params.period ?: LeaderboardPeriod.ALL_TIME)
        if (period !in LeaderboardPeriod.all) invalidRequest("Unknown period $period")
        return boardWindow(period, clock.todayUtc()) to followingScope(viewer, params.scope)
    }

    /**
     * The athletes the [ageGroup], [weightClass] and [gender] filters admit (segments/leaderboard-brackets): those whose indexed brackets
     * match every filter given, so an athlete without brackets is on no filtered board. `InvalidRequest` for an unknown value.
     */
    private fun bracketsOf(ageGroup: String?, weightClass: String?, gender: String?): Op<Boolean> {
        val filters =
            listOf(
                    Triple(ageGroup, LeaderboardAgeGroup.all, LeaderboardBrackets.ageGroup),
                    Triple(weightClass, LeaderboardWeightClass.all, LeaderboardBrackets.weightClass),
                    Triple(gender, LeaderboardGender.all, LeaderboardBrackets.gender),
                )
                .mapNotNull { (value, known, column) ->
                    value?.let {
                        if (it !in known) invalidRequest("Unknown bracket $it")
                        column eq it
                    }
                }
        if (filters.isEmpty()) return Op.TRUE
        return exists(
            LeaderboardBrackets.select(LeaderboardBrackets.did).where {
                filters.fold(LeaderboardBrackets.did eq SegmentBoardEfforts.authorDid) { all, filter -> all and filter }
            },
        )
    }

    /**
     * Whether [author] is the segment importer, whose segments alone may be served one-way or with a climb (segments/segment-direction).
     */
    private fun byImporter(author: String): Boolean = segmentImporter.isImporter(author)

    internal fun JdbcTransaction.views(rows: List<ResultRow>, viewer: Did?, withPhotos: Boolean = false): List<SegmentView> {
        val creators = basicProfiles(rows.map { it[Segments.authorDid] }, avatars)
        val conditions =
            conditionsOf(rows.map { it[Segments.uri] }, viewer, clock.now().toEpochMilliseconds(), avatars, media, withPhotos, stewards)
        val onPaths = servedPathsOf(rows.map { it[Segments.uri] })
        // Public and the same for every viewer (segments/official-trail-status).
        val official =
            officialStatusesOf(rows.map { it[Segments.uri] }, clock.now()) { dids -> stewards?.run { verifiedOrgViews(dids) }.orEmpty() }
        val stewardships = stewards?.run { stewardshipsOf(rows.map { it[Segments.uri] }) }.orEmpty()
        val landManagers = stewards?.run { stewardshipsOf(rows.map { it[Segments.uri] }, GrantRole.LAND_MANAGER) }.orEmpty()
        val raceOrganizers = stewards?.run { raceOrganizersOf(rows.map { it[Segments.uri] }, viewer) }.orEmpty()
        val workdays = stewards?.run { workdaysOf(rows.map { it[Segments.uri] }, viewer) }.orEmpty()
        return rows.map {
            val author = it[Segments.authorDid]
            // Effort elevation only as the segment's aggregate, never an effort's own (segments/segment-elevation).
            val elevation = servedElevation(it, activeAthletes)
            val record = AtJson.decodeFromString(SegmentRecord.serializer(), it[Segments.record])
            val effective =
                effectiveTrail(
                    if (byImporter(author)) TrailAttributesSanitizer.clean(record.trail) else null,
                    communityOf(it.getOrNull(Segments.trailCommunity)),
                )
            SegmentView(
                uri = AtUri(it[Segments.uri]),
                cid = Cid(it[Segments.cid]),
                creator = creators[author] ?: unknownProfile(author),
                record = record,
                distanceMeters = it[Segments.distanceM],
                track = trackViewOf(it[Segments.kind], it[Segments.trackType], it[Segments.distanceM]),
                status = it[Segments.status],
                duplicateOf = it[Segments.duplicateOf]?.let(::AtUri),
                group = AtUri(it[Segments.groupUri] ?: it[Segments.uri]),
                paths = onPaths[it[Segments.uri]].orEmpty().sorted().map(::AtUri),
                name = it[Segments.currentName],
                elevationGain = elevation?.gain,
                elevationLoss = elevation?.loss,
                elevationSource = elevation?.source,
                // Only the importer's data-driven one-way rule and terrain climb are honoured, never an athlete's own
                // (segments/segment-direction).
                oneWay = true.takeIf { record.oneWay == true && byImporter(author) },
                climb = SegmentClimbs.of(record.climb)?.takeIf { byImporter(author) },
                // The importer's attributes, never an athlete's own (segments/trail-attributes), with riders' adopted values over them
                // on any segment (segments/trail-detail-suggestions).
                trail = effective.trail,
                trailDetails = effective.details,
                conditions = conditions[it[Segments.uri]],
                officialStatus = official[it[Segments.uri]],
                stewardship = stewardships[it[Segments.uri]],
                landManager = landManagers[it[Segments.uri]],
                raceOrganizer = raceOrganizers[it[Segments.uri]],
                nextWorkday = workdays[it[Segments.uri]],
            )
        }
    }

    /** Whether the precision-6 [line] has a point (every [SegmentGeometry.REFERENCE_SPACING_M]) in the box, in 1e-7 degrees. */
    private fun crosses(line: String, minLat: Int, minLng: Int, maxLat: Int, maxLng: Int): Boolean =
        SegmentGeometry.resample(SegmentGeometry.decodePolyline(line).orEmpty()).any {
            it.lat * E7_PER_DEGREE in minLat.toDouble()..maxLat.toDouble() && it.lng * E7_PER_DEGREE in minLng.toDouble()..maxLng.toDouble()
        }

    companion object {
        /** `getSegmentLeaderboard#raceEfforts`' values. */
        private const val RACE_EFFORTS_SHOWN = "shown"
        private const val RACE_EFFORTS_HIDDEN = "hidden"

        /** A listed segment's conditions when only its official closure lists it: no riders. */
        private val NO_CONDITIONS = TrailConditions(riders = 0, tags = emptyList(), photoCount = 0)

        /** The most segment group members `getSegment` lists, as its lexicon caps them. */
        private const val MAX_ROUTE_MEMBERS = 100

        /** The batches of candidates one search reads at most: 300 rows at the default batch size. */
        private const val SEARCH_BATCHES = 3

        /** How well a name matches a name search: the whole name, its start, a word's start, anywhere. Lower is better. */

        /** How recent an effort makes the viewer a recent rider, for the quick check (segments/trail-detail-suggestions). */
        private const val RECENT_EFFORT_DAYS = 14L

        /** The ranks an activity's efforts show (segments/segment-efforts). */
        private const val TOP_RANKS = 10

        private const val MS_PER_TENTH = 100L
        private const val MS_PER_SECOND = 1000L

        /** An athlete's best time on a board. */
        private val BEST = SegmentEfforts.elapsedS.min()

        /** An athlete's best lap on a track (segments/lap-tracks). */
        private val BEST_LAP = SegmentEfforts.bestLapMs.min()

        /** An athlete's best time on a board, over its board efforts. */
        private val BOARD_BEST = SegmentBoardEfforts.rankMs.min()

        /** [BOARD_BEST], named so a query over a board's bests can read it. */
        private val BEST_TIME = BOARD_BEST.alias("best")

        /** An athlete's competition rank on a board: 1 for the fastest, equal times sharing a rank and the next one skipping. */
        private val PLACE = rank().over().orderBy(BOARD_BEST, SortOrder.ASC).alias("place")

        /** [PLACE] on each of several boards read at once: partitioned by segment and board type (see [topRanks]). */
        private val BOARD_PLACE =
            rank()
                .over()
                .partitionBy(SegmentBoardEfforts.segmentUri, SegmentBoardEfforts.board)
                .orderBy(BOARD_BEST, SortOrder.ASC)
                .alias("place")

        /** How many of an athlete's efforts a Mayors board counts. */
        private val EFFORTS = SegmentBoardEfforts.id.count()

        /** The local date an athlete's Mayors count was reached: their latest counted effort's. */
        private val REACHED = SegmentBoardEfforts.startedOn.max()

        /** When an athlete's Mayors count was reached: the start of their latest counted effort. Orders the board; never served. */
        private val REACHED_AT = SegmentBoardEfforts.startedAt.max()

        /** When an athlete's first counted effort started: the Mayors board's last tie-break before the athlete. Never served. */
        private val FIRST_AT = SegmentBoardEfforts.startedAt.min()

        /** One athlete's place on a board: their [best] time and its [rank]. */
        private data class Place(val athlete: String, val best: Long, val rank: Int)

        /** An effort's ID, rebuilt from its view as the matcher writes it, for the keyset cursor. */
        private fun effortId(effort: EffortView) = "${effort.activity.value} ${effort.segment.uri.value} ${effort.startOffset}"
    }
}

/**
 * The window of a leaderboard, Mayors board or Regulars board for [period] (a known [BoardPeriod] value) on [today]: its first local date
 * and the first one after it, as `YYYY-MM-DD`, each null when unbounded. "This" windows have no end, so an effort dated ahead of the UTC
 * date still counts, and weeks start on Monday.
 */
internal fun boardWindow(period: String, today: LocalDate): DateWindow {
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val window: Pair<LocalDate?, LocalDate?> =
        when (period) {
            BoardPeriod.ALL_TIME -> null to null
            BoardPeriod.TODAY -> today to null
            BoardPeriod.THIS_YEAR -> today.withDayOfYear(1) to null
            BoardPeriod.LAST_YEAR -> today.withDayOfYear(1).minusYears(1) to today.withDayOfYear(1)
            BoardPeriod.THIS_MONTH -> today.withDayOfMonth(1) to null
            BoardPeriod.LAST_MONTH -> today.withDayOfMonth(1).minusMonths(1) to today.withDayOfMonth(1)
            BoardPeriod.THIS_WEEK -> monday to null
            BoardPeriod.LAST_WEEK -> monday.minusWeeks(1) to monday
            else -> today.minusDays(LAST_DAYS - 1) to null
        }
    return DateWindow(window.first?.toString(), window.second?.toString())
}

/** A board's window: its first local date [since] and the first one after it, [until], as `YYYY-MM-DD`, each null when unbounded. */
internal data class DateWindow(val since: String?, val until: String?)

/** The days [BoardPeriod.LAST_90_DAYS] covers, today included. */
private const val LAST_DAYS = 90L

/** A search box, 1e-7 degrees. */
internal data class SearchBox(val minLat: Int, val minLng: Int, val maxLat: Int, val maxLng: Int)

private const val BOX_SIDES = 4

/** A name search's box, checked like an area search's: all four sides or none, else `InvalidRequest`. */
internal fun nameSearchBox(minLat: Int?, minLng: Int?, maxLat: Int?, maxLng: Int?): SearchBox? {
    val given = listOfNotNull(minLat, minLng, maxLat, maxLng)
    if (given.isEmpty()) return null
    if (given.size != BOX_SIDES) invalidRequest("Give all four sides of the box, or none")
    val box = SearchBox(given[0], given[1], given[2], given[3])
    requireSearchBox(box.minLat, box.minLng, box.maxLat, box.maxLng)
    return box
}

/** The centre a name search orders by, 1e-7 degrees. */
internal data class NameSearchCentre(val lat: Int, val lng: Int)

/** A name search's centre, both coordinates or none, on the globe, else `InvalidRequest`. */
internal fun nameSearchCentre(lat: Int?, lng: Int?): NameSearchCentre? {
    if (lat == null && lng == null) return null
    if (lat == null || lng == null) invalidRequest("Give both nearLat and nearLng, or neither")
    if (!validPositionE7(lat, lng)) invalidRequest("The centre is outside the globe")
    return NameSearchCentre(lat, lng)
}

/**
 * How far a bounding box ([minLat]..[maxLat], [minLng]..[maxLng] columns) lies from a point ([lat], [lng], 1e-7 degrees), for ordering
 * only: the gap to the box along each axis (zero inside it), longitude scaled by the cosine at [lat] in thousandths. A point is a box whose
 * sides are one column. Plain `GREATEST` and `BIGINT` arithmetic, so H2 runs it too.
 */
@Suppress("LongParameterList") // A point and a box's four sides.
internal class BoxDistance(
    private val lat: Int,
    private val lng: Int,
    private val minLat: Expression<Int>,
    private val maxLat: Expression<Int>,
    private val minLng: Expression<Int>,
    private val maxLng: Expression<Int>,
) : ExpressionWithColumnType<Long>() {
    override val columnType = LongColumnType()

    private val lngScale = (cos(Math.toRadians(lat.e7ToDegrees())) * PER_MILLE).roundToLong()

    override fun toQueryBuilder(queryBuilder: QueryBuilder) {
        queryBuilder {
            gap(minLat, maxLat, lat)
            append(" * $PER_MILLE + ")
            gap(minLng, maxLng, lng)
            append(" * $lngScale")
        }
    }

    private fun QueryBuilder.gap(min: Expression<Int>, max: Expression<Int>, at: Int) {
        append("GREATEST(CAST(")
        append(min)
        append(" AS BIGINT) - $at, $at - CAST(")
        append(max)
        append(" AS BIGINT), 0)")
    }

    private companion object {
        const val PER_MILLE = 1000
    }
}

/**
 * This query ordered as a capped name search reads its matches, as [NAME_HIT_ORDER] ranks them: best match, then nearest [near] by the box,
 * then name, then [uri] so equal ones come in the same order every time.
 */
@Suppress("LongParameterList") // The name, the centre, and the box's four columns.
private fun Query.orderByBestMatches(
    name: Column<String>,
    q: String,
    match: NameMatch,
    near: NameSearchCentre?,
    minLat: Column<Int>,
    maxLat: Column<Int>,
    minLng: Column<Int>,
    maxLng: Column<Int>,
    uri: Column<String>,
): Query {
    val lower = name.lowerCase()
    return listOfNotNull(
            nameRank(lower, q, match),
            near?.let { (lat, lng) -> BoxDistance(lat, lng, minLat, maxLat, minLng, maxLng) },
            lower,
            uri,
        )
        .fold(this) { query, expression -> query.orderBy(expression, SortOrder.ASC) }
}

/** The most matching segments, and paths, one path name search reads. */
private const val MAX_NAME_MATCHES = 5_000

/** One batch of a name search's rows read: the [hits] they make and how many [rows] were read. */
internal data class NameBatch(val hits: List<NameHit>, val rows: Int)

/** The batch [bestHits] reads first; each later one is twice the last. */
internal const val FIRST_NAME_BATCH = 100

/**
 * Hits read best first by [read] (`size` rows from `skip`, given back with how many rows it read), a batch at a time, until they hold
 * [need] distinct results or the rows run out, at most [MAX_NAME_MATCHES] rows. Rows come in the order [NAME_HIT_ORDER] ranks results by,
 * so a result left unread ranks no better than [need] of those read, and an early page never reads every match.
 */
internal fun bestHits(need: Int, read: (size: Int, skip: Long) -> NameBatch): List<NameHit> {
    val hits = mutableListOf<NameHit>()
    val results = mutableSetOf<Pair<Boolean, String>>()
    var skip = 0L
    var batch = maxOf(need * 2, FIRST_NAME_BATCH)
    while (skip < MAX_NAME_MATCHES) {
        val size = minOf(batch.toLong(), MAX_NAME_MATCHES - skip).toInt()
        val (found, rows) = read(size, skip)
        skip += rows
        hits += found
        found.mapTo(results) { it.path to it.key }
        if (rows < size || results.size >= need) break
        batch *= 2
    }
    return hits
}

/** A path name search's match: a path or a segment group by [key], its name's [rank], its box's distance [away] and its [name]. */
internal data class NameHit(val key: String, val path: Boolean, val rank: Int, val away: Long, val name: String)

private val NAME_HIT_ORDER: Comparator<NameHit> = compareBy<NameHit>({ it.rank }, { it.away }, { it.name })

/** How well [name] (lower-cased) matches [q], as a name search ranks it ([NAME_WHOLE] best). */
internal fun rankOf(name: String, q: String): Int =
    when {
        name == q -> NAME_WHOLE
        name.startsWith(q) -> NAME_PREFIX
        name.contains(" $q") -> NAME_WORD
        else -> NAME_ANYWHERE
    }

/** [BoxDistance] in Kotlin: how far a box (1e-7 degrees) lies from [centre], for ordering only. */
@Suppress("MagicNumber") // Thousandths, as BoxDistance scales longitude.
internal fun boxDistance(centre: NameSearchCentre, minLat: Int, maxLat: Int, minLng: Int, maxLng: Int): Long {
    fun gap(min: Int, max: Int, at: Int) = maxOf(min.toLong() - at, at - max.toLong(), 0L)
    val lngScale = (cos(Math.toRadians(centre.lat.e7ToDegrees())) * 1000).roundToLong()
    return gap(minLat, maxLat, centre.lat) * 1000 + gap(minLng, maxLng, centre.lng) * lngScale
}

/** Whether a segment is indexed at [uri], whatever its status or labels. */
private fun JdbcTransaction.segmentIndexed(uri: String): Boolean = Segments.select(Segments.uri).where { Segments.uri eq uri }.any()

/** Whether [viewer] has an effort on [segment] dated [since] or later, of any visibility: told only to them. */
private fun JdbcTransaction.hasEffortSince(segment: String, viewer: Did, since: String): Boolean =
    SegmentEfforts.select(SegmentEfforts.id)
        .where { effortsOnSince(segment, since) and (SegmentEfforts.authorDid eq viewer.value) }
        .limit(1)
        .any()

/**
 * The brief view of a [Segments] row: its current name, its kind only when it isn't a run, and a track's view when the row holds its type
 * (segments/lap-tracks).
 */
internal fun ResultRow.segmentViewBasic(): SegmentViewBasic =
    SegmentViewBasic(
        AtUri(this[Segments.uri]),
        name = this[Segments.currentName],
        sport = this[Segments.sport],
        distanceMeters = this[Segments.distanceM],
        status = this[Segments.status],
        kind = this[Segments.kind].takeIf { it != SegmentKind.RUN },
        track = trackViewOf(this[Segments.kind], getOrNull(Segments.trackType), this[Segments.distanceM]),
    )

/** A segment's track view: its type and whether it's ranked now ([Tracks]), on a track of a known type only. */
internal fun trackViewOf(kind: String, type: String?, distanceM: Long): TrackView? =
    type?.takeIf { kind == SegmentKind.TRACK }?.let { TrackView(type = it, ranked = Tracks.isRanked(it, distanceM)) }

/** Whether a steward or land manager says anything on a trail now: a status, a notice or tags (segments/trail-updates). */
private fun saysSomething(said: TrailStewardship?): Boolean =
    said != null && (said.status != null || said.notice != null || said.tags.isNotEmpty())

/** Segments on a path that [viewer] may find: those a search by name lists to them, whatever their sport and wherever they are. */
internal fun onPathListed(viewer: Did?): Op<Boolean> = SegmentPlace.shownInSearch(viewer) and (Segments.kind neq SegmentKind.LIFT)
