package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipApplicationRecord
import io.github.solcott.activitytracker.lexicon.app.ClubTrailUpdateRecord
import io.github.solcott.activitytracker.lexicon.app.ClubTrailsSpaceType
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.TrailCondition
import io.github.solcott.activitytracker.lexicon.app.TrailReportRecord
import io.github.solcott.activitytracker.lexicon.app.effectiveExpiry
import io.github.solcott.activitytracker.lexicon.app.knownStatus
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * `club.trailUpdate`, `club.stewardshipApplication` and `feed.trailReport#club` as `AtJson` writes and reads them (clubs/trail-stewards).
 */
class TrailStewardSerializationTest {
    private val at = Instant.parse("2026-04-20T15:00:00Z")
    private val trail = AtUri("at://did:plc:importer/${Nsid.FEED_PATH}/corner-canyon")

    @Test
    fun trailUpdateRoundTripsWithItsType() {
        val record =
            ClubTrailUpdateRecord(
                subjects = listOf(trail),
                expiresAt = Instant.parse("2026-05-03T06:00:00Z"),
                createdAt = at,
                status = OfficialTrailState.CLOSED,
                reopensAt = Instant.parse("2026-05-03T06:00:00Z"),
                notice = "Lower loop reroute until May 3",
                conditions = listOf(TrailCondition.MUDDY),
            )
        val json = AtJson.encodeToJsonElement(ClubTrailUpdateRecord.serializer(), record).jsonObject
        assertEquals(Nsid.CLUB_TRAIL_UPDATE, json["\$type"]?.jsonPrimitive?.content)
        assertEquals(record, AtJson.decodeFromJsonElement(ClubTrailUpdateRecord.serializer(), json))
    }

    @Test
    fun anExpiryPastNinetyDaysIsReadAsNinetyDays() {
        val record = ClubTrailUpdateRecord(subjects = listOf(trail), expiresAt = at + 400.days, createdAt = at)
        assertEquals(at + 90.days, record.effectiveExpiry)
    }

    @Test
    fun anUnknownStatusIsIgnored() {
        val record = ClubTrailUpdateRecord(subjects = listOf(trail), expiresAt = at, createdAt = at, status = "rerouted")
        assertNull(record.knownStatus)
    }

    @Test
    fun applicationOmitsWhatItLacks() {
        val record =
            ClubStewardshipApplicationRecord(
                about = "Draper Trail Alliance builds and keeps the Draper foothills trails.",
                relationship = "Volunteer agreement with Draper City Parks",
                contact = "trails@drapertrails.org",
                createdAt = at,
                subjects = listOf(trail),
            )
        val json = AtJson.encodeToJsonElement(ClubStewardshipApplicationRecord.serializer(), record).jsonObject
        assertEquals(Nsid.CLUB_STEWARDSHIP_APPLICATION, json["\$type"]?.jsonPrimitive?.content)
        assertFalse("area" in json)
        assertEquals(record, AtJson.decodeFromJsonElement(ClubStewardshipApplicationRecord.serializer(), json))
    }

    @Test
    fun aReportMayNameTheClubItIsFor() {
        val segment = StrongRef(AtUri("at://did:plc:importer/${Nsid.FEED_SEGMENT}/lower-loop"), Cid("bafysegment"))
        val record =
            TrailReportRecord(segment = segment, createdAt = at, conditions = listOf(TrailCondition.MUDDY), club = Did("did:plc:dta"))
        val json = AtJson.encodeToJsonElement(TrailReportRecord.serializer(), record).jsonObject
        assertEquals("did:plc:dta", json["club"]?.jsonPrimitive?.content)
        assertEquals(record, AtJson.decodeFromJsonElement(TrailReportRecord.serializer(), json))
    }

    @Test
    fun theTrailsSpaceHoldsOnlyTrailUpdates() {
        assertEquals(listOf(Nsid.CLUB_TRAIL_UPDATE), ClubTrailsSpaceType.collections)
    }
}
