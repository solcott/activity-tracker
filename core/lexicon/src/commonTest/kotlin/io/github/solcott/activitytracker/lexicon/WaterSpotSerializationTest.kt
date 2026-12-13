package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SiteCondition
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteReportRecord
import io.github.solcott.activitytracker.lexicon.app.SiteWater
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SurfBreak
import io.github.solcott.activitytracker.lexicon.app.WATER_TEMPS
import io.github.solcott.activitytracker.lexicon.app.WaterBody
import io.github.solcott.activitytracker.lexicon.app.WaterSport
import io.github.solcott.activitytracker.lexicon.app.radiusOf
import io.github.solcott.activitytracker.lexicon.app.sportOf
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Instant
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Surf and swim spots and their reports as `AtJson` writes and reads them (sites/water-spots). */
class WaterSpotSerializationTest {
    private val importer = Did("did:plc:importer")
    private val at = Instant.parse("2026-12-12T12:00:00Z")

    @Test
    fun spotKindSettings() {
        val surf = requireNotNull(SiteKind.radiusOf(SiteKind.SURF))
        assertEquals(Triple(50, 3000, 300), Triple(surf.min, surf.max, surf.default))
        val swim = requireNotNull(SiteKind.radiusOf(SiteKind.SWIM))
        assertEquals(Triple(25, 500, 150), Triple(swim.min, swim.max, swim.default))
        assertEquals(Sport.SURF, SiteKind.sportOf(SiteKind.SURF))
        assertEquals(Sport.SWIM, SiteKind.sportOf(SiteKind.SWIM))
    }

    @Test
    fun surfSpotWithWaterDetailsRoundTrips() {
        val record =
            SiteRecord(
                kind = SiteKind.SURF,
                name = "Ala Moana Bowls",
                lat = 212_880_000,
                lng = -1_578_520_000,
                radius = 300,
                source = SegmentSource.OSM,
                license = "ODbL-1.0",
                createdAt = at,
                water = SiteWater(sports = listOf(WaterSport.SURF, WaterSport.KITE), `break` = SurfBreak.REEF, water = WaterBody.SEA),
            )
        val json = AtJson.encodeToJsonElement(SiteRecord.serializer(), record).jsonObject
        val water = json.getValue("water").jsonObject
        assertEquals(listOf("surf", "kite"), water["sports"]?.jsonArray?.map { it.jsonPrimitive.content })
        assertEquals("reef", water["break"]?.jsonPrimitive?.content)
        assertEquals("sea", water["water"]?.jsonPrimitive?.content)
        assertEquals(record, AtJson.decodeFromJsonElement(SiteRecord.serializer(), json))
    }

    @Test
    fun reportWithAWaterTemperatureRoundTrips() {
        val record =
            SiteReportRecord(
                site = StrongRef(AtUri.of(importer, Nsid.FEED_SITE, "osm-node-1"), Cid("bafyspot")),
                conditions = listOf(SiteCondition.WAIST_CHEST, SiteCondition.CLEAN),
                waterTemp = 160,
                createdAt = at,
            )
        val json = AtJson.encodeToJsonElement(SiteReportRecord.serializer(), record).jsonObject
        assertEquals(160, json["waterTemp"]?.jsonPrimitive?.content?.toInt())
        assertEquals(listOf("waistChest", "clean"), json["conditions"]?.jsonArray?.map { it.jsonPrimitive.content })
        assertFalse("note" in json)
        assertEquals(record, AtJson.decodeFromJsonElement(SiteReportRecord.serializer(), json))
        assertEquals(-20..400, SiteReportRecord.WATER_TEMPS)
    }
}
