package io.github.solcott.activitytracker.app.site

import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.contentSamples
import io.github.solcott.activitytracker.app.fixtures.fakeCrag
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.fixtures.fakeTickCrag
import io.github.solcott.activitytracker.app.fixtures.pagedSamples
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AscentView
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.ConsensusGrade
import io.github.solcott.activitytracker.lexicon.app.GradeScale
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.RouteConsensus
import io.github.solcott.activitytracker.lexicon.app.RouteRecord
import io.github.solcott.activitytracker.lexicon.app.RouteSource
import io.github.solcott.activitytracker.lexicon.app.RouteStyleCount
import io.github.solcott.activitytracker.lexicon.app.RouteView
import io.github.solcott.activitytracker.lexicon.app.RouteViewerState
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SiteClimbing
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.Tick
import io.github.solcott.activitytracker.lexicon.app.TickResult
import io.github.solcott.activitytracker.lexicon.app.isSend
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.location.siteOutline
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.PagedState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** A route at Left Flank as the AppView serves it (climbing/route-records), imported from OpenStreetMap unless [creator] is given. */
@Suppress("LongParameterList") // The route's fields.
fun fakeRouteView(
    name: String,
    grade: String?,
    style: String = ClimbingStyle.SPORT,
    system: String? = GradeSystem.YDS,
    length: Int? = 20,
    ascents: Int = 0,
    climbers: Int = ascents,
    status: String = SegmentStatus.ACTIVE,
    consensus: RouteConsensus? = null,
    best: String? = null,
    creator: Did = Did("did:plc:importer"),
    rkey: String = "3kroute" + name.lowercase().filter { it.isLetterOrDigit() },
): RouteView {
    val crag = fakeTickCrag()
    return RouteView(
        uri = Fixed.uri(creator, Nsid.FEED_ROUTE, rkey),
        cid = Cid("bafy$rkey"),
        creator = fakeProfileBasic(creator, handle = if (creator == Did("did:plc:importer")) "importer.test" else "alice.test"),
        record =
            RouteRecord(
                crag = StrongRef(crag.uri, Cid("bafycrag")),
                name = name,
                style = style,
                source = if (creator == Did("did:plc:importer")) RouteSource.OSM else RouteSource.ATHLETE,
                license = if (creator == Did("did:plc:importer")) "ODbL-1.0" else "CC0-1.0",
                createdAt = Fixed.CREATED_AT,
                grade = grade,
                gradeSystem = system?.takeIf { grade != null },
                length = length,
            ),
        crag = crag,
        ascents = ascents,
        climbers = climbers,
        status = status,
        consensus = consensus,
        viewer = best?.let { RouteViewerState(best = it) },
    )
}

/** Left Flank's routes easiest first, as its Routes card and Crag routes page list them: 5.10, 5.11 and 5.12, and one ungraded. */
fun fakeCragRoutes(): List<RouteView> =
    listOf(
        fakeRouteView("Bathtub Mary", "5.10a", ascents = 41, best = TickResult.ONSIGHT),
        fakeRouteView("Crack Attack", "5.10b", style = ClimbingStyle.TRAD, length = 30, ascents = 9),
        fakeRouteView("Breakfast Burrito", "5.10d", ascents = 22, best = TickResult.FLASH),
        fakeRouteView("Mercy the Huff", "5.11a", ascents = 17),
        fakeRouteView("Return of Chris Snyder", "5.11c", length = 25, ascents = 38, best = TickResult.REDPOINT),
        fakeRouteView("Paradise Lost", "5.12b", length = 30, ascents = 6),
        fakeRouteView("Unnamed Corner", null, style = ClimbingStyle.TRAD, length = null),
    )

private const val SPORT_ROUTES = 58
private const val TRAD_ROUTES = 6

/** Left Flank's route records, sport and trad together: its sign's Routes figure and All 64 routes. */
internal const val CRAG_ACTIVE_ROUTES = SPORT_ROUTES + TRAD_ROUTES

/** Left Flank's style counts: 58 sport and 6 trad. */
fun fakeCragStyleCounts(): ImmutableList<RouteStyleCount> =
    persistentListOf(RouteStyleCount(ClimbingStyle.SPORT, count = SPORT_ROUTES), RouteStyleCount(ClimbingStyle.TRAD, count = TRAD_ROUTES))

/** Left Flank's Routes card: its first routes of both styles, "All 64 routes". */
fun fakeCragRoutesCard(climbing: SiteClimbing? = fakeCrag().record.climbing): CragRoutesCard =
    CragRoutesCard(
        crag = fakeCrag().uri,
        routes = fakeCragRoutes().toImmutableList(),
        summary = CragRoutesSummary(fakeCragStyleCounts(), total = CRAG_ACTIVE_ROUTES),
        climbing = climbing,
    )

object RouteSamples {
    /** Twelve climbers: 5.11b (3), 5.11c (7) and 5.11d (2). */
    private val consensus =
        RouteConsensus(
            climbers = 12,
            grades =
                listOf(ConsensusGrade("5.11b", climbers = 3), ConsensusGrade("5.11c", climbers = 7), ConsensusGrade("5.11d", climbers = 2)),
            gradeSystem = GradeSystem.YDS,
        )

    /** Return of Chris Snyder: 5.11c, sport, 25 m, 38 ascents by 31 climbers, most say 5.11c as given. */
    val route: RouteView = fakeRouteView("Return of Chris Snyder", "5.11c", length = 25, ascents = 38, climbers = 31, consensus = consensus)

    /** Alice's Crack Attack, proposed: only she has ticked it. */
    val proposedRoute: RouteView =
        fakeRouteView(
            "Crack Attack",
            "5.9",
            style = ClimbingStyle.TRAD,
            length = 30,
            ascents = 1,
            status = SegmentStatus.PROPOSED,
            creator = Fixed.ALICE,
            best = TickResult.REDPOINT,
        )

    /** Breakfast Burrito with two climbers' ticks visible: no consensus, "Given 5.10d". */
    val noConsensusRoute: RouteView = fakeRouteView("Breakfast Burrito", "5.10d", ascents = 2, climbers = 2)

    /** The Millipede, a V4 boulder problem. */
    val boulderRoute: RouteView =
        fakeRouteView("The Millipede", "V4", style = ClimbingStyle.BOULDER, system = GradeSystem.V_SCALE, length = null, ascents = 12)

    /** [route]'s ascents: Bob's flash, Alice's redpoint on her 2nd go (pinned first) and Carol's attempt. */
    fun ascents(of: RouteView = route): List<AscentView> =
        listOf(
            ascent(of, Fixed.BOB, "2026-05-30", TickResult.FLASH, note = null),
            ascent(of, Fixed.ALICE, "2026-05-24", TickResult.REDPOINT, note = "Clipped the chains at last", go = 2),
            ascent(of, Fixed.CAROL, "2026-05-20", TickResult.ATTEMPT, note = "Pumped at the third bolt"),
        )

    /**
     * [athlete]'s ascent of [route] on [day], on their climb `3kclimb<name>` (3kclimbbob for did:plc:bob): a send their first go unless
     * [go].
     */
    @Suppress("LongParameterList") // Each sample sets only what it shows.
    private fun ascent(route: RouteView, athlete: Did, day: String, result: String, note: String?, go: Int = 1) =
        AscentView(
            athlete = fakeProfileBasic(athlete),
            activity = Fixed.uri(athlete, Nsid.FEED_ACTIVITY, "3kclimb" + athlete.value.substringAfterLast(':')),
            startedOn = day,
            tick = Tick(StrongRef(route.uri, route.cid), result = result, note = note),
            send = TickResult.isSend(result),
            go = go.takeIf { TickResult.isSend(result) },
        )

    private fun state(content: ContentState<RouteView?>, ascents: List<AscentView> = content.data?.let(::ascents).orEmpty()) =
        RouteState(
            content = content,
            outline = content.data?.let { fakeCrag().record.let { r -> siteOutline(r.lat, r.lng, r.radius) } },
            ascents = if (content.data == null) PagedStates.loading() else PagedStates.end(ascents, Unit),
            viewerDid = Fixed.ALICE.value,
        )

    val loaded: RouteState
        get() = state(ContentStates.loaded(route))

    val proposed: RouteState
        get() = state(ContentStates.loaded(proposedRoute), ascents(proposedRoute).filter { it.athlete.did == Fixed.ALICE })

    val noConsensus: RouteState
        get() = state(ContentStates.loaded(noConsensusRoute), ascents(noConsensusRoute).take(1))

    val boulder: RouteState
        get() = state(ContentStates.loaded(boulderRoute))

    /** A route no one the viewer may see has ticked: "No ascents that you can see yet". */
    val noAscents: RouteState
        get() = state(ContentStates.loaded(noConsensusRoute), emptyList())

    val all: Map<String, RouteState>
        get() = contentSamples<RouteView?, RouteState>(null, route) { state(it) }

    /** Kept apart from [all], whose keys are the content-loading set. */
    val variants: Map<String, RouteState>
        get() = mapOf("proposed" to proposed, "noConsensus" to noConsensus, "boulder" to boulder, "noAscents" to noAscents)
}

object CragRoutesSamples {
    private fun state(routes: PagedState<RouteView, CragRoutesSummary>) =
        CragRoutesState(routes = routes, climbing = fakeCrag().record.climbing, cragName = "Left Flank")

    val all: Map<String, CragRoutesState>
        get() = pagedSamples(fakeCragRoutes(), CragRoutesSummary(fakeCragStyleCounts(), total = CRAG_ACTIVE_ROUTES)) { state(it) }

    /** Sport chosen: its chip selected. */
    val sport: CragRoutesState
        get() =
            state(
                    PagedStates.end(
                        fakeCragRoutes().filter { it.record.style == ClimbingStyle.SPORT },
                        CragRoutesSummary(fakeCragStyleCounts(), total = 58),
                    ),
                )
                .copy(style = ClimbingStyle.SPORT)

    /** "burrito" typed: Breakfast Burrito found. */
    val searching: CragRoutesState
        get() =
            state(PagedStates.end(fakeCragRoutes(), CragRoutesSummary(fakeCragStyleCounts(), total = CRAG_ACTIVE_ROUTES)))
                .copy(
                    query = textFieldStateOf("burrito"),
                    results = ContentStates.loaded(fakeCragRoutes().filter { it.record.name == "Breakfast Burrito" }.toImmutableList()),
                )

    val variants: Map<String, CragRoutesState>
        get() = mapOf("sport" to sport, "searching" to searching)
}

object CreateRouteSamples {
    private fun state(content: ContentState<SiteView?>, name: String = "Crack Attack") =
        CreateRouteState(
            content = content,
            cragName = "Left Flank",
            name = textFieldStateOf(name),
            named = name.isNotBlank(),
            style = ClimbingStyle.TRAD,
            styles = CreateRouteState.stylesOf(content.data).toImmutableList(),
            gradeSystem = GradeSystem.YDS,
            grade = "5.9".takeIf { name.isNotBlank() },
            grades = GradeScale.grades(GradeSystem.YDS).toImmutableList(),
            length = textFieldStateOf("30".takeIf { name.isNotBlank() }.orEmpty()),
        )

    val loaded: CreateRouteState
        get() = state(ContentStates.loaded(fakeCrag()))

    /** Breakfast Burrito typed: the crag's route offered with Tick this instead, Publish unavailable. */
    val duplicate: CreateRouteState
        get() =
            state(ContentStates.loaded(fakeCrag()), "Breakfast burrito")
                .copy(duplicates = persistentListOf(fakeCragRoutes().first { it.record.name == "Breakfast Burrito" }))

    val all: Map<String, CreateRouteState>
        get() =
            mapOf(
                SampleKind.LOADING to CreateRouteState(content = ContentStates.loading(null), cragName = "Left Flank"),
                SampleKind.FAILED to CreateRouteState(content = ContentStates.failed(null), cragName = "Left Flank"),
                SampleKind.LOADED to loaded,
                SampleKind.INVALID to state(ContentStates.loaded(fakeCrag()), name = ""),
            )

    val variants: Map<String, CreateRouteState>
        get() = mapOf("duplicate" to duplicate)
}
