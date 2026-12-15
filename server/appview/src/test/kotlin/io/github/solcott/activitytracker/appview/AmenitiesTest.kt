package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.Amenities
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AmenityDetails
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.AmenityView
import io.github.solcott.activitytracker.lexicon.app.AmenityWater
import io.github.solcott.activitytracker.lexicon.app.FinishAmenities
import io.github.solcott.activitytracker.lexicon.app.GetPlaceAmenities
import io.github.solcott.activitytracker.lexicon.app.MAX_RESULTS
import io.github.solcott.activitytracker.lexicon.app.PutAmenities
import io.github.solcott.activitytracker.lexicon.app.SearchAmenities
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.StagedAmenity
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.jetbrains.exposed.v1.jdbc.selectAll

/** OpenStreetMap amenities (places/amenities): the importer's load procedures, along a path or segment, near a site, and in a box. */
class AmenitiesTest : SiteTestBase() {
    private val withImporter = config.copy(segmentImporter = Did(importer))

    /** A 10 km trail running north from the origin. */
    private val trail = listOf(0.0 to 0.0, 0.0 to 10_000.0)

    private fun pathUri(rkey: String) = "at://$importer/${Nsid.FEED_PATH}/$rkey"

    private fun path(rkey: String, vararg pieces: List<Pair<Double, Double>>, kind: String = "trail", sports: List<String>? = null) {
        val lines = pieces.joinToString(",") { "\"${lineOf(it)}\"" }
        val open = sports?.joinToString(",", prefix = ",\"sports\":[", postfix = "]") { "\"$it\"" }.orEmpty()
        commit(
            importer,
            Nsid.FEED_PATH,
            rkey,
            """{"name":"Ridge","kind":"$kind","lines":[$lines],"source":"osm","license":"ODbL-1.0"$open,""" +
                """"createdAt":"2026-10-01T00:00:00Z"}""",
        )
    }

    /** An amenity of [kind] keyed [key] at [east], [north] metres from the origin, unnamed and with no details (`copy` adds them). */
    private fun amenity(key: String, kind: String, east: Double, north: Double) =
        at(east, north).let { StagedAmenity(key, kind = kind, lat = (it.lat * 1e7).roundToInt(), lng = (it.lng * 1e7).roundToInt()) }

    /** Stages [amenities] for [dataset] in [revision] as [caller] over XRPC: the status and the rejected keys. */
    private suspend fun HttpClient.put(
        vararg amenities: StagedAmenity,
        dataset: String = "osm-us-utah",
        revision: String = "r1",
        caller: String = importer,
    ): Pair<HttpStatusCode, List<String>> {
        val (response, output) =
            procedure(
                PutAmenities.NSID,
                PutAmenities.Input.serializer(),
                PutAmenities.Input(
                    dataset,
                    revision = revision,
                    source = "OpenStreetMap",
                    license = "ODbL-1.0",
                    amenities = amenities.toList(),
                ),
                PutAmenities.Output.serializer(),
                caller,
            )
        return response.status to output?.rejected.orEmpty().map { it.id }
    }

    private suspend fun HttpClient.finish(dataset: String = "osm-us-utah", revision: String = "r1", caller: String = importer) =
        procedure(
            FinishAmenities.NSID,
            FinishAmenities.Input.serializer(),
            FinishAmenities.Input(dataset, revision = revision),
            FinishAmenities.Output.serializer(),
            caller,
        )

    private suspend fun HttpClient.amenitiesOf(subject: String, viewer: String? = alice): List<AmenityView> =
        xrpcOk(GetPlaceAmenities.method, mapOf("subject" to subject), viewer).amenities

    private fun errorOf(text: String) = AtJson.parseToJsonElement(text).jsonObject["error"].toString().trim('"')

    private fun assertNear(expected: Int, actual: Int?, what: String) =
        assertTrue(actual != null && abs(actual - expected) <= 2, "$what: expected about $expected, got $actual")

    private fun stored(): List<String> = runBlocking { db.tx { Amenities.selectAll().map { it[Amenities.key] } }.sorted() }

    @Test
    fun someoneElseLoadsAmenities() = testApplication {
        application { appView(withImporter, db, verifier) }
        val (status, _) = client.put(amenity("n1", AmenityKind.DRINKING_WATER, 40.0, 5150.0), caller = alice)
        assertEquals(HttpStatusCode.Forbidden, status)
        val (finished, _) = client.finish(caller = alice)
        assertEquals(HttpStatusCode.Forbidden, finished.status)
        assertEquals("NotImporter", errorOf(finished.bodyAsText()))
        assertEquals(emptyList(), stored())
    }

    @Test
    fun noImporterConfiguredRefusesEveryone() = testApplication {
        application { appView(config, db, verifier) }
        assertEquals(HttpStatusCode.Forbidden, client.put(amenity("n1", AmenityKind.TOILETS, 0.0, 0.0)).first)
    }

    @Test
    fun unknownKindLoaded() = testApplication {
        application { appView(withImporter, db, verifier) }
        val (status, rejected) =
            client.put(
                // A kind this AppView doesn't know, as `putIn` was to one before segments/whitewater-sections.
                amenity("n1", "boatHouse", 0.0, 100.0),
                amenity("n2", AmenityKind.DRINKING_WATER, 0.0, 200.0),
                amenity("x3", AmenityKind.TOILETS, 0.0, 300.0),
                amenity("n4", AmenityKind.TOILETS, 0.0, 300.0).copy(lat = 950_000_000),
            )
        assertEquals(HttpStatusCode.OK, status)
        assertEquals(listOf("n1", "x3", "n4"), rejected)
        assertEquals(listOf("n2"), stored())
    }

    @Test
    fun theWhitewaterKindsAreKnown() = testApplication {
        application { appView(withImporter, db, verifier) }
        val kinds = listOf(AmenityKind.PUT_IN, AmenityKind.EGRESS, AmenityKind.PUT_IN_EGRESS, AmenityKind.PORTAGE, AmenityKind.RAPID)
        val (_, rejected) = client.put(*kinds.mapIndexed { i, kind -> amenity("n$i", kind, 0.0, 100.0 * i) }.toTypedArray())
        assertEquals(emptyList(), rejected)
        assertEquals(kinds.indices.map { "n$it" }, stored())
    }

    @Test
    fun riversideBikeTrail() = testApplication {
        application { appView(withImporter, db, verifier) }
        path("bike", trail, sports = listOf("ride"))
        path("road", trail, kind = "road")
        path("river", trail, kind = "river", sports = listOf("paddle"))
        client.put(
            amenity("n1", AmenityKind.PUT_IN, 50.0, 0.0),
            amenity("n2", AmenityKind.RAPID, -30.0, 4000.0),
            amenity("n3", AmenityKind.TOILETS, 50.0, 10.0),
        )
        assertEquals(listOf("n3"), client.amenitiesOf(pathUri("bike")).map { it.key }, "a ride trail lists no put-in or rapid")
        assertEquals(listOf("n3"), client.amenitiesOf(pathUri("road")).map { it.key }, "nor a path with no sports")
        assertEquals(listOf("n1", "n3", "n2"), client.amenitiesOf(pathUri("river")).map { it.key })
        segment("3ka", path = listOf(0.0 to 3000.0, 0.0 to 5000.0), sport = "ride")
        segment("3kb", path = listOf(0.0 to 3000.0, 0.0 to 5000.0), sport = "paddle")
        assertEquals(emptyList(), client.amenitiesOf(segmentUri("3ka")), "a ride segment lists no rapid")
        assertEquals(listOf("n2"), client.amenitiesOf(segmentUri("3kb")).map { it.key })
    }

    @Test
    fun takeOutUpTheBank() = testApplication {
        application { appView(withImporter, db, verifier) }
        path("river", trail, kind = "river", sports = listOf("paddle"))
        client.put(
            // A take-out 220 m past the end, kept by the end rule; a portage and a rapid as far off aren't.
            amenity("n1", AmenityKind.EGRESS, 0.0, 10_220.0),
            amenity("w2", AmenityKind.PORTAGE, 220.0, 10_000.0),
            amenity("n3", AmenityKind.RAPID, 220.0, 5_000.0),
            amenity("n4", AmenityKind.PUT_IN_EGRESS, -250.0, 0.0),
            amenity("n5", AmenityKind.PUT_IN, 400.0, 0.0),
        )
        val served = client.amenitiesOf(pathUri("river"))
        assertEquals(listOf("n4", "n1"), served.map { it.key })
        assertNear(10_000, served[1].along, "the take-out at the end")
        assertNear(220, served[1].off, "up the bank")
    }

    @Test
    fun aRapidIsServedWithItsClass() = testApplication {
        application { appView(withImporter, db, verifier) }
        path("river", trail, kind = "river", sports = listOf("paddle"))
        val about = "Big hole river left; " + "scout from the right bank. ".repeat(20)
        client.put(
            amenity("n1", AmenityKind.RAPID, 20.0, 3000.0)
                .copy(name = "Skull", details = AmenityDetails(whitewaterClass = 4, about = about)),
            amenity("n2", AmenityKind.RAPID, 20.0, 4000.0).copy(details = AmenityDetails(whitewaterClass = 9)),
        )
        val (skull, unclassed) = client.amenitiesOf(pathUri("river"))
        assertEquals("Skull", skull.name)
        assertEquals(4, skull.details?.whitewaterClass)
        val kept = skull.details!!.about!!
        assertTrue(kept.startsWith("Big hole river left") && kept.length <= AmenityDetails.MAX_ABOUT_GRAPHEMES, "clamped: $kept")
        assertNull(unclassed.details, "a class past 6 is no class")
    }

    @Test
    fun aBatchOverTheLimitOrAMalformedRunIsInvalid() = testApplication {
        application { appView(withImporter, db, verifier) }
        val many = (1..501).map { amenity("n$it", AmenityKind.TOILETS, 0.0, it.toDouble()) }.toTypedArray()
        assertEquals(HttpStatusCode.BadRequest, client.put(*many).first)
        assertEquals(HttpStatusCode.BadRequest, client.put(amenity("n1", AmenityKind.TOILETS, 0.0, 0.0), dataset = "Not A Region").first)
        assertEquals(emptyList(), stored())
    }

    @Test
    fun detailsAreKeptWithinTheLexiconsLimits() = testApplication {
        application { appView(withImporter, db, verifier) }
        path("ridge", trail)
        val details =
            AmenityDetails(
                seasonal = "May-Oct" + " and more".repeat(40),
                water = AmenityWater.UNTREATED,
                capacity = 2_000_000,
                website = "not a link",
                phone = "+1 801 555 0100",
            )
        client.put(amenity("n1", AmenityKind.DRINKING_WATER, 40.0, 5150.0).copy(name = "  ", details = details))
        val served = client.amenitiesOf(pathUri("ridge")).single()
        assertNull(served.name, "a blank name is no name")
        val kept = served.details!!
        assertTrue(kept.seasonal!!.encodeToByteArray().size <= AmenityDetails.MAX_SEASONAL_LENGTH)
        assertTrue(kept.seasonal!!.startsWith("May-Oct"))
        assertEquals(AmenityWater.UNTREATED, kept.water)
        assertNull(kept.capacity, "out of range")
        assertNull(kept.website, "not a web address")
        assertEquals("+1 801 555 0100", kept.phone)
    }

    @Test
    fun alongATrail() = testApplication {
        application { appView(withImporter, db, verifier) }
        path("ridge", trail)
        client.put(
            // Water partway along: 40 m off the line, 5,150 m along it.
            amenity("n1", AmenityKind.DRINKING_WATER, 40.0, 5150.0).copy(details = AmenityDetails(seasonal = "summer")),
            // Viewpoint too far off: 400 m from the line.
            amenity("n2", AmenityKind.VIEWPOINT, 400.0, 3000.0).copy(name = "Eagle Point"),
            // A trailhead 250 m past the end, kept by the end rule; parking 250 m off the middle isn't.
            amenity("n3", AmenityKind.TRAILHEAD, 0.0, 10_250.0),
            amenity("w4", AmenityKind.PARKING, 250.0, 5000.0),
            amenity("n5", AmenityKind.TOILETS, -100.0, 1000.0),
        )
        val served = client.amenitiesOf(pathUri("ridge"))
        assertEquals(listOf("n5", "n1", "n3"), served.map { it.key }, "ordered along the line")
        val water = served[1]
        assertNear(5150, water.along, "water along")
        assertNear(40, water.off, "water off")
        assertEquals("summer", water.details?.seasonal)
        assertNull(water.away)
        assertNear(10_000, served[2].along, "trailhead along")
        assertNear(250, served[2].off, "trailhead off")
        assertEquals(served, client.amenitiesOf(pathUri("ridge"), viewer = null), "signed out, as getPath")
    }

    @Test
    fun aPathsPiecesAreMeasuredInOrder() = testApplication {
        application { appView(withImporter, db, verifier) }
        path("ridge", listOf(0.0 to 0.0, 0.0 to 2000.0), listOf(5000.0 to 0.0, 5000.0 to 1000.0))
        client.put(amenity("n1", AmenityKind.SHELTER, 5050.0, 500.0))
        assertNear(2500, client.amenitiesOf(pathUri("ridge")).single().along, "the first piece's 2 km, then 500 m")
    }

    @Test
    fun segmentDrawnTheOtherWay() = testApplication {
        application { appView(withImporter, db, verifier) }
        path("ridge", trail)
        segment("3ka", path = listOf(0.0 to 8000.0, 0.0 to 2000.0))
        client.put(amenity("n1", AmenityKind.HUT, 20.0, 7500.0).copy(details = AmenityDetails(hut = "wilderness")))
        assertNear(500, client.amenitiesOf(segmentUri("3ka")).single().along, "hut along the segment")
        assertNear(7500, client.amenitiesOf(pathUri("ridge")).single().along, "hut along the path")
    }

    @Test
    fun deletedSegment() = testApplication {
        application { appView(withImporter, db, verifier) }
        segment("3ka", path = listOf(0.0 to 0.0, 0.0 to 2000.0))
        client.put(amenity("n1", AmenityKind.DRINKING_WATER, 10.0, 1000.0))
        assertEquals(1, client.amenitiesOf(segmentUri("3ka")).size)
        commit(alice, Nsid.FEED_SEGMENT, "3ka", null)
        assertEquals("NotFound", client.xrpcError(GetPlaceAmenities.method, mapOf("subject" to segmentUri("3ka")), viewer = alice))
        assertEquals("NotFound", client.xrpcError(GetPlaceAmenities.method, mapOf("subject" to pathUri("nowhere"))))
        assertEquals(
            "NotFound",
            client.xrpcError(GetPlaceAmenities.method, mapOf("subject" to "at://$alice/${Nsid.FEED_ACTIVITY}/3kx")),
            "not a place",
        )
    }

    @Test
    fun waterPointRemovedFromOsm() = testApplication {
        application { appView(withImporter, db, verifier) }
        path("ridge", trail)
        client.put(amenity("n1", AmenityKind.DRINKING_WATER, 10.0, 1000.0), amenity("n2", AmenityKind.DRINKING_WATER, 10.0, 2000.0))
        assertEquals(0, client.finish().second?.removed)
        assertEquals(listOf("n1", "n2"), client.amenitiesOf(pathUri("ridge")).map { it.key })
        client.put(amenity("n1", AmenityKind.DRINKING_WATER, 10.0, 1000.0), revision = "r2")
        assertEquals(1, client.finish(revision = "r2").second?.removed)
        assertEquals(listOf("n1"), client.amenitiesOf(pathUri("ridge")).map { it.key }, "the cached answer was cleared")
    }

    @Test
    fun runNotFinished() = testApplication {
        application { appView(withImporter, db, verifier) }
        path("ridge", trail)
        client.put(amenity("n1", AmenityKind.DRINKING_WATER, 10.0, 1000.0), amenity("n2", AmenityKind.DRINKING_WATER, 10.0, 2000.0))
        client.finish()
        client.put(
            amenity("n1", AmenityKind.DRINKING_WATER, 10.0, 1000.0),
            amenity("n3", AmenityKind.TOILETS, 10.0, 3000.0),
            revision = "r2",
        )
        // The same element in a neighbouring region's extract.
        client.put(amenity("n1", AmenityKind.DRINKING_WATER, 10.0, 1000.0), dataset = "osm-us-idaho")
        val keys = runBlocking { db.tx { Amenities.selectAll().count() } }
        assertEquals(4, keys)
        assertEquals(listOf("n1", "n2", "n3"), client.amenitiesOf(pathUri("ridge")).map { it.key }, "each once")
    }

    @Test
    fun diveCentresNearADiveSite() = testApplication {
        application { appView(withImporter, db, verifier) }
        site("blue")
        client.put(
            amenity("n1", AmenityKind.DIVE_CENTRE, 0.0, 11_000.0).copy(name = "Far Divers"),
            amenity("n2", AmenityKind.DIVE_CENTRE, 6000.0, 0.0).copy(name = "Near Divers"),
            amenity("n3", AmenityKind.DIVE_CENTRE, 0.0, -30_000.0),
            // Toilets near a dive site: its reach holds none.
            amenity("n4", AmenityKind.TOILETS, 100.0, 0.0),
            amenity("n5", AmenityKind.PARKING, 0.0, 300.0),
            amenity("n6", AmenityKind.PARKING, 0.0, 800.0),
        )
        val served = client.amenitiesOf(siteUri("blue"))
        assertEquals(listOf("n5", "n2", "n1"), served.map { it.key }, "nearest first")
        assertNear(6000, served[1].away, "near centre away")
        assertNear(11_000, served[2].away, "far centre away")
        assertNull(served[1].along)
        assertEquals(served, client.amenitiesOf(siteUri("blue"), viewer = null), "signed out, as getSite")
    }

    @Test
    fun aCragListsTrailKindsWithin3Km() = testApplication {
        application { appView(withImporter, db, verifier) }
        commit(
            importer,
            Nsid.FEED_SITE,
            "crag",
            siteJson(0.0, 0.0, 75, "Wall", source = "osm").replaceFirst("{", """{"kind":"${SiteKind.CRAG}","""),
        )
        client.put(
            amenity("n1", AmenityKind.TRAILHEAD, 0.0, 2500.0),
            amenity("n2", AmenityKind.TRAILHEAD, 0.0, 3500.0),
            amenity("n3", AmenityKind.DIVE_CENTRE, 0.0, 100.0),
        )
        assertEquals(listOf("n1"), client.amenitiesOf("at://$importer/${Nsid.FEED_SITE}/crag").map { it.key })
    }

    /** `searchAmenities` over a box [side] metres a side, centred on the origin, of [kinds]: the status and body. */
    private suspend fun HttpClient.search(
        sideDegrees: Double,
        kinds: List<String>?,
        minAboveMax: Boolean = false,
    ): Pair<HttpStatusCode, String> {
        val half = (sideDegrees / 2 * 1e7).roundToInt()
        val lat = (origin.lat * 1e7).roundToInt()
        val lng = (origin.lng * 1e7).roundToInt()
        val (minLat, maxLat) = if (minAboveMax) (lat + half) to (lat - half) else (lat - half) to (lat + half)
        val query =
            listOf("minLat" to minLat, "minLng" to lng - half, "maxLat" to maxLat, "maxLng" to lng + half).joinToString("&") {
                "${it.first}=${it.second}"
            } + kinds.orEmpty().joinToString("") { "&kinds=$it" }
        val response = get("/xrpc/${SearchAmenities.NSID}?$query")
        return response.status to response.bodyAsText()
    }

    @Test
    fun streetLevelBox() = testApplication {
        application { appView(withImporter, db, verifier) }
        client.put(
            amenity("w1", AmenityKind.PARKING, 100.0, 100.0),
            amenity("n2", AmenityKind.TOILETS, -100.0, 200.0),
            amenity("n3", AmenityKind.DRINKING_WATER, 0.0, 0.0),
            amenity("n4", AmenityKind.PARKING, 5000.0, 0.0),
        )
        client.put(amenity("w1", AmenityKind.PARKING, 100.0, 100.0), dataset = "osm-us-idaho")
        val (status, body) = client.search(0.02, listOf(AmenityKind.PARKING, AmenityKind.TOILETS))
        assertEquals(HttpStatusCode.OK, status, body)
        val output = AtJson.decodeFromString(SearchAmenities.Output.serializer(), body)
        assertEquals(listOf("n2", "w1"), output.amenities.map { it.key }, "in the box, of those kinds, each once")
        assertNull(output.tooWide)
        val all = AtJson.decodeFromString(SearchAmenities.Output.serializer(), client.search(0.02, null).second)
        assertEquals(listOf("n2", "n3", "w1"), all.amenities.map { it.key }, "every known kind")
        val unknown = AtJson.decodeFromString(SearchAmenities.Output.serializer(), client.search(0.02, listOf("putIn")).second)
        assertEquals(emptyList(), unknown.amenities, "unknown kinds match nothing")
    }

    @Test
    fun keysHeldByManyDatasetsFillTheAnswerEachAtItsNewestCopy() = testApplication {
        application { appView(withImporter, db, verifier) }
        val keys = (1..SearchAmenities.MAX_RESULTS).map { "n${1000 + it}" }
        for (dataset in listOf("osm-a", "osm-b", "osm-c", "osm-d", "osm-e")) {
            client.put(*keys.map { amenity(it, AmenityKind.PARKING, 0.0, 0.0) }.toTypedArray(), dataset = dataset)
        }
        val newest = runBlocking {
            db.tx { Amenities.selectAll().groupBy { it[Amenities.key] }.mapValues { (_, rows) -> rows.maxOf { it[Amenities.importedAt] } } }
        }
        val (status, body) = client.search(0.02, null)
        assertEquals(HttpStatusCode.OK, status, body)
        val served = AtJson.decodeFromString(SearchAmenities.Output.serializer(), body).amenities
        assertEquals(keys, served.map { it.key })
        assertTrue(served.all { it.importedAt.toEpochMilliseconds() == newest.getValue(it.key) })
    }

    @Test
    fun boxTooWide() = testApplication {
        application { appView(withImporter, db, verifier) }
        client.put(amenity("n1", AmenityKind.TOILETS, 0.0, 0.0))
        val (status, body) = client.search(0.2, null)
        assertEquals(HttpStatusCode.OK, status, body)
        val output = AtJson.decodeFromString(SearchAmenities.Output.serializer(), body)
        assertEquals(emptyList(), output.amenities)
        assertEquals(true, output.tooWide)
        val (inverted, error) = client.search(0.02, null, minAboveMax = true)
        assertEquals(HttpStatusCode.BadRequest, inverted)
        assertEquals("InvalidRequest", errorOf(error))
    }
}
