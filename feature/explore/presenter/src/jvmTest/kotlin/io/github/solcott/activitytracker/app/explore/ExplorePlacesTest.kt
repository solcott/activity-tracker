package io.github.solcott.activitytracker.app.explore

import co.touchlab.kermit.Logger
import com.slack.circuit.test.CircuitReceiveTurbine
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.MapBounds
import io.github.solcott.activitytracker.app.MapViewport
import io.github.solcott.activitytracker.app.TestAmenities
import io.github.solcott.activitytracker.app.awaitUntil
import io.github.solcott.activitytracker.app.browse.BrowseStart
import io.github.solcott.activitytracker.app.browse.MapBrowseEvent
import io.github.solcott.activitytracker.app.browse.NameScope
import io.github.solcott.activitytracker.app.presenterTestOf
import io.github.solcott.activitytracker.app.segment.BrowseSport
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.site.SiteScreen
import io.github.solcott.activitytracker.app.testProfiles
import io.github.solcott.activitytracker.data.amenities.AmenityRepository
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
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
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SearchPathNames
import io.github.solcott.activitytracker.lexicon.app.SearchSegments
import io.github.solcott.activitytracker.lexicon.app.SearchSiteNames
import io.github.solcott.activitytracker.lexicon.app.SearchSites
import io.github.solcott.activitytracker.lexicon.app.SegmentRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.location.FakeLocationTracker
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.LocationSample
import io.github.solcott.activitytracker.location.LocationTracker
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.TrackerPlaceLocator
import io.github.solcott.activitytracker.location.UnsupportedLocationTracker
import io.github.solcott.activitytracker.location.pointE7
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.hasAnswer
import io.github.solcott.uistate.hasLoaded
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/** Explore (places/explore): every kind of place in one list and one name search, the kind chips, and the place chosen. */
class ExplorePlacesTest {
    private val alice = Did("did:plc:alice")
    private val carol = Did("did:plc:carol")
    private val centre = GeoPoint(44.4759, -73.2121)

    private fun lngEast(east: Double) = centre.lng + east / (111_320.0 * cos(Math.toRadians(centre.lat)))

    /** A 1 km run north from a point [east] metres east of the centre. */
    private fun trail(rkey: String, name: String, east: Double) =
        SegmentView(
            AtUri.of(carol, Nsid.FEED_SEGMENT, rkey),
            cid = Cid("bafy$rkey"),
            creator = ProfileViewBasic(did = carol, handle = Handle("carol.test")),
            record =
                SegmentRecord(
                    name,
                    sport = "run",
                    line =
                        SegmentGeometry.encodePolyline(
                            listOf(GeoPoint(centre.lat, lngEast(east)), GeoPoint(centre.lat + 0.009, lngEast(east))),
                        ),
                    source = "athlete",
                    license = "CC0-1.0",
                    createdAt = Instant.parse("2026-10-01T00:00:00Z"),
                ),
            distanceMeters = 1000,
        )

    private fun site(rkey: String, name: String, east: Double, kind: String = SiteKind.DIVE) =
        SiteView(
            AtUri.of(carol, Nsid.FEED_SITE, rkey),
            cid = Cid("bafy$rkey"),
            creator = ProfileViewBasic(did = carol, handle = Handle("carol.test")),
            kind = kind,
            record =
                SiteRecord(
                    kind = kind,
                    name = name,
                    lat = e7(centre.lat),
                    lng = e7(lngEast(east)),
                    radius = 150,
                    source = "osm",
                    license = "ODbL-1.0",
                    createdAt = Instant.parse("2026-10-01T00:00:00Z"),
                ),
        )

    private val loop = trail("3kloop", "Butler Loop", 100.0)
    private val climb = trail("3kclimb", "Far Climb", 3_000.0)
    private val wreck = site("3kwreck", "General Butler", 500.0)
    private val crag = site("3kcrag", "Lone Rock", 1_500.0, SiteKind.CRAG)
    private val elsewhere = site("3kelse", "Butler", 200_000.0)

    private val requests = mutableListOf<Pair<String, Map<String, List<String>>>>()
    private val amenities = TestAmenities()

    /** Whether the site queries fail. */
    private var sitesFail = false

    /** The site name search's second page, when it has one. */
    private var moreSites = emptyList<SiteView>()

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                val path = request.url.encodedPath.removePrefix("/xrpc/")
                val params = request.url.parameters.entries().associate { it.key to it.value }
                if (path.startsWith("app.activitytracker.feed.search")) requests += path to params
                val q = params["q"]?.single()?.lowercase().orEmpty()
                when (path) {
                    "com.atproto.server.getServiceAuth" -> respond("""{"token":"service-jwt"}""", headers = json)
                    Nsid.FEED_SEARCH_SEGMENTS ->
                        respond(
                            AtJson.encodeToString(SearchSegments.Output.serializer(), SearchSegments.Output(listOf(climb, loop))),
                            headers = json,
                        )
                    Nsid.FEED_SEARCH_PATH_NAMES -> {
                        val found = listOf(loop, climb).filter { q in it.record.name.lowercase() }
                        val output = SearchPathNames.Output(found.map { SearchPathNames.Result(group = listOf(it)) })
                        respond(AtJson.encodeToString(SearchPathNames.Output.serializer(), output), headers = json)
                    }
                    Nsid.FEED_SEARCH_SITES ->
                        if (sitesFail) respond("", HttpStatusCode.InternalServerError)
                        else {
                            val output = SearchSites.Output(listOf(crag, wreck).filter { it.kind in params["kinds"].orEmpty() })
                            respond(AtJson.encodeToString(SearchSites.Output.serializer(), output), headers = json)
                        }
                    Nsid.FEED_SEARCH_SITE_NAMES -> {
                        val pool = if (params["minLat"] == null) listOf(elsewhere, wreck, crag) else listOf(wreck, crag)
                        val output =
                            if (params["cursor"] != null) SearchSiteNames.Output(moreSites)
                            else
                                SearchSiteNames.Output(
                                    pool.filter { q in it.record.name.lowercase() },
                                    cursor = "more".takeIf { moreSites.isNotEmpty() },
                                )
                        respond(AtJson.encodeToString(SearchSiteNames.Output.serializer(), output), headers = json)
                    }
                    Nsid.FEED_SEARCH_AMENITIES -> respond(amenities.boxBody(request.url.encodedQuery), headers = json)
                    Nsid.FEED_GET_AUTHOR_ACTIVITIES ->
                        respond(
                            AtJson.encodeToString(GetAuthorActivities.Output.serializer(), GetAuthorActivities.Output(emptyList())),
                            headers = json,
                        )
                    else -> respond("", HttpStatusCode.NotFound)
                }
            },
        ) {
            expectSuccess = false
        }

    private val navigator = FakeNavigator(ExploreScreen)

    private fun e7(degrees: Double) = (degrees * 1e7).roundToInt()

    private fun viewport(halfSpan: Double = 0.05, at: GeoPoint = centre) =
        MapViewport(
            minLat = e7(at.lat - halfSpan),
            minLng = e7(at.lng - halfSpan),
            maxLat = e7(at.lat + halfSpan),
            maxLng = e7(at.lng + halfSpan),
            centerLat = e7(at.lat),
            centerLng = e7(at.lng),
        )

    private fun names(state: ExploreState) = state.areaPlaces.map { it.place.sortName }

    private fun found(state: ExploreState) = state.results.items.map { it.sortName }

    private val ExploreState.areaLoaded
        get() = area.hasLoaded && area.status is LoadStatus.Idle

    private val ExploreState.resultsAnswered
        get() = results.hasAnswer && results.refresh is LoadStatus.Idle

    private fun asked(nsid: String) = requests.count { it.first == nsid }

    private suspend fun test(
        tracker: LocationTracker =
            FakeLocationTracker(
                listOf(
                    LocationSample(
                        centre.lat,
                        centre.lng,
                        altitude = null,
                        speed = null,
                        accuracy = null,
                        time = Instant.parse("2026-11-04T12:00:00Z"),
                    ),
                ),
            ),
        block: suspend CircuitReceiveTurbine<ExploreState>.() -> Unit,
    ) {
        val (db, _, clients) = signedInTestSession(http, did = alice)
        presenterTestOf(
            {
                ExplorePresenter(
                    navigator,
                    SegmentRepository(clients),
                    SiteRepository(clients),
                    FeedRepository(db, clients, LocalLikes(), Logger),
                    TrackerPlaceLocator(tracker),
                    UnitsRepository(testProfiles(clients), Logger, UnitSystem.Metric),
                    AmenityRepository(clients),
                    Clock.System,
                )
            },
            block = block,
        )
    }

    /** Waits for the map to be placed, reports [viewport], and waits for its places. */
    private suspend fun CircuitReceiveTurbine<ExploreState>.browse(viewport: MapViewport = viewport()): ExploreState {
        awaitUntil { it.browse.start == BrowseStart.Placed }.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport))
        return awaitUntil { it.areaLoaded }
    }

    @Test
    fun anAreaListsEveryKindOfPlaceNearestFirstAndMarksItsSites() = runTest {
        test {
            val loaded = browse()
            assertNull(loaded.kind, "All to begin with")
            assertEquals(listOf("Butler Loop", "General Butler", "Lone Rock", "Far Climb"), names(loaded))
            assertEquals(listOf(wreck, crag).map { it.uri.value }.toSet(), loaded.browse.placeMarks.map { it.uri }.toSet())
            assertEquals(4, loaded.browse.mapLines.size, "two trails and two outlines")
            assertFalse(loaded.offersFilters, "no sport to choose among sites")

            loaded.eventSink(loaded.openEvent(ExplorePlace.Site(wreck)))
            assertEquals(SiteScreen(wreck.uri.value), navigator.awaitNextScreen())
            loaded.eventSink(ExploreEvent.Open(loop.uri))
            assertEquals(SegmentScreen(loop.uri.value), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aKindReadsOnlyItsOwnPlaces() = runTest {
        test {
            val all = browse()
            assertEquals(1, asked(Nsid.FEED_SEARCH_SEGMENTS))
            all.eventSink(ExploreEvent.KindChanged(ExploreKind.CRAGS))
            assertEquals(emptyList(), names(awaitUntil { it.kind == ExploreKind.CRAGS }), "the last kind's places go at once")
            assertEquals(listOf("Lone Rock"), names(awaitUntil { it.areaLoaded }))
            assertEquals(listOf(SiteKind.CRAG), requests.last { it.first == Nsid.FEED_SEARCH_SITES }.second["kinds"])
            assertEquals(1, asked(Nsid.FEED_SEARCH_SEGMENTS), "no trail is asked for")

            val sites = asked(Nsid.FEED_SEARCH_SITES)
            all.eventSink(ExploreEvent.KindChanged(ExploreKind.TRAILS))
            assertEquals(listOf("Butler Loop", "Far Climb"), names(awaitUntil { it.kind == ExploreKind.TRAILS && it.areaLoaded }))
            assertEquals(sites, asked(Nsid.FEED_SEARCH_SITES), "no site is asked for")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSportNarrowsTrailsAloneAndIsThereOnComingBack() = runTest {
        test {
            browse().eventSink(ExploreEvent.KindChanged(ExploreKind.TRAILS))
            val trails = awaitUntil { it.kind == ExploreKind.TRAILS && it.areaLoaded }
            trails.eventSink(ExploreEvent.SportChanged(BrowseSport.RIDE))
            awaitUntil { it.filter.sport == BrowseSport.RIDE && it.areaLoaded }
            trails.eventSink(ExploreEvent.KindChanged(null))
            val all = awaitUntil { it.kind == null && it.areaLoaded }
            assertEquals(4, names(all).size, "the sport narrows nothing under All")
            trails.eventSink(ExploreEvent.KindChanged(ExploreKind.TRAILS))
            assertEquals(BrowseSport.RIDE, awaitUntil { it.kind == ExploreKind.TRAILS }.filter.sport)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anAreaHalfReadHasFailedAndRetryReadsItAgain() = runTest {
        sitesFail = true
        test {
            awaitUntil { it.browse.start == BrowseStart.Placed }.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport()))
            val failed = awaitUntil { it.area.status is LoadStatus.Failed }
            assertFalse(failed.area.hasLoaded, "the trails alone never pass for the area")
            sitesFail = false
            failed.eventSink(ExploreEvent.Retry)
            assertEquals(4, names(awaitUntil { it.areaLoaded }).size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aNameSearchMergesBothByHowWellTheyMatch() = runTest {
        moreSites = listOf(site("3kmore", "Old Butler Quarry", 900.0))
        test {
            val loaded = browse()
            loaded.browse.eventSink(MapBrowseEvent.ScopeChanged(NameScope.Everywhere))
            loaded.browse.query.edit { append("butler") }
            val first = awaitUntil { it.resultsAnswered && it.results.items.isNotEmpty() }
            assertEquals(
                listOf("Butler", "Butler Loop", "General Butler"),
                found(first),
                "the whole name, its start, then a word's start, however far",
            )
            first.eventSink(ExploreEvent.LoadMore)
            val more = awaitUntil { it.results.items.size == 4 }
            assertEquals("Old Butler Quarry", found(more).last())
            assertEquals(1, asked(Nsid.FEED_SEARCH_PATH_NAMES), "the trails had no second page")
            assertEquals(listOf("more"), requests.last { it.first == Nsid.FEED_SEARCH_SITE_NAMES }.second["cursor"])
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSiteFoundOutOfViewIsFramedThenOpened() = runTest {
        test {
            val loaded = browse()
            val opening = loaded.browse.camera
            loaded.browse.eventSink(MapBrowseEvent.ScopeChanged(NameScope.Everywhere))
            loaded.browse.query.edit { append("butler") }
            val results = awaitUntil { it.resultsAnswered && it.results.items.isNotEmpty() }
            results.eventSink(ExploreEvent.TapRow(elsewhere.uri))
            val framed = awaitUntil { it.browse.selected == elsewhere.uri && it.browse.camera != opening }
            val at = pointE7(elsewhere.record.lat, elsewhere.record.lng)
            assertEquals(MapBounds.of(listOf(at)), framed.browse.camera?.bounds)
            assertNull(framed.chosen?.metersAway, "a name result's card doesn't say how far")
            navigator.expectNoGoToEvents()
            framed.eventSink(ExploreEvent.TapRow(elsewhere.uri))
            assertEquals(SiteScreen(elsewhere.uri.value), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theChosenPlaceStaysWhileTheMapMovesOffIt() = runTest {
        test {
            val loaded = browse()
            loaded.browse.eventSink(MapBrowseEvent.Select(wreck.uri))
            val chosen = awaitUntil { it.chosen != null }
            val away = assertNotNull(chosen.chosen?.metersAway)
            assertTrue(away in 498..502, "$away m east of the centre")
            assertTrue(chosen.isSelected(ExplorePlace.Site(wreck)))
            assertNotNull(chosen.selection(UnitSystem.Metric))

            chosen.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport(at = GeoPoint(centre.lat, lngEast(3_000.0)))))
            val moved = awaitUntil { it.areaLoaded && it.chosen?.metersAway != away }
            assertEquals(wreck.uri, moved.chosen?.place?.key)
            assertTrue(moved.browse.placeMarks.any { it.uri == wreck.uri.value }, "still marked on the map")

            moved.eventSink(ExploreEvent.KindChanged(ExploreKind.TRAILS))
            assertNull(awaitUntil { it.kind == ExploreKind.TRAILS }.chosen)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun typingDropsTheChosenPlace() = runTest {
        test {
            val loaded = browse()
            loaded.browse.eventSink(MapBrowseEvent.Select(wreck.uri))
            awaitUntil { it.chosen != null }.browse.query.edit { append("lone") }
            assertNull(awaitUntil { it.browse.selected == null }.chosen)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun withoutAMapANameSearchLooksEverywhereByMatchAlone() = runTest {
        test(UnsupportedLocationTracker()) {
            val state = awaitUntil { it.browse.start != BrowseStart.Locating }
            assertFalse(state.browse.hasArea)
            state.browse.query.edit { append("rock") }
            assertEquals(listOf("Lone Rock"), found(awaitUntil { it.resultsAnswered && it.results.items.isNotEmpty() }))
            assertEquals(setOf("q", "kinds"), requests.single { it.first == Nsid.FEED_SEARCH_SITE_NAMES }.second.keys)
            assertEquals(setOf("q"), requests.single { it.first == Nsid.FEED_SEARCH_PATH_NAMES }.second.keys)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** places/amenities: Dive sites asks for dive centres and slipways at street zoom, as marks only. */
    @Test
    fun diveSitesDrawDiveCentresAndSlipwaysAtStreetZoom() = runTest {
        amenities.inBox =
            listOf(TestAmenities.view("n1", AmenityKind.DIVE_CENTRE, lat = centre.lat, lng = centre.lng + 0.005, name = "Blue Water"))
        test {
            awaitUntil { it.browse.start == BrowseStart.Placed }.eventSink(ExploreEvent.KindChanged(ExploreKind.DIVE_SITES))
            awaitUntil { it.kind == ExploreKind.DIVE_SITES }.browse.eventSink(MapBrowseEvent.ViewportChanged(viewport(halfSpan = 0.02)))
            val zoomed = awaitUntil { it.areaLoaded && it.browse.amenities.isNotEmpty() }
            assertEquals(listOf("General Butler"), names(zoomed), "never listed")
            val kinds = amenities.boxes.last().split('&').filter { it.startsWith("kinds=") }.map { it.removePrefix("kinds=") }
            assertEquals(ExploreAmenities.diveSites.sorted(), kinds.sorted())
            val centreRow = zoomed.browse.amenities.single()
            zoomed.browse.eventSink(zoomed.browse.selectAmenityEvent(centreRow.id))
            assertEquals(centreRow, awaitUntil { it.browse.selectedAmenity != null }.selection(UnitSystem.Metric)?.amenity)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
