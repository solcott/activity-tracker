package io.github.solcott.activitytracker.traildatasets

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** GeoJSON polygons read and written alike by the segment importer and the AppView (clubs/organization-accounts). */
class GeoJsonPolygonsTest {
    private val square = "[[[-112.2,40.4],[-111.7,40.4],[-111.7,40.9],[-112.2,40.9],[-112.2,40.4]]]"

    @Test
    fun aPolygonAFeatureHoldingOneAndAMultiPolygonAreRead() {
        assertEquals("Polygon", GeoJsonPolygons.read("""{"type":"Polygon","coordinates":$square}""")?.geometryType)
        assertEquals(
            "Polygon",
            GeoJsonPolygons.read("""{"type":"Feature","properties":{},"geometry":{"type":"Polygon","coordinates":$square}}""")
                ?.geometryType,
        )
        val multi = assertNotNull(GeoJsonPolygons.read("""{"type":"MultiPolygon","coordinates":[$square,$square]}"""))
        assertEquals(2, multi.numGeometries)
    }

    @Test
    fun otherGeometriesAndMalformedRingsAreNotRead() {
        assertNull(GeoJsonPolygons.read("""{"type":"LineString","coordinates":[[0,0],[1,1]]}"""))
        assertNull(GeoJsonPolygons.read("""{"type":"Polygon","coordinates":[[[0,0],[1,0],[0,0]]]}"""))
        assertNull(GeoJsonPolygons.read("""{"type":"Polygon","coordinates":[[[0,0],[1,0],[1,1],[0,1]]]}"""))
        assertNull(GeoJsonPolygons.read("not json"))
    }

    @Test
    fun polygonsAreWrittenToSixDecimalsAndReadBack() {
        val shape = assertNotNull(GeoJsonPolygons.read("""{"type":"Polygon","coordinates":$square}"""))
        assertEquals("""{"type":"Polygon","coordinates":$square}""", GeoJsonPolygons.write(shape))
        val multi = assertNotNull(GeoJsonPolygons.read("""{"type":"MultiPolygon","coordinates":[$square,$square]}"""))
        assertEquals("""{"type":"MultiPolygon","coordinates":[$square,$square]}""", GeoJsonPolygons.write(multi))
        val fine = assertNotNull(GeoJsonPolygons.read("""{"type":"Polygon","coordinates":[[[0.1234567,0],[1,0],[1,1],[0.1234567,0]]]}"""))
        assertEquals("""{"type":"Polygon","coordinates":[[[0.123457,0],[1,0],[1,1],[0.123457,0]]]}""", GeoJsonPolygons.write(fine))
    }
}
