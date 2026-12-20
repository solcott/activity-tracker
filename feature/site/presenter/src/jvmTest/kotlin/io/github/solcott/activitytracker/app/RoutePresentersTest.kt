package io.github.solcott.activitytracker.app

import co.touchlab.kermit.Logger
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.site.CragRoutesEvent
import io.github.solcott.activitytracker.app.site.CragRoutesPresenter
import io.github.solcott.activitytracker.app.site.CragRoutesScreen
import io.github.solcott.activitytracker.app.site.CreateRouteEvent
import io.github.solcott.activitytracker.app.site.CreateRoutePresenter
import io.github.solcott.activitytracker.app.site.CreateRouteScreen
import io.github.solcott.activitytracker.app.site.RouteEvent
import io.github.solcott.activitytracker.app.site.RoutePresenter
import io.github.solcott.activitytracker.app.site.RouteScreen
import io.github.solcott.activitytracker.app.site.SessionRoutePicks
import io.github.solcott.activitytracker.app.site.SiteScreen
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.segments.SegmentNames
import io.github.solcott.activitytracker.data.sites.RouteRepository
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.RouteRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.uistate.LoadStatus
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest

/** The route page, a crag's routes and the Add route form (climbing/route-records, climbing/route-ticks). */
class RoutePresentersTest {
    private val alice = Did("did:plc:alice")
    private val crag = "at://did:plc:imp/${Nsid.FEED_SITE}/3kcrag"
    private val routeUri = "at://did:plc:imp/${Nsid.FEED_ROUTE}/osm-node-1"
    private var status = SegmentStatus.ACTIVE
    private var consensus =
        ""","consensus":{"climbers":12,"grades":[{"grade":"5.11b","climbers":3},""" +
            """{"grade":"5.11c","climbers":7},{"grade":"5.11d","climbers":2}],"gradeSystem":"yds"}"""
    /** Names (normalized) the AppView's check finds at the crag. */
    private val existing = mutableSetOf<String>()
    private val checks = CopyOnWriteArrayList<String>()
    private val searches = CopyOnWriteArrayList<String>()
    private var failSearch = false
    /** Held open, when set, until the test completes it, so a second Publish arrives while the first runs. */
    private var checkGate: CompletableDeferred<Unit>? = null

    private fun profile(did: String) = """{"did":"$did","handle":"${did.substringAfterLast(':')}.test"}"""

    @Suppress("LongParameterList") // The route's fields.
    private fun route(
        name: String,
        grade: String?,
        rkey: String,
        style: String = "sport",
        ascents: Int = 0,
        status: String = SegmentStatus.ACTIVE,
        extra: String = "",
    ) =
        """{"uri":"at://did:plc:imp/${Nsid.FEED_ROUTE}/$rkey","cid":"bafy$rkey","creator":${profile("did:plc:imp")},""" +
            """"record":{"${'$'}type":"${Nsid.FEED_ROUTE}","crag":{"uri":"$crag","cid":"bafycrag"},"name":"$name","style":"$style",""" +
            """"source":"osm","license":"ODbL-1.0","createdAt":"2026-09-01T00:00:00Z"""" +
            (grade?.let { ""","grade":"$it","gradeSystem":"yds"""" }.orEmpty()) +
            """},"crag":{"uri":"$crag","kind":"crag","name":"Left Flank"},"ascents":$ascents,"climbers":$ascents,"status":"$status"$extra}"""

    private fun ascent(did: String, rkey: String, day: String, result: String) =
        """{"athlete":${profile(did)},"activity":"at://$did/${Nsid.FEED_ACTIVITY}/$rkey","startedOn":"$day",""" +
            """"tick":{"route":{"uri":"$routeUri","cid":"bafyrxxx"},"result":"$result"}}"""

    /** Easiest first, as the AppView serves them. */
    private val cragRoutes =
        listOf(
            route("Bathtub Mary", "5.10a", "osm-node-2", ascents = 41, extra = ""","viewer":{"best":"onsight"}"""),
            route("Crack Attack", "5.10b", "osm-node-3", style = "trad"),
            route("Return of Chris Snyder", "5.11c", "osm-node-1", ascents = 38),
        )

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                val params = request.url.parameters
                when (request.url.encodedPath) {
                    "/xrpc/com.atproto.server.getServiceAuth" -> respond("""{"token":"service-jwt"}""", headers = json)
                    "/xrpc/${Nsid.FEED_GET_ROUTE}" -> {
                        val served =
                            route("Return of Chris Snyder", "5.11c", "osm-node-1", ascents = 38, status = status, extra = consensus)
                        respond("""{"route":$served}""", headers = json)
                    }
                    "/xrpc/${Nsid.FEED_GET_ROUTE_ASCENTS}" ->
                        respond(
                            """{"ascents":[${ascent("did:plc:bob", "3kb", "2026-10-02", "flash")},""" +
                                """${ascent(alice.value, "3ka", "2026-09-30", "redpoint")}]}""",
                            headers = json,
                        )
                    "/xrpc/${Nsid.FEED_GET_SITE}" ->
                        respond(
                            """{"site":{"uri":"$crag","cid":"bafycrag","creator":${profile("did:plc:imp")},"kind":"crag",""" +
                                """"record":{"kind":"crag","name":"Left Flank","lat":378350000,"lng":-836650000,"radius":150,""" +
                                """"source":"osm","license":"ODbL-1.0","createdAt":"2026-09-01T00:00:00Z",""" +
                                """"climbing":{"styles":["trad","sport"],"gradeSystem":"yds"}},"status":"active"}}""",
                            headers = json,
                        )
                    "/xrpc/${Nsid.FEED_GET_CRAG_ROUTES}" -> {
                        val style = params["style"]
                        val shown = cragRoutes.filter { style == null || it.contains(""""style":"$style"""") }
                        respond(
                            """{"routes":[${shown.joinToString(",")}],"styleCounts":[{"style":"sport","count":2},""" +
                                """{"style":"trad","count":1}],"total":${shown.size}}""",
                            headers = json,
                        )
                    }
                    "/xrpc/${Nsid.FEED_SEARCH_ROUTES}" -> {
                        searches += params["q"].orEmpty()
                        if (failSearch) return@MockEngine respond("", HttpStatusCode.InternalServerError)
                        val elsewhere =
                            route("Breakfast Burrito", "5.10d", "osm-node-9").replace(crag, "at://did:plc:imp/${Nsid.FEED_SITE}/3kother")
                        respond("""{"routes":[${cragRoutes[0]},$elsewhere]}""", headers = json)
                    }
                    "/xrpc/${Nsid.FEED_CHECK_ROUTE}" -> {
                        checkGate?.await()
                        val name = AtJson.parseToJsonElement(request.body.toByteArray().decodeToString()).toString()
                        checks += name
                        val dup = existing.any { name.lowercase().filter(Char::isLetterOrDigit).contains(it) }
                        respond(
                            """{"duplicates":[${if (dup) cragRoutes[2] else ""}],"remaining":19}""",
                            headers = json,
                        )
                    }
                    else -> respond("", HttpStatusCode.InternalServerError)
                }
            },
        ) {
            expectSuccess = false
        }

    private lateinit var db: AppDatabase
    private lateinit var names: SegmentNames
    private lateinit var clients: SessionClients

    /** The athlete's units: metres unless a test says feet. */
    private lateinit var units: UnitsRepository

    private suspend fun repos(): Pair<RouteRepository, SiteRepository> {
        val session = signedInTestSession(http, did = alice)
        val (database, _, sessionClients) = session
        db = database
        clients = sessionClients
        units = UnitsRepository(testProfiles(clients), Logger, UnitSystem.Metric)
        val writer = OutboxWriter(database, clients, Clock.System)
        val outbox = OutboxProcessor(database, clients, Logger)
        names = SegmentNames(clients, writer, outbox, Clock.System)
        return RouteRepository(clients, writer, outbox, Clock.System) to SiteRepository(clients)
    }

    private suspend fun queuedRoutes(): List<RouteRecord> =
        db.outbox()
            .pending(alice.value)
            .filter { it.collection == Nsid.FEED_ROUTE }
            .map { AtJson.decodeFromString(RouteRecord.serializer(), it.recordJson!!) }

    @Test
    fun aRouteLoadsItsSignGradeCardAndTheViewersAscentFirst() = runTest {
        val (routes, sites) = repos()
        val screen = RouteScreen(routeUri, "Left Flank")
        val navigator = FakeNavigator(screen)
        presenterTestOf({ RoutePresenter(screen, navigator, routes, sites, names) }) {
            val loaded = awaitUntil { it.route != null && it.ascents.items.size == 2 && it.outline != null }
            val sign = assertNotNull(loaded.sign(UnitSystem.Metric))
            assertEquals("Return of Chris Snyder", sign.name)
            assertNull(sign.status, "an active route has no badge")
            val card = assertNotNull(loaded.gradeCard)
            assertEquals(listOf("5.11b", "5.11c", "5.11d"), card.bars.map { it.grade })
            assertTrue(card.bars.single { it.most }.given, "most say 5.11c, as given")
            assertEquals(listOf(alice, Did("did:plc:bob")), loaded.shownAscents.map { it.athlete.did }, "own pinned first")
            assertTrue(loaded.isOwn(loaded.shownAscents.first()))

            loaded.eventSink(RouteEvent.OpenAscent(loaded.shownAscents.first()))
            assertEquals(ActivityDetailScreen("at://$alice/${Nsid.FEED_ACTIVITY}/3ka"), navigator.awaitNextScreen())
            loaded.eventSink(RouteEvent.OpenCrag)
            assertEquals(SiteScreen(crag), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aProposedRouteShowsItsBadgeAndWithoutAConsensusOnlyTheGivenGrade() = runTest {
        status = SegmentStatus.PROPOSED
        consensus = ""
        val (routes, sites) = repos()
        val screen = RouteScreen(routeUri)
        presenterTestOf({ RoutePresenter(screen, FakeNavigator(screen), routes, sites, names) }) {
            val loaded = awaitUntil { it.route != null }
            assertTrue(loaded.proposed)
            assertNotNull(assertNotNull(loaded.sign(UnitSystem.Metric)).status)
            assertTrue(assertNotNull(loaded.gradeCard).bars.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aCragsRoutesComeInBandsWithStyleChipsAndASearchAtTheCrag() = runTest {
        val (routes, sites) = repos()
        val screen = CragRoutesScreen(crag, "Left Flank")
        presenterTestOf({ CragRoutesPresenter(screen, FakeNavigator(screen), routes, sites) }) {
            val loaded = awaitUntil { it.routes.items.size == 3 && it.climbing != null }
            assertEquals(listOf("5.10", "5.11"), loaded.bands.map { (it.heading as AppText.Written).text })
            assertEquals(3, loaded.chips.size, "All, Sport 2 and Trad 1")
            assertEquals("onsight", loaded.viewOf(loaded.bands.first().routes.first())?.viewer?.best)

            loaded.eventSink(CragRoutesEvent.StyleChosen(ClimbingStyle.TRAD))
            val trad = awaitUntil { it.style == ClimbingStyle.TRAD && it.routes.items.size == 1 }
            assertEquals("Crack Attack", trad.routes.items.single().record.name)

            trad.query.edit { replace(0, length, "mary") }
            val found = awaitUntil { it.results?.data?.isNotEmpty() == true }
            assertEquals(listOf("Bathtub Mary"), found.shownResults.map { it.record.name }, "only the crag's matches")
            assertEquals(listOf("mary"), searches)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A failed search at the crag says why with Retry, which sends it again. */
    @Test
    fun aFailedSearchAtTheCragIsRetried() = runTest {
        val (routes, sites) = repos()
        val screen = CragRoutesScreen(crag, "Left Flank")
        failSearch = true
        presenterTestOf({ CragRoutesPresenter(screen, FakeNavigator(screen), routes, sites) }) {
            awaitUntil { it.routes.items.size == 3 }.query.edit { replace(0, length, "mary") }
            val failed = awaitUntil { it.results?.status is LoadStatus.Failed }
            failSearch = false
            failed.eventSink(CragRoutesEvent.RetrySearch)
            awaitUntil { it.results?.data?.isNotEmpty() == true }
            assertEquals(listOf("mary", "mary"), searches)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aMissingRouteIsPublishedOnceAndHandedBack() = runTest {
        val (routes, sites) = repos()
        val picks = SessionRoutePicks()
        val screen = CreateRouteScreen(crag, "Left Flank", name = "Crack Attack Direct")
        val navigator = FakeNavigator(screen)
        val gate = CompletableDeferred<Unit>().also { checkGate = it }
        presenterTestOf({ CreateRoutePresenter(screen, navigator, routes, sites, picks, units) }) {
            val ready = awaitUntil { it.canPublish }
            assertEquals(ClimbingStyle.TRAD, ready.style, "the crag's first style")
            assertEquals("yds", ready.gradeSystem)
            ready.eventSink(CreateRouteEvent.GradeChosen("5.9"))
            ready.length.edit { replace(0, length, "30") }
            val graded = awaitUntil { it.grade == "5.9" && it.length.text.toString() == "30" }
            graded.eventSink(CreateRouteEvent.Publish)
            awaitUntil { it.publishing }.eventSink(CreateRouteEvent.Publish)
            gate.complete(Unit)
            navigator.awaitPop()

            val record = queuedRoutes().single()
            assertEquals("Crack Attack Direct", record.name)
            assertEquals(Triple("trad", "5.9", "yds"), Triple(record.style, record.grade, record.gradeSystem))
            assertEquals(30, record.length)
            assertEquals("athlete" to "CC0-1.0", record.source to record.license)
            assertEquals(1, checks.size, "checked once")
            val picked = assertNotNull(picks.pending)
            assertTrue(picked.added)
            assertEquals(crag, picked.crag)
            assertEquals("Crack Attack Direct", picked.view.name)
            assertEquals(SegmentStatus.PROPOSED, picked.view.status)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** sites/crags: an athlete in feet types the length in feet, labelled so, and it is saved in whole metres. */
    @Test
    fun aLengthInFeetIsSavedInWholeMetres() = runTest {
        val (routes, sites) = repos()
        val screen = CreateRouteScreen(crag, "Left Flank", name = "Crack Attack Direct")
        val navigator = FakeNavigator(screen)
        val feet = UnitsRepository(testProfiles(clients), Logger, UnitSystem.Imperial)
        presenterTestOf({ CreateRoutePresenter(screen, navigator, routes, sites, SessionRoutePicks(), feet) }) {
            val ready = awaitUntil { it.canPublish }
            assertEquals(AppText.named("route_create_length_in", AppText.named("unit_symbol_ft")), ready.lengthLabel)
            ready.length.edit { replace(0, length, "100") }
            val typed = awaitUntil { it.length.text.toString() == "100" }
            assertEquals(StatText.elevation(30.0, UnitSystem.Imperial), typed.lengthSummary)
            typed.eventSink(CreateRouteEvent.Publish)
            navigator.awaitPop()
            assertEquals(30, queuedRoutes().single().length)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aDuplicateIsOfferedAndPublishWaitsForAnotherName() = runTest {
        existing += "returnofchrissnyder"
        val (routes, sites) = repos()
        val picks = SessionRoutePicks()
        val screen = CreateRouteScreen(crag, "Left Flank", name = "return of chris snyder")
        val navigator = FakeNavigator(screen)
        presenterTestOf({ CreateRoutePresenter(screen, navigator, routes, sites, picks, units) }) {
            awaitUntil { it.canPublish }.eventSink(CreateRouteEvent.Publish)
            val offered = awaitUntil { it.duplicates.isNotEmpty() && !it.publishing }
            assertFalse(offered.canPublish, "Publish waits for another name")
            assertEquals("Return of Chris Snyder", offered.duplicates.single().record.name)
            assertTrue(queuedRoutes().isEmpty())

            offered.name.edit { replace(0, length, "Return of Chris Snyder Direct") }
            val renamed = awaitUntil { it.duplicates.isEmpty() }
            assertTrue(renamed.canPublish)
            renamed.name.edit { replace(0, length, "return of chris snyder") }
            val back = awaitUntil { it.duplicates.isNotEmpty() }
            assertFalse(back.canPublish)

            back.eventSink(CreateRouteEvent.TickInstead(back.duplicates.single()))
            navigator.awaitPop()
            val picked = assertNotNull(picks.pending)
            assertFalse(picked.added)
            assertEquals(routeUri, picked.ref.uri.value)
            assertEquals("bafyosm-node-1", picked.ref.cid.value)
            assertTrue(queuedRoutes().isEmpty(), "nothing published")
            cancelAndIgnoreRemainingEvents()
        }
    }
}
