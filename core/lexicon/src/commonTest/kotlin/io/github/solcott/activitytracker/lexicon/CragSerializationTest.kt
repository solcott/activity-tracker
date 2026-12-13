package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.CragPick
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SiteClimbing
import io.github.solcott.activitytracker.lexicon.app.SiteCondition
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteReportRecord
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.radiusOf
import io.github.solcott.activitytracker.lexicon.app.sportOf
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Crags, the athlete's crag pick and crag reports as `AtJson` writes and reads them (sites/crags). */
class CragSerializationTest {
    private val importer = Did("did:plc:importer")
    private val at = Instant.parse("2026-12-12T12:00:00Z")
    private val cragUri = AtUri.of(importer, Nsid.FEED_SITE, "osm-way-1")

    private fun crag(name: String, climbing: SiteClimbing) =
        SiteRecord(
            kind = SiteKind.CRAG,
            name = name,
            lat = 377_830_000,
            lng = -836_830_000,
            radius = 120,
            source = SegmentSource.OSM,
            license = "ODbL-1.0",
            createdAt = at,
            climbing = climbing,
        )

    @Test
    fun cragKindSettings() {
        assertEquals(20, SiteKind.radiusOf(SiteKind.CRAG)?.min)
        assertEquals(1000, SiteKind.radiusOf(SiteKind.CRAG)?.max)
        assertEquals(75, SiteKind.radiusOf(SiteKind.CRAG)?.default)
        assertEquals(Sport.CLIMB, SiteKind.sportOf(SiteKind.CRAG))
    }

    @Test
    fun cragRoundTrips() {
        val record =
            crag(
                "Left Flank",
                SiteClimbing(
                    styles = listOf(ClimbingStyle.SPORT),
                    routes = 64,
                    gradeSystem = GradeSystem.YDS,
                    gradeMin = "5.10a",
                    gradeMax = "5.13d",
                    rock = "sandstone",
                    area = "Red River Gorge",
                ),
            )
        val json = AtJson.encodeToJsonElement(SiteRecord.serializer(), record).jsonObject
        val climbing = json.getValue("climbing").jsonObject
        assertEquals("sport", climbing["styles"]?.jsonArray?.single()?.jsonPrimitive?.content)
        assertEquals("yds", climbing["gradeSystem"]?.jsonPrimitive?.content)
        assertEquals("Red River Gorge", climbing["area"]?.jsonPrimitive?.content)
        assertEquals(record, AtJson.decodeFromJsonElement(SiteRecord.serializer(), json))
    }

    @Test
    fun boulderFieldRoundTripsWithoutWhatItLacks() {
        val record =
            crag(
                "Horse Pens 40",
                SiteClimbing(
                    styles = listOf(ClimbingStyle.BOULDER),
                    routes = 214,
                    gradeSystem = GradeSystem.V_SCALE,
                    gradeMin = "V0",
                    gradeMax = "V11",
                ),
            )
        val json = AtJson.encodeToJsonElement(SiteRecord.serializer(), record).jsonObject
        val climbing = json.getValue("climbing").jsonObject
        assertEquals("vScale", climbing["gradeSystem"]?.jsonPrimitive?.content)
        assertFalse("rock" in climbing)
        assertFalse("area" in climbing)
        assertEquals(record, AtJson.decodeFromJsonElement(SiteRecord.serializer(), json))
    }

    @Test
    fun unknownStyleAndSystemStillDecode() {
        val json =
            """{"${'$'}type":"${Nsid.FEED_SITE}","kind":"crag","name":"Ice Wall","lat":0,"lng":0,"radius":75,"source":"osm",""" +
                """"license":"ODbL-1.0","createdAt":"2026-12-12T12:00:00Z","climbing":{"styles":["ice"],"gradeSystem":"wi"}}"""
        val record = AtJson.decodeFromString(SiteRecord.serializer(), json)
        assertEquals(listOf("ice"), record.climbing?.styles)
        assertEquals("wi", record.climbing?.gradeSystem)
    }

    @Test
    fun pickOnTheActivityAndItsDetails() {
        val activity =
            ActivityRecord(sport = Sport.CLIMB, startedAt = at, elapsedTime = 3600, createdAt = at, crag = CragPick(site = cragUri))
        val json = AtJson.encodeToJsonElement(ActivityRecord.serializer(), activity).jsonObject
        assertEquals(cragUri.value, json.getValue("crag").jsonObject["site"]?.jsonPrimitive?.content)
        assertEquals(activity, AtJson.decodeFromJsonElement(ActivityRecord.serializer(), json))

        // None: an empty pick, kept as an empty object.
        val none = activity.copy(crag = CragPick())
        val noneJson = AtJson.encodeToJsonElement(ActivityRecord.serializer(), none).jsonObject
        assertTrue(noneJson.getValue("crag").jsonObject.isEmpty())
        assertEquals(none, AtJson.decodeFromJsonElement(ActivityRecord.serializer(), noneJson))

        val details =
            ActivityDetailsRecord(
                activity = AtUri("at://did:plc:alice/${Nsid.FEED_ACTIVITY}/3k"),
                createdAt = at,
                crag = CragPick(site = cragUri),
            )
        val detailsJson = AtJson.encodeToJsonElement(ActivityDetailsRecord.serializer(), details).jsonObject
        assertEquals(details, AtJson.decodeFromJsonElement(ActivityDetailsRecord.serializer(), detailsJson))
    }

    @Test
    fun reportRoundTrips() {
        val record =
            SiteReportRecord(
                site = StrongRef(cragUri, Cid("bafycrag")),
                conditions = listOf(SiteCondition.DAMP, SiteCondition.SEEPING),
                note = "Seeping on the left side after the rain.",
                createdAt = at,
            )
        val json = AtJson.encodeToJsonElement(SiteReportRecord.serializer(), record).jsonObject
        assertEquals(Nsid.FEED_SITE_REPORT, json["\$type"]?.jsonPrimitive?.content)
        assertEquals("seeping", json["conditions"]?.jsonArray?.get(1)?.jsonPrimitive?.content)
        assertFalse("images" in json)
        assertEquals(record, AtJson.decodeFromJsonElement(SiteReportRecord.serializer(), json))
    }
}
