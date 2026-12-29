@file:Suppress("TooManyFunctions") // The route queries, and the tick reads activity views and route views share.

package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.RouteTicks
import io.github.solcott.activitytracker.appview.db.Routes
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.db.hidesFromLeaderboards
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.duplicatesResolving
import io.github.solcott.activitytracker.appview.index.movedSiteUri
import io.github.solcott.activitytracker.appview.index.routeDuplicatesOf
import io.github.solcott.activitytracker.appview.index.ticksCounted
import io.github.solcott.activitytracker.appview.segments.ACTIVITY_ORDER
import io.github.solcott.activitytracker.appview.segments.DatedActivity
import io.github.solcott.activitytracker.appview.segments.GradedSend
import io.github.solcott.activitytracker.appview.segments.requireImporter
import io.github.solcott.activitytracker.appview.todayUtc
import io.github.solcott.activitytracker.appview.utcDate
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AscentView
import io.github.solcott.activitytracker.lexicon.app.CheckRoute
import io.github.solcott.activitytracker.lexicon.app.CheckRoutes
import io.github.solcott.activitytracker.lexicon.app.ClimbResult
import io.github.solcott.activitytracker.lexicon.app.ConsensusGrade
import io.github.solcott.activitytracker.lexicon.app.GetCragRoutes
import io.github.solcott.activitytracker.lexicon.app.GetPyramid
import io.github.solcott.activitytracker.lexicon.app.GetRoute
import io.github.solcott.activitytracker.lexicon.app.GetRouteAscents
import io.github.solcott.activitytracker.lexicon.app.GradeScale
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.Paging
import io.github.solcott.activitytracker.lexicon.app.PublishedRoute
import io.github.solcott.activitytracker.lexicon.app.Pyramid
import io.github.solcott.activitytracker.lexicon.app.PyramidGrade
import io.github.solcott.activitytracker.lexicon.app.PyramidKind
import io.github.solcott.activitytracker.lexicon.app.PyramidPeriod
import io.github.solcott.activitytracker.lexicon.app.PyramidRoute
import io.github.solcott.activitytracker.lexicon.app.RouteConsensus
import io.github.solcott.activitytracker.lexicon.app.RouteRecord
import io.github.solcott.activitytracker.lexicon.app.RouteStyleCount
import io.github.solcott.activitytracker.lexicon.app.RouteView
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.RouteViewerState
import io.github.solcott.activitytracker.lexicon.app.SearchRoutes
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.Tick
import io.github.solcott.activitytracker.lexicon.app.TickResult
import io.github.solcott.activitytracker.lexicon.app.TickSummary
import io.github.solcott.activitytracker.lexicon.app.TickView
import io.github.solcott.activitytracker.lexicon.app.isBoulder
import io.github.solcott.activitytracker.lexicon.app.normalizedName
import io.github.solcott.activitytracker.lexicon.app.rank
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import java.time.LocalDate
import kotlin.time.Clock
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * Climbing routes (climbing/route-records) and what the AppView derives, per viewer, from the ticks they may see (climbing/route-ticks):
 * ascents, climbers, the consensus grade, the viewer's best result and an athlete's pyramid. Routes are public, but an account that isn't
 * served, a taken-down route or a crag that isn't served hides them, and a proposed route is shown only to its creator and its tickers.
 * Every tick read goes through [ticksVisibleTo]: the tick's own tier (the narrowest of its activity's and its Ticks category's) and its
 * activity's row, blocks, take-downs and served accounts included, a signed-out viewer getting Public ticks only. Nothing is stored.
 */
class RouteViews(
    private val db: Database,
    private val avatars: AvatarUrls,
    private val clock: Clock = Clock.System,
    /** The segment importer's account, the only caller of [checkImported] and whose allowance is always whole. */
    private val segmentImporter: Did? = null,
) {
    /** A route with its figures, consensus and the viewer's best. `NotFound` when it isn't served ([requireRoute]). */
    suspend fun route(viewer: Did?, params: GetRoute.Params): GetRoute.Output = db.tx {
        GetRoute.Output(viewsOf(listOf(requireRoute(viewer, params.uri.value)), viewer, consensus = true).single())
    }

    /**
     * A crag's active routes and the proposed ones listed to the viewer, by grade within the crag's system, then name; other systems and
     * ungraded routes after. Style counts and the total count every listed route, whatever the style asked for. Paged by offset.
     */
    suspend fun cragRoutes(viewer: Did?, params: GetCragRoutes.Params): GetCragRoutes.Output = db.tx {
        val crag = movedSiteUri(params.crag.value)
        val cragRow =
            Sites.selectAll().where { (Sites.uri eq crag) and (Sites.kind eq SiteKind.CRAG) and SitePlace.servedTo(viewer) }.firstOrNull()
                ?: throw notFound("Crag not found")
        val system = climbingOf(cragRow)?.gradeSystem
        val listed = routesWithCrags().selectAll().where { (Routes.cragUri eq crag) and routeListed(viewer) }.sortedWith(gradeOrder(system))
        val styles =
            listed
                .groupingBy { it[Routes.style] }
                .eachCount()
                .entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .take(MAX_LISTED_KINDS)
                .map { RouteStyleCount(it.key, count = it.value) }
        val chosen = params.style?.let { style -> listed.filter { it[Routes.style] == style } } ?: listed
        val limit = Paging.clamp(params.limit, GetCragRoutes.MAX_LIMIT, CRAG_ROUTES_DEFAULT_LIMIT)
        val page = offsetPageAt(chosen, offsetOf(params.cursor), limit)
        GetCragRoutes.Output(
            viewsOf(page.items, viewer, consensus = false),
            styleCounts = styles,
            total = listed.size,
            cursor = page.cursor,
        )
    }

    /** Listed routes whose names hold the query, ignoring case: those at the given crag first, then the rest, each by name. */
    suspend fun search(viewer: Did?, params: SearchRoutes.Params): SearchRoutes.Output {
        val q = params.q.trim().lowercase().take(SearchRoutes.MAX_Q_LENGTH)
        if (q.length < MIN_QUERY) invalidRequest("A route search needs at least $MIN_QUERY characters")
        val limit = Paging.clamp(params.limit, SearchRoutes.MAX_LIMIT)
        return db.tx {
            val matches = routeListed(viewer) and (Routes.name.lowerCase() like NameMatch(q).anywhere)
            val crag = params.crag?.let { movedSiteUri(it.value) }
            fun page(where: Op<Boolean>, n: Int) =
                if (n <= 0) emptyList()
                else
                    routesWithCrags()
                        .selectAll()
                        .where { matches and where }
                        .orderBy(Routes.name.lowerCase() to SortOrder.ASC, Routes.uri to SortOrder.ASC)
                        .limit(n)
                        .toList()
            val first = crag?.let { page(Routes.cragUri eq it, limit) }.orEmpty()
            val rest = page(crag?.let { Routes.cragUri neq it } ?: Op.TRUE, limit - first.size)
            SearchRoutes.Output(viewsOf(first + rest, viewer, consensus = false))
        }
    }

    /**
     * [caller]'s check of a name before publishing it as a route at a crag: the live routes there it would duplicate, earliest first, and
     * how many more new routes they may create today. `InvalidRequest` for a crag that isn't an indexed crag or an empty name.
     */
    suspend fun check(caller: Did, input: CheckRoute.Input): CheckRoute.Output = db.tx {
        val crag = movedSiteUri(input.crag.value)
        val served = Sites.select(Sites.uri).where { (Sites.uri eq crag) and (Sites.kind eq SiteKind.CRAG) and SitePlace.servedTo(caller) }
        if (served.empty()) invalidRequest("Not an indexed crag")
        val name = input.name.take(CheckRoute.MAX_NAME_LENGTH).trim()
        if (name.isEmpty()) invalidRequest("An empty route name")
        val uris = routeDuplicatesOf(crag, RouteRecord.normalizedName(name))
        val rows =
            if (uris.isEmpty()) emptyMap()
            else routesWithCrags().selectAll().where { (Routes.uri inList uris) and routeServed(caller) }.associateBy { it[Routes.uri] }
        CheckRoute.Output(
            viewsOf(uris.mapNotNull { rows[it] }, caller, consensus = false),
            remaining = remainingCreations(RoutePlace, caller, segmentImporter, clock.now().toEpochMilliseconds()),
        )
    }

    /**
     * A route's ticks the viewer may see under the ascents rules ([ascentsVisibleTo]), with its duplicates': newest activity day first,
     * sends before other results on a day. Paged by offset. `NotFound` when the route isn't served ([requireRoute]).
     */
    suspend fun ascents(viewer: Did?, params: GetRouteAscents.Params): GetRouteAscents.Output = db.tx {
        val route = requireRoute(viewer, params.route.value)[Routes.uri]
        val uris = duplicatesResolving(listOf(route)).keys
        val rows =
            tickRows(viewer, (RouteTicks.routeUri inList uris) and ascentsVisibleTo(viewer))
                .sortedWith(
                    compareByDescending<TickRow> { it.day }
                        .thenByDescending { it.send }
                        .thenByDescending { it.startedAt }
                        .thenByDescending { it.activity }
                        .thenBy { it.index },
                )
        val limit = Paging.clamp(params.limit, GetRouteAscents.MAX_LIMIT, Paging.DEFAULT_LIMIT)
        val paged = offsetPageAt(rows, offsetOf(params.cursor), limit)
        val page = paged.items
        val athletes = basicProfiles(page.map { it.author }, avatars)
        val goes = goesOf(page.filter { it.send }, page.associate { it.route to route }, viewer)
        GetRouteAscents.Output(
            page.map {
                AscentView(
                    athletes[it.author] ?: unknownProfile(it.author),
                    activity = AtUri(it.activity),
                    startedOn = it.dayText(),
                    tick = it.tick(),
                    send = it.send,
                    go = goes[it],
                )
            },
            cursor = paged.cursor,
        )
    }

    /**
     * An athlete's pyramids: the routes of their sends the viewer may see in the period, each once at its first send there, by grade system
     * and grade, hardest first; routes whose grade has no index are left out. `NotFound` for an athlete the viewer may not know of.
     */
    suspend fun pyramid(viewer: Did?, params: GetPyramid.Params): GetPyramid.Output {
        // An open value: one this AppView doesn't know is the default, the last 12 months.
        val since = if (params.period == PyramidPeriod.ALL) null else clock.todayUtc().toEpochDay() - DAYS_IN_YEAR
        return db.tx {
            val athlete = resolveShownActor(viewer, params.actor) ?: throw notFound("Actor not found")
            val sends =
                tickRows(
                        viewer,
                        (RouteTicks.authorDid eq athlete) and (RouteTicks.isSend eq true) and ticksVisibleTo(viewer),
                    )
                    // By the day each send counts on: its activity's local day, else its UTC day.
                    .filter { since == null || it.day >= since }
            val routes = resolvedRoutes(sends.map { it.route }, viewer).filterValues { it.indexedGrade() != null }
            val rowsByUri = routes.values.associateBy { it[Routes.uri] }
            val firsts =
                sends
                    .filter { it.route in routes }
                    .groupBy { routes.getValue(it.route)[Routes.uri] }
                    .mapValues { (_, its) -> its.minWith(compareBy<TickRow> { it.day }.thenBy { it.startedAt }.thenBy { it.index }) }
            val pyramids =
                firsts.entries
                    .groupBy { checkNotNull(rowsByUri.getValue(it.key)[Routes.gradeSystem]) }
                    .map { (system, entries) -> pyramidOf(system, entries.map { rowsByUri.getValue(it.key) to it.value }) }
                    .sortedWith(compareByDescending<Pyramid> { it.sends }.thenBy { it.gradeSystem })
                    .take(MAX_LISTED_KINDS)
            GetPyramid.Output(pyramids)
        }
    }

    /**
     * The segment importer's check of which of its route rkeys are indexed (climbing/route-records), in the order given, with each one's
     * CID and its crag's. Writes nothing. `NotImporter` for anyone else.
     */
    suspend fun checkImported(caller: Did, input: CheckRoutes.Input): CheckRoutes.Output {
        segmentImporter.requireImporter(caller, "check routes")
        if (input.ids.size > CheckRoutes.MAX_IDS) invalidRequest("At most ${CheckRoutes.MAX_IDS} ids per call, not ${input.ids.size}")
        if (input.ids.any { !SegmentCandidates.ID_PATTERN.matches(it) }) invalidRequest("An id must be 1 to 64 of a-z, 0-9 and -")
        val uris = input.ids.associateBy { AtUri.of(caller, Nsid.FEED_ROUTE, it).value }
        return db.tx {
            val rows =
                uris.keys
                    .inChunks { chunk -> Routes.select(Routes.uri, Routes.cid, Routes.cragCid).where { Routes.uri inList chunk }.toList() }
                    .associateBy { it[Routes.uri] }
            CheckRoutes.Output(
                uris.mapNotNull { (uri, id) ->
                    rows[uri]?.let { PublishedRoute(id, cid = Cid(it[Routes.cid]), cragCid = Cid(it[Routes.cragCid])) }
                },
            )
        }
    }

    /**
     * The route at [uri] as [viewer] may open it: served with its crag ([routeServed]) and open to them ([openTo]). `NotFound` otherwise.
     */
    private fun JdbcTransaction.requireRoute(viewer: Did?, uri: String): ResultRow {
        val row = routesWithCrags().selectAll().where { (Routes.uri eq uri) and routeServed(viewer) }.firstOrNull()
        return row?.takeIf { it[Routes.uri] in openTo(listOf(it), viewer) } ?: throw RoutePlace.notFound()
    }

    /** Views of route [rows] (each joined to its crag) for [viewer]: figures and best from one read each, the consensus when asked. */
    private fun JdbcTransaction.viewsOf(rows: List<ResultRow>, viewer: Did?, consensus: Boolean): List<RouteView> {
        if (rows.isEmpty()) return emptyList()
        val uris = rows.map { it[Routes.uri] }
        val creators = basicProfiles(rows.map { it[Routes.authorDid] }, avatars)
        val figures = figuresOf(uris, viewer)
        val best = viewer?.let { bestOf(uris, it) }.orEmpty()
        return rows.map { row ->
            val uri = row[Routes.uri]
            val author = row[Routes.authorDid]
            val counts = figures[uri]
            RouteView(
                uri = AtUri(uri),
                cid = Cid(row[Routes.cid]),
                creator = creators[author] ?: unknownProfile(author),
                record = AtJson.decodeFromString(RouteRecord.serializer(), row[Routes.record]),
                crag = row.siteViewBasic(climbingOf(row)),
                ascents = counts?.ascents ?: 0,
                climbers = counts?.climbers ?: 0,
                status = row[Routes.status],
                duplicateOf = row[Routes.duplicateOf]?.let(::AtUri),
                consensus = if (consensus) consensusOf(row, viewer) else null,
                viewer = viewer?.let { RouteViewerState(best = best[uri]) },
            )
        }
    }

    /**
     * Each of [routes]' Ascents and Climbers figures for [viewer]: the distinct activities with a send of it (or of a route duplicating it)
     * they may see under the ascents rules, and the distinct athletes among them; from one read.
     */
    private fun JdbcTransaction.figuresOf(routes: List<String>, viewer: Did?): Map<String, RouteFigures> {
        val countsFor = duplicatesResolving(routes)
        val sends =
            countsFor.keys.inChunks { chunk ->
                ticksWithActivities()
                    .select(RouteTicks.routeUri, RouteTicks.activityUri, RouteTicks.authorDid)
                    .where { (RouteTicks.routeUri inList chunk) and (RouteTicks.isSend eq true) and ascentsVisibleTo(viewer) }
                    .withDistinct()
                    .map { Triple(countsFor.getValue(it[RouteTicks.routeUri]), it[RouteTicks.activityUri], it[RouteTicks.authorDid]) }
            }
        return sends
            .groupBy { it.first }
            .mapValues { (_, its) ->
                RouteFigures(ascents = its.map { it.second }.distinct().size, climbers = its.map { it.third }.distinct().size)
            }
    }

    /** [viewer]'s best result on each of [routes] (with their duplicates): their best send, else their latest other result. */
    private fun JdbcTransaction.bestOf(routes: List<String>, viewer: Did): Map<String, String> {
        val countsFor = duplicatesResolving(routes)
        val own =
            countsFor.keys.inChunks { chunk ->
                tickRows(viewer, (RouteTicks.routeUri inList chunk) and (RouteTicks.authorDid eq viewer.value) and ticksCounted())
            }
        return own.groupBy { countsFor.getValue(it.route) }
            .mapValues { (_, ticks) ->
                val sends = ticks.filter { it.send }
                if (sends.isNotEmpty()) sends.maxBy { TickResult.rank(it.result) }.result
                else ticks.maxWith(compareBy<TickRow> { it.startedAt }.thenBy { it.index }).result
            }
    }

    /**
     * The route [row]'s consensus for [viewer]: per distinct climber, their latest tick they may see under the ascents rules (of it or a
     * route duplicating it), its felt grade else the route's grade, counted per grade; null under [MIN_CONSENSUS_CLIMBERS].
     */
    private fun JdbcTransaction.consensusOf(row: ResultRow, viewer: Did?): RouteConsensus? {
        val system = row[Routes.gradeSystem]
        val given = row[Routes.grade]
        val uris = duplicatesResolving(listOf(row[Routes.uri])).keys
        val said =
            tickRows(viewer, (RouteTicks.routeUri inList uris) and ascentsVisibleTo(viewer))
                .groupBy { it.author }
                .values
                .mapNotNull { ticks ->
                    val latest = ticks.maxWith(compareBy<TickRow> { it.day }.thenBy { it.startedAt }.thenBy { it.index })
                    (latest.felt ?: given)?.let { GradeScale.canonical(system, it) }
                }
        if (said.size < MIN_CONSENSUS_CLIMBERS) return null
        val grades =
            said
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedWith(
                    compareBy<Map.Entry<String, Int>> { GradeScale.index(system, it.key) == null }
                        .thenBy { GradeScale.index(system, it.key) ?: 0 }
                        .thenBy { it.key },
                )
                .take(RouteConsensus.MAX_GRADES)
                .map { ConsensusGrade(it.key, climbers = it.value) }
        return RouteConsensus(climbers = said.size, grades = grades, gradeSystem = system)
    }

    /** The pyramid of [system] from each distinct route's first send in the period. */
    private fun pyramidOf(system: String, firsts: List<Pair<ResultRow, TickRow>>): Pyramid {
        val byGrade =
            firsts
                .groupBy { (row, _) -> checkNotNull(row.indexedGrade()) }
                .entries
                .sortedByDescending { it.key }
                .take(Pyramid.MAX_GRADES)
                .map { (index, its) ->
                    PyramidGrade(
                        GradeScale.grades(system)[index],
                        index = index,
                        routes =
                            its.sortedWith(compareByDescending<Pair<ResultRow, TickRow>> { it.second.day }.thenBy { it.first[Routes.name] })
                                .take(PyramidGrade.MAX_ROUTES)
                                .map { (row, tick) ->
                                    PyramidRoute(
                                        row.routeViewBasic(),
                                        result = tick.result,
                                        startedOn = tick.dayText(),
                                        activity = AtUri(tick.activity),
                                    )
                                },
                    )
                }
        return Pyramid(
            kind = if (GradeSystem.isBoulder(system)) PyramidKind.BOULDERS else PyramidKind.ROUTES,
            gradeSystem = system,
            sends = firsts.size,
            grades = byGrade,
            hardest = byGrade.firstOrNull()?.grade,
        )
    }

    private data class RouteFigures(val ascents: Int, val climbers: Int)

    private companion object {
        const val MIN_QUERY = 2
        const val MIN_CONSENSUS_CLIMBERS = 3
        const val DAYS_IN_YEAR = 365L
        /** `getCragRoutes`' default page, as its lexicon states. */
        const val CRAG_ROUTES_DEFAULT_LIMIT = 50
        /** The most style counts `getCragRoutes` and pyramids `getPyramid` list, as their lexicons state. */
        const val MAX_LISTED_KINDS = 16
    }
}

/**
 * An activity's ticks as [viewer] may see them: each one's view (only those whose route is served), the summary, and for each that was its
 * athlete's new [hardest] send whether it is of a boulder problem.
 */
internal data class ActivityTicks(val views: List<TickView>, val summary: TickSummary, val hardest: List<Boolean> = emptyList())

/**
 * Each of [activities]' ticks [viewer] may see ([ticksVisibleTo]), from the narrowest record listing them that admits them: their views,
 * with the route resolved to the route it duplicates and whether each send is the athlete's first of that route among the sends [viewer]
 * may see, and the summary (count, sends, first sends, the hardest send's grade). [hardest] are the activities' new hardest sends
 * (feed/activity-highlights), marked on the ticks they are on.
 */
internal fun JdbcTransaction.ticksOf(
    activities: List<String>,
    viewer: Did?,
    hardest: List<HighlightRow> = emptyList(),
): Map<String, ActivityTicks> {
    val rows = activities.inChunks { chunk -> tickRows(viewer, (RouteTicks.activityUri inList chunk) and ticksVisibleTo(viewer)) }
    if (rows.isEmpty()) return emptyMap()
    val routes = resolvedRoutes(rows.map { it.route }, viewer)
    val first = firstSendsAmong(rows, routes, viewer)
    val records = hardest.map { Triple(it.activity, it.tick, it.subject) }.toSet()
    fun isRecord(tick: TickRow) = tick.send && Triple(tick.activity, tick.index, tick.route) in records
    val goes =
        goesOf(
            rows.filter { it.send && it.route in routes },
            rows.filter { it.route in routes }.associate { it.route to routes.getValue(it.route)[Routes.uri] },
            viewer,
        )
    return rows
        .groupBy { it.activity }
        .mapValues { (_, ticks) ->
            val ordered = ticks.sortedBy { it.index }
            val views = ordered.mapNotNull { tick ->
                routes[tick.route]?.let {
                    TickView(
                        tick.tick(),
                        route = it.routeViewBasic(),
                        firstSend = tick in first,
                        go = goes[tick],
                        hardestYet = true.takeIf { _ -> isRecord(tick) },
                    )
                }
            }
            val hardestSent =
                ordered
                    .filter { it.send }
                    .mapNotNull { routes[it.route] }
                    .filter { it.indexedGrade() != null }
                    .maxWithOrNull(
                        compareBy<ResultRow> { !GradeSystem.isBoulder(it[Routes.gradeSystem]) }.thenBy { it.indexedGrade() },
                    )
            ActivityTicks(
                views.take(MAX_TICK_VIEWS),
                TickSummary(
                    count = ordered.size,
                    sends = ordered.count { it.send },
                    firstSends = ordered.count { it in first },
                    hardestGrade = hardestSent?.get(Routes.grade),
                    hardestSystem = hardestSent?.get(Routes.gradeSystem),
                    climbs = climbsOf(ordered, routes),
                ),
                hardest = ordered.filter(::isRecord).mapNotNull { routes[it.route] }.map { GradeSystem.isBoulder(it[Routes.gradeSystem]) },
            )
        }
}

private const val MAX_TICK_VIEWS = 100

/**
 * [author]'s sends, all their own, Only me ones included, of routes with a grade on a known scale, a duplicate taking the grade of the
 * route it duplicates: what their new hardest sends are judged over (feed/activity-highlights), whoever may be shown the route.
 */
internal fun JdbcTransaction.gradedSends(author: String): List<GradedSend> {
    val sends =
        tickRows(Did(author), (RouteTicks.authorDid eq author) and (RouteTicks.isSend eq true) and ticksCounted() and countsForRecords())
    fun rows(uris: Collection<String>) =
        uris.distinct().inChunks { chunk -> Routes.selectAll().where { Routes.uri inList chunk }.toList() }.associateBy { it[Routes.uri] }
    val own = rows(sends.map { it.route })
    val originals = rows(own.values.mapNotNull { it.duplicated() })
    return sends.mapNotNull { send ->
        val route = own[send.route]?.let { row -> row.duplicated()?.let(originals::get) ?: row }
        val grade = route?.indexedGrade()
        val system = route?.get(Routes.gradeSystem)
        if (grade == null || system == null) null
        else GradedSend(send.activity, send.startedAt, send.index, route = send.route, system = system, grade = grade)
    }
}

/** Each of [ticks] whose route is served and graded in a system we know, as its grade and result alone (feed/effort-pictures). */
private fun climbsOf(ticks: List<TickRow>, routes: Map<String, ResultRow>): List<ClimbResult>? =
    ticks
        .mapNotNull { tick ->
            val route = routes[tick.route]?.takeIf { it.indexedGrade() != null }
            val grade = route?.get(Routes.grade)
            val system = route?.get(Routes.gradeSystem)
            if (grade == null || system == null) null else ClimbResult(grade, gradeSystem = system, sent = tick.send)
        }
        .take(TickSummary.MAX_CLIMBS)
        .ifEmpty { null }

/**
 * The sends among [rows] that are their athlete's first of the route (resolved by [routes]) among every send of theirs [viewer] may see:
 * none earlier by its activity's start, or earlier on the same activity.
 */
private fun JdbcTransaction.firstSendsAmong(rows: List<TickRow>, routes: Map<String, ResultRow>, viewer: Did?): Set<TickRow> {
    val sends = rows.filter { it.send && it.route in routes }
    if (sends.isEmpty()) return emptySet()
    val countsFor = duplicatesResolving(sends.map { routes.getValue(it.route)[Routes.uri] }.distinct())
    val authors = sends.map { it.author }.distinct()
    val earlier =
        countsFor.keys
            .inChunks { chunk ->
                tickRows(
                    viewer,
                    (RouteTicks.routeUri inList chunk) and
                        (RouteTicks.authorDid inList authors) and
                        (RouteTicks.isSend eq true) and
                        ticksVisibleTo(viewer),
                )
            }
            .groupBy { it.author to countsFor.getValue(it.route) }
            .mapValues { (_, its) -> its.minWith(SEND_ORDER) }
    return sends
        .filter { tick ->
            val firstOfRoute = earlier[tick.author to routes.getValue(tick.route)[Routes.uri]]
            firstOfRoute == null || SEND_ORDER.compare(tick, firstOfRoute) <= 0
        }
        .toSet()
}

private val SEND_ORDER = compareBy<TickRow, DatedActivity>(ACTIVITY_ORDER) { it }.thenBy { it.index }

/**
 * Which go each of [sends] took: 1 plus its athlete's ticks of the route since their previous send of it, the route being the one
 * [canonical] names for the tick's (the route it duplicates, if any), counting every route that resolves to it and only the ticks [viewer]
 * may see, in [SEND_ORDER].
 */
private fun JdbcTransaction.goesOf(sends: List<TickRow>, canonical: Map<String, String>, viewer: Did?): Map<TickRow, Int> {
    if (sends.isEmpty()) return emptyMap()
    val resolving = duplicatesResolving(sends.mapNotNull { canonical[it.route] }.distinct())
    val authors = sends.map { it.author }.distinct()
    val goes = mutableMapOf<TickRow, Int>()
    resolving.keys
        .inChunks { chunk ->
            tickRows(viewer, (RouteTicks.routeUri inList chunk) and (RouteTicks.authorDid inList authors) and ticksVisibleTo(viewer))
        }
        .groupBy { it.author to resolving.getValue(it.route) }
        .values
        .forEach { ticks ->
            var since = 0
            for (tick in ticks.sortedWith(SEND_ORDER)) {
                if (tick.send) {
                    goes[tick] = since + 1
                    since = 0
                } else {
                    since++
                }
            }
        }
    return sends.mapNotNull { send -> goes[send]?.let { send to it } }.toMap()
}

/** A tick row with its activity's day and start, as the derived views read it. */
internal data class TickRow(
    override val activity: String,
    val origin: String,
    val listedIn: String,
    val index: Int,
    val author: String,
    val route: String,
    val routeCid: String,
    val result: String,
    val send: Boolean,
    val felt: String?,
    val note: String?,
    val visibility: String,
    /** The activity's local day, epoch days; null when it has no offset. */
    val startedOn: Long?,
    override val startedAt: Long,
) : DatedActivity {
    /** The activity's local day, else its UTC day, as epoch days. */
    val day: Long
        get() = startedOn ?: utcDate(startedAt).toEpochDay()

    fun dayText(): String = LocalDate.ofEpochDay(day).toString()

    fun tick() = Tick(StrongRef(AtUri(route), Cid(routeCid)), result = result, feltGrade = felt, note = note)
}

/** Ticks joined to their activity's row. */
private fun ticksWithActivities() = RouteTicks.join(Activities, JoinType.INNER, RouteTicks.activityUri, Activities.uri)

/**
 * The tick rows [where] admits, each activity's from the narrowest record listing them among those [viewer] may see ([ticksVisibleTo]),
 * chosen before [where]'s other filters so every read picks the same one (mid-move an activity's ticks may sit in two places, and a viewer
 * admitted to both reads the narrower), in the order climbed.
 */
private fun JdbcTransaction.tickRows(viewer: Did?, where: Op<Boolean>): List<TickRow> {
    val rows =
        ticksWithActivities()
            .select(
                RouteTicks.activityUri,
                RouteTicks.origin,
                RouteTicks.listedIn,
                RouteTicks.tickIndex,
                RouteTicks.authorDid,
                RouteTicks.routeUri,
                RouteTicks.routeCid,
                RouteTicks.result,
                RouteTicks.isSend,
                RouteTicks.feltGrade,
                RouteTicks.note,
                RouteTicks.visibility,
                Activities.startedOn,
                Activities.startedAt,
            )
            .where(where)
            .map {
                TickRow(
                    it[RouteTicks.activityUri],
                    it[RouteTicks.origin],
                    it[RouteTicks.listedIn],
                    it[RouteTicks.tickIndex],
                    it[RouteTicks.authorDid],
                    it[RouteTicks.routeUri],
                    it[RouteTicks.routeCid],
                    it[RouteTicks.result],
                    it[RouteTicks.isSend],
                    it[RouteTicks.feltGrade],
                    it[RouteTicks.note],
                    it[RouteTicks.visibility],
                    it[Activities.startedOn],
                    it[Activities.startedAt],
                )
            }
    if (rows.isEmpty()) return rows
    val read = copiesRead(rows.map { it.activity }.distinct(), viewer)
    return rows
        .groupBy { it.activity }
        .values
        .flatMap { ticks ->
            ticks.filter { read[it.activity] == (it.origin to it.listedIn) }.sortedBy { it.index }
        }
}

/** The record (origin and listing) each of [activities]' ticks are read from for [viewer]: the narrowest [ticksVisibleTo] admits. */
private fun JdbcTransaction.copiesRead(activities: List<String>, viewer: Did?): Map<String, Pair<String, String>> =
    activities
        .inChunks { chunk ->
            ticksWithActivities()
                .select(RouteTicks.activityUri, RouteTicks.origin, RouteTicks.listedIn, RouteTicks.visibility)
                .where { (RouteTicks.activityUri inList chunk) and ticksVisibleTo(viewer) }
                .withDistinct()
                .toList()
        }
        .groupBy { it[RouteTicks.activityUri] }
        .mapValues { (_, copies) ->
            narrowestListing(copies, { it[RouteTicks.visibility] }, { it[RouteTicks.listedIn] }, { it[RouteTicks.origin] }).let {
                it[RouteTicks.origin] to it[RouteTicks.listedIn]
            }
        }

/**
 * Ticks [viewer] may see: admitted to the tick's own tier and to its activity's row, neither hidden from them by a label
 * ([listedActivityRows]), on an activity that takes ticks and isn't a recording or combined member ([ticksCounted]).
 */
internal fun ticksVisibleTo(viewer: Did?): Op<Boolean> = RouteTicks.rowsVisibleTo(viewer) and listedActivityRows(viewer) and ticksCounted()

/**
 * [ticksVisibleTo], less athletes who hide from leaderboards but for the viewer's own: what a route's ascents, figures and consensus count.
 */
internal fun ascentsVisibleTo(viewer: Did?): Op<Boolean> {
    val shownOnBoards = not(hidesFromLeaderboards(RouteTicks.authorDid))
    return ticksVisibleTo(viewer) and (viewer?.let { (RouteTicks.authorDid eq it.value) or shownOnBoards } ?: shownOnBoards)
}

/** Routes joined to their crag's site row. */
private fun routesWithCrags() = Routes.join(Sites, JoinType.INNER, Routes.cragUri, Sites.uri)

/** Routes served to [viewer] over [routesWithCrags]: the route and its crag served, the crag indexed as a crag. */
private fun routeServed(viewer: Did?): Op<Boolean> =
    RoutePlace.servedTo(viewer) and (Sites.kind eq SiteKind.CRAG) and SitePlace.servedTo(viewer)

/** Routes lists show [viewer]: [routeServed], not hidden by a label, and active or proposed by or ticked by them ([Place.listedTo]). */
private fun routeListed(viewer: Did?): Op<Boolean> =
    routeServed(viewer) and RoutePlace.listedTo(viewer) and unhidden(viewer, Routes.authorDid, Routes.uri)

/**
 * The route row each of [uris] is shown as to [viewer]: the route it duplicates when it is a served duplicate of a served route, else its
 * own; absent when it isn't served (with its crag) or isn't open to them ([openTo]), so its ticks count but aren't listed.
 */
private fun JdbcTransaction.resolvedRoutes(uris: Collection<String>, viewer: Did?): Map<String, ResultRow> {
    fun served(list: Collection<String>) =
        list
            .distinct()
            .inChunks { chunk ->
                routesWithCrags().selectAll().where { (Routes.uri inList chunk) and routeServed(viewer) }.toList()
            }
            .associateBy { it[Routes.uri] }
    val own = served(uris)
    val originals = served(own.values.mapNotNull { it.duplicated() })
    val resolved = own.mapValues { (_, row) -> row.duplicated()?.let(originals::get) ?: row }
    val open = openTo(resolved.values, viewer)
    return resolved.filterValues { it[Routes.uri] in open }
}

/**
 * Those of route [rows] [viewer] may open (climbing/route-records): an active route, or one whose original is active, to anyone; a proposed
 * or archived one (archived only ever from proposed), or a duplicate of one, only to its creator, the original's creator and athletes who
 * ticked the original or a route duplicating it, at any tier. Its twin in SQL is `RoutePlace`'s `listedTo` (search), which judges a route
 * by its own status and so never lists a duplicate or an archived route; `RoutesTest` holds the two to the same people for a proposed one.
 */
private fun JdbcTransaction.openTo(rows: Collection<ResultRow>, viewer: Did?): Set<String> {
    val originals =
        rows
            .mapNotNull { it.duplicated() }
            .distinct()
            .inChunks { chunk -> Routes.select(Routes.uri, Routes.status, Routes.authorDid).where { Routes.uri inList chunk }.toList() }
            .associateBy { it[Routes.uri] }
    val open = mutableSetOf<String>()
    // Each route only a ticker may open, by the route whose tickers open it.
    val gated = mutableMapOf<String, String>()
    for (row in rows) {
        val uri = row[Routes.uri]
        val original = row.duplicated()?.let(originals::get)
        val status = (original ?: row)[Routes.status]
        when {
            status == SegmentStatus.ACTIVE -> open += uri
            viewer == null -> Unit
            viewer.value == row[Routes.authorDid] || viewer.value == original?.get(Routes.authorDid) -> open += uri
            else -> gated[uri] = (original ?: row)[Routes.uri]
        }
    }
    if (viewer != null && gated.isNotEmpty()) {
        val countsFor = duplicatesResolving(gated.values.distinct())
        val ticked =
            countsFor.keys
                .inChunks { chunk ->
                    RouteTicks.select(RouteTicks.routeUri)
                        .where { (RouteTicks.routeUri inList chunk) and (RouteTicks.authorDid eq viewer.value) }
                        .withDistinct()
                        .map { countsFor.getValue(it[RouteTicks.routeUri]) }
                }
                .toSet()
        gated.filterValues { it in ticked }.keys.let(open::addAll)
    }
    return open
}

private fun ResultRow.duplicated(): String? = this[Routes.duplicateOf]?.takeIf { this[Routes.status] == SegmentStatus.DUPLICATE }

/** A route row's grade index when its system's scale knows it, else null. */
private fun ResultRow.indexedGrade(): Int? = this[Routes.gradeIndex]?.takeIf { GradeScale.isKnown(this[Routes.gradeSystem]) }

/** A route row (joined to its crag) as rows and ticks name it. */
private fun ResultRow.routeViewBasic(): RouteViewBasic =
    RouteViewBasic(
        uri = AtUri(this[Routes.uri]),
        crag = siteViewBasic(climbingOf(this)),
        name = this[Routes.name],
        style = this[Routes.style],
        grade = this[Routes.grade],
        gradeSystem = this[Routes.gradeSystem],
        length = this[Routes.lengthM],
        pitches = this[Routes.pitches],
        status = this[Routes.status],
    )

/**
 * A crag's routes in list order: graded in [system] by grade index, then those of other systems by system and index, then the ungraded,
 * each by name.
 */
private fun gradeOrder(system: String?): Comparator<ResultRow> =
    compareBy<ResultRow> {
            when {
                it.indexedGrade() == null -> 2
                it[Routes.gradeSystem] == system -> 0
                else -> 1
            }
        }
        .thenBy { if (it.indexedGrade() == null) "" else it[Routes.gradeSystem].orEmpty() }
        .thenBy { it.indexedGrade() ?: 0 }
        .thenBy { it[Routes.name].lowercase() }
        .thenBy { it[Routes.uri] }
