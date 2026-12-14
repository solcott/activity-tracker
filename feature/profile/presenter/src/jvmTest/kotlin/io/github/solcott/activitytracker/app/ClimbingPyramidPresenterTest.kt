package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.profile.ClimbingPyramidEvent
import io.github.solcott.activitytracker.app.profile.ClimbingPyramidPresenter
import io.github.solcott.activitytracker.app.profile.ClimbingPyramidScreen
import io.github.solcott.activitytracker.app.profile.ClimbingPyramidState
import io.github.solcott.activitytracker.app.site.RouteScreen
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.sites.RouteRepository
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.GetPyramid
import io.github.solcott.activitytracker.lexicon.app.GradeScale
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.Pyramid
import io.github.solcott.activitytracker.lexicon.app.PyramidGrade
import io.github.solcott.activitytracker.lexicon.app.PyramidKind
import io.github.solcott.activitytracker.lexicon.app.PyramidPeriod
import io.github.solcott.activitytracker.lexicon.app.PyramidRoute
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.TickResult
import io.github.solcott.activitytracker.lexicon.app.isBoulder
import io.github.solcott.uistate.hasLoaded
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.test.runTest

/** Alice opens Bob's pyramid of sends (climbing/route-ticks). */
class ClimbingPyramidPresenterTest {
    private val bob = "did:plc:bob"
    private val crag = SiteViewBasic(AtUri("at://did:plc:importer/${Nsid.FEED_SITE}/lf"), kind = "crag", name = "Left Flank")

    /** The pyramids `getPyramid` serves, by period, and the periods asked for. */
    private var served = emptyMap<String, List<Pyramid>>()
    private val periods = mutableListOf<String>()

    private fun route(name: String, grade: String, system: String) =
        RouteViewBasic(
            AtUri("at://did:plc:importer/${Nsid.FEED_ROUTE}/${name.filter { it.isLetter() }.lowercase()}"),
            crag = crag,
            name = name,
            style = if (GradeSystem.isBoulder(system)) ClimbingStyle.BOULDER else ClimbingStyle.SPORT,
            grade = grade,
            gradeSystem = system,
        )

    private fun pyramid(kind: String, system: String, vararg grades: Pair<String, List<String>>) =
        Pyramid(
            kind = kind,
            gradeSystem = system,
            sends = grades.sumOf { it.second.size },
            hardest = grades.firstOrNull()?.first,
            grades =
                grades.map { (grade, names) ->
                    PyramidGrade(
                        grade,
                        index = GradeScale.index(system, grade) ?: 0,
                        routes =
                            names.map {
                                PyramidRoute(
                                    route(it, grade, system),
                                    result = TickResult.REDPOINT,
                                    startedOn = "2026-11-01",
                                    activity = AtUri("at://$bob/${Nsid.FEED_ACTIVITY}/3kclimb"),
                                )
                            },
                    )
                },
        )

    private val routes = pyramid(PyramidKind.ROUTES, GradeSystem.YDS, "5.11c" to listOf("Return of Chris Snyder", "Kaleidoscope"))
    private val vScale = pyramid(PyramidKind.BOULDERS, GradeSystem.V_SCALE, "V5" to listOf("Rail"), "V3" to listOf("Pinch", "Crimp"))
    private val font = pyramid(PyramidKind.BOULDERS, GradeSystem.FONT, "6C" to listOf("Marie-Rose"))

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                when (request.url.encodedPath) {
                    "/xrpc/com.atproto.server.getServiceAuth" -> respond("""{"token":"service-jwt"}""", headers = json)
                    "/xrpc/${Nsid.FEED_GET_PYRAMID}" -> {
                        val period = request.url.parameters["period"] ?: PyramidPeriod.YEAR
                        periods += period
                        val output = GetPyramid.Output(served[period].orEmpty())
                        respond(AtJson.encodeToString(GetPyramid.Output.serializer(), output), headers = json)
                    }
                    else -> respond("", HttpStatusCode.NotFound)
                }
            },
        ) {
            expectSuccess = false
        }

    private val navigator = FakeNavigator(ClimbingPyramidScreen(bob, "Bob"))

    private suspend fun presenter(): @Composable () -> ClimbingPyramidState {
        val (db, _, clients) = signedInTestSession(http, did = Did("did:plc:alice"))
        val zones = TestZones(db, clients)
        val repository = RouteRepository(clients, zones.writer, zones.outbox, Clock.System)
        val profiles = zones.profiles()
        return { ClimbingPyramidPresenter(ClimbingPyramidScreen(bob, "Bob"), navigator, repository, profiles) }
    }

    @Test
    fun onlyKindsWithSendsHaveChips() = runTest {
        served = mapOf(PyramidPeriod.YEAR to listOf(routes))
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.content.hasLoaded && it.pyramids.isNotEmpty() }
            assertEquals(listOf(PyramidKind.ROUTES), loaded.kinds)
            assertEquals("Bob", loaded.name)
            assertEquals(GradeSystem.YDS, loaded.shown?.gradeSystem)
            assertFalse(loaded.offersSystems)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun boulderSendsAloneShowBoulders() = runTest {
        served = mapOf(PyramidPeriod.YEAR to listOf(vScale))
        presenterTestOf(presenter()) {
            val loaded = awaitUntil { it.pyramids.isNotEmpty() }
            assertEquals(listOf(PyramidKind.BOULDERS), loaded.kinds)
            assertEquals(PyramidKind.BOULDERS, loaded.shownKind)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun switchingThePeriodReadsThePyramidsAgain() = runTest {
        served = mapOf(PyramidPeriod.YEAR to listOf(routes), PyramidPeriod.ALL to listOf(routes, vScale))
        presenterTestOf(presenter()) {
            awaitUntil { it.pyramids.isNotEmpty() }.eventSink(ClimbingPyramidEvent.SelectPeriod(PyramidPeriod.ALL))
            val all = awaitUntil { it.period == PyramidPeriod.ALL && it.pyramids.size == 2 }
            assertEquals(listOf(PyramidKind.ROUTES, PyramidKind.BOULDERS), all.kinds)
            assertEquals(listOf(PyramidPeriod.YEAR, PyramidPeriod.ALL), periods)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun tappingAGradeListsItsRoutesAndARouteOpens() = runTest {
        served = mapOf(PyramidPeriod.YEAR to listOf(routes))
        presenterTestOf(presenter()) {
            awaitUntil { it.pyramids.isNotEmpty() }.eventSink(ClimbingPyramidEvent.SelectGrade("5.11c"))
            val tapped = awaitUntil { it.shownGrade != null }
            assertEquals(listOf("Return of Chris Snyder", "Kaleidoscope"), tapped.shownGrade?.routes?.map { it.route.name })
            val uri = tapped.shownGrade!!.routes.first().route.uri.value
            tapped.eventSink(ClimbingPyramidEvent.OpenRoute(uri))
            assertEquals(RouteScreen(uri), navigator.awaitNextScreen())
            tapped.eventSink(ClimbingPyramidEvent.SelectGrade("5.11c"))
            assertNull(awaitUntil { it.grade == null }.shownGrade, "a second tap closes it")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun severalSystemsShowTheOneWithMostSendsAndOfferTheOthers() = runTest {
        served = mapOf(PyramidPeriod.YEAR to listOf(routes, font, vScale))
        presenterTestOf(presenter()) {
            awaitUntil { it.pyramids.isNotEmpty() }.eventSink(ClimbingPyramidEvent.SelectKind(PyramidKind.BOULDERS))
            val boulders = awaitUntil { it.shownKind == PyramidKind.BOULDERS }
            assertTrue(boulders.offersSystems)
            assertEquals(listOf(GradeSystem.V_SCALE, GradeSystem.FONT), boulders.systems)
            assertEquals(GradeSystem.V_SCALE, boulders.shown?.gradeSystem)
            boulders.eventSink(ClimbingPyramidEvent.SelectSystem(GradeSystem.FONT))
            assertEquals("6C", awaitUntil { it.system == GradeSystem.FONT }.shown?.hardest)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
