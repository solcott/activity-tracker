package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidateRejection
import io.github.solcott.activitytracker.lexicon.app.StagedAmenity
import io.ktor.http.HttpStatusCode
import java.io.StringWriter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** `stage-amenities` (places/amenities) against a fake AppView: batches under one revision, then the finish, never after a failed batch. */
class StageAmenitiesTest {
    private val clock =
        object : Clock {
            override fun now() = Instant.parse("2026-12-10T12:00:00Z")
        }

    private val file =
        AmenitiesFile(
            "us-utah",
            (1..1_201).map { StagedAmenity("n$it", kind = AmenityKind.DRINKING_WATER, lat = 400_000_000 + it, lng = -1_110_000_000) },
        )

    @Test
    fun aRegionIsStagedInBatchesUnderOneRevisionThenFinished() = runTest {
        val fake = FakeServices()
        fake.on(Nsid.IMPORTER_PUT_AMENITIES) { call ->
            val first = call.body!!.getValue("amenities").jsonArray.first().jsonObject.getValue("key").jsonPrimitive.content
            if (first == "n1") json("""{"rejected":[{"id":"n7","reason":"Unknown kind"}]}""") else json("""{"rejected":[]}""")
        }
        fake.on(Nsid.IMPORTER_FINISH_AMENITIES) { json("""{"removed":3}""") }
        val result = stageAmenities(Clients(fake.http, fake.settings), file, clock)
        val puts = fake.calls(Nsid.IMPORTER_PUT_AMENITIES)
        assertEquals(listOf(500, 500, 201), puts.map { it.body!!.getValue("amenities").jsonArray.size })
        assertEquals(setOf("20261210T120000Z"), puts.map { it.body!!.getValue("revision").jsonPrimitive.content }.toSet())
        assertEquals(
            setOf(listOf("osm-us-utah", "OpenStreetMap", "ODbL-1.0")),
            puts.map { call -> listOf("dataset", "source", "license").map { call.body!!.getValue(it).jsonPrimitive.content } }.toSet(),
        )
        // The finish comes last, naming the run's dataset and revision.
        val appViewCalls = fake.calls.filter { it.host == "appview.test" }.map { it.nsid }
        assertEquals(Nsid.IMPORTER_FINISH_AMENITIES, appViewCalls.last())
        assertEquals(1, appViewCalls.count { it == Nsid.IMPORTER_FINISH_AMENITIES })
        val finish = fake.calls(Nsid.IMPORTER_FINISH_AMENITIES).single().body!!
        assertEquals(
            "osm-us-utah" to "20261210T120000Z",
            finish.getValue("dataset").jsonPrimitive.content to finish.getValue("revision").jsonPrimitive.content,
        )
        assertEquals(
            AmenityStageResult(
                "osm-us-utah",
                "20261210T120000Z",
                1_200,
                listOf(SegmentCandidateRejection("n7", reason = "Unknown kind")),
                3,
            ),
            result,
        )
    }

    @Test
    fun aFailedBatchIsNeverFinished() = runTest {
        val fake = FakeServices()
        var batches = 0
        fake.on(Nsid.IMPORTER_PUT_AMENITIES) {
            if (++batches == 2) error(HttpStatusCode.InternalServerError, "InternalServerError") else json("""{"rejected":[]}""")
        }
        fake.on(Nsid.IMPORTER_FINISH_AMENITIES) { json("""{"removed":0}""") }
        assertFailsWith<XrpcException> { stageAmenities(Clients(fake.http, fake.settings), file, clock) }
        assertEquals(2, fake.calls(Nsid.IMPORTER_PUT_AMENITIES).size)
        assertEquals(emptyList(), fake.calls(Nsid.IMPORTER_FINISH_AMENITIES))
    }

    @Test
    fun anAccountTheAppViewDoesNotTakeAsImporterIsTold() = runTest {
        val fake = FakeServices()
        fake.on(Nsid.IMPORTER_PUT_AMENITIES) { error(HttpStatusCode.Forbidden, "NotImporter") }
        assertFailsWith<Clients.NotImporter> { stageAmenities(Clients(fake.http, fake.settings), file, clock) }
        assertEquals(emptyList(), fake.calls(Nsid.IMPORTER_FINISH_AMENITIES))
    }

    @Test
    fun theFileRoundTrips() {
        val out = StringWriter()
        val written = file.copy(extractTimestamp = Instant.parse("2026-12-01T00:00:00Z"))
        writeAmenities(out, written)
        assertEquals(written, readAmenities(out.toString().lineSequence()))
        assertFailsWith<IllegalArgumentException> { readAmenities(sequenceOf("""{"region":"us-utah","amenitiesVersion":99}""")) }
    }
}
