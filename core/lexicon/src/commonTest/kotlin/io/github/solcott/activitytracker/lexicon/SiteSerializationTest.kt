package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.CheckSites
import io.github.solcott.activitytracker.lexicon.app.DiveSitePosition
import io.github.solcott.activitytracker.lexicon.app.DiveType
import io.github.solcott.activitytracker.lexicon.app.GetSiteVisits
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SiteAccess
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteReach
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteViewerState
import io.github.solcott.activitytracker.lexicon.app.SiteViewerVisits
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.lexicon.app.isOverhead
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.lexicon.app.overheadType
import io.github.solcott.activitytracker.lexicon.app.radiusOf
import io.github.solcott.activitytracker.lexicon.app.withLocation
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.lexicon.community.CalendarLocation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** `feed.site`, its views and queries as `AtJson` writes and reads them (sites/site-kinds). */
class SiteSerializationTest {
    private val alice = Did("did:plc:alice")
    private val siteUri = AtUri.of(alice, Nsid.FEED_SITE, "3l2abcdefgh22")

    private fun record(derivedFrom: StrongRef? = null) =
        SiteRecord(
            kind = SiteKind.DIVE,
            name = "Blue Hole",
            lat = 284_000_000,
            lng = 345_000_000,
            radius = 100,
            source = SegmentSource.ATHLETE,
            license = "CC0-1.0",
            createdAt = Instant.parse("2026-10-15T12:00:00Z"),
            derivedFrom = derivedFrom,
        )

    /** sites/site-records: the community geo is the integer centre with seven decimals and the site's name, written with its `$type`. */
    @Test
    fun aSitesLocationIsItsCentreAsACommunityGeo() {
        val site = record().copy(lat = 405_601_234, lng = -1_116_512_345).withLocation()
        assertEquals(CalendarLocation.Geo("40.5601234", longitude = "-111.6512345", name = "Blue Hole"), site.location)
        val json = AtJson.encodeToJsonElement(SiteRecord.serializer(), site).jsonObject
        assertEquals(CalendarLocation.Geo.TYPE, json["location"]?.jsonObject?.get("\$type")?.jsonPrimitive?.content)
        assertEquals(site, AtJson.decodeFromJsonElement(SiteRecord.serializer(), json))
        assertEquals("-0.0000001", record().copy(lat = -1).withLocation().location?.latitude, "a sign kept below a degree")
    }

    @Test
    fun recordRoundTripsWithItsTypeAndKind() {
        val withSource = record(StrongRef(AtUri.of(alice, Nsid.FEED_ACTIVITY, "3l2abcdefgh33"), Cid("bafyactivity")))
        val json = AtJson.encodeToJsonElement(SiteRecord.serializer(), withSource).jsonObject
        assertEquals(Nsid.FEED_SITE, json["\$type"]?.jsonPrimitive?.content)
        assertEquals(SiteKind.DIVE, json["kind"]?.jsonPrimitive?.content)
        assertEquals(withSource, AtJson.decodeFromJsonElement(SiteRecord.serializer(), json))
    }

    @Test
    fun recordKeepsAnUnknownKindAndIgnoresUnknownFields() {
        val json = AtJson.encodeToJsonElement(SiteRecord.serializer(), record()).jsonObject
        assertFalse("derivedFrom" in json)
        assertFalse("attribution" in json)
        val decoded =
            AtJson.decodeFromString(
                SiteRecord.serializer(),
                """{"${'$'}type":"${Nsid.FEED_SITE}","kind":"crag","name":"Peak","lat":1,"lng":2,"radius":1000,"source":"osm",""" +
                    """"license":"ODbL-1.0","createdAt":"2026-10-15T12:00:00Z","later":true}""",
            )
        assertEquals("crag", decoded.kind)
        assertEquals(1000, decoded.radius)
        assertNull(decoded.derivedFrom)
    }

    @Test
    fun summitKeepsItsElevationAndReachRoundTrips() {
        val summit = record().copy(kind = SiteKind.SUMMIT, name = "Mount Timpanogos", radius = 30, elevation = 3582)
        val json = AtJson.encodeToJsonElement(SiteRecord.serializer(), summit).jsonObject
        assertEquals(3582, json["elevation"]?.jsonPrimitive?.content?.toInt())
        assertEquals(summit, AtJson.decodeFromJsonElement(SiteRecord.serializer(), json))
        assertFalse("elevation" in AtJson.encodeToJsonElement(SiteRecord.serializer(), record()).jsonObject)
        val reach =
            SiteReach(
                site = SiteViewBasic(siteUri, kind = SiteKind.SUMMIT, name = "Mount Timpanogos"),
                reachedAfter = 6720,
                elevation = 3582,
            )
        assertEquals(reach, AtJson.decodeFromString(SiteReach.serializer(), AtJson.encodeToString(SiteReach.serializer(), reach)))
        val viewer =
            SiteViewerState(
                visits = SiteViewerVisits(count = 7, firstOn = "2019-07-04", latestOn = "2026-08-14", firstThisYearOn = "2026-06-22"),
            )
        assertEquals(
            viewer,
            AtJson.decodeFromString(SiteViewerState.serializer(), AtJson.encodeToString(SiteViewerState.serializer(), viewer)),
        )
        assertEquals(30, SiteKind.radiusOf(SiteKind.PASS)?.default)
        assertEquals(
            listOf(SiteKind.DIVE, SiteKind.SUMMIT, SiteKind.PASS, SiteKind.CRAG, SiteKind.SURF, SiteKind.SWIM, SiteKind.VENUE),
            SiteKind.known,
        )
    }

    @Test
    fun caveSiteKeepsItsTypeAndAccess() {
        val cave =
            record()
                .copy(
                    name = "Devil's Eye",
                    source = SegmentSource.OSM,
                    license = "ODbL-1.0",
                    diveType = DiveType.CAVE,
                    access = SiteAccess(fee = true, permit = true, operator = "Ginnie Springs Outdoors"),
                )
        val json = AtJson.encodeToJsonElement(SiteRecord.serializer(), cave).jsonObject
        assertEquals(DiveType.CAVE, json["diveType"]?.jsonPrimitive?.content)
        val access = json["access"]?.jsonObject
        assertEquals("Ginnie Springs Outdoors", access?.get("operator")?.jsonPrimitive?.content)
        assertEquals(cave, AtJson.decodeFromJsonElement(SiteRecord.serializer(), json))
        val plain = AtJson.encodeToJsonElement(SiteRecord.serializer(), record()).jsonObject
        assertFalse("diveType" in plain)
        assertFalse("access" in plain)
        assertEquals(DiveType.CAVE, cave.overheadType)
        assertEquals(DiveType.CAVERN, cave.copy(diveType = DiveType.CAVERN).overheadType)
        assertNull(cave.copy(diveType = "wreck").overheadType)
        assertNull(cave.copy(kind = SiteKind.SUMMIT).overheadType)
        assertTrue(DiveType.isOverhead(DiveType.CAVERN))
        assertFalse(DiveType.isOverhead(null))
    }

    @Test
    fun viewsCarryTheKindAndFallBackToTheOriginalName() {
        val view =
            SiteView(
                uri = siteUri,
                cid = Cid("bafysite"),
                creator = ProfileViewBasic(did = alice, handle = Handle("alice.test")),
                kind = SiteKind.DIVE,
                record = record(),
                status = SegmentStatus.PROPOSED,
                viewer = SiteViewerState(canVoteOnNames = true),
            )
        val decoded = AtJson.decodeFromJsonElement(SiteView.serializer(), AtJson.encodeToJsonElement(SiteView.serializer(), view))
        assertEquals(view, decoded)
        assertEquals("Blue Hole", decoded.currentName)
        assertEquals("Shark Alley", decoded.copy(name = "Shark Alley").currentName)
        val basic = SiteViewBasic(siteUri, kind = SiteKind.DIVE, name = "Blue Hole", status = SegmentStatus.ACTIVE)
        assertEquals(basic, AtJson.decodeFromString(SiteViewBasic.serializer(), AtJson.encodeToString(SiteViewBasic.serializer(), basic)))
    }

    @Test
    fun visitsAndImporterChecksRoundTrip() {
        val visits = GetSiteVisits.Output(visits = emptyList(), cursor = "c")
        assertEquals(
            visits,
            AtJson.decodeFromString(GetSiteVisits.Output.serializer(), AtJson.encodeToString(GetSiteVisits.Output.serializer(), visits)),
        )
        val input = CheckSites.Input(kind = SiteKind.DIVE, sites = listOf(DiveSitePosition("osm-node-1", lat = 1, lng = 2)))
        assertEquals(
            input,
            AtJson.decodeFromString(CheckSites.Input.serializer(), AtJson.encodeToString(CheckSites.Input.serializer(), input)),
        )
    }
}
