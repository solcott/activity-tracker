package io.github.solcott.activitytracker.data.segments

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.xrpc.nullWhenNotFound
import io.github.solcott.activitytracker.data.AREA_CAP
import io.github.solcott.activitytracker.data.AREA_MAX_REQUESTS
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.data.readArea
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.CheckSegment
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.GetActivitySegments
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetPaths
import io.github.solcott.activitytracker.lexicon.app.GetSegment
import io.github.solcott.activitytracker.lexicon.app.GetSegmentEfforts
import io.github.solcott.activitytracker.lexicon.app.GetSegmentLeaderboard
import io.github.solcott.activitytracker.lexicon.app.GetSegmentMayors
import io.github.solcott.activitytracker.lexicon.app.LeaderboardEntry
import io.github.solcott.activitytracker.lexicon.app.MayorEntry
import io.github.solcott.activitytracker.lexicon.app.Paging
import io.github.solcott.activitytracker.lexicon.app.PathView
import io.github.solcott.activitytracker.lexicon.app.SearchPathNames
import io.github.solcott.activitytracker.lexicon.app.SearchSegmentNames
import io.github.solcott.activitytracker.lexicon.app.SearchSegments
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.groupKey
import io.github.solcott.activitytracker.lexicon.formy.isSharedActivity
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import io.github.solcott.uistate.pageOf
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** Segments and the efforts on them, read from the AppView (segments/segment-records, segments/segment-efforts). */
@SingleIn(SessionScope::class)
@Inject
@Suppress("TooManyFunctions") // Each segment query the AppView serves, and its outcome or page form.
class SegmentRepository(private val clients: SessionClients) {
    /** The activities the signed-in athlete published a segment from this session ([SegmentPublisher]), so their pages can say so. */
    val createdFrom: StateFlow<Set<AtUri>>
        field = MutableStateFlow(emptySet())

    /** Notes that a segment was published from [activity]. */
    fun markCreated(activity: AtUri) = createdFrom.update { it + activity }

    /** Forgets [activity]'s note, once its page has said so. */
    fun dismissCreated(activity: AtUri) = createdFrom.update { it - activity }

    /** The segment at [uri], with the signed-in athlete's best effort on it. */
    suspend fun segment(uri: AtUri): SegmentView = segmentDetail(uri).segment

    /**
     * The segment at [uri] as [segment] reads it, with its terrain profile when its elevation comes from terrain
     * (segments/segment-elevation).
     */
    suspend fun segmentDetail(uri: AtUri): GetSegment.Output = clients.appView.query(GetSegment.method, GetSegment.Params(uri))

    /**
     * The segment at [uri], or null when the AppView no longer serves it (`NotFound`: deleted, never indexed or taken down), as a starred
     * segment's lookup reads it.
     */
    suspend fun segmentLookup(uri: AtUri): Outcome<SegmentView?> = outcomeOf { nullWhenNotFound { segment(uri) } }

    /** [segment] as a stream: loading, then the segment or why it couldn't be read. Each collection reads it again. */
    fun segmentOutcome(uri: AtUri): Flow<Outcome<SegmentView>> = outcomeFlow { segment(uri) }

    /** [segmentDetail] as a stream like [segmentOutcome]: the segment and its profile from one read. */
    fun segmentDetailOutcome(uri: AtUri): Flow<Outcome<GetSegment.Output>> = outcomeFlow { segmentDetail(uri) }

    /** The first page of the signed-in athlete's own efforts on [segment], fastest first, as a stream like [segmentOutcome]. */
    fun ownEffortsOutcome(segment: AtUri): Flow<Outcome<List<EffortView>>> = outcomeFlow { efforts(segment).efforts }

    /** The efforts on [activity] the signed-in athlete may see, in the order they began. */
    suspend fun activitySegments(activity: AtUri): List<EffortView> =
        // Another app's shared activity has no segments here.
        if (activity.isSharedActivity) emptyList()
        else clients.appView.query(GetActivitySegments.method, GetActivitySegments.Params(activity)).efforts

    /** One page of [actor]'s efforts on [segment], fastest first; the signed-in athlete's own when [actor] is null. */
    suspend fun efforts(segment: AtUri, actor: String? = null, cursor: String? = null): GetSegmentEfforts.Output =
        clients.appView.query(
            GetSegmentEfforts.method,
            GetSegmentEfforts.Params(segment, actor = actor ?: clients.did.value, cursor = cursor),
        )

    /**
     * The live segments of [sport] that [line] (precision 6) would duplicate, earliest first, and how many more segments the signed-in
     * athlete may create today; asked before publishing one ([SegmentPublisher]).
     */
    suspend fun check(sport: String, line: String): CheckSegment.Output =
        clients.appView.procedure(CheckSegment.method, CheckSegment.Input(sport, line = line))

    /**
     * One page of [segment]'s leaderboard (segments/segment-leaderboards), fastest first, with the signed-in athlete's own entry and the
     * board types as its [BoardMeta]. [board] is a `SegmentBoard` value, null for the AppView's default (the busiest type), and [brackets]
     * limits it to athletes in each bracket given (segments/leaderboard-brackets). [limit] null is the AppView's default page.
     * [raceEffortsHidden] ranks each athlete by their fastest effort that isn't a race effort (segments/segment-leaderboards); the meta
     * says whether the segment has been raced, so the chip is offered.
     */
    @Suppress("LongParameterList") // The board's filters.
    suspend fun leaderboardPage(
        segment: AtUri,
        period: String,
        scope: String,
        board: String?,
        cursor: String? = null,
        brackets: LeaderboardBrackets = LeaderboardBrackets(),
        limit: Int? = null,
        raceEffortsHidden: Boolean = false,
    ): Outcome<Page<LeaderboardEntry, BoardMeta<LeaderboardEntry>>> = outcomeOf {
        val output =
            clients.appView.query(
                GetSegmentLeaderboard.method,
                GetSegmentLeaderboard.Params(
                    segment,
                    period = period,
                    scope = scope,
                    board = board,
                    ageGroup = brackets.ageGroup,
                    weightClass = brackets.weightClass,
                    gender = brackets.gender,
                    raceEfforts = RACE_EFFORTS_HIDDEN.takeIf { raceEffortsHidden },
                    limit = limit,
                    cursor = cursor,
                ),
            )
        Page(output.entries, BoardMeta(output.viewer, output.board, output.boards, raced = output.raced == true), output.cursor)
    }

    /**
     * One page of [segment]'s Mayors board (segments/segment-mayors), most efforts first, with the signed-in athlete's own entry and the
     * board types as its [BoardMeta]. [period] is a `MayorPeriod` value; the other filters are as for [leaderboardPage], and [limit] null
     * is the AppView's default page.
     */
    @Suppress("LongParameterList") // The board's filters.
    suspend fun mayorsPage(
        segment: AtUri,
        period: String,
        scope: String,
        board: String?,
        cursor: String? = null,
        brackets: LeaderboardBrackets = LeaderboardBrackets(),
        limit: Int? = null,
    ): Outcome<Page<MayorEntry, BoardMeta<MayorEntry>>> = outcomeOf {
        val output =
            clients.appView.query(
                GetSegmentMayors.method,
                GetSegmentMayors.Params(
                    segment,
                    period = period,
                    scope = scope,
                    board = board,
                    ageGroup = brackets.ageGroup,
                    weightClass = brackets.weightClass,
                    gender = brackets.gender,
                    limit = limit,
                    cursor = cursor,
                ),
            )
        Page(output.entries, BoardMeta(output.viewer, output.board, output.boards), output.cursor)
    }

    /** One page of segments whose line passes through [params]' box. */
    suspend fun search(params: SearchSegments.Params): SearchSegments.Output = clients.appView.query(SearchSegments.method, params)

    /**
     * Every segment whose line passes through [box]' box (its limit and cursor are ignored), following the cursors until there are none, or
     * until [cap] segments or [maxRequests] requests, which marks the result [AreaSegments.capped] (segments/segment-browse). The cap keeps
     * whole segment groups (segments/segment-groups), each page bringing every member of its segment groups, so a trail is never listed in
     * part. The paths they lie on come too, unless [withPaths] is false.
     */
    suspend fun areaSegments(
        box: SearchSegments.Params,
        cap: Int = AREA_CAP,
        maxRequests: Int = AREA_MAX_REQUESTS,
        withPaths: Boolean = true,
    ): Outcome<AreaSegments> = outcomeOf {
        val read =
            readArea(cap, maxRequests, keyOf = SegmentView::uri) { cursor ->
                val page = search(box.copy(limit = Paging.MAX_LIMIT, cursor = cursor))
                pageOf(page.segments, page.cursor)
            }
        val segments = wholeGroups(read.items, cap)
        val paths = if (withPaths) pathViews(segments.flatMap { it.paths }.distinct()) else emptyList()
        AreaSegments(segments, read.capped, paths = paths)
    }

    /**
     * The views of [uris] (segments/segment-paths), [GetPaths] 25 at a time, the requests at once. Never kept for the session: a view's
     * sports and group count are what the segments on it the viewer may find cover, which change as segments are published, become active
     * or are taken down.
     */
    suspend fun pathViews(uris: List<AtUri>): List<PathView> = coroutineScope {
        uris
            .chunked(GetPaths.MAX_URIS)
            .map { chunk -> async { clients.appView.query(GetPaths.method, GetPaths.Params(chunk)).paths } }
            .awaitAll()
            .flatten()
    }

    /** A trail or road and every segment on it the viewer may find (segments/path-page). */
    fun pathOutcome(uri: AtUri): Flow<Outcome<GetPath.Output>> = outcomeFlow { clients.appView.query(GetPath.method, GetPath.Params(uri)) }

    /** One page of trails and roads, and segment groups on none, found by [params]' query (segments/segment-paths). */
    suspend fun pathNamesPage(params: SearchPathNames.Params): Outcome<Page<SearchPathNames.Result, Unit>> = outcomeOf {
        val output = clients.appView.query(SearchPathNames.method, params)
        Page(output.results, Unit, output.cursor)
    }

    /** One page of segments whose current name contains [params]' query, best match first (segments/segment-records). */
    suspend fun namesPage(params: SearchSegmentNames.Params): Outcome<Page<SegmentView, Unit>> = outcomeOf {
        val output = clients.appView.query(SearchSegmentNames.method, params)
        Page(output.segments, Unit, output.cursor)
    }
}

/**
 * The segments crossing an area, whether there were more than [SegmentRepository.areaSegments] read, and the views of the [paths] they lie
 * on (segments/segment-paths).
 */
data class AreaSegments(val segments: List<SegmentView>, val capped: Boolean, val paths: List<PathView> = emptyList())

/** The first segment groups of [segments], in order of their first member, while they fit in [cap] (always the first one). */
fun wholeGroups(segments: Collection<SegmentView>, cap: Int): List<SegmentView> {
    if (segments.size <= cap) return segments.toList()
    val groups = segments.groupBy { it.groupKey }.values
    val kept = mutableListOf<SegmentView>()
    for (group in groups) {
        if (kept.isNotEmpty() && kept.size + group.size > cap) break
        kept += group
    }
    return kept
}

/** `feed.getSegmentLeaderboard#raceEfforts`'s value hiding race efforts; leaving it out shows them. */
private const val RACE_EFFORTS_HIDDEN = "hidden"
