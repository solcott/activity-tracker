package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.ClubEventDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubTrailUpdateRecord
import io.github.solcott.activitytracker.lexicon.app.CourseGrantRequest
import io.github.solcott.activitytracker.lexicon.app.CourseGrantView
import io.github.solcott.activitytracker.lexicon.app.GetCourseCrossings
import io.github.solcott.activitytracker.lexicon.app.GetSegmentLeaderboard
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.TrailStewardshipRace
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Course grants' fields as `AtJson` writes and reads them (clubs/race-events, segments/trail-updates, segments/segment-leaderboards). */
class CourseGrantSerializationTest {
    private val at = Instant.parse("2026-05-16T13:00:00Z")
    private val segment = AtUri("at://did:plc:importer/${Nsid.FEED_SEGMENT}/lower-loop")

    @Test
    fun aRaceCarriesItsCourseGrantRequest() {
        val details =
            ClubEventDetailsRecord(
                kind = ClubEventKind.WORKOUT,
                timeZone = "America/Denver",
                createdAt = at,
                race =
                    ClubEventDetailsRecord.Race(
                        course = listOf(StrongRef(segment, Cid("bafyseg"))),
                        windowStart = at,
                        windowEnd = Instant.parse("2026-05-17T02:00:00Z"),
                        courseGrant = CourseGrantRequest(contact = "races@example.com", about = "Permit 2026-114 from Draper City"),
                    ),
            )
        val json = AtJson.encodeToJsonElement(ClubEventDetailsRecord.serializer(), details).jsonObject
        val grant = json["race"]?.jsonObject?.get("courseGrant")?.jsonObject
        assertEquals("races@example.com", grant?.get("contact")?.jsonPrimitive?.content)
        assertEquals(details, AtJson.decodeFromJsonElement(ClubEventDetailsRecord.serializer(), json))

        val bare = details.copy(race = details.race?.copy(courseGrant = CourseGrantRequest(contact = "races@example.com")))
        val bareJson = AtJson.encodeToJsonElement(ClubEventDetailsRecord.serializer(), bare).toString()
        assertFalse("about" in bareJson)
        val withdrawn = details.copy(race = details.race?.copy(courseGrant = null))
        assertFalse("courseGrant" in AtJson.encodeToString(ClubEventDetailsRecord.serializer(), withdrawn))
    }

    @Test
    fun aGrantViewReadsItsStateAndChange() {
        val view =
            AtJson.decodeFromString(
                CourseGrantView.serializer(),
                """{"state":"waiting","changed":true,"windowEnd":"2026-05-17T02:00:00Z","somethingNew":1}""",
            )
        assertEquals("waiting", view.state)
        assertEquals(true, view.changed)
        assertEquals(Instant.parse("2026-05-17T02:00:00Z"), view.windowEnd)
    }

    @Test
    fun aScheduledTrailUpdateRoundTrips() {
        val record =
            ClubTrailUpdateRecord(
                subjects = listOf(segment),
                expiresAt = Instant.parse("2026-05-18T06:00:00Z"),
                createdAt = at,
                status = OfficialTrailState.CLOSED,
                startsAt = at,
                endsAt = Instant.parse("2026-05-17T02:00:00Z"),
            )
        val json = AtJson.encodeToJsonElement(ClubTrailUpdateRecord.serializer(), record).jsonObject
        assertEquals("2026-05-16T13:00:00Z", json["startsAt"]?.jsonPrimitive?.content)
        assertEquals(record, AtJson.decodeFromJsonElement(ClubTrailUpdateRecord.serializer(), json))
        val unscheduled = AtJson.encodeToString(ClubTrailUpdateRecord.serializer(), record.copy(startsAt = null, endsAt = null))
        assertFalse("startsAt" in unscheduled || "endsAt" in unscheduled)
    }

    @Test
    fun aRaceClosureNamesItsRaceOnlyWhenServed() {
        val race = TrailStewardshipRace(windowEnd = Instant.parse("2026-05-17T02:00:00Z"))
        val json = AtJson.encodeToString(TrailStewardshipRace.serializer(), race)
        assertFalse("name" in json || "event" in json)
        assertEquals(race, AtJson.decodeFromString(TrailStewardshipRace.serializer(), json))
    }

    @Test
    fun theLeaderboardAsksForAndReadsRaceEfforts() {
        val params = GetSegmentLeaderboard.Params(segment, raceEfforts = "hidden")
        val json = AtJson.encodeToJsonElement(GetSegmentLeaderboard.Params.serializer(), params).jsonObject
        assertEquals("hidden", json["raceEfforts"]?.jsonPrimitive?.content)
        val output = AtJson.decodeFromString(GetSegmentLeaderboard.Output.serializer(), """{"entries":[],"raced":true}""")
        assertTrue(output.raced == true)
        assertNull(AtJson.decodeFromString(GetSegmentLeaderboard.Output.serializer(), """{"entries":[]}""").raced)
    }

    @Test
    fun courseCrossingsQuery() {
        assertEquals(Nsid.CLUB_GET_COURSE_CROSSINGS, GetCourseCrossings.method.nsid)
        val output = AtJson.decodeFromString(GetCourseCrossings.Output.serializer(), """{"crossings":[]}""")
        assertTrue(output.crossings.isEmpty())
    }
}
