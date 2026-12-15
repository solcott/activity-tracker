package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals

/** Whitewater access and rapids are kept only near lines open to paddle (places/amenities). */
class AmenityReachTest {
    /** A riverside bike path along 39.1°N, and a paddle section 2 km south of it. */
    private val bikePath = listOf(GeoPoint(39.1, -109.2), GeoPoint(39.1, -109.1))
    private val section = listOf(GeoPoint(north(39.1, -2_000.0), -109.2), GeoPoint(north(39.1, -2_000.0), -109.1))

    private fun amenity(id: Long, kind: String, metersNorthOfPath: Double) =
        OsmAmenity(OsmMember.Type.NODE, id, kind, null, GeoPoint(north(39.1, metersNorthOfPath), -109.15))

    @Test
    fun putInByABikePath() {
        val places = RegionPlaces(listOf(bikePath, section), emptyList(), paddleLines = listOf(section))
        val amenities =
            listOf(
                amenity(1, AmenityKind.PUT_IN, 100.0),
                amenity(2, AmenityKind.DRINKING_WATER, 100.0),
                amenity(3, AmenityKind.RAPID, -1_800.0),
            )
        assertEquals(listOf("n2", "n3"), keptAmenities(amenities, places).map { it.key }, "the put-in is 2 km from every paddle line")
    }

    @Test
    fun everyWhitewaterKindNeedsAPaddleLine() {
        val places = RegionPlaces(listOf(bikePath), emptyList())
        val kinds = AmenityTags.WHITEWATER_KINDS.mapIndexed { i, kind -> amenity(i + 1L, kind, 50.0) }
        assertEquals(emptyList(), keptAmenities(kinds, places))
        val paddle = RegionPlaces(listOf(bikePath), emptyList(), paddleLines = listOf(bikePath))
        assertEquals(kinds, keptAmenities(kinds, paddle))
    }

    @Test
    fun paddleLinesComeFromTheRegionsFiles() {
        val files = RegionFiles(createTempDirectory("reach").toFile(), "test-region")
        fun entry(id: String, line: List<GeoPoint>, sports: List<String>?) =
            PathEntry(
                id,
                if (sports == null) PathKind.ROAD else PathKind.RIVER,
                id,
                listOf(SegmentGeometry.encodePolyline(line)),
                SegmentGeometry.lengthMeters(line).toLong(),
                SegmentSource.OSM,
                LICENSE_OSM,
                sports = sports,
            )
        files.paths.bufferedWriter().use {
            writePaths(it, "test-region", listOf(entry("road", bikePath, null), entry("river", section, listOf(SegmentSportGroup.PADDLE))))
        }
        val places = regionPlaces(files)
        assertEquals(2 to 1, places.lines.size to places.paddleLines.size)
    }
}
