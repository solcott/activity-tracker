package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.location.GeoPoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Which mapped features a line lies along (segments/trail-candidates). */
class FeatureMatcherTest {
    /** About 1.11 m of latitude. */
    private val m = 0.00001

    /** A north-going line at longitude offset [eastM] metres (roughly), from [fromM] to [toM] metres north. */
    private fun north(fromM: Double, toM: Double, eastM: Double = 0.0): List<GeoPoint> {
        val lng = -111.85 + eastM * m * 1.4
        return listOf(GeoPoint(40.5 + fromM * m * 0.9, lng), GeoPoint(40.5 + toM * m * 0.9, lng))
    }

    private val tc5 = FeatureLine("us-ut-draper:TC_5", north(0.0, 500.0))
    private val tc7 = FeatureLine("us-ut-draper:TC_7", north(500.0, 1000.0))

    @Test
    fun `an OSM line digitised a few metres off a Draper trail lies along it`() {
        val matcher = FeatureMatcher(listOf(tc7))
        assertEquals(listOf("us-ut-draper:TC_7"), matcher.featuresOf(north(520.0, 980.0, eastM = 6.0), 64))
    }

    @Test
    fun `features are listed in the direction of travel`() {
        val matcher = FeatureMatcher(listOf(tc7, tc5))
        assertEquals(listOf("us-ut-draper:TC_5", "us-ut-draper:TC_7"), matcher.featuresOf(north(0.0, 1000.0), 64))
        assertEquals(listOf("us-ut-draper:TC_7", "us-ut-draper:TC_5"), matcher.featuresOf(north(1000.0, 0.0), 64))
    }

    @Test
    fun `a crossing and a junction's approach don't count`() {
        val crossing = listOf(GeoPoint(40.5 + 250 * m * 0.9, -111.86), GeoPoint(40.5 + 250 * m * 0.9, -111.84))
        val matcher = FeatureMatcher(listOf(tc5, tc7))
        assertEquals(emptyList(), matcher.featuresOf(crossing, 64))
        // Running on into TC_7 for 30 m past the junction.
        assertEquals(listOf("us-ut-draper:TC_5"), matcher.featuresOf(north(100.0, 530.0), 64))
    }

    @Test
    fun `a short connector ridden whole counts`() {
        val connector = FeatureLine("us-ut-draper:TC_9", north(0.0, 60.0, eastM = 200.0))
        val matcher = FeatureMatcher(listOf(connector))
        assertEquals(listOf("us-ut-draper:TC_9"), matcher.featuresOf(north(-300.0, 360.0, eastM = 200.0), 64))
    }

    @Test
    fun `a line away from every feature lists none`() {
        val matcher = FeatureMatcher(listOf(tc5, tc7))
        assertEquals(emptyList(), matcher.featuresOf(north(0.0, 1000.0, eastM = 100.0), 64))
        assertEquals(emptyList(), FeatureMatcher(emptyList()).featuresOf(north(0.0, 1000.0), 64))
    }

    @Test
    fun `a path's pieces list each feature once`() {
        val matcher = FeatureMatcher(listOf(tc5, tc7))
        assertEquals(
            listOf("us-ut-draper:TC_7", "us-ut-draper:TC_5"),
            matcher.featuresOfPieces(listOf(north(600.0, 1000.0), north(0.0, 400.0), north(700.0, 900.0)), 256),
        )
    }

    @Test
    fun `features change only when they differ`() {
        val stored = JsonObject(mapOf("features" to JsonArray(listOf(JsonPrimitive("d:a")))))
        assertNull(featuresChange(stored, listOf("d:a")))
        assertEquals(JsonArray(listOf(JsonPrimitive("d:b"))), featuresChange(stored, listOf("d:b")))
        assertEquals(JsonNull, featuresChange(stored, null))
        assertNull(featuresChange(JsonObject(emptyMap()), emptyList()))
    }
}
