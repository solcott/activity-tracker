package io.github.solcott.activitytracker.data.sites

import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.SearchSiteNames
import io.github.solcott.activitytracker.location.GeoPoint
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

/** The reads behind the Venue and Crag strips: a location fix leaves the device only rounded to 0.01° (sites/venues). */
class VenuePicksTest {
    private val requests = mutableListOf<Map<String, List<String>>>()

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                val path = request.url.encodedPath.removePrefix("/xrpc/")
                if (path == "com.atproto.server.getServiceAuth") return@MockEngine respond("""{"token":"service-jwt"}""", headers = json)
                requests += request.url.parameters.entries().associate { it.key to it.value }
                when (path) {
                    Nsid.FEED_SEARCH_SITE_NAMES ->
                        respond(
                            AtJson.encodeToString(SearchSiteNames.Output.serializer(), SearchSiteNames.Output(emptyList())),
                            headers = json,
                        )
                    Nsid.FEED_GET_ACTIVITY_VENUES -> respond("""{"yours":[]}""", headers = json)
                    Nsid.FEED_GET_ACTIVITY_CRAGS -> respond("""{"crags":[],"yours":[]}""", headers = json)
                    else -> respondError(HttpStatusCode.NotFound)
                }
            },
        )

    @Test
    fun aNameSearchSendsTheFixRounded() = runTest {
        val (_, _, clients) = signedInTestSession(http, did = Did("did:plc:alice"))

        VenuePicks(clients).search("crag", listOf("climbing"), near = GeoPoint(40.761_234, -111.891_987))

        val params = requests.single()
        assertEquals(listOf("407600000"), params["nearLat"], "40.76°, about a kilometre, not the fix")
        assertEquals(listOf("-1118900000"), params["nearLng"])
    }

    @Test
    fun theStripsListsNameTheActivityOnceItsSaved() = runTest {
        val (_, _, clients) = signedInTestSession(http, did = Did("did:plc:alice"))
        val activity = AtUri("at://did:plc:alice/${Nsid.FEED_ACTIVITY}/3c1")

        VenuePicks(clients).activityVenues(activity)
        SiteRepository(clients).activityCrags(activity)

        assertEquals(List(2) { mapOf("activity" to listOf(activity.value)) }, requests)
    }

    @Test
    fun theStripsListsForAnUnsavedActivityNameItsSportOnly() = runTest {
        val (_, _, clients) = signedInTestSession(http, did = Did("did:plc:alice"))

        VenuePicks(clients).ownVenues(ActivityType("swim", "pool"))
        SiteRepository(clients).activityCrags(null)

        assertEquals(listOf(mapOf("sport" to listOf("swim"), "subSport" to listOf("pool")), emptyMap()), requests)
    }
}
