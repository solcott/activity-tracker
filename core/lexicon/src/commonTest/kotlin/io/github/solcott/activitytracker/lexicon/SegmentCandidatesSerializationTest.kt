package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.CheckSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.DatasetAgreement
import io.github.solcott.activitytracker.lexicon.app.DatasetQuality
import io.github.solcott.activitytracker.lexicon.app.DetailCount
import io.github.solcott.activitytracker.lexicon.app.FinishSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.GetRiddenSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.PutSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidate
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidateCheck
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidateRejection
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.SegmentQualityReport
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.TrailDetail
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/** The segment importer's calls (`importer.*`) as `AtJson` writes and reads them. */
class SegmentCandidatesSerializationTest {
    private val candidate =
        SegmentCandidate(
            id = "osm-way-123",
            sport = "ride",
            name = "Hogback Trail",
            line = "_p~iF~ps|U_ulLnnqC",
            source = SegmentSource.OSM,
            license = "ODbL-1.0",
        )

    @Test
    fun putRoundTrips() {
        val input = PutSegmentCandidates.Input("us-vermont", revision = "2026-10-21", candidates = listOf(candidate))
        val json = AtJson.encodeToJsonElement(PutSegmentCandidates.Input.serializer(), input).jsonObject
        assertEquals(setOf("region", "revision", "candidates"), json.keys)
        assertEquals(
            setOf("id", "sport", "name", "line", "source", "license"),
            json.getValue("candidates").jsonArray.single().jsonObject.keys,
        )
        assertEquals(input, AtJson.decodeFromJsonElement(PutSegmentCandidates.Input.serializer(), json))

        val agency =
            candidate.copy(id = "agency-1", source = SegmentSource.AGENCY, license = "CC0-1.0", attribution = "National Park Service")
        val agencyJson = AtJson.encodeToJsonElement(SegmentCandidate.serializer(), agency).jsonObject
        assertEquals(setOf("id", "sport", "name", "line", "source", "license", "attribution"), agencyJson.keys)
        assertEquals(agency, AtJson.decodeFromJsonElement(SegmentCandidate.serializer(), agencyJson))

        val output = PutSegmentCandidates.Output(listOf(SegmentCandidateRejection("osm-way-9", reason = "a line of 120 m")))
        assertEquals(
            output,
            AtJson.decodeFromString(
                PutSegmentCandidates.Output.serializer(),
                AtJson.encodeToString(PutSegmentCandidates.Output.serializer(), output),
            ),
        )
        assertEquals(Nsid.IMPORTER_PUT_SEGMENT_CANDIDATES, PutSegmentCandidates.method.nsid)
    }

    @Test
    fun finishAndListRoundTrip() {
        val finish = FinishSegmentCandidates.Input("us-vermont", revision = "2026-10-21")
        assertEquals(
            finish,
            AtJson.decodeFromString(
                FinishSegmentCandidates.Input.serializer(),
                AtJson.encodeToString(FinishSegmentCandidates.Input.serializer(), finish),
            ),
        )
        assertEquals(3, AtJson.decodeFromString(FinishSegmentCandidates.Output.serializer(), """{"removed":3}""").removed)

        val page = GetRiddenSegmentCandidates.Output(listOf(candidate), cursor = "osm-way-123")
        assertEquals(
            page,
            AtJson.decodeFromString(
                GetRiddenSegmentCandidates.Output.serializer(),
                AtJson.encodeToString(GetRiddenSegmentCandidates.Output.serializer(), page),
            ),
        )
        // Unknown fields from a newer AppView are ignored; a last page has no cursor.
        val last = AtJson.decodeFromString(GetRiddenSegmentCandidates.Output.serializer(), """{"candidates":[],"later":1}""")
        assertNull(last.cursor)
        assertEquals(Nsid.IMPORTER_GET_RIDDEN_SEGMENT_CANDIDATES, GetRiddenSegmentCandidates.method.nsid)
        assertEquals(Nsid.IMPORTER_FINISH_SEGMENT_CANDIDATES, FinishSegmentCandidates.method.nsid)
    }

    @Test
    fun qualityReportRoundTrips() {
        val report =
            SegmentQualityReport(
                datasets =
                    listOf(
                        DatasetQuality(
                            dataset = "us-ut-draper",
                            features = 180,
                            completeness = listOf(DetailCount(TrailDetail.SURFACE, given = 171)),
                            lastEdited = Instant.parse("2026-10-02T00:00:00Z"),
                            sparseLines = 1,
                            spikes = 2,
                            missedJunctions = 3,
                        ),
                    ),
                agreement =
                    listOf(
                        DatasetAgreement(
                            "us-ut-draper",
                            other = "osm",
                            detail = TrailDetail.DOG,
                            sharedMeters = 30_000,
                            agreedMeters = 24_000,
                        ),
                    ),
            )
        val finish = FinishSegmentCandidates.Input("us-utah", revision = "20261129T000000Z", quality = report)
        val json = AtJson.encodeToString(FinishSegmentCandidates.Input.serializer(), finish)
        assertEquals(finish, AtJson.decodeFromString(FinishSegmentCandidates.Input.serializer(), json))
        // An unknown edit date is left out, not written as null.
        assertFalse("medianEdited" in json)
        val output = AtJson.decodeFromString(FinishSegmentCandidates.Output.serializer(), """{"removed":0,"qualityStored":false}""")
        assertEquals(false, output.qualityStored)
        // A candidate from an older importer names no dataset.
        assertNull(
            AtJson.decodeFromString(
                    SegmentCandidate.serializer(),
                    """{"id":"a","sport":"ride","name":"A","line":"x","source":"osm","license":"ODbL-1.0"}""",
                )
                .dataset,
        )
    }

    @Test
    fun checkingCandidatesRoundTrips() {
        val input = CheckSegmentCandidates.Input("us-vermont", ids = listOf("osm-way-1", "osm-way-2"))
        assertEquals(
            """{"region":"us-vermont","ids":["osm-way-1","osm-way-2"]}""",
            AtJson.encodeToString(CheckSegmentCandidates.Input.serializer(), input),
        )
        val output =
            AtJson.decodeFromString(
                CheckSegmentCandidates.Output.serializer(),
                """{"candidates":[{"id":"osm-way-1","duplicates":["at://did:plc:alice/app.activitytracker.feed.segment/3ks"]},""" +
                    """{"id":"osm-way-2","duplicates":[]}]}""",
            )
        assertEquals(
            listOf(
                SegmentCandidateCheck("osm-way-1", duplicates = listOf(AtUri("at://did:plc:alice/app.activitytracker.feed.segment/3ks"))),
                SegmentCandidateCheck("osm-way-2", duplicates = emptyList()),
            ),
            output.candidates,
        )
        assertEquals(Nsid.IMPORTER_CHECK_SEGMENT_CANDIDATES, CheckSegmentCandidates.method.nsid)
    }

    @Test
    fun idsAreLowercaseTokensAndCallsAreNotIndexed() {
        assertTrue(SegmentCandidates.ID_PATTERN.matches("us-vermont"))
        assertFalse(SegmentCandidates.ID_PATTERN.matches("US Vermont"))
        assertFalse(SegmentCandidates.ID_PATTERN.matches("a".repeat(65)))
        assertTrue(Nsid.indexedCollections.none { it.startsWith("${Nsid.NAMESPACE}.importer.") })
    }
}
