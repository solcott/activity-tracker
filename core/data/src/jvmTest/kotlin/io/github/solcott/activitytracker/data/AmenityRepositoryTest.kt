package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.data.amenities.Amenity
import io.github.solcott.activitytracker.data.amenities.AmenityBox
import io.github.solcott.activitytracker.data.amenities.AmenityRepository
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.AmenityWater
import io.github.solcott.dataresult.DataError
import io.github.solcott.dataresult.Outcome
import io.github.solcott.dataresult.dataOrNull
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** The amenity reads (places/amenities): along a path, near a site, in a box, and the kinds this build doesn't know left out. */
class AmenityRepositoryTest {
    private val path = AtUri("at://did:plc:importer/${Nsid.FEED_PATH}/anns")
    private val site = AtUri("at://did:plc:importer/${Nsid.FEED_SITE}/shag")

    /** What `getPlaceAmenities` answers, by subject. */
    private val answers =
        mapOf(
            path.value to
                """{"amenities":[""" +
                    """{"key":"n1","kind":"trailhead","lat":447590000,"lng":-732121000,""" +
                    """"importedAt":"2026-12-01T00:00:00Z","along":0,"off":20},""" +
                    """{"key":"n2","kind":"drinkingWater","lat":447600000,"lng":-732121000,"importedAt":"2026-12-01T00:00:00Z",""" +
                    """"details":{"water":"untreated","seasonal":"May-Oct"},"along":5150,"off":40},""" +
                    """{"key":"n3","kind":"boatHouse","lat":447610000,"lng":-732121000,""" +
                    """"importedAt":"2026-12-01T00:00:00Z","along":5200,"off":10}""" +
                    """]}""",
            site.value to
                """{"amenities":[""" +
                    """{"key":"n7","kind":"diveCentre","name":"Blue Water","lat":447590000,""" +
                    """"lng":-732121000,"importedAt":"2026-12-01T00:00:00Z",""" +
                    """"details":{"openingHours":"Mo-Su 08:00-18:00","website":"https://blue.example"},"away":6000},""" +
                    """{"key":"w8","kind":"slipway","lat":447600000,"lng":-732121000,"importedAt":"2026-12-01T00:00:00Z","away":11000}""" +
                    """]}""",
        )

    /** The query strings `searchAmenities` was asked with. */
    private val searched = mutableListOf<String>()
    private var methodMissing = false

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                when (request.url.encodedPath) {
                    "/xrpc/com.atproto.server.getServiceAuth" -> respond("""{"token":"service-jwt"}""", headers = json)
                    "/xrpc/${Nsid.FEED_GET_PLACE_AMENITIES}" ->
                        if (methodMissing) {
                            respond(
                                """{"error":"MethodNotImplemented","message":"Method Not Implemented"}""",
                                HttpStatusCode.NotImplemented,
                                json,
                            )
                        } else {
                            answers[request.url.parameters["subject"]]?.let { respond(it, headers = json) }
                                ?: respond("""{"error":"NotFound","message":"No place"}""", HttpStatusCode.BadRequest, json)
                        }
                    "/xrpc/${Nsid.FEED_SEARCH_AMENITIES}" -> {
                        searched += request.url.encodedQuery
                        respond(
                            """{"amenities":[{"key":"w5","kind":"parking","lat":447590000,"lng":-732121000,""" +
                                """"importedAt":"2026-12-01T00:00:00Z","details":{"capacity":40,"fee":true}}]}""",
                            headers = json,
                        )
                    }
                    else -> respondError(HttpStatusCode.NotFound)
                }
            },
        ) {
            expectSuccess = false
        }

    private suspend fun amenities(): AmenityRepository {
        val (_, _, clients) = signedInTestSession(http, did = Did("did:plc:alice"))
        return AmenityRepository(clients)
    }

    @Test
    fun aPathsAmenitiesComeInOrderAlongIt() = runTest {
        val read = assertIs<Outcome.Data<List<Amenity>>>(amenities().along(path)).data
        assertEquals(listOf("n1", "n2"), read.map { it.key }, "the unknown boatHouse is left out")
        val water = read[1]
        assertEquals(AmenityKind.DRINKING_WATER, water.kind)
        assertEquals(5150, water.along)
        assertEquals(40, water.off)
        assertEquals(AmenityWater.UNTREATED, water.details.water)
        assertEquals("May-Oct", water.details.seasonal)
        assertNull(water.name)
    }

    @Test
    fun aSitesAmenitiesComeNearestFirstWithHowFarAway() = runTest {
        val read = amenities().along(site).dataOrNull().orEmpty()
        assertEquals(listOf("Blue Water", null), read.map { it.name })
        assertEquals(listOf(6000, 11000), read.map { it.away })
        assertEquals("https://blue.example", read.first().details.website)
    }

    @Test
    fun anUnknownKindIsLeftOutAndTheRestKept() = runTest {
        val read = amenities().along(path).dataOrNull().orEmpty()
        assertTrue(read.none { it.kind == "boatHouse" })
        assertEquals(2, read.size)
    }

    @Test
    fun aStreetLevelBoxAsksForItsKinds() = runTest {
        val box = AmenityBox(447500000, -732200000, 447700000, -732000000)
        val read = amenities().inBox(box, listOf(AmenityKind.PARKING, AmenityKind.TOILETS)).dataOrNull().orEmpty()
        assertEquals(listOf(40), read.map { it.details.capacity })
        val query = searched.single()
        assertTrue("kinds=parking" in query && "kinds=toilets" in query, query)
    }

    @Test
    fun aTooWideBoxAnswersNoneWithoutAsking() = runTest {
        val box = AmenityBox(447000000, -733000000, 449000000, -731000000)
        assertEquals(emptyList(), amenities().inBox(box, emptyList()).dataOrNull())
        assertTrue(searched.isEmpty())
    }

    @Test
    fun anOlderAppViewIsAFailureTheCardLeavesOut() = runTest {
        methodMissing = true
        val failed = assertIs<Outcome.Error>(amenities().along(path))
        assertIs<DataError.Api>(failed.cause)
    }
}
