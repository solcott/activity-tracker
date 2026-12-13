package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.TrackType
import io.github.solcott.activitytracker.location.SegmentGeometry
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import kotlin.io.path.createTempFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.locationtech.jts.algorithm.Area
import org.locationtech.jts.geom.Coordinate

/**
 * `extract` end to end on the lap-track fixture (`tracks.osm`, generated: see the README): an unnamed running track drawn clockwise in a
 * named school, a 2.1 km cycle circuit, an unnamed 140 m pump track in a sports park mapped as a multipolygon, a two-way kart raceway, a
 * track mapped as an area, an indoor velodrome, a raceway that doesn't close and an unnamed track in no venue; then the file read and
 * staged as the `segment-import` skill's stage step does.
 */
class ExtractTracksTest {
    private fun tracksFixture(): File = File(requireNotNull(ExtractTracksTest::class.java.getResource("/tracks.osm.pbf")).toURI())

    private data class Row(val sport: String, val type: String?, val name: String, val ccw: Boolean, val closed: Boolean)

    @Test
    fun theFixturesTracksAreCandidatesAndTheRestAreCounted() {
        val out = createTempFile("tracks", ".ndjson").toFile()
        val log = captured { extract(tracksFixture(), emptyList(), "test-tracks", out) }
        val file = out.bufferedReader().useLines { readCandidates(it) }
        assertTrue(file.candidates.all { it.kind == SegmentKind.TRACK && it.oneWay == true }, "no trail candidates from track ways")
        val rows =
            file.candidates
                .map { c ->
                    val points = checkNotNull(SegmentGeometry.decodePolyline(c.line))
                    val ccw = Area.ofRingSigned(points.map { Coordinate(it.lng, it.lat) }.toTypedArray()) < 0
                    Row(c.sport, c.trackType, c.name, ccw, points.first() == points.last())
                }
                .sortedBy { it.name }
        assertEquals(
            listOf(
                Row("ride", TrackType.CYCLING, "Draper Cycle Circuit", ccw = true, closed = true),
                Row("run", TrackType.RUNNING, "Highland High School Track", ccw = true, closed = true),
                Row("motor", TrackType.CIRCUIT, "Miller Kart Circuit (clockwise)", ccw = false, closed = true),
                Row("motor", TrackType.CIRCUIT, "Miller Kart Circuit (counterclockwise)", ccw = true, closed = true),
                Row("ride", TrackType.PUMP, "Valley Sports Park Pump Track", ccw = true, closed = true),
            ),
            rows,
        )
        val surfaces = file.candidates.associate { it.name to it.trail?.surfaces?.map { s -> s.surface } }
        assertEquals(listOf("paved"), surfaces["Valley Sports Park Pump Track"])
        assertTrue(
            "Tracks osm: 8 track ways gave 5 candidates; skipped 1 areas, 1 indoor, 1 unclosed, 1 unnamed outside any named venue" in log,
            log,
        )
    }

    @Test
    fun theStageStepAcceptsTheFileAndSendsEachTracksType() = runTest {
        val out = createTempFile("tracks", ".ndjson").toFile()
        captured { extract(tracksFixture(), emptyList(), "test-tracks", out) }
        val fake = FakeServices()
        fake.on(Nsid.IMPORTER_PUT_SEGMENT_CANDIDATES) { json("""{"rejected":[]}""") }
        fake.on(Nsid.IMPORTER_FINISH_SEGMENT_CANDIDATES) { json("""{"removed":0}""") }
        val clock =
            object : Clock {
                override fun now() = Instant.parse("2026-12-13T12:00:00Z")
            }
        val file = out.bufferedReader().useLines { readCandidates(it) }.copy(quality = QualityReport.read(QualityReport.fileFor(out)))
        val result = stage(Clients(fake.http, fake.settings), file, clock)
        assertEquals(5, result.staged)
        val sent = fake.calls(Nsid.IMPORTER_PUT_SEGMENT_CANDIDATES).single().body!!.getValue("candidates").jsonArray.map { it.jsonObject }
        assertEquals(
            listOf("circuit", "circuit", "cycling", "pump", "running"),
            sent.map { it.getValue("trackType").jsonPrimitive.content }.sorted(),
        )
        assertTrue(sent.all { it.getValue("kind").jsonPrimitive.content == "track" })
    }

    private fun captured(block: () -> Unit): String {
        val buffer = ByteArrayOutputStream()
        val original = System.out
        System.setOut(PrintStream(buffer, true))
        try {
            block()
        } finally {
            System.setOut(original)
        }
        return buffer.toString()
    }
}
