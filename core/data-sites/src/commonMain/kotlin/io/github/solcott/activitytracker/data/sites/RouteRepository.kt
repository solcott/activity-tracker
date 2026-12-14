package io.github.solcott.activitytracker.data.sites

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.TicksChange
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.AscentView
import io.github.solcott.activitytracker.lexicon.app.CheckRoute
import io.github.solcott.activitytracker.lexicon.app.GetCragRoutes
import io.github.solcott.activitytracker.lexicon.app.GetPyramid
import io.github.solcott.activitytracker.lexicon.app.GetRoute
import io.github.solcott.activitytracker.lexicon.app.GetRouteAscents
import io.github.solcott.activitytracker.lexicon.app.Paging
import io.github.solcott.activitytracker.lexicon.app.Pyramid
import io.github.solcott.activitytracker.lexicon.app.PyramidPeriod
import io.github.solcott.activitytracker.lexicon.app.RouteRecord
import io.github.solcott.activitytracker.lexicon.app.RouteSource
import io.github.solcott.activitytracker.lexicon.app.RouteStyleCount
import io.github.solcott.activitytracker.lexicon.app.RouteView
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SearchRoutes
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.normalizedName
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Climbing routes and what's derived from ticks of them (climbing/route-records, climbing/route-ticks): a route, a crag's routes, a search,
 * the check before a route is published and its publishing through the outbox, a route's ascents and an athlete's pyramid.
 */
@SingleIn(SessionScope::class)
@Inject
@Suppress("TooManyFunctions") // One read per thing the route pages, the tick editor and the pyramid ask of the AppView.
class RouteRepository(
    private val clients: SessionClients,
    private val writer: OutboxWriter,
    private val outbox: OutboxProcessor,
    private val clock: Clock,
) {
    private val publishing = Mutex()

    /** Routes published this session, by crag and normalized name, so a second publish of the same route returns the first. */
    private val published = mutableMapOf<Pair<String, String>, AddedRoute>()

    /** The route at [uri], with its crag, figures, consensus and the viewer's best result. */
    suspend fun route(uri: AtUri): RouteView = clients.appView.query(GetRoute.method, GetRoute.Params(uri)).route

    /** [route] as a stream: loading, then the route or why it couldn't be read. */
    fun routeOutcome(uri: AtUri): Flow<Outcome<RouteView>> = outcomeFlow { route(uri) }

    /** A page of [crag]'s routes easiest first, of [style] when given, with the crag's style counts. */
    suspend fun cragRoutes(crag: AtUri, style: String? = null, cursor: String? = null, limit: Int = CRAG_PAGE): CragRoutes {
        val output = clients.appView.query(GetCragRoutes.method, GetCragRoutes.Params(crag, style = style, limit = limit, cursor = cursor))
        return CragRoutes(output.routes, output.styleCounts, output.total, output.cursor)
    }

    /** A page of [crag]'s routes as [Paging] lists read it, the style counts and total as its metadata. */
    suspend fun cragRoutesPage(crag: AtUri, style: String?, cursor: String?): Outcome<Page<RouteView, CragRoutesMeta>> = outcomeOf {
        val page = cragRoutes(crag, style, cursor)
        Page(page.routes, CragRoutesMeta(page.styleCounts, page.total), page.cursor)
    }

    /** Up to 25 routes whose names hold [query], those at [crag] first. */
    suspend fun search(query: String, crag: AtUri? = null): List<RouteView> =
        clients.appView.query(SearchRoutes.method, SearchRoutes.Params(query, crag = crag)).routes

    /** The routes at [crag] a route named [name] would duplicate, and how many more the athlete may add today. */
    suspend fun check(crag: AtUri, name: String): CheckRoute.Output =
        clients.appView.procedure(CheckRoute.method, CheckRoute.Input(crag, name = name.trim()))

    /**
     * Queues the athlete's route [name] at [crag] (whose record has [cragCid]) through the outbox, under [LICENSE], and sends it if it can.
     * Returns it as the tick editor names it before the AppView indexes it: its ref carries [TicksChange.PENDING_ROUTE_CID] until the move
     * that saves the tick reads the real one from the repo. Publishing the same name at the same crag again this session returns the first,
     * writing nothing, so a double tap adds one route.
     */
    @Suppress("LongParameterList") // The record's fields.
    suspend fun publish(
        crag: SiteViewBasic,
        cragCid: Cid,
        name: String,
        style: String,
        grade: String? = null,
        gradeSystem: String? = null,
        length: Int? = null,
        pitches: Int? = null,
    ): AddedRoute {
        val key = crag.uri.value to RouteRecord.normalizedName(name)
        val added = publishing.withLock {
            published[key]?.let {
                return it
            }
            val rkey = Tid.next(clock)
            val graded = grade?.trim()?.takeIf { it.isNotEmpty() }
            val record =
                RouteRecord(
                    crag = StrongRef(crag.uri, cragCid),
                    name = name.trim(),
                    style = style,
                    source = RouteSource.ATHLETE,
                    license = LICENSE,
                    createdAt = clock.now(),
                    grade = graded,
                    gradeSystem = gradeSystem.takeIf { graded != null },
                    length = length,
                    pitches = pitches,
                )
            writer.put(Nsid.FEED_ROUTE, rkey, RouteRecord.serializer(), record)
            val uri = AtUri.of(clients.did, Nsid.FEED_ROUTE, rkey)
            val view =
                RouteViewBasic(
                    uri = uri,
                    crag = crag,
                    name = record.name,
                    style = style,
                    grade = record.grade,
                    gradeSystem = record.gradeSystem,
                    length = length,
                    pitches = pitches,
                    status = SegmentStatus.PROPOSED,
                )
            AddedRoute(StrongRef(uri, TicksChange.PENDING_ROUTE_CID), view).also { published[key] = it }
        }
        outbox.drain()
        return added
    }

    /** Forgets the route at [uri] as published this session: its refused write was discarded, so adding it again writes it again. */
    suspend fun discarded(uri: AtUri) {
        publishing.withLock { published.values.removeAll { it.ref.uri == uri } }
    }

    /** A page of [route]'s ascents the viewer may see, newest first. */
    suspend fun ascentsPage(route: AtUri, cursor: String?): Outcome<Page<AscentView, Unit>> = outcomeOf {
        val output =
            clients.appView.query(GetRouteAscents.method, GetRouteAscents.Params(route, limit = Paging.DEFAULT_LIMIT, cursor = cursor))
        Page(output.ascents, Unit, output.cursor)
    }

    /** [actor]'s pyramids over [period], one per grade system, most sends first. */
    suspend fun pyramids(actor: String, period: String = PyramidPeriod.YEAR): List<Pyramid> =
        clients.appView.query(GetPyramid.method, GetPyramid.Params(actor, period = period)).pyramids

    /** [pyramids] as a stream: loading, then the pyramids or why they couldn't be read. */
    fun pyramidsOutcome(actor: String, period: String): Flow<Outcome<List<Pyramid>>> = outcomeFlow { pyramids(actor, period) }

    companion object {
        /** The licence of routes athletes add: public domain. */
        const val LICENSE = "CC0-1.0"

        private const val CRAG_PAGE = 50
    }
}

/** A route the athlete just added: the [ref] a tick names it by, and the [view] the tick editor shows. */
data class AddedRoute(val ref: StrongRef, val view: RouteViewBasic)

/** A page of a crag's routes and what the AppView says of all of them. */
data class CragRoutes(val routes: List<RouteView>, val styleCounts: List<RouteStyleCount>, val total: Int, val cursor: String?)

/** A crag's route counts per style and in all, as a paged list's metadata. */
data class CragRoutesMeta(val styleCounts: List<RouteStyleCount>, val total: Int)
