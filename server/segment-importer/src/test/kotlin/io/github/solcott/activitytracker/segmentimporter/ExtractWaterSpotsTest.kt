package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteWater
import io.github.solcott.activitytracker.lexicon.app.SurfBreak
import io.github.solcott.activitytracker.lexicon.app.WaterBody
import io.github.solcott.activitytracker.lexicon.app.WaterSport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The water pass of `extract-sites` (sites/site-import): surf and swim spots, on [OsmBuilder] data. */
class ExtractWaterSpotsTest {
    @Test
    fun aSurfingReefNodeIsASurfSpotWithItsBreak() {
        val data = osm { node(1, 21.66, -158.05, mapOf("sport" to "surfing", "natural" to "reef", "name" to "Pipeline")) }
        val entry = entryOf(data.waterSpots().single())
        assertEquals("osm-node-1", entry.id)
        assertEquals(SiteKind.SURF, entry.kind)
        assertEquals(WaterSpotRadius.SURF_M, entry.radius)
        assertEquals(SiteWater(sports = listOf(WaterSport.SURF), `break` = SurfBreak.REEF), entry.water)
    }

    @Test
    fun aKiteOnlySpotCoversItsBay() {
        val data = osm { node(1, 20.90, -156.43, mapOf("sport" to "windsurfing;kitesurfing", "natural" to "bay", "name" to "Kanaha")) }
        val spot = data.waterSpots().single()
        assertEquals(WaterSpotRadius.KITE_M, spot.radius)
        assertEquals(SiteWater(sports = listOf(WaterSport.KITE, WaterSport.WINDSURF), water = WaterBody.SEA), spot.water)
    }

    @Test
    fun aBathingPlaceIsASwimSpotInTheLakeHoldingIt() {
        val data = osm {
            node(10, 39.00, -120.00)
            node(11, 39.00, -119.98)
            node(12, 39.02, -119.98)
            node(13, 39.02, -120.00)
            way(100, 10, 11, 12, 13, 10, tags = mapOf("natural" to "water", "water" to "lake", "name" to "Big Lake"))
            node(1, 39.01, -119.99, mapOf("leisure" to "bathing_place", "name" to "North Beach"))
        }
        val spot = data.waterSpots().single()
        assertEquals(SiteKind.SWIM, spot.kind)
        assertEquals(WaterSpotRadius.SWIM_M, spot.radius)
        assertEquals(SiteWater(water = WaterBody.LAKE), spot.water)
    }

    @Test
    fun aSurfBeachForSwimmingTooIsTwoSpots() {
        val data = osm {
            node(1, 36.95, -122.02, mapOf("natural" to "beach", "sport" to "surfing;swimming", "name" to "Cowell's"))
        }
        val entries = data.waterSpots().map(::entryOf)
        assertEquals(listOf("osm-node-1" to SiteKind.SURF, "osm-node-1-swim" to SiteKind.SWIM), entries.map { it.id to it.kind })
        assertEquals(SurfBreak.BEACH, entries[0].water?.`break`)
        assertNull(entries[1].water)
    }

    @Test
    fun poolsWaterParksAndIndoorPlacesAreNoSpots() {
        val data = osm {
            node(1, 40.0, -105.0, mapOf("leisure" to "swimming_pool", "sport" to "swimming", "name" to "Rec Pool"))
            node(2, 40.1, -105.0, mapOf("leisure" to "water_park", "sport" to "surfing", "name" to "Wave Park"))
            node(3, 40.2, -105.0, mapOf("leisure" to "bathing_place", "indoor" to "yes", "name" to "Indoor Lido"))
            node(4, 40.3, -105.0, mapOf("leisure" to "swimming_area", "building" to "yes", "name" to "Hall"))
            node(5, 40.4, -105.0, mapOf("natural" to "water", "water" to "lake", "name" to "Plain Lake"))
            node(6, 40.5, -105.0, mapOf("sport" to "surfing"))
        }
        assertTrue(data.waterSpots().isEmpty())
    }

    @Test
    fun anOutlineIsPlacedAtItsCentroidCoveringItsFarthestPoint() {
        val data = osm {
            node(10, 34.000, -118.500)
            node(11, 34.000, -118.498)
            node(12, 34.002, -118.498)
            node(13, 34.002, -118.500)
            way(100, 10, 11, 12, 13, 10, tags = mapOf("leisure" to "swimming_area", "name" to "Cove"))
        }
        val spot = data.waterSpots().single()
        assertEquals(34.001, spot.at.lat, 1e-6)
        // The corners lie about 144 m from the centre: 144 + 50, within swim's 25..500.
        assertTrue(spot.radius in 190..200, "radius ${spot.radius}")
    }
}
