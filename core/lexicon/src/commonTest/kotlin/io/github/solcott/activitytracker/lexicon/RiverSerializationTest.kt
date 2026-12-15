package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.PathRecord
import io.github.solcott.activitytracker.lexicon.app.PathView
import io.github.solcott.activitytracker.lexicon.app.RiverGauge
import io.github.solcott.activitytracker.lexicon.app.RiverTrend
import io.github.solcott.activitytracker.lexicon.app.RiverView
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** Whitewater sections' records and views (segments/whitewater-sections). */
class RiverSerializationTest {
    private val line = "_p~iF~ps|U_ulLnnqC"

    @Test
    fun riverPathWithAGaugeRoundTrips() {
        val record =
            PathRecord(
                name = "Westwater Canyon",
                kind = PathKind.RIVER,
                lines = listOf(line),
                source = SegmentSource.OSM,
                license = "ODbL-1.0",
                createdAt = Instant.parse("2026-12-14T00:00:00Z"),
                sports = listOf(SegmentSportGroup.PADDLE),
                trail = TrailAttributes(whitewaterClass = 3, whitewaterHardest = 4),
                river = RiverGauge("USGS-09163500", runnableFromLps = 42_475, runnableToLps = 339_802),
            )
        val json = AtJson.encodeToString(PathRecord.serializer(), record)
        assertTrue(""""kind":"river"""" in json, json)
        assertTrue(""""river":{"usgsSite":"USGS-09163500","runnableFromLps":42475,"runnableToLps":339802}""" in json, json)
        assertTrue(""""whitewaterHardest":4""" in json, json)
        assertEquals(record, AtJson.decodeFromString(PathRecord.serializer(), json))
    }

    @Test
    fun pathViewCarriesItsFlow() {
        val view =
            PathView(
                AtUri("at://did:plc:importer/${Nsid.FEED_PATH}/westwater"),
                cid = Cid("bafyreid"),
                kind = PathKind.RIVER,
                name = "Westwater Canyon",
                lines = listOf(line),
                lengthMeters = 27_520,
                source = SegmentSource.OSM,
                license = "ODbL-1.0",
                sports = listOf(SegmentSportGroup.PADDLE),
                groupCount = 4,
                river =
                    RiverView(
                        "USGS-09163500",
                        gaugeName = "COLORADO RIVER NEAR COLORADO- UTAH STATE LINE",
                        runnableFromLps = 42_475,
                        runnableToLps = 339_802,
                        flowLps = 137_620,
                        observedAt = Instant.parse("2026-12-14T15:35:00Z"),
                        trend = RiverTrend.RISING,
                        rapidCount = 11,
                    ),
            )
        val json = AtJson.encodeToString(PathView.serializer(), view)
        assertTrue(""""flowLps":137620""" in json, json)
        assertTrue(""""trend":"rising"""" in json, json)
        assertEquals(view, AtJson.decodeFromString(PathView.serializer(), json))
    }

    @Test
    fun gaugeNotReadYetHasNoReading() {
        val json = """{"usgsSite":"USGS-09163500","future":1}"""
        val river = AtJson.decodeFromString(RiverView.serializer(), json)
        assertNull(river.flowLps)
        assertNull(river.trend)
        assertFalse("flowLps" in AtJson.encodeToString(RiverView.serializer(), river))
    }
}
