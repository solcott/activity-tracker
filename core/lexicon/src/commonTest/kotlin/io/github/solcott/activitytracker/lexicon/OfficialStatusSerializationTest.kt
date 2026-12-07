package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.GetPathConditions
import io.github.solcott.activitytracker.lexicon.app.OfficialStatus
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.PathRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidate
import io.github.solcott.activitytracker.lexicon.app.SegmentRecord
import io.github.solcott.activitytracker.lexicon.app.closed
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** Mapped features on records and the official status on views (segments/official-trail-status). */
class OfficialStatusSerializationTest {
    private val at = Instant.parse("2026-11-28T15:15:00Z")

    @Test
    fun segmentFeaturesRoundTrip() {
        val record =
            SegmentRecord(
                "Oak Vista",
                sport = "ride",
                line = "line",
                source = "osm",
                license = "ODbL-1.0",
                createdAt = at,
                features = listOf("us-ut-draper:TC_5", "us-ut-draper:TC_7"),
            )
        val json = AtJson.encodeToString(SegmentRecord.serializer(), record)
        assertTrue(""""features":["us-ut-draper:TC_5","us-ut-draper:TC_7"]""" in json, json)
        assertEquals(record, AtJson.decodeFromString(SegmentRecord.serializer(), json))
        val plain = AtJson.encodeToString(SegmentRecord.serializer(), record.copy(features = null))
        assertFalse("features" in plain, "no features, no field")
    }

    @Test
    fun pathAndCandidateFeaturesRoundTrip() {
        val path =
            PathRecord(
                "Oak Vista Trail",
                kind = "trail",
                lines = listOf("line"),
                source = "osm",
                license = "ODbL-1.0",
                createdAt = at,
                features = listOf("us-ut-draper:TC_7"),
            )
        assertEquals(path, AtJson.decodeFromString(PathRecord.serializer(), AtJson.encodeToString(PathRecord.serializer(), path)))
        val candidate =
            SegmentCandidate(
                "c1",
                sport = "ride",
                name = "Oak",
                line = "line",
                source = "osm",
                license = "ODbL-1.0",
                features = listOf("us-ut-draper:TC_7"),
            )
        assertEquals(
            candidate,
            AtJson.decodeFromString(SegmentCandidate.serializer(), AtJson.encodeToString(SegmentCandidate.serializer(), candidate)),
        )
    }

    @Test
    fun officialStatusDecodes() {
        val json = """{"state":"closed","since":"2026-11-28T15:15:00Z","checkedAt":"2026-11-28T16:00:00Z","source":"Draper City"}"""
        val status = AtJson.decodeFromString(OfficialStatus.serializer(), json)
        assertEquals(OfficialTrailState.CLOSED, status.state)
        assertTrue(status.closed)
        assertEquals(at, status.since)
        val firstPoll =
            AtJson.decodeFromString(OfficialStatus.serializer(), """{"state":"open","checkedAt":"2026-11-28T16:00:00Z","source":"X"}""")
        assertNull(firstPoll.since)
        assertFalse(firstPoll.closed)
    }

    @Test
    fun pathConditionsRowsCarryIt() {
        val json =
            """{"segments":[{"segment":"at://did:plc:i/app.activitytracker.feed.segment/c1","name":"Oak","conditions":""" +
                """{"riders":0,"tags":[],"photoCount":0},"officialStatus":{"state":"closed","checkedAt":"2026-11-28T16:00:00Z",""" +
                """"source":"Draper City"}}],"segmentCount":6,"photoCount":0}"""
        val out = AtJson.decodeFromString(GetPathConditions.Output.serializer(), json)
        assertEquals("Draper City", out.segments.single().officialStatus?.source)
    }
}
