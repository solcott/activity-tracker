package io.github.solcott.activitytracker.lexicon.formy

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FormyValuesTest {
    @Test
    fun decimalStringsReadAsTheLexiconWritesThem() {
        assertEquals(51214.6, FormyValues.decimal("51214.6"))
        assertEquals(25.0, FormyValues.decimal("25"))
        assertEquals(-3.5, FormyValues.decimal("-3.5"))
    }

    @Test
    fun aBadDecimalStringIsAbsent() {
        for (bad in listOf("1e4", "+1", ".5", "1.", "NaN", "Infinity", " 1", "1,5", "", "0x10", "9".repeat(65))) {
            assertNull(FormyValues.decimal(bad), bad)
        }
        assertNull(FormyValues.decimal(null))
    }

    @Test
    fun decimalStringsAreWrittenWithoutTrailingZeros() {
        assertEquals("914.4", FormyValues.decimalString(914.4))
        assertEquals("25", FormyValues.decimalString(25.0))
        assertEquals("22.86", FormyValues.decimalString(22.86))
        assertEquals("0", FormyValues.decimalString(-0.001))
    }

    @Test
    fun theUpstreamAltitudeExampleRoundTrips() {
        assertEquals("qcBEB", FormyValues.encodeAltitude(listOf(1609, 1612, 1610)))
        assertEquals(listOf(1609, 1612, 1610), FormyValues.altitude("qcBEB", points = 3))
    }

    @Test
    fun altitudeBelowSeaLevelRoundTrips() {
        val metres = listOf(-28, -30, 12, 4000)
        assertEquals(metres, FormyValues.altitude(FormyValues.encodeAltitude(metres), points = 4))
    }

    @Test
    fun altitudeIsIgnoredWhenItsCountDiffersFromThePolyline() {
        assertNull(FormyValues.altitude("qcBEB", points = 2))
        assertNull(FormyValues.altitude("qcBEB", points = null))
    }

    @Test
    fun malformedAltitudeIsIgnored() {
        assertNull(FormyValues.altitude("qc", points = 1)) // Cut off mid-value.
        assertNull(FormyValues.altitude("q c", points = 1)) // Outside the format.
    }

    @Test
    fun polylinePointsAreCounted() {
        // Google's example: (38.5, -120.2), (40.7, -120.95), (43.252, -126.453).
        assertEquals(3, FormyValues.polylinePoints("_p~iF~ps|U_ulLnnqC_mqNvxq`@"))
        assertNull(FormyValues.polylinePoints("_p~iF")) // One coordinate, no pair.
    }

    @Test
    fun theRecordDecodesFromAnotherAppsJson() {
        val json =
            """{"${'$'}type":"space.for-my.activity","sport":"run","discipline":"trail","startedAt":"2026-06-01T07:00:00.000Z",""" +
                """"createdAt":"2026-06-01T10:00:00.000Z","distance":"21097.5","elapsedTime":7200,"officialTimeMs":7199000,""" +
                """"createdWith":{"clientId":"https://treeline.world/client-metadata.json"},""" +
                """"labels":{"${'$'}type":"com.atproto.label.defs#selfLabels","values":[]},"futureField":1}"""
        val record = AtJson.decodeFromString(FormyActivityRecord.serializer(), json)
        assertEquals("run", record.sport)
        assertEquals("trail", record.discipline)
        assertEquals(7200L, record.elapsedTime)
        assertEquals("https://treeline.world/client-metadata.json", record.createdWith?.clientId)
        assertEquals(Nsid.FORMY_ACTIVITY, FormyActivityRecord.TYPE)
    }

    @Test
    fun sharedActivitiesAreIndexedFromTheFirehose() {
        assertEquals("space.for-my.activity", Nsid.FORMY_ACTIVITY)
        // indexedCollections is the AppView's Jetstream filter (JetstreamConsumer), so this is what puts the collection in it.
        assertTrue(Nsid.FORMY_ACTIVITY in Nsid.indexedCollections)
    }
}
