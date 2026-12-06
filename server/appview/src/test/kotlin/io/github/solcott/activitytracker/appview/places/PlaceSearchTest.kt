package io.github.solcott.activitytracker.appview.places

import io.github.solcott.activitytracker.appview.api.XrpcError
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.SearchPlaces
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/** `searchPlaces` over a fake Photon (openspec add-clubs-core design D10). */
class PlaceSearchTest {
    private val requests = mutableListOf<String>()
    private var down = false
    private val photon =
        HttpClient(
            MockEngine { request ->
                requests += request.url.toString()
                if (down) return@MockEngine respond("", HttpStatusCode.BadGateway)
                respond(PHOTON_ANSWER, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            },
        )
    private val alice = Did("did:plc:alice")

    private class TestClock(var now: Instant = Instant.parse("2026-12-01T12:00:00Z")) : Clock {
        override fun now() = now
    }

    @Test
    fun photonAnswersPlacesInTheCountryNamedWithTheirState() = runTest {
        val places = PhotonPlaceSearch(photon, "http://photon.test/", "us").search("draper", 5)
        val url = requests.single()
        assertTrue(
            url.startsWith("http://photon.test/api?") && "countrycode=US" in url && "layer=city" in url && "layer=house" !in url,
            url,
        )
        assertEquals(listOf("Draper, Utah", "Lone Peak, Utah"), places.map { it.name })
        val draper = places.first()
        assertEquals(405_246_000, draper.lat)
        assertEquals(-1_118_638_000, draper.lng)
        val area = assertNotNull(draper.area)
        assertEquals(404_700_000, area.minLat)
        assertEquals(-1_117_900_000, area.maxLng)
        assertNull(places[1].area, "a peak has no extent")
    }

    @Test
    fun answersAreCachedByQueryAndCreditOpenStreetMap() = runTest {
        val views = PlaceSearchViews(PhotonPlaceSearch(photon, "http://photon.test", "us"))
        val first = views.places(alice, SearchPlaces.Params("Draper"))
        val again = views.places(alice, SearchPlaces.Params("  draper "))
        assertEquals(first, again)
        assertEquals(1, requests.size)
        assertEquals(OSM_ATTRIBUTION, first.attribution)
    }

    @Test
    fun eachCallerIsLimitedPerWindow() = runTest {
        val clock = TestClock()
        val views = PlaceSearchViews(PhotonPlaceSearch(photon, "http://photon.test", "us"), clock, perCaller = 2, window = 1.hours)
        views.places(alice, SearchPlaces.Params("one"))
        views.places(alice, SearchPlaces.Params("two"))
        val refused = assertFailsWith<XrpcError> { views.places(alice, SearchPlaces.Params("three")) }
        assertEquals("RateLimitExceeded", refused.error)
        views.places(Did("did:plc:bob"), SearchPlaces.Params("three"))
        clock.now += 61.minutes
        views.places(alice, SearchPlaces.Params("three"))
    }

    @Test
    fun withNoGeocoderOrADownOneSearchIsUnavailable() = runTest {
        assertEquals(
            SearchPlaces.PLACE_SEARCH_UNAVAILABLE,
            assertFailsWith<XrpcError> { PlaceSearchViews(null).places(alice, SearchPlaces.Params("draper")) }.error,
        )
        down = true
        val views = PlaceSearchViews(PhotonPlaceSearch(photon, "http://photon.test", "us"))
        assertEquals(
            SearchPlaces.PLACE_SEARCH_UNAVAILABLE,
            assertFailsWith<XrpcError> { views.places(alice, SearchPlaces.Params("draper")) }.error,
        )
    }

    @Test
    fun aQueryTooShortIsRefusedWithoutAsking() = runTest {
        val views = PlaceSearchViews(PhotonPlaceSearch(photon, "http://photon.test", "us"))
        assertEquals("InvalidRequest", assertFailsWith<XrpcError> { views.places(alice, SearchPlaces.Params(" d ")) }.error)
        assertTrue(requests.isEmpty())
    }

    private companion object {
        val PHOTON_ANSWER =
            """
            {"type":"FeatureCollection","features":[
              {"type":"Feature","geometry":{"type":"Point","coordinates":[-111.8638,40.5246]},
               "properties":{"name":"Draper","state":"Utah","country":"United States","countrycode":"US","osm_key":"place",
                 "osm_value":"city","extent":[-111.87,40.53,-111.79,40.47]}},
              {"type":"Feature","geometry":{"type":"Point","coordinates":[-111.7559,40.5189]},
               "properties":{"name":"Lone Peak","state":"Utah","countrycode":"US","osm_key":"natural","osm_value":"peak"}},
              {"type":"Feature","geometry":{"type":"Point","coordinates":[-111.86,40.52]},
               "properties":{"name":"Draper","state":"Utah","countrycode":"US","osm_key":"boundary","osm_value":"administrative"}},
              {"type":"Feature","geometry":{"type":"Point"},"properties":{"name":"Broken"}}
            ]}
            """
                .trimIndent()
    }
}
