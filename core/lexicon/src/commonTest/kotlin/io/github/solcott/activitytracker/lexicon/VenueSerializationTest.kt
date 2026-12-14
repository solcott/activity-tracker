package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteVenue
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.VenueFacility
import io.github.solcott.activitytracker.lexicon.app.VenuePick
import io.github.solcott.activitytracker.lexicon.app.admits
import io.github.solcott.activitytracker.lexicon.app.admitsAny
import io.github.solcott.activitytracker.lexicon.app.admitsSport
import io.github.solcott.activitytracker.lexicon.app.forSport
import io.github.solcott.activitytracker.lexicon.app.isKnown
import io.github.solcott.activitytracker.lexicon.app.radiusOf
import io.github.solcott.activitytracker.lexicon.app.sportOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Venues, their facilities and the athlete's venue pick as `AtJson` writes and reads them, and the facility table (sites/venues). */
class VenueSerializationTest {
    private val importer = Did("did:plc:importer")
    private val at = Instant.parse("2026-12-13T12:00:00Z")
    private val venueUri = AtUri.of(importer, Nsid.FEED_SITE, "osm-way-7")

    @Test
    fun venueKindSettings() {
        assertTrue(SiteKind.isKnown(SiteKind.VENUE))
        assertEquals(15, SiteKind.radiusOf(SiteKind.VENUE)?.min)
        assertEquals(500, SiteKind.radiusOf(SiteKind.VENUE)?.max)
        assertEquals(60, SiteKind.radiusOf(SiteKind.VENUE)?.default)
        assertNull(SiteKind.sportOf(SiteKind.VENUE))
    }

    @Test
    fun recCentreRoundTrips() {
        val record =
            SiteRecord(
                kind = SiteKind.VENUE,
                name = "County Ice & Aquatic Center",
                lat = 407_600_000,
                lng = -1_118_900_000,
                radius = 120,
                source = SegmentSource.OSM,
                license = "ODbL-1.0",
                createdAt = at,
                venue = SiteVenue(facilities = listOf(VenueFacility.POOL, VenueFacility.ICE_RINK), poolLength = 5000),
            )
        val json = AtJson.encodeToJsonElement(SiteRecord.serializer(), record).jsonObject
        val venue = json.getValue("venue").jsonObject
        assertEquals(listOf("pool", "iceRink"), venue.getValue("facilities").jsonArray.map { it.jsonPrimitive.content })
        assertEquals("5000", venue["poolLength"]?.jsonPrimitive?.content)
        assertEquals(record, AtJson.decodeFromJsonElement(SiteRecord.serializer(), json))
    }

    @Test
    fun aPickAndAnEmptyPickRoundTripOnBothRecords() {
        val swim =
            ActivityRecord(
                sport = Sport.SWIM,
                subSport = SubSport.POOL,
                startedAt = at,
                elapsedTime = 1800,
                createdAt = at,
                venue = VenuePick(site = venueUri),
            )
        val json = AtJson.encodeToJsonElement(ActivityRecord.serializer(), swim).jsonObject
        assertEquals(venueUri.toString(), json.getValue("venue").jsonObject["site"]?.jsonPrimitive?.content)
        assertEquals(swim, AtJson.decodeFromJsonElement(ActivityRecord.serializer(), json))
        val none = swim.copy(venue = VenuePick())
        assertEquals(
            none,
            AtJson.decodeFromJsonElement(ActivityRecord.serializer(), AtJson.encodeToJsonElement(ActivityRecord.serializer(), none)),
        )
        val details =
            ActivityDetailsRecord(
                activity = AtUri("at://did:plc:alice/${Nsid.FEED_ACTIVITY}/3k"),
                createdAt = at,
                venue = VenuePick(site = venueUri),
            )
        assertEquals(
            details,
            AtJson.decodeFromJsonElement(
                ActivityDetailsRecord.serializer(),
                AtJson.encodeToJsonElement(ActivityDetailsRecord.serializer(), details),
            ),
        )
    }

    @Test
    fun everyRowOfTheFacilityTableAdmitsItsSports() {
        for (facility in listOf(VenueFacility.CLIMBING, VenueFacility.BOULDERING)) {
            assertTrue(VenueFacility.admits(facility, Sport.CLIMB, null))
            assertTrue(VenueFacility.admits(facility, Sport.CLIMB, SubSport.BOULDERING))
            assertFalse(VenueFacility.admits(facility, Sport.SWIM, null))
        }
        assertTrue(VenueFacility.admits(VenueFacility.POOL, Sport.SWIM, SubSport.POOL))
        assertTrue(VenueFacility.admits(VenueFacility.POOL, Sport.SWIM, null))
        assertTrue(VenueFacility.admits(VenueFacility.POOL, Sport.WATER_FITNESS, null))
        assertTrue(VenueFacility.admits(VenueFacility.POOL, Sport.DIVE, SubSport.POOL))
        assertTrue(VenueFacility.admits(VenueFacility.POOL, Sport.DIVE, SubSport.POOL_APNEA))
        for (sport in listOf(Sport.ICE_SKATE, Sport.CURLING, Sport.ICE_HOCKEY)) {
            assertTrue(VenueFacility.admits(VenueFacility.ICE_RINK, sport, null))
            assertFalse(VenueFacility.admits(VenueFacility.POOL, sport, null))
        }
        assertTrue(VenueFacility.admits(VenueFacility.INDOOR_TRACK, Sport.RUN, SubSport.INDOOR_TRACK))
        assertTrue(VenueFacility.admits(VenueFacility.INDOOR_TRACK, Sport.RUN, null))
    }

    @Test
    fun openWaterSwimsTreadmillRunsAndOutdoorDivesAreRefused() {
        assertFalse(VenueFacility.admits(VenueFacility.POOL, Sport.SWIM, SubSport.OPEN_WATER))
        assertFalse(VenueFacility.admits(VenueFacility.INDOOR_TRACK, Sport.RUN, SubSport.TREADMILL))
        assertFalse(VenueFacility.admits(VenueFacility.POOL, Sport.DIVE, null))
        assertFalse(VenueFacility.admits("sauna", Sport.SWIM, null))
        assertFalse(VenueFacility.admitsAny(listOf(VenueFacility.POOL, VenueFacility.ICE_RINK), Sport.RIDE, null))
        assertTrue(VenueFacility.admitsAny(listOf(VenueFacility.POOL, VenueFacility.ICE_RINK), Sport.ICE_HOCKEY, null))
    }

    @Test
    fun eachSportSearchesTheFacilitiesThatAdmitIt() {
        assertEquals(listOf(VenueFacility.CLIMBING, VenueFacility.BOULDERING), VenueFacility.forSport(Sport.CLIMB))
        assertEquals(listOf(VenueFacility.POOL), VenueFacility.forSport(Sport.DIVE))
        assertEquals(listOf(VenueFacility.ICE_RINK), VenueFacility.forSport(Sport.CURLING))
        assertEquals(listOf(VenueFacility.INDOOR_TRACK), VenueFacility.forSport(Sport.RUN))
        assertFalse(VenueFacility.admitsSport(Sport.RIDE))
    }
}
