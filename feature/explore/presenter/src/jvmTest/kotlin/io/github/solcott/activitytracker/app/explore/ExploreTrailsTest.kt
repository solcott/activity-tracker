package io.github.solcott.activitytracker.app.explore

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withCompositionLocals
import co.touchlab.kermit.Logger
import com.slack.circuit.retained.LocalRetainedStateRegistry
import com.slack.circuit.retained.RetainedStateRegistry
import com.slack.circuit.test.CircuitReceiveTurbine
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.MapBounds
import io.github.solcott.activitytracker.app.MapViewport
import io.github.solcott.activitytracker.app.TestAmenities
import io.github.solcott.activitytracker.app.amenity.AmenityGlyph
import io.github.solcott.activitytracker.app.awaitUntil
import io.github.solcott.activitytracker.app.browse.BrowseStart
import io.github.solcott.activitytracker.app.browse.MapBrowseEvent
import io.github.solcott.activitytracker.app.browse.NameScope
import io.github.solcott.activitytracker.app.presenterTestOf
import io.github.solcott.activitytracker.app.segment.BrowseRow
import io.github.solcott.activitytracker.app.segment.BrowseSecondRow
import io.github.solcott.activitytracker.app.segment.BrowseSport
import io.github.solcott.activitytracker.app.segment.PathScreen
import io.github.solcott.activitytracker.app.segment.SegmentBrowseTexts
import io.github.solcott.activitytracker.app.segment.SegmentGroupRow
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.segment.SnowKind
import io.github.solcott.activitytracker.app.segment.SurfaceClass
import io.github.solcott.activitytracker.app.segment.TrailRating
import io.github.solcott.activitytracker.app.testProfiles
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.amenities.AmenityRepository
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.data.rivers.RiverVerdict
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.AmenityDetails
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.GetPaths
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.PathView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.RiverView
import io.github.solcott.activitytracker.lexicon.app.SearchPathNames
import io.github.solcott.activitytracker.lexicon.app.SearchSegments
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.lexicon.app.TrailSacScale
import io.github.solcott.activitytracker.lexicon.app.TrailSurface
import io.github.solcott.activitytracker.lexicon.app.TrailSurfaces
import io.github.solcott.activitytracker.lexicon.app.groupKey
import io.github.solcott.activitytracker.lexicon.app.snow
import io.github.solcott.activitytracker.location.FakeLocationTracker
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.LocationSample
import io.github.solcott.activitytracker.location.LocationTracker
import io.github.solcott.activitytracker.location.PlaceLocator
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.TrackMath
import io.github.solcott.activitytracker.location.TrackerPlaceLocator
import io.github.solcott.activitytracker.location.UnsupportedLocationTracker
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.hasAnswer
import io.github.solcott.uistate.hasLoaded
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest

/**
 * Explore's trails and roads (places/explore, segments/segment-browse): where it opens, the area's runs nearest first, their filters, and
 * name search with its scope. What it does with every kind together is [ExplorePlacesTest]'s.
 */
@Suppress("LargeClass") // Every filter, list and map of trails, the whitewater sections' rows among them, over one fake AppView.
class ExploreTrailsTest {
    private val alice = Did("did:plc:alice")
    private val carol = Did("did:plc:carol")

    /** Burlington, Vermont: where the map's centre sits. */
    private val centre = GeoPoint(44.4759, -73.2121)

    /** A 1 km run north from a point [east] metres east of the centre, or a lift. */
    private fun segment(rkey: String, name: String, east: Double, sport: String = "run", kind: String? = null): SegmentView {
        val lng = centre.lng + east / (111_320.0 * kotlin.math.cos(Math.toRadians(centre.lat)))
        val line = SegmentGeometry.encodePolyline(listOf(GeoPoint(centre.lat, lng), GeoPoint(centre.lat + 0.009, lng)))
        return SegmentView(
            AtUri.of(carol, Nsid.FEED_SEGMENT, rkey),
            cid = Cid("bafy$rkey"),
            creator = ProfileViewBasic(did = carol, handle = Handle("carol.test")),
            record =
                SegmentRecord(
                    name,
                    sport = sport,
                    line = line,
                    source = "athlete",
                    license = "CC0-1.0",
                    createdAt = Instant.parse("2026-10-01T00:00:00Z"),
                    kind = kind,
                ),
            distanceMeters = 1000,
        )
    }

    private val far = segment("3kf", "Far Climb", 3000.0)
    private val near = segment("3kn", "Near Loop", 100.0)
    private val lift = segment("3kl", "Summit Chair", 500.0, sport = "alpine", kind = SegmentKind.LIFT)
    private val hogback = segment("3kh", "Hogback Climb", 200.0)

    /** Near Loop the other way as a ride: in Near Loop's segment group (segments/segment-groups). */
    private val nearRide =
        segment("3kr", "Near Loop", 100.0, sport = "ride").let { it.copy(group = near.uri, record = it.record.copy(line = reversed(it))) }

    private fun reversed(segment: SegmentView) =
        SegmentGeometry.encodePolyline(SegmentGeometry.decodePolyline(segment.record.line)!!.reversed())

    /** The trails and roads the AppView serves (segments/segment-paths). */
    private var trails = emptyList<PathView>()

    /** The area the AppView serves; the search requests, by method. */
    private var area = listOf(far, near, lift)
    private val requests = mutableListOf<Pair<String, Map<String, List<String>>>>()
    /** Holds the area's answers until completed, while set. */
    private var areaGate: CompletableDeferred<Unit>? = null
    private var latest = emptyList<ActivityView>()

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                val path = request.url.encodedPath.removePrefix("/xrpc/")
                val params = request.url.parameters.entries().associate { it.key to it.value }
                when (path) {
                    "com.atproto.server.getServiceAuth" -> respond("""{"token":"service-jwt"}""", headers = json)
                    Nsid.FEED_SEARCH_SEGMENTS -> {
                        requests += path to params
                        areaGate?.await()
                        val sports = params["sports"] ?: params["sport"]
                        val shown = area.filter { sports == null || it.record.sport in sports }
                        respond(AtJson.encodeToString(SearchSegments.Output.serializer(), SearchSegments.Output(shown)), headers = json)
                    }
                    Nsid.FEED_SEARCH_PATH_NAMES -> {
                        requests += path to params
                        val q = params.getValue("q").single()
                        val sports = params["sports"] ?: params["sport"]
                        val found =
                            // As the area serves them, so a segment on a path carries it.
                            (listOf(hogback, near) + area.filter { it.group != null } + far)
                                .map { s -> area.find { it.uri == s.uri } ?: s }
                                .filter { q.lowercase() in it.record.name.lowercase() && (sports == null || it.record.sport in sports) }
                        val pathed = trails.filter { trail ->
                            found.any { trail.uri in it.paths } || q.lowercase() in trail.name.lowercase()
                        }
                        val results =
                            pathed.map { SearchPathNames.Result(path = it) } +
                                found
                                    .filter { it.paths.isEmpty() }
                                    .groupBy { it.groupKey }
                                    .values
                                    .map { SearchPathNames.Result(group = it) }
                        respond(
                            AtJson.encodeToString(SearchPathNames.Output.serializer(), SearchPathNames.Output(results)),
                            headers = json,
                        )
                    }
                    Nsid.FEED_SEARCH_AMENITIES -> respond(places.boxBody(request.url.encodedQuery), headers = json)
                    Nsid.FEED_GET_PATHS -> {
                        val asked = params["uris"].orEmpty()
                        val output = GetPaths.Output(trails.filter { it.uri.value in asked })
                        respond(AtJson.encodeToString(GetPaths.Output.serializer(), output), headers = json)
                    }
                    Nsid.FEED_GET_AUTHOR_ACTIVITIES ->
                        respond(
                            AtJson.encodeToString(GetAuthorActivities.Output.serializer(), GetAuthorActivities.Output(latest)),
                            headers = json,
                        )
                    else -> respond("", HttpStatusCode.NotFound)
                }
            },
        ) {
            expectSuccess = false
        }

    private val navigator = FakeNavigator(ExploreScreen)

    /** The area's amenities (places/amenities). */
    private val places = TestAmenities()

    /** A box of [halfSpan] degrees either side of the centre, as the map reports it. */
    private fun viewport(halfSpan: Double = 0.02) =
        MapViewport(
            minLat = e7(centre.lat - halfSpan),
            minLng = e7(centre.lng - halfSpan),
            maxLat = e7(centre.lat + halfSpan),
            maxLng = e7(centre.lng + halfSpan),
            centerLat = e7(centre.lat),
            centerLng = e7(centre.lng),
        )

    private fun e7(degrees: Double) = (degrees * 1e7).roundToInt()

    private fun names(state: ExploreState) =
        state.rows.map {
            when (val row = it.row) {
                is BrowseRow.Path -> row.path.name
                is BrowseRow.Group -> row.group.shown.record.name
            }
        }

    /** The area's rows, each with how far away it is. */
    private val ExploreState.rows: List<Row>
        get() = areaPlaces.map { Row((it.place as ExplorePlace.Trail).row, it.metersAway) }

    private data class Row(val row: BrowseRow, val metersAway: Int?)

    /** The name results' rows. */
    private val ExploreState.found: List<BrowseRow>
        get() = results.items.map { (it as ExplorePlace.Trail).row }

    private fun ExploreState.tapRowEvent(row: BrowseRow) = tapRowEvent(ExplorePlace.Trail(row))

    /** A row that is a segment group on no path, as its group. */
    private val BrowseRow.group: SegmentGroupRow
        get() = (this as BrowseRow.Group).group

    private val ExploreState.areaLoaded
        get() = area.hasLoaded && area.status is LoadStatus.Idle

    private val ExploreState.resultsAnswered
        get() = results.hasAnswer && results.refresh is LoadStatus.Idle

    private suspend fun test(
        tracker: LocationTracker = FakeLocationTracker(listOf(sample())),
        locator: PlaceLocator = TrackerPlaceLocator(tracker),
        clock: Clock = Clock.System,
        around: @Composable (@Composable () -> ExploreState) -> ExploreState = { it() },
        block: suspend CircuitReceiveTurbine<ExploreState>.() -> Unit,
    ) {
        val (db, _, clients) = signedInTestSession(http, did = alice)
        val segments = SegmentRepository(clients)
        val sites = SiteRepository(clients)
        val feed = FeedRepository(db, clients, LocalLikes(), Logger)
        val units = UnitsRepository(testProfiles(clients), Logger, UnitSystem.Metric)
        val places = AmenityRepository(clients)
        presenterTestOf({ around { ExplorePresenter(navigator, segments, sites, feed, locator, units, places, clock) } }) {
            // Trails & roads alone, whose chips offer the sport and the surface.
            awaitItem().eventSink(ExploreEvent.KindChanged(ExploreKind.TRAILS))
            block()
        }
    }

    private fun sample(lat: Double = centre.lat, lng: Double = centre.lng) =
        LocationSample(lat, lng, altitude = null, speed = null, accuracy = null, time = Instant.parse("2026-11-04T12:00:00Z"))

    @Test
    fun opensAtTheLocationAndListsTheAreasRunsNearestFirst() = runTest {
        test {
            val placed = awaitUntil { it.browse.start == BrowseStart.Placed }
            assertEquals(centre.lat, placed.browse.camera?.lat)
            assertFalse(placed.browse.askLocation, "already granted")

            placed.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport()))
            val loaded = awaitUntil { it.areaLoaded }
            assertEquals(listOf("Near Loop", "Far Climb"), names(loaded), "nearest first, no lift")
            assertEquals(listOf(true), loaded.browse.mapLines.filter { it.uri == lift.uri.value }.map { it.lift }, "the lift is on the map")
            assertEquals(3, loaded.browse.mapLines.size)

            loaded.browse.eventSink(MapBrowseEvent.Select(near.uri))
            assertEquals(near.uri, awaitUntil { it.browse.selected != null }.browse.selected)
            loaded.eventSink(ExploreEvent.Open(near.uri))
            assertEquals(SegmentScreen(near.uri.value), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRowTapSelectsThenOpensAndBrowsingAnAreaNeverMovesTheMap() = runTest {
        test {
            val placed = awaitUntil { it.browse.start == BrowseStart.Placed }
            val opening = placed.browse.camera
            placed.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport()))
            val loaded = awaitUntil { it.areaLoaded }

            // Far Climb's line lies east of this view, but every run an area lists crosses the map's own view.
            loaded.eventSink(ExploreEvent.TapRow(far.uri))
            val selected = awaitUntil { it.browse.selected == far.uri }
            assertEquals(opening, selected.browse.camera, "the map stays")
            navigator.expectNoGoToEvents()

            selected.eventSink(ExploreEvent.TapRow(far.uri))
            assertEquals(SegmentScreen(far.uri.value), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun selectingANameResultOutOfViewFramesItsLineWithoutSearchingAgain() = runTest {
        test {
            val placed = awaitUntil { it.browse.start == BrowseStart.Placed }
            placed.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport()))
            awaitUntil { it.areaLoaded }
            placed.browse.eventSink(MapBrowseEvent.ScopeChanged(NameScope.Everywhere))
            placed.browse.query.edit { append("climb") }
            val found = awaitUntil { it.resultsAnswered && it.found.size == 2 }
            val searches = requests.count { it.first == Nsid.FEED_SEARCH_PATH_NAMES }
            val opening = found.browse.camera

            // Hogback Climb is 200 m from the centre, in view: selecting it leaves the map where it is.
            found.eventSink(ExploreEvent.TapRow(hogback.uri))
            assertEquals(opening, awaitUntil { it.browse.selected == hogback.uri }.browse.camera)

            // Far Climb is 3 km east, past the view's edge: the map frames its whole line.
            found.eventSink(ExploreEvent.TapRow(far.uri))
            val framed = awaitUntil { it.browse.selected == far.uri && it.browse.camera != opening }
            val line = SegmentGeometry.decodePolyline(far.record.line)!!
            assertEquals(MapBounds.of(line), framed.browse.camera?.bounds)
            assertEquals((opening?.id ?: 0) + 1, framed.browse.camera?.id)

            framed.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport().copy(centerLng = e7(line.first().lng))))
            testScheduler.advanceUntilIdle()
            assertEquals(searches, requests.count { it.first == Nsid.FEED_SEARCH_PATH_NAMES }, "the search isn't run again")
            assertEquals(listOf("Hogback Climb", "Far Climb"), expectMostRecentItem().found.map { it.group.shown.record.name })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun tooWideAnAreaAsksNothing() = runTest {
        test {
            awaitUntil { it.browse.start == BrowseStart.Placed }.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport(halfSpan = 1.0)))
            val wide = awaitUntil { it.browse.tooWide }
            testScheduler.advanceUntilIdle()
            assertTrue(requests.none { it.first == Nsid.FEED_SEARCH_SEGMENTS })
            assertFalse(wide.area.hasLoaded)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aNewSportGroupDropsTheLastOnesRuns() = runTest {
        test {
            awaitUntil { it.browse.start == BrowseStart.Placed }.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport()))
            val all = awaitUntil { it.areaLoaded }
            val gate = CompletableDeferred<Unit>()
            areaGate = gate
            all.eventSink(ExploreEvent.SportChanged(BrowseSport.RIDE))
            val changing = awaitUntil { it.filter.sport == BrowseSport.RIDE }
            assertEquals(emptyList(), names(changing), "no run segments stay listed")
            assertFalse(changing.area.hasLoaded, "loading, not empty")
            gate.complete(Unit)
            assertEquals(emptyList(), names(awaitUntil { it.areaLoaded }))
            assertEquals(listOf("ride"), requests.last().second["sport"])
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun snowBrowsesEverySnowGroupUntilAKindIsChosen() = runTest {
        val resort = segment("3ks", "Lynx", 300.0, sport = SegmentSportGroup.ALPINE)
        val nordic = segment("3kx", "Lower Loop", 400.0, sport = SegmentSportGroup.NORDIC)
        val sled = segment("3kl", "Rodelbahn", 500.0, sport = SegmentSportGroup.SLED)
        area = listOf(near, resort, nordic, sled)
        test {
            awaitUntil { it.browse.start == BrowseStart.Placed }.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport()))
            val all = awaitUntil { it.areaLoaded }
            all.eventSink(ExploreEvent.SurfaceChanged(SurfaceClass.PAVED))
            awaitUntil { it.filter.surface == SurfaceClass.PAVED }.eventSink(ExploreEvent.SportChanged(BrowseSport.SNOW))
            val snow = awaitUntil { it.filter.sport == BrowseSport.SNOW && it.areaLoaded }
            assertNull(snow.filter.surface, "snow has no surface row")
            assertEquals(BrowseSecondRow.SNOW, snow.filter.secondRow)
            assertEquals(listOf("Lynx", "Lower Loop", "Rodelbahn"), names(snow))
            assertEquals(SegmentSportGroup.snow, requests.last().second["sports"])
            assertNull(requests.last().second["sport"])

            snow.eventSink(ExploreEvent.SnowChanged(SnowKind.NORDIC))
            val nordics = awaitUntil { it.filter.snow == SnowKind.NORDIC && it.areaLoaded }
            assertEquals(listOf("Lower Loop"), names(nordics))
            assertEquals(listOf(SegmentSportGroup.NORDIC), requests.last().second["sport"])

            nordics.eventSink(ExploreEvent.SnowChanged(SnowKind.SLED))
            val sleds = awaitUntil { it.filter.snow == SnowKind.SLED && it.areaLoaded }
            assertEquals(listOf("Rodelbahn"), names(sleds))
            assertEquals(listOf(SegmentSportGroup.SLED), requests.last().second["sport"])

            sleds.eventSink(ExploreEvent.SportChanged(BrowseSport.RUN))
            assertNull(awaitUntil { it.filter.sport == BrowseSport.RUN }.filter.snow, "leaving snow forgets its kind")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun snowmobileBrowsesItsOwnGroupWithNoSecondRow() = runTest {
        val corridor = segment("3kc", "Corridor 7", 300.0, sport = SegmentSportGroup.SNOWMOBILE)
        val resort = segment("3ks", "Lynx", 400.0, sport = SegmentSportGroup.ALPINE)
        area = listOf(near, corridor, resort)
        test {
            awaitUntil { it.browse.start == BrowseStart.Placed }.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport()))
            awaitUntil { it.areaLoaded }.eventSink(ExploreEvent.SportChanged(BrowseSport.SNOWMOBILE))
            val snowmobile = awaitUntil { it.filter.sport == BrowseSport.SNOWMOBILE && it.areaLoaded }
            assertEquals(BrowseSecondRow.NONE, snowmobile.filter.secondRow)
            assertEquals(listOf("Corridor 7"), names(snowmobile), "the resort's runs aren't listed")
            assertEquals(listOf(SegmentSportGroup.SNOWMOBILE), requests.last().second["sport"])
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Motor browses only motor tracks (segments/lap-tracks, segments/segment-browse: Circuits). */
    @Test
    fun motorBrowsesOnlyTheCircuit() = runTest {
        val kart = segment("3kk", "Thunder Kart Circuit", 300.0, sport = SegmentSportGroup.MOTOR, kind = SegmentKind.TRACK)
        val oval = segment("3ko", "Highland High Track", 400.0, sport = SegmentSportGroup.RUN, kind = SegmentKind.TRACK)
        area = listOf(near, kart, oval)
        test {
            awaitUntil { it.browse.start == BrowseStart.Placed }.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport()))
            awaitUntil { it.areaLoaded }.eventSink(ExploreEvent.SportChanged(BrowseSport.MOTOR))
            val motor = awaitUntil { it.filter.sport == BrowseSport.MOTOR && it.areaLoaded }
            assertEquals(BrowseSecondRow.NONE, motor.filter.secondRow)
            assertEquals(listOf("Thunder Kart Circuit"), names(motor))
            assertEquals(listOf(SegmentSportGroup.MOTOR), requests.last().second["sport"])
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSurfaceHidesOtherRowsWithoutLoadingAgain() = runTest {
        fun surfaced(segment: SegmentView, vararg surfaces: Pair<String, Int>) =
            segment.copy(
                trail = TrailAttributes(surfaces = surfaces.map { (surface, percent) -> TrailSurface(surface, percent = percent) }),
            )
        area =
            listOf(
                surfaced(near, TrailSurfaces.PAVED to 100),
                surfaced(hogback, TrailSurfaces.PAVED to 50, TrailSurfaces.DIRT to 50),
                surfaced(far, TrailSurfaces.GRAVEL to 90, TrailSurfaces.PAVED to 10),
            )
        test {
            awaitUntil { it.browse.start == BrowseStart.Placed }.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport()))
            val all = awaitUntil { it.areaLoaded }
            assertEquals(3, names(all).size)
            val loads = requests.count { it.first == Nsid.FEED_SEARCH_SEGMENTS }
            all.eventSink(ExploreEvent.SurfaceChanged(SurfaceClass.PAVED))
            assertEquals(listOf("Near Loop"), names(awaitUntil { it.filter.surface == SurfaceClass.PAVED }))
            all.eventSink(ExploreEvent.SurfaceChanged(SurfaceClass.MIXED))
            assertEquals(listOf("Hogback Climb"), names(awaitUntil { it.filter.surface == SurfaceClass.MIXED }))
            all.eventSink(ExploreEvent.SurfaceChanged(SurfaceClass.UNPAVED))
            assertEquals(listOf("Far Climb"), names(awaitUntil { it.filter.surface == SurfaceClass.UNPAVED }))
            assertEquals(loads, requests.count { it.first == Nsid.FEED_SEARCH_SEGMENTS }, "the surface loads nothing")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aNameSearchLooksInTheAreaThenEverywhere() = runTest {
        test {
            val placed = awaitUntil { it.browse.start == BrowseStart.Placed }
            placed.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport()))
            awaitUntil { it.areaLoaded }
            placed.browse.query.edit { append("hog") }
            val found = awaitUntil { it.resultsAnswered && it.found.isNotEmpty() }
            assertEquals(listOf("Hogback Climb"), found.found.map { it.group.shown.record.name })
            val sent = requests.last { it.first == Nsid.FEED_SEARCH_PATH_NAMES }.second
            assertEquals(listOf("${e7(centre.lat - 0.02)}"), sent["minLat"], "this area")
            assertEquals(listOf("${e7(centre.lat)}"), sent["nearLat"])

            found.browse.query.edit { append("b") }
            val refining = awaitUntil { it.browse.query.text.toString() == "hogb" }
            assertEquals(
                listOf("Hogback Climb"),
                refining.found.map { it.group.shown.record.name },
                "kept until the new query answers",
            )

            refining.browse.eventSink(MapBrowseEvent.SearchEverywhere)
            awaitUntil { it.browse.scope == NameScope.Everywhere && it.resultsAnswered }
            val everywhere = requests.last { it.first == Nsid.FEED_SEARCH_PATH_NAMES }.second
            assertNull(everywhere["minLat"], "no box")
            assertEquals(listOf("${e7(centre.lat)}"), everywhere["nearLat"], "still nearest first")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun withoutAMapANameSearchLooksEverywhereByMatchAlone() = runTest {
        test(UnsupportedLocationTracker()) {
            val state = awaitUntil { it.browse.start != BrowseStart.Locating }
            assertFalse(state.browse.hasArea)
            state.browse.query.edit { append("loop") }
            assertEquals(
                listOf("Near Loop"),
                awaitUntil { it.resultsAnswered && it.found.isNotEmpty() }.found.map { it.group.shown.record.name },
            )
            val sent = requests.single { it.first == Nsid.FEED_SEARCH_PATH_NAMES }.second
            assertEquals(setOf("q"), sent.keys)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** The athlete's latest activity, started at [start]. */
    private fun latestActivityAt(start: GeoPoint) =
        listOf(
            ActivityView(
                uri = AtUri.of(alice, Nsid.FEED_ACTIVITY, "3ka"),
                cid = Cid("bafy3kax"),
                author = ProfileViewBasic(did = alice, handle = Handle("alice.test")),
                record =
                    ActivityRecord(
                        Sport.RUN,
                        startedAt = Instant.parse("2026-11-01T08:00:00Z"),
                        elapsedTime = 1800,
                        createdAt = Instant.parse("2026-11-01T08:00:00Z"),
                        polyline = TrackMath.encodePolyline(listOf(sample(start.lat, start.lng), sample(start.lat + 0.01, start.lng))),
                    ),
                likeCount = 0,
                commentCount = 0,
                indexedAt = Instant.parse("2026-11-01T09:00:00Z"),
            ),
        )

    @Test
    fun aRefusedPermissionOpensAtTheLatestActivity() = runTest {
        val start = GeoPoint(44.4654, -72.6874)
        latest = latestActivityAt(start)
        test(AskingLocationTracker()) {
            val asking = awaitUntil { it.browse.askLocation }
            assertEquals(BrowseStart.Locating, asking.browse.start)
            asking.browse.eventSink(MapBrowseEvent.PermissionResult(granted = false))
            val placed = awaitUntil { it.browse.start == BrowseStart.Placed }
            assertEquals(start.lat, placed.browse.camera?.lat)
            assertEquals(start.lng, placed.browse.camera?.lng)
            assertFalse(placed.browse.askLocation)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun withNowhereToOpenItWaitsForTheAthlete() = runTest {
        test(UnsupportedLocationTracker()) {
            val nowhere = awaitUntil { it.browse.start == BrowseStart.Nowhere }
            assertNull(nowhere.browse.camera)
            nowhere.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport()))
            val loaded = awaitUntil { it.areaLoaded }
            assertEquals(listOf("Near Loop", "Far Climb"), names(loaded))
            assertEquals(BrowseStart.Placed, loaded.browse.start, "the athlete found somewhere")
            cancelAndIgnoreRemainingEvents()
        }
    }

    // The order of a late location and the fallback is MapBrowseLocateTest's (virtual time throughout); these only show the presenter
    // hands browse its locator, so a location answering after the hold still moves the map. The presenter shares runTest's clock while
    // the fallback reads on real threads, so a gate the test opens could land after the limit; the locator answers on that clock instead.

    @Test
    fun aLateLocationMovesAMapThatOpenedAtTheLatestActivity() = runTest {
        latest = latestActivityAt(GeoPoint(44.4654, -72.6874))
        test(locator = LateLocator(centre)) {
            val moved = awaitUntil { it.browse.camera?.lat == centre.lat }
            assertEquals(centre.lng, moved.browse.camera?.lng)
            assertEquals(BrowseStart.Placed, moved.browse.start)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aLateLocationMovesAMapThatOpenedNowhere() = runTest {
        test(locator = LateLocator(centre)) {
            val moved = awaitUntil { it.browse.start == BrowseStart.Placed }
            assertEquals(centre.lat, moved.browse.camera?.lat)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A desktop whose location answers [at] ten (virtual) seconds in: past its one-second hold, inside the late limit. */
    private class LateLocator(private val at: GeoPoint) : PlaceLocator {
        override val hold: Duration = 1.seconds

        override fun permission(): Boolean = true

        override suspend fun here(): GeoPoint {
            delay(10.seconds)
            return at
        }
    }

    /** A phone whose location permission hasn't been asked for yet. */
    private class AskingLocationTracker : LocationTracker {
        override fun hasPermission(): Boolean = false

        override fun updates(): Flow<LocationSample> = emptyFlow()
    }

    @Test
    fun aRoutesSegmentsAreOneRowShownAsTheChosenSport() = runTest {
        area = listOf(far, near, nearRide, lift)
        test {
            awaitUntil { it.browse.start == BrowseStart.Placed }.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport()))
            val loaded = awaitUntil { it.areaLoaded }
            assertEquals(listOf("Near Loop", "Far Climb"), names(loaded), "one row for both of Near Loop's runs")
            val row = loaded.rows.first().row.group
            assertEquals(listOf("ride", "run"), row.sports, "in app order")
            assertTrue(row.bothWays)
            assertEquals(nearRide.uri, row.shown.uri, "the first group's run when every group is shown")
            assertEquals(3, loaded.browse.mapLines.size, "one line for the group")

            loaded.eventSink(ExploreEvent.SportChanged(BrowseSport.RUN))
            val runs = awaitUntil { it.filter.sport == BrowseSport.RUN && it.areaLoaded }
            assertEquals(near.uri, runs.rows.first().row.group.shown.uri)
            assertFalse(runs.rows.first().row.group.bothWays, "only the run, one way")

            runs.eventSink(ExploreEvent.SportChanged(null))
            val all = awaitUntil { it.filter.sport == null && it.areaLoaded }
            all.eventSink(all.tapRowEvent(all.rows.first().row))
            val selected = awaitUntil { it.browse.selected != null }
            assertEquals(nearRide.uri, selected.browse.selected)
            selected.eventSink(selected.tapRowEvent(selected.rows.first().row))
            assertEquals(SegmentScreen(nearRide.uri.value), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRoutesNameResultsAreOneRow() = runTest {
        area = listOf(far, near, nearRide, lift)
        test {
            val placed = awaitUntil { it.browse.start == BrowseStart.Placed }
            placed.browse.eventSink(MapBrowseEvent.ScopeChanged(NameScope.Everywhere))
            placed.browse.query.edit { append("loop") }
            val found = awaitUntil { it.resultsAnswered && it.found.isNotEmpty() }
            assertEquals(1, found.found.size)
            assertEquals(setOf(near.uri, nearRide.uri), found.found.single().group.members.map { it.uri }.toSet())
            assertEquals(1, found.browse.mapLines.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private val loop =
        PathView(
            AtUri.of(Did("did:plc:importer"), Nsid.FEED_PATH, "loop"),
            cid = Cid("bafyloop"),
            kind = PathKind.TRAIL,
            name = "Loop Trail",
            lines = listOf(near.record.line),
            lengthMeters = 1000,
            source = "osm",
            license = "ODbL-1.0",
            sports = listOf("ride", "run"),
            groupCount = 1,
        )

    @Test
    fun segmentsOnATrailAreItsRowAndOpenItsPage() = runTest {
        trails = listOf(loop)
        area = listOf(far, near.copy(paths = listOf(loop.uri)), nearRide.copy(paths = listOf(loop.uri)), lift)
        test {
            awaitUntil { it.browse.start == BrowseStart.Placed }.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport()))
            val loaded = awaitUntil { it.areaLoaded }
            assertEquals(listOf("Loop Trail", "Far Climb"), names(loaded), "the trail, then a segment on no path")
            val trail = loaded.rows.first().row as BrowseRow.Path
            assertEquals(1, trail.groups.size, "both of Near Loop's runs as one group on it")
            assertTrue(loaded.browse.mapLines.any { it.uri == loop.uri.value }, "the map draws the trail's line")
            loaded.eventSink(loaded.tapRowEvent(trail))
            val selected = awaitUntil { it.browse.selected == loop.uri }
            selected.eventSink(selected.tapRowEvent(trail))
            assertEquals(PathScreen(loop.uri.value), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Turning an Android phone starts the app's session again, with only what was saved. */
    @Test
    fun turningThePhoneKeepsTheChipsAndTheChosenPlace() = runTest {
        var saveable by mutableStateOf(SaveableStateRegistry(null) { true })
        var shown by mutableStateOf(true)
        var last: ExploreState? = null
        test(
            around = { presenter ->
                if (shown) {
                    withCompositionLocals(
                        LocalRetainedStateRegistry provides remember { RetainedStateRegistry() },
                        LocalSaveableStateRegistry provides saveable,
                    ) {
                        presenter().also { last = it }
                    }
                } else {
                    // While the activity is gone.
                    checkNotNull(last).copy(chosen = null, kind = null)
                }
            },
        ) {
            awaitUntil { it.browse.start == BrowseStart.Placed }.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport()))
            val loaded = awaitUntil { it.areaLoaded }
            loaded.browse.eventSink(MapBrowseEvent.ScopeChanged(NameScope.Everywhere))
            loaded.eventSink(ExploreEvent.SportChanged(BrowseSport.RUN))
            val narrowed = awaitUntil { it.areaLoaded && it.filter.sport == BrowseSport.RUN && it.rows.isNotEmpty() }
            narrowed.eventSink(narrowed.tapRowEvent(narrowed.rows.first().row))
            awaitUntil { it.chosen != null }

            val saved = saveable.performSave()
            shown = false
            awaitUntil { it.kind == null }
            saveable = SaveableStateRegistry(saved) { true }
            shown = true
            val turned = awaitUntil { it.kind == ExploreKind.TRAILS && it.chosen == null && it.browse.start == BrowseStart.Placed }
            turned.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport()))
            val back = awaitUntil { it.areaLoaded && it.chosen != null }
            assertEquals(ExploreKind.TRAILS, back.kind)
            assertEquals(BrowseSport.RUN, back.filter.sport)
            assertEquals(NameScope.Everywhere, back.browse.scope)
            assertEquals(near.uri, back.chosen?.place?.key)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** The area reads only some of a long trail's segments, so its nearest point can lie on one it didn't read. */
    @Test
    fun aTrailIsAsFarAwayInItsRowAsOnItsCard() = runTest {
        val long = loop.copy(lines = listOf(far.record.line, near.record.line))
        trails = listOf(long)
        area = listOf(far.copy(paths = listOf(long.uri)))
        test {
            awaitUntil { it.browse.start == BrowseStart.Placed }.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport()))
            val loaded = awaitUntil { it.areaLoaded }
            val away = assertNotNull(loaded.rows.single().metersAway)
            assertTrue(away < 1000, "by its nearest line, not the 3 km to the segment read: $away m")
            loaded.eventSink(loaded.tapRowEvent(loaded.rows.single().row))
            assertEquals(away, awaitUntil { it.chosen != null }.chosen?.metersAway)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aTrailFoundByNameOpensWithTheChosenSport() = runTest {
        trails = listOf(loop)
        area = listOf(far, near.copy(paths = listOf(loop.uri)), lift)
        test {
            val placed = awaitUntil { it.browse.start == BrowseStart.Placed }
            placed.browse.eventSink(MapBrowseEvent.ScopeChanged(NameScope.Everywhere))
            placed.eventSink(ExploreEvent.SportChanged(BrowseSport.RUN))
            placed.browse.query.edit { append("loop") }
            val found = awaitUntil { it.resultsAnswered && it.found.isNotEmpty() }
            val row = found.found.single() as BrowseRow.Path
            assertEquals(loop.uri, row.key)
            found.eventSink(found.openEvent(ExplorePlace.Trail(row)))
            assertEquals(PathScreen(loop.uri.value, "run"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun linesTakeTheirRatingAndANewSportRatesThemAgain() = runTest {
        // Easy on the MTB scale, Difficult on the SAC scale (segments/trail-ratings).
        val rated = loop.copy(trail = TrailAttributes(mtbScale = 1, sacScale = TrailSacScale.DEMANDING_MOUNTAIN_HIKING))
        trails = listOf(rated)
        area = listOf(far, near.copy(paths = listOf(loop.uri)), lift)
        test {
            awaitUntil { it.browse.start == BrowseStart.Placed }.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport()))
            val all = awaitUntil { it.areaLoaded }
            fun ratings(state: ExploreState) = state.browse.mapLines.associate { it.uri to it.rating }
            assertEquals(
                mapOf(loop.uri.value to TrailRating.EASY, far.uri.value to null, lift.uri.value to null),
                ratings(all),
                "no sport: the trail's first scale; the athlete's segment and the lift unrated",
            )
            assertEquals(TrailRating.EASY, all.rows.first().row.rating, "the row agrees with its line")
            all.eventSink(ExploreEvent.SportChanged(BrowseSport.RUN))
            val runs = awaitUntil { it.filter.sport == BrowseSport.RUN && it.areaLoaded }
            assertEquals(TrailRating.DIFFICULT, ratings(runs)[loop.uri.value], "run reads the SAC scale")
            assertEquals(TrailRating.DIFFICULT, runs.rows.first().row.rating)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** segments/segment-browse, places/amenities: at street zoom the area's amenities are marks, never rows or counted. */
    @Test
    fun zoomedInNearATrailhead() = runTest {
        places.inBox =
            listOf(
                TestAmenities.view(
                    "w1",
                    AmenityKind.PARKING,
                    lat = centre.lat + 0.002,
                    lng = centre.lng,
                    details = AmenityDetails(capacity = 40, fee = true),
                ),
                TestAmenities.view("n2", AmenityKind.TOILETS, lat = centre.lat + 0.003, lng = centre.lng),
            )
        test {
            awaitUntil { it.browse.start == BrowseStart.Placed }.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport(halfSpan = 0.01)))
            val zoomed = awaitUntil { it.areaLoaded && it.browse.amenities.size == 2 }
            assertEquals(2, zoomed.browse.shownAmenityMarks.size)
            assertEquals(listOf("Near Loop", "Far Climb"), names(zoomed), "the list holds only trails and roads")
            assertEquals(AppText.named("map_browse_heading_area", AppText.whole(2)), zoomed.heading)
            val kinds = places.boxes.single().split('&').filter { it.startsWith("kinds=") }.map { it.removePrefix("kinds=") }
            assertEquals(ExploreAmenities.trails.sorted(), kinds.sorted(), "every kind but dive centres and slipways")

            // Tapping the parking mark pins its card: its row, capacity and fee, Directions, and no Open.
            zoomed.browse.eventSink(MapBrowseEvent.Select(near.uri))
            val parking = awaitUntil { it.browse.selected != null }.browse.amenities.first { it.glyph == AmenityGlyph.Parking }
            zoomed.browse.eventSink(zoomed.browse.selectAmenityEvent(parking.id))
            val pinned = awaitUntil { it.browse.selectedAmenity != null }
            assertNull(pinned.browse.selected, "pinning an amenity drops the selected row")
            val card = assertNotNull(pinned.selection(UnitSystem.Metric))
            assertFalse(card.offersOpen)
            assertEquals(parking, card.amenity)
            assertEquals(AppText.named("amenity_directions"), card.openLabel)
            assertTrue(pinned.browse.shownAmenityMarks.single { it.selected }.id == parking.id)

            pinned.browse.eventSink(pinned.browse.clearSelectionEvent)
            assertNull(awaitUntil { it.browse.selectedAmenity == null }.selection(UnitSystem.Metric))
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** segments/segment-browse: zoomed out past 0.05 degrees, no amenity is asked for or drawn. */
    @Test
    fun zoomedOutDrawsNoAmenities() = runTest {
        places.inBox = listOf(TestAmenities.view("w1", AmenityKind.PARKING, lat = centre.lat, lng = centre.lng))
        test {
            val placed = awaitUntil { it.browse.start == BrowseStart.Placed }
            placed.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport(halfSpan = 0.01)))
            awaitUntil { it.browse.amenities.isNotEmpty() }
            val asked = places.boxes.size
            placed.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport(halfSpan = 0.15)))
            val out = awaitUntil { it.browse.amenities.isEmpty() }
            assertTrue(out.browse.shownAmenityMarks.isEmpty())
            testScheduler.advanceUntilIdle()
            assertEquals(asked, places.boxes.size, "a box 0.3 degrees a side asks nothing")
            cancelAndIgnoreRemainingEvents()
        }
    }

    // Whitewater sections (segments/segment-browse).

    private val readAt = Instant.parse("2026-12-15T18:00:00Z")

    private fun clockAt(now: Instant) =
        object : Clock {
            override fun now(): Instant = now
        }

    /** A paddle segment down the canyon, and Westwater Canyon, a section reading runnable 25 minutes before [readAt]. */
    private val canyon = segment("3kww", "Westwater Canyon", 300.0, sport = "paddle").copy(oneWay = true)

    private val westwater =
        PathView(
            AtUri.of(Did("did:plc:importer"), Nsid.FEED_PATH, "westwater"),
            cid = Cid("bafywestwater"),
            kind = PathKind.RIVER,
            name = "Westwater Canyon",
            lines = listOf(canyon.record.line),
            lengthMeters = 27_520,
            source = "osm",
            license = "ODbL-1.0",
            sports = listOf("paddle"),
            groupCount = 4,
            trail = TrailAttributes(whitewaterClass = 3, whitewaterHardest = 4),
            river =
                RiverView(
                    usgsSite = "USGS-09163500",
                    gaugeName = "Colorado River near CO-UT state line",
                    runnableFromLps = 42_475,
                    runnableToLps = 339_802,
                    flowLps = 137_620,
                    observedAt = readAt - 25.minutes,
                    trend = "rising",
                ),
        )

    private fun section() {
        trails = listOf(westwater)
        area = listOf(far, canyon.copy(paths = listOf(westwater.uri)))
    }

    private fun sectionRow(state: ExploreState) =
        state.rows.map { it.row }.filterIsInstance<BrowseRow.Path>().single { it.path.uri == westwater.uri }

    @Test
    fun runnableSection() = runTest {
        section()
        test(clock = clockAt(readAt)) {
            awaitUntil { it.browse.start == BrowseStart.Placed }.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport()))
            val loaded = awaitUntil { it.areaLoaded }
            val row = sectionRow(loaded)
            assertEquals(RiverVerdict.Runnable, row.verdict, "asked of RiverFlow with the clock")
            assertEquals(
                AppText.dotted(
                    AppText.named("river_section"),
                    StatText.distance(27_520.0, UnitSystem.Imperial, 1),
                    AppText.named("river_class", AppText.written("III (IV)")),
                    AppText.named("river_now_runnable"),
                    AppText.count("path_segment_count", 4),
                ),
                SegmentBrowseTexts.details(row, UnitSystem.Imperial),
            )
            assertTrue(loaded.browse.mapLines.single { it.uri == westwater.uri.value }.downstream, "its line carries the chevrons")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun staleReading() = runTest {
        section()
        test(clock = clockAt(readAt + 7.hours)) {
            awaitUntil { it.browse.start == BrowseStart.Placed }.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport()))
            val row = sectionRow(awaitUntil { it.areaLoaded })
            assertNull(row.verdict, "a reading 7 hours old says neither low, runnable nor high")
            val line = SegmentBrowseTexts.details(row, UnitSystem.Imperial)
            assertFalse(AppText.named("river_now_runnable") in parts(line))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun rideFilter() = runTest {
        section()
        places.inBox = listOf(TestAmenities.view("n1", AmenityKind.RAPID, details = AmenityDetails(whitewaterClass = 4)))
        test(clock = clockAt(readAt)) {
            awaitUntil { it.browse.start == BrowseStart.Placed }.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport(halfSpan = 0.01)))
            val all = awaitUntil { it.areaLoaded && it.browse.amenities.isNotEmpty() }
            // A second answer, so the state shows the sport's own request has been answered.
            places.inBox = places.inBox + TestAmenities.view("n2", AmenityKind.PORTAGE, lat = centre.lat + 0.001)
            all.eventSink(ExploreEvent.SportChanged(BrowseSport.RIDE))
            // Ride's own amenity request answers with the second list.
            val ride = awaitUntil { it.filter.sport == BrowseSport.RIDE && it.areaLoaded && it.browse.amenities.size == 2 }
            assertTrue(ride.rows.none { (it.row as? BrowseRow.Path)?.river == true }, "no section is listed")
            val kinds = places.boxes.last().split('&').filter { it.startsWith("kinds=") }.map { it.removePrefix("kinds=") }
            assertTrue(kinds.none { it in ExploreAmenities.river }, "no rapids or river access under Ride")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun paddleListsTheSectionAndItsRapids() = runTest {
        section()
        places.inBox = listOf(TestAmenities.view("n1", AmenityKind.RAPID, details = AmenityDetails(whitewaterClass = 4)))
        test(clock = clockAt(readAt)) {
            awaitUntil { it.browse.start == BrowseStart.Placed }.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport(halfSpan = 0.01)))
            val all = awaitUntil { it.areaLoaded && it.browse.amenities.isNotEmpty() }
            all.eventSink(ExploreEvent.SportChanged(BrowseSport.PADDLE))
            val paddle = awaitUntil { it.filter.sport == BrowseSport.PADDLE && it.areaLoaded && it.rows.isNotEmpty() }
            assertEquals(RiverVerdict.Runnable, sectionRow(paddle).verdict)
            // Paddle asks for the same kinds as All, so the first answer stands.
            assertEquals(ExploreAmenities.trails, ExploreAmenities.of(ExploreKind.TRAILS, listOf("paddle")))
            assertEquals(1, paddle.browse.amenities.size)
            val kinds = places.boxes.last().split('&').filter { it.startsWith("kinds=") }.map { it.removePrefix("kinds=") }
            assertTrue(kinds.containsAll(ExploreAmenities.river), "rapids, put-ins, take-outs and portages under Paddle")
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A dotted line's parts, in order. */
    private fun parts(text: AppText): List<AppText> =
        if (text is AppText.Named && text.name == "text_dot_pair") parts(text.args[0]) + parts(text.args[1]) else listOf(text)
}
