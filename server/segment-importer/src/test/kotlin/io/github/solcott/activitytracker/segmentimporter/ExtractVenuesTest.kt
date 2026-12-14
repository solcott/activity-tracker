package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteVenue
import io.github.solcott.activitytracker.lexicon.app.VenueFacility
import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The venue pass of `extract-sites` (sites/site-import): indoor venues and their facilities, on [OsmBuilder] data. */
class ExtractVenuesTest {
    @Test
    fun aClimbingGymHasClimbingWallsAndBouldering() {
        val data = osm {
            rectangle(100, 40.70, -111.90, 60.0, 40.0, centre("Momentum Millcreek", "sport" to "climbing", "climbing:boulder" to "yes"))
        }
        val entry = entryOf(data.indoorVenues().single())
        assertEquals("osm-way-100", entry.id)
        assertEquals(SiteKind.VENUE, entry.kind)
        assertEquals("Momentum Millcreek", entry.name)
        assertEquals(SiteVenue(listOf(VenueFacility.CLIMBING, VenueFacility.BOULDERING)), entry.venue)
        assertEquals("osm", entry.source)
        assertEquals("ODbL-1.0", entry.license)
    }

    @Test
    fun aBoulderingGymHasBoulderingAlone() {
        val tags =
            centre("The Front", "sport" to "climbing", "climbing:boulder" to "yes", "climbing:toprope" to "no") +
                ("leisure" to "fitness_centre")
        val data = osm { node(1, 40.75, -111.88, tags) }
        assertEquals(listOf(VenueFacility.BOULDERING), data.indoorVenues().single().venue.facilities)
    }

    @Test
    fun aClimbingGymWithoutBoulderingHasClimbingWalls() {
        val data = osm { node(1, 40.75, -111.88, centre("Rope Gym", "sport" to "climbing;fitness")) }
        assertEquals(listOf(VenueFacility.CLIMBING), data.indoorVenues().single().venue.facilities)
    }

    @Test
    fun aRecCentreTakesItsUnnamedPoolAndRinkAndTheyGiveNoneOfTheirOwn() {
        val data = osm {
            rectangle(100, 40.60, -111.90, 200.0, 150.0, centre("County Ice & Aquatic Center"))
            rectangle(200, 40.6002, -111.9002, 50.0, 25.0, mapOf("leisure" to "swimming_pool", "length" to "50"))
            rectangle(300, 40.5997, -111.8997, 60.0, 30.0, mapOf("leisure" to "ice_rink"))
        }
        val venue = data.indoorVenues().single()
        assertEquals(100, venue.id)
        assertEquals(SiteVenue(listOf(VenueFacility.POOL, VenueFacility.ICE_RINK), poolLength = 5000), venue.venue)
    }

    @Test
    fun aFitnessCentreWithNoFacilityGivesNoEntry() {
        val data = osm {
            rectangle(100, 40.70, -111.90, 40.0, 40.0, mapOf("leisure" to "fitness_centre", "name" to "Iron Works", "sport" to "fitness"))
        }
        assertTrue(data.indoorVenues().isEmpty())
    }

    @Test
    fun anOutdoorTrackGivesNoVenueAndAnIndoorOneDoes() {
        val data = osm {
            rectangle(100, 40.70, -111.90, 180.0, 90.0, mapOf("leisure" to "track", "name" to "High School Track"))
            rectangle(200, 40.80, -111.90, 180.0, 90.0, mapOf("leisure" to "track", "indoor" to "yes", "name" to "Olympic Oval"))
        }
        val venue = data.indoorVenues().single()
        assertEquals("Olympic Oval", venue.name)
        assertEquals(listOf(VenueFacility.INDOOR_TRACK), venue.venue.facilities)
    }

    @Test
    fun aStandaloneNamedPoolIsItsOwnVenueAndAnUnnamedOneGivesNothing() {
        val data = osm {
            rectangle(
                100,
                40.70,
                -111.90,
                50.0,
                25.0,
                mapOf("leisure" to "swimming_pool", "name" to "Northwest Aquatics", "length" to "25 m"),
            )
            rectangle(200, 40.71, -111.90, 25.0, 12.0, mapOf("leisure" to "swimming_pool"))
        }
        val venue = data.indoorVenues().single()
        assertEquals("osm-way-100", entryOf(venue).id)
        assertEquals(SiteVenue(listOf(VenueFacility.POOL), poolLength = 2500), venue.venue)
    }

    @Test
    fun aLargeCentreIsSizedByHalfItsDiagonalAndANodeTakesTheDefault() {
        val data = osm {
            rectangle(100, 40.70, -111.90, 400.0, 300.0, centre("Big Rec", "sport" to "swimming"))
            node(1, 40.80, -111.90, centre("Small Gym", "sport" to "climbing"))
        }
        val (node, way) = data.indoorVenues().partition { it.type == OsmMember.Type.NODE }
        assertTrue(way.single().radius in 249..251, "${way.single().radius}")
        assertEquals(60, node.single().radius)
        // The centroid of the outline.
        assertEquals(40.70, way.single().at.lat, 1e-4)
    }

    @Test
    fun aPoolLengthIsKeptInCentimetresWithinTheRecordsBounds() {
        assertEquals(5000, VenueTags.poolLengthOf(mapOf("length" to "50")))
        assertEquals(2286, VenueTags.poolLengthOf(mapOf("length" to "22.86")))
        assertNull(VenueTags.poolLengthOf(mapOf("length" to "5")))
        assertNull(VenueTags.poolLengthOf(mapOf("length" to "25 yd")))
        assertNull(VenueTags.poolLengthOf(emptyMap()))
    }

    @Test
    fun aBackyardPoolIsNeverImported() {
        val data = osm {
            rectangle(100, 40.70, -111.90, 300.0, 300.0, mapOf("landuse" to "residential"))
            rectangle(200, 40.70, -111.90, 10.0, 5.0, mapOf("leisure" to "swimming_pool", "access" to "private", "name" to "Smith Pool"))
            // Untagged access, but in a residential area and named: still a backyard pool.
            rectangle(300, 40.7005, -111.9005, 10.0, 5.0, mapOf("leisure" to "swimming_pool", "name" to "Jones Pool"))
        }
        assertTrue(data.indoorVenues().isEmpty())
    }

    @Test
    fun aHotelPoolInACentreAddsNoPool() {
        val data = osm {
            rectangle(100, 40.70, -111.90, 120.0, 80.0, centre("Grand Hotel Spa"))
            rectangle(200, 40.70, -111.90, 20.0, 10.0, mapOf("leisure" to "swimming_pool", "access" to "customers"))
        }
        assertTrue(data.indoorVenues().isEmpty())
    }

    @Test
    fun aPoolInAHouseOrAnExcludedKindGivesNothing() {
        val data = osm {
            rectangle(100, 40.70, -111.90, 30.0, 30.0, mapOf("building" to "house"))
            rectangle(200, 40.70, -111.90, 8.0, 4.0, mapOf("leisure" to "swimming_pool", "name" to "House Pool"))
            rectangle(300, 40.80, -111.90, 8.0, 4.0, mapOf("leisure" to "swimming_pool", "swimming_pool" to "wading", "name" to "Splash"))
        }
        assertTrue(data.indoorVenues().isEmpty())
    }

    @Test
    fun aPublicPoolInAResidentialAreaIsKept() {
        val data = osm {
            rectangle(100, 40.70, -111.90, 600.0, 600.0, mapOf("landuse" to "residential"))
            rectangle(
                200,
                40.70,
                -111.90,
                50.0,
                25.0,
                mapOf("leisure" to "swimming_pool", "access" to "yes", "name" to "Liberty Park Pool"),
            )
        }
        assertEquals("Liberty Park Pool", data.indoorVenues().single().name)
    }

    @Test
    fun aCentresPoolInAResidentialAreaStillCounts() {
        // A rec centre within a neighbourhood's landuse: the named centre says the pool is open, not a backyard.
        val data = osm {
            rectangle(100, 40.70, -111.90, 800.0, 800.0, mapOf("landuse" to "residential"))
            rectangle(200, 40.70, -111.90, 120.0, 80.0, centre("Neighbourhood Rec"))
            rectangle(300, 40.70, -111.90, 25.0, 12.0, mapOf("leisure" to "swimming_pool"))
        }
        assertEquals(listOf(VenueFacility.POOL), data.indoorVenues().single().venue.facilities)
    }

    @Test
    fun aFacilityBelongsToTheSmallestCentreHoldingIt() {
        val data = osm {
            rectangle(100, 40.70, -111.90, 500.0, 500.0, centre("Sports Park", "sport" to "climbing"))
            rectangle(200, 40.70, -111.90, 120.0, 80.0, centre("Ice Arena"))
            rectangle(300, 40.70, -111.90, 60.0, 30.0, mapOf("leisure" to "ice_rink"))
        }
        val byName = data.indoorVenues().associate { it.name to it.venue.facilities }
        assertEquals(mapOf("Sports Park" to listOf(VenueFacility.CLIMBING), "Ice Arena" to listOf(VenueFacility.ICE_RINK)), byName)
    }

    @Test
    fun theReaderKeepsVenueElementsButNotPrivatePools() {
        assertTrue(VenueTags.mayBeVenue(mapOf("leisure" to "sports_centre")))
        assertTrue(VenueTags.mayBeVenue(mapOf("leisure" to "swimming_pool")))
        assertTrue(!VenueTags.mayBeVenue(mapOf("leisure" to "swimming_pool", "access" to "private")))
        assertTrue(!VenueTags.mayBeVenue(mapOf("leisure" to "track")))
    }

    private fun centre(name: String, vararg more: Pair<String, String>): Map<String, String> =
        mapOf("leisure" to "sports_centre", "name" to name) + more

    /**
     * A closed way [id] with [tags], [widthM] east to west and [heightM] north to south around [lat], [lng], its corner nodes numbered from
     * `id * 10`.
     */
    @Suppress("LongParameterList") // Where and how big, and its tags.
    private fun OsmBuilder.rectangle(id: Long, lat: Double, lng: Double, widthM: Double, heightM: Double, tags: Map<String, String>) {
        val dLat = heightM / 2 / METERS_PER_DEGREE_LAT
        val dLng = widthM / 2 / (METERS_PER_DEGREE_LAT * cos(Math.toRadians(lat)))
        val first = id * 10
        node(first, lat - dLat, lng - dLng)
        node(first + 1, lat - dLat, lng + dLng)
        node(first + 2, lat + dLat, lng + dLng)
        node(first + 3, lat + dLat, lng - dLng)
        way(id, first, first + 1, first + 2, first + 3, first, tags = tags)
    }

    private companion object {
        const val METERS_PER_DEGREE_LAT = 111_195.0
    }
}
