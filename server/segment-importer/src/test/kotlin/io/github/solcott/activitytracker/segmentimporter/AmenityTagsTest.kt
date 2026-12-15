package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.AmenityDetails
import io.github.solcott.activitytracker.lexicon.app.AmenityHut
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.AmenityWater
import io.github.solcott.activitytracker.lexicon.graphemeCount
import io.github.solcott.activitytracker.location.GeoPoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Which OSM elements become amenities, of which kind, and what of their tags they keep (places/amenities). */
class AmenityTagsTest {
    private fun node(tags: Map<String, String>) = osm { node(1, 40.0, -111.0, tags) }.amenities()

    @Test
    fun waterPointWithQuality() {
        val amenity = node(mapOf("amenity" to "drinking_water", "drinking_water" to "untreated", "seasonal" to "summer")).single()
        assertEquals(
            OsmAmenity(
                OsmMember.Type.NODE,
                1,
                AmenityKind.DRINKING_WATER,
                name = null,
                at = GeoPoint(40.0, -111.0),
                details = AmenityDetails(seasonal = "summer", water = AmenityWater.UNTREATED),
            ),
            amenity,
        )
        assertEquals("n1", amenity.key)
    }

    @Test
    fun carParkAsAnArea() {
        val data = osm {
            node(1, 40.0, -111.0)
            node(2, 40.0, -110.998)
            node(3, 40.002, -110.998)
            node(4, 40.002, -111.0)
            way(10, 1, 2, 3, 4, 1, tags = mapOf("amenity" to "parking", "capacity" to "40", "fee" to "yes"))
        }
        val amenity = data.amenities().single()
        assertEquals("w10", amenity.key)
        assertEquals(AmenityKind.PARKING, amenity.kind)
        assertEquals(40.001, amenity.at.lat, 1e-9)
        assertEquals(-110.999, amenity.at.lng, 1e-9)
        assertEquals(AmenityDetails(fee = true, capacity = 40), amenity.details)
    }

    @Test
    fun springThatIsNotDrinkable() {
        assertEquals(emptyList(), node(mapOf("natural" to "spring", "drinking_water" to "no")))
        assertEquals(emptyList(), node(mapOf("natural" to "spring", "drinking_water" to "maybe")))
        val spring = node(mapOf("natural" to "spring", "drinking_water" to "yes", "name" to "Cold Spring")).single()
        assertEquals(AmenityKind.DRINKING_WATER to "Cold Spring", spring.kind to spring.name)
        assertEquals(AmenityWater.YES, spring.details?.water)
    }

    @Test
    fun untaggedSpring() {
        assertEquals(emptyList(), node(mapOf("natural" to "spring", "name" to "Dry Spring")))
        assertEquals(AmenityWater.TREATED, node(mapOf("natural" to "spring", "drinking_water" to "treated")).single().details?.water)
    }

    @Test
    fun busShelter() {
        assertEquals(emptyList(), node(mapOf("amenity" to "shelter", "shelter_type" to "public_transport")))
        for (structure in
            listOf("parking", "parking_canopy", "bicycle_parking", "drive", "drive_through", "fuel_station", "mail", "roller_coaster")) {
            assertEquals(emptyList(), node(mapOf("amenity" to "shelter", "shelter_type" to structure)), structure)
        }
        assertEquals(AmenityKind.SHELTER, node(mapOf("amenity" to "shelter", "shelter_type" to "lean_to")).single().kind)
        assertEquals(AmenityKind.SHELTER, node(mapOf("amenity" to "shelter")).single().kind)
    }

    @Test
    fun privateCarPark() {
        val data = osm {
            node(1, 40.0, -111.0)
            node(2, 40.0, -110.998)
            node(3, 40.002, -110.998)
            way(10, 1, 2, 3, 1, tags = mapOf("amenity" to "parking", "access" to "private"))
            way(11, 1, 2, 3, 1, tags = mapOf("amenity" to "parking", "parking" to "underground"))
            way(12, 1, 2, 3, 1, tags = mapOf("amenity" to "toilets", "access" to "private"))
        }
        assertEquals(emptyList(), data.amenities())
    }

    @Test
    fun wildernessHut() {
        val data = osm {
            node(1, 40.0, -111.0)
            node(2, 40.0, -110.9998)
            node(3, 40.0002, -110.9998)
            way(10, 1, 2, 3, 1, tags = mapOf("tourism" to "wilderness_hut", "name" to "Granite Hut"))
        }
        val hut = data.amenities().single()
        assertEquals(Triple(AmenityKind.HUT, "Granite Hut", AmenityHut.WILDERNESS), Triple(hut.kind, hut.name, hut.details?.hut))
        assertEquals(AmenityHut.ALPINE, node(mapOf("tourism" to "alpine_hut")).single().details?.hut)
    }

    @Test
    fun scubaShop() {
        assertEquals(AmenityKind.DIVE_CENTRE, node(mapOf("shop" to "scuba_diving")).single().kind)
        assertEquals(AmenityKind.DIVE_CENTRE, node(mapOf("amenity" to "dive_centre")).single().kind)
    }

    @Test
    fun eachRuleGivesItsKind() {
        val expected =
            mapOf(
                mapOf("highway" to "trailhead") to AmenityKind.TRAILHEAD,
                mapOf("amenity" to "water_point") to AmenityKind.DRINKING_WATER,
                mapOf("amenity" to "toilets") to AmenityKind.TOILETS,
                mapOf("tourism" to "viewpoint") to AmenityKind.VIEWPOINT,
                mapOf("waterway" to "waterfall") to AmenityKind.WATERFALL,
                mapOf("amenity" to "bicycle_repair_station") to AmenityKind.BIKE_REPAIR,
                mapOf("leisure" to "slipway") to AmenityKind.SLIPWAY,
            )
        for ((tags, kind) in expected) assertEquals(listOf(kind), node(tags).map { it.kind }, "$tags")
        assertEquals(emptyList(), node(mapOf("amenity" to "bench", "name" to "A bench")))
    }

    @Test
    fun aTrailheadThatIsAlsoACarParkIsOneOfEach() {
        val both = node(mapOf("highway" to "trailhead", "amenity" to "parking", "capacity" to "12", "name" to "Lake Trailhead"))
        assertEquals(listOf(AmenityKind.TRAILHEAD, AmenityKind.PARKING), both.map { it.kind })
        assertEquals(listOf("n1", "n1"), both.map { it.key })
        // Capacity is a car park's: the trailhead keeps none.
        assertEquals(listOf(null, 12), both.map { it.details?.capacity })
    }

    @Test
    fun detailsAreReadFromTheirTagsAndFallbacks() {
        val tags =
            mapOf(
                "amenity" to "toilets",
                "seasonal" to "yes",
                "opening_hours" to "Mo-Su 08:00-20:00",
                "fee" to "no",
                "drinking_water" to "yes",
                "capacity" to "4",
                "contact:website" to "https://example.org/toilets",
                "contact:phone" to "+1 801 555 0100; +1 801 555 0101",
            )
        assertEquals(
            AmenityDetails(
                seasonal = "yes",
                openingHours = "Mo-Su 08:00-20:00",
                fee = false,
                website = "https://example.org/toilets",
                phone = "+1 801 555 0100",
            ),
            node(tags).single().details,
        )
        val plain = mapOf("amenity" to "toilets", "seasonal" to "no", "fee" to "donation", "website" to "not a site")
        assertNull(node(plain).single().details)
    }

    @Test
    fun undrinkableWater() {
        assertEquals(emptyList(), node(mapOf("amenity" to "drinking_water", "drinking_water" to "no")))
        assertEquals(emptyList(), node(mapOf("amenity" to "water_point", "drinking_water" to "no")))
        assertEquals(AmenityKind.DRINKING_WATER, node(mapOf("amenity" to "water_point")).single().kind)
    }

    @Test
    fun noPublicAccess() {
        assertEquals(emptyList(), node(mapOf("amenity" to "parking", "access" to "no")))
        assertEquals(emptyList(), node(mapOf("amenity" to "toilets", "access" to "no")))
    }

    @Test
    fun feeAsAnAmount() {
        assertEquals(true, node(mapOf("amenity" to "parking", "fee" to "USD 5")).single().details?.fee)
        assertNull(node(mapOf("amenity" to "parking", "fee" to "0")).single().details)
    }

    @Test
    fun websiteWithoutAScheme() {
        assertEquals(
            "https://example.org/lot",
            node(mapOf("amenity" to "parking", "website" to "example.org/lot")).single().details?.website,
        )
        assertEquals("http://example.org", node(mapOf("amenity" to "parking", "website" to "http://example.org")).single().details?.website)
        assertNull(node(mapOf("amenity" to "parking", "website" to "ftp://example.org")).single().details)
        assertNull(node(mapOf("amenity" to "parking", "website" to "example.org/" + "a".repeat(500))).single().details)
    }

    @Test
    fun longTextsAreCutToTheLexiconsLengths() {
        val amenity = node(mapOf("tourism" to "viewpoint", "name" to "Ridge ".repeat(40), "opening_hours" to "x".repeat(600))).single()
        assertTrue(graphemeCount(amenity.name!!) <= 100)
        assertEquals(AmenityDetails.MAX_OPENING_HOURS_GRAPHEMES, amenity.details?.openingHours?.length)
    }

    private fun kinds(vararg whitewater: String) = whitewater.map { value -> node(mapOf("whitewater" to value)).map { it.kind } }

    @Test
    fun sharedPutInAndTakeOut() {
        assertEquals(listOf(listOf(AmenityKind.PUT_IN_EGRESS)), kinds("put_in;egress"), "one amenity, neither a put-in nor an egress")
        assertEquals(listOf(listOf(AmenityKind.PUT_IN_EGRESS)), kinds("egress;put_in"))
        assertEquals(listOf(listOf(AmenityKind.PUT_IN), listOf(AmenityKind.EGRESS)), kinds("put_in", "egress"))
    }

    @Test
    fun otherSpellings() {
        assertEquals(
            listOf(listOf(AmenityKind.PUT_IN_EGRESS), listOf(AmenityKind.PUT_IN_EGRESS), listOf(AmenityKind.RAPID)),
            kinds("put_in_out", "put-in;egress", "rapids"),
        )
        assertEquals(listOf(listOf(AmenityKind.PORTAGE)), kinds("portage"))
        assertEquals(listOf(emptyList<String>()), kinds("hazard"), "hazards aren't amenities")
    }

    @Test
    fun portagePath() {
        val data = osm {
            node(1, 39.1, -109.1)
            node(2, 39.1, -109.098)
            node(3, 39.102, -109.098)
            way(10, 1, 2, 3, tags = mapOf("whitewater" to "portage_way", "highway" to "path"))
        }
        val portage = data.amenities().single()
        assertEquals("w10" to AmenityKind.PORTAGE, portage.key to portage.kind)
        assertEquals(39.1 + 0.002 / 3, portage.at.lat, 1e-6, "at its centroid")
    }

    @Test
    fun gradedRapid() {
        val description = "Lateral waves push left onto the Skull Rock eddy; scout from river right."
        val skull =
            node(mapOf("whitewater" to "rapid", "name" to "Skull", "whitewater:rapid_grade" to "IV", "description" to description)).single()
        assertEquals(
            OsmAmenity(
                OsmMember.Type.NODE,
                1,
                AmenityKind.RAPID,
                name = "Skull",
                at = GeoPoint(40.0, -111.0),
                details = AmenityDetails(whitewaterClass = 4, about = description),
            ),
            skull,
        )
        val unnamed =
            node(mapOf("whitewater" to "rapid", "whitewater:rapid_name" to "Sock-it-to-Me", "whitewater:rapid_grade" to "3+")).single()
        assertEquals("Sock-it-to-Me" to 3, unnamed.name to unnamed.details?.whitewaterClass, "named by its rapid name")
        assertNull(node(mapOf("whitewater" to "rapid", "whitewater:rapid_grade" to "X")).single().details, "X gives no class")
        val long = node(mapOf("whitewater" to "put_in", "description" to "a".repeat(300))).single().details?.about
        assertEquals(200, long?.let(::graphemeCount), "cut to 200 graphemes")
        assertNull(
            node(mapOf("amenity" to "toilets", "description" to "Vault toilet")).single().details,
            "only whitewater kinds keep a description",
        )
        assertNull(node(mapOf("whitewater" to "put_in", "whitewater:rapid_name" to "Skull")).single().name, "only a rapid takes it")
    }
}
