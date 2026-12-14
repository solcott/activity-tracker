package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.AmenityDetails
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.AmenityWater
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Instant

/**
 * `extract-amenities` (places/amenities): which amenities are kept near what a region imports, on [OsmAmenity] lists and end to end on
 * `amenities.osm.pbf`. After editing `amenities.osm`, rebuild its PBF and review the diff:
 * ```bash
 * cd server/segment-importer/src/test/resources
 * osmium cat amenities.osm -o amenities.osm.pbf -O --output-header="osmosis_replication_timestamp=2026-12-01T00:00:00Z"
 * ```
 */
class ExtractAmenitiesTest {
    /** A trail running 8.5 km east along 40°N, and a 17 km road along 40.1°N, as `extract --paths` writes them. */
    private val trail = listOf(GeoPoint(40.0, -111.0), GeoPoint(40.0, -110.95), GeoPoint(40.0, -110.9))
    private val road = listOf(GeoPoint(40.1, -111.0), GeoPoint(40.1, -110.9), GeoPoint(40.1, -110.8))
    private val diveSite = GeoPoint(41.0, -111.0)

    private fun amenity(id: Long, kind: String, lat: Double, lng: Double) =
        OsmAmenity(OsmMember.Type.NODE, id, kind, null, GeoPoint(lat, lng))

    private fun keys(amenities: List<OsmAmenity>, places: RegionPlaces = RegionPlaces(listOf(trail, road), emptyList())) =
        keptAmenities(amenities, places).map { it.key }

    @Test
    fun waterByATrail() {
        assertEquals(listOf("n1"), keys(listOf(amenity(1, AmenityKind.DRINKING_WATER, north(40.0, 80.0), -110.95))))
        assertEquals(emptyList(), keys(listOf(amenity(1, AmenityKind.DRINKING_WATER, north(40.0, 600.0), -110.95))))
    }

    @Test
    fun townCarPark() {
        val places = RegionPlaces(listOf(trail, road), emptyList())
        assertEquals(emptyList(), keys(listOf(amenity(1, AmenityKind.PARKING, north(40.1, 200.0), -110.9)), places))
        // At a line's end, or by a trailhead kept for a line, it's kept.
        assertEquals(listOf("n2"), keys(listOf(amenity(2, AmenityKind.PARKING, north(40.1, 200.0), -110.8)), places))
        val atTrailhead =
            listOf(
                amenity(3, AmenityKind.TRAILHEAD, north(40.1, 100.0), -110.9),
                amenity(4, AmenityKind.PARKING, north(40.1, 250.0), -110.9),
            )
        assertEquals(listOf("n3", "n4"), keys(atTrailhead, places))
    }

    @Test
    fun diveCentreInTown() {
        val places = RegionPlaces(emptyList(), listOf(AmenitySite(SiteKind.DIVE, diveSite)))
        val amenities =
            listOf(
                amenity(1, AmenityKind.DIVE_CENTRE, north(41.0, 9_000.0), -111.0),
                amenity(2, AmenityKind.DIVE_CENTRE, north(41.0, 30_000.0), -111.0),
                amenity(3, AmenityKind.TOILETS, north(41.0, 100.0), -111.0),
                amenity(4, AmenityKind.PARKING, north(41.0, 400.0), -111.0),
                amenity(5, AmenityKind.PARKING, north(41.0, 900.0), -111.0),
            )
        assertEquals(listOf("n1", "n4"), keys(amenities, places))
    }

    @Test
    fun summitsPassesAndCragsReachForTheTrailKinds() {
        val places = RegionPlaces(emptyList(), listOf(AmenitySite(SiteKind.CRAG, diveSite)))
        val amenities =
            listOf(
                amenity(1, AmenityKind.TRAILHEAD, north(41.0, 2_500.0), -111.0),
                amenity(2, AmenityKind.HUT, north(41.0, 3_500.0), -111.0),
                amenity(3, AmenityKind.VIEWPOINT, north(41.0, 100.0), -111.0),
            )
        assertEquals(listOf("n1"), keys(amenities, places))
    }

    @Test
    fun theRegionsFilesAreReadAndTheKeptAmenitiesWritten() {
        val dir = createTempDirectory("amenities").toFile()
        val files = RegionFiles(dir, "test-region")
        files.paths.bufferedWriter().use {
            writePaths(it, "test-region", listOf(pathEntry("trail", PathKind.TRAIL, trail), pathEntry("road", PathKind.ROAD, road)))
        }
        files.sites.bufferedWriter().use {
            writeSites(
                it,
                "test-region",
                null,
                listOf(SiteEntry("osm-node-9", "Reef", 410_000_000, -1_110_000_000, 150, "osm", "ODbL-1.0")),
            )
        }
        extractAmenities(resource("amenities.osm.pbf"), files)
        val written = files.amenities.bufferedReader().useLines { readAmenities(it) }
        assertEquals("test-region", written.region)
        assertEquals(Instant.parse("2026-12-01T00:00:00Z"), written.extractTimestamp)
        // Water by the trail, the dive centre 9 km from the dive site, and the car park at the trail's start; not the town car park 200 m
        // from the road's middle, the viewpoint 700 m off, the bus shelter, the toilets by the dive site or the dive centre 30 km off.
        assertEquals(listOf("n1", "n3", "w20"), written.amenities.map { it.key })
        assertEquals(AmenityDetails(seasonal = "summer", water = AmenityWater.UNTREATED), written.amenities[0].details)
        val lot = written.amenities[2]
        assertEquals(
            Triple(AmenityKind.PARKING, "Trailhead Lot", AmenityDetails(fee = true, capacity = 40)),
            Triple(lot.kind, lot.name, lot.details),
        )
    }

    @Test
    fun anotherRegionsFileOrNoFileIsRefused() {
        val dir = createTempDirectory("amenities").toFile()
        assertFailsWith<IllegalArgumentException> { regionPlaces(RegionFiles(dir, "test-region")) }
        RegionFiles(dir, "test-region").paths.bufferedWriter().use { writePaths(it, "other-region", emptyList()) }
        assertFailsWith<IllegalArgumentException> { regionPlaces(RegionFiles(dir, "test-region")) }
    }

    @Test
    fun theCommandTakesTheExtractAndRegion() {
        assertEquals(
            Command.ExtractAmenities(File("r.osm.pbf"), "us-utah", File("build/segment-import")),
            parse(listOf("extract-amenities", "r.osm.pbf", "--region", "us-utah")),
        )
        assertEquals(
            Command.ExtractAmenities(File("r.osm.pbf"), "us-utah", File("out")),
            parse(listOf("extract-amenities", "r.osm.pbf", "--region", "us-utah", "--dir", "out")),
        )
        assertEquals(null, parse(listOf("extract-amenities", "--region", "us-utah")))
        assertEquals(Command.StageAmenities(File("a.ndjson")), parse(listOf("stage-amenities", "a.ndjson")))
    }

    private fun pathEntry(id: String, kind: String, line: List<GeoPoint>) =
        PathEntry(
            id,
            kind,
            id,
            listOf(SegmentGeometry.encodePolyline(line)),
            SegmentGeometry.lengthMeters(line).toLong(),
            SegmentSource.OSM,
            LICENSE_OSM,
        )

    private fun resource(name: String) = File(requireNotNull(javaClass.getResource("/$name")).toURI())
}
