package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetSegmentLines
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.PathRecord
import io.github.solcott.activitytracker.lexicon.app.RiverGauge
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import java.io.File
import kotlin.io.path.createTempFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject

/** The gauge mapping file links sections to USGS gauges and runnable ranges, written onto their records (segments/whitewater-sections). */
class RiverGaugesTest {
    private val lat = 39.1
    private val lng = -109.1
    private val line = SegmentGeometry.encodePolyline(listOf(GeoPoint(lat, lng), GeoPoint(north(lat, 5_000.0), lng)))

    private val westwater =
        PathEntry(
            "westwater",
            PathKind.RIVER,
            "Westwater Canyon",
            listOf(line),
            5_000,
            "osm",
            "ODbL-1.0",
            sports = listOf(SegmentSportGroup.PADDLE),
            sectionElements = listOf("r123"),
        )
    private val daily = westwater.copy(id = "daily", name = "Daily", kind = PathKind.TRAIL, sectionElements = listOf("w456"))

    private fun entry(section: String = "r123", range: GaugeRange? = null, source: String? = SOURCE) =
        GaugeEntry(section, "USGS-09163500", range, source.takeIf { range != null })

    private fun link(vararg entries: GaugeEntry) = RiverGauges.link(GaugeMappingFile(entries.toList()), listOf(westwater, daily))

    @Test
    fun sectionWithARange() {
        val links = link(entry(range = GaugeRange(1_500.0, 12_000.0, "cfs")))
        assertEquals(emptyList(), links.refused)
        assertEquals(mapOf("westwater" to RiverGauge("USGS-09163500", runnableFromLps = 42_475, runnableToLps = 339_802)), links.byPath)
    }

    @Test
    fun rangeChanged() {
        val links = link(entry(range = GaugeRange(1_500.0, 14_000.0, "cfs")))
        assertEquals(396_436, links.byPath.getValue("westwater").runnableToLps)
        val metric = link(entry(range = GaugeRange(42.5, 396.4, "m3s"))).byPath.getValue("westwater")
        assertEquals(42_500 to 396_400, metric.runnableFromLps to metric.runnableToLps)
    }

    @Test
    fun rangeUpsideDown() {
        val links = link(entry(range = GaugeRange(3_000.0, 800.0, "cfs")))
        assertEquals(mapOf("westwater" to RiverGauge("USGS-09163500")), links.byPath, "the gauge link is kept")
        val why = links.refused.single()
        assertTrue("range refused" in why && "from 3000.0 down to 800.0 cfs" in why, why)
    }

    @Test
    fun aRangeNeedsAUnitAndAPublicSource() {
        assertTrue("neither cfs nor m3s" in link(entry(range = GaugeRange(1.0, 2.0, "gpm"))).refused.single())
        val unsourced = link(entry(range = GaugeRange(1_500.0, 12_000.0, "cfs"), source = null))
        assertEquals(RiverGauge("USGS-09163500"), unsourced.byPath["westwater"])
        assertTrue("public source" in unsourced.refused.single())
    }

    @Test
    fun anEntryNamingNoImportedSectionIsRefused() {
        val links =
            link(
                entry("r999"),
                entry("w456"),
                entry("n1"),
                GaugeEntry("r123", "09163500"),
                entry("r123"),
                entry("r123"),
            )
        assertEquals(mapOf("westwater" to RiverGauge("USGS-09163500")), links.byPath)
        assertEquals(5, links.refused.size, links.refused.joinToString("\n"))
        assertTrue("no section of the region's paths file is made from r999" in links.refused[0])
        assertTrue("plain paddle trail" in links.refused[1], "Daily couldn't be oriented")
        assertTrue("isn't an OSM way or relation" in links.refused[2])
        assertTrue("isn't a USGS site" in links.refused[3])
        assertTrue("already has a gauge" in links.refused[4])
    }

    @Test
    fun theFileReads() {
        val file = createTempFile("gauges", ".json").toFile()
        file.writeText(
            """{"sections":[{"section":"r123","name":"Westwater Canyon","usgsSite":"USGS-09163500",
              |"range":{"from":1500,"to":12000,"unit":"cfs"},"source":"$SOURCE"}]}"""
                .trimMargin(),
        )
        assertEquals(
            GaugeMappingFile(listOf(entry(range = GaugeRange(1_500.0, 12_000.0, "cfs")).copy(name = "Westwater Canyon"))),
            RiverGauges.read(file),
        )
        file.writeText("""{"sections":[{"section":"r123"}]}""")
        assertFailsWith<IllegalArgumentException> { RiverGauges.read(file) }
    }

    @Test
    fun theSeededFilesRead() {
        val dir = File(System.getProperty("user.dir")).resolve("../../scripts/river-gauges").normalize()
        val seeded = dir.listFiles { file -> file.extension == "json" }.orEmpty()
        for (file in seeded) RiverGauges.read(file)
    }

    @Test
    fun theCommandTakesAGaugeFile() {
        assertEquals(Command.PublishPaths(File("p.ndjson")), parse(listOf("publish-paths", "p.ndjson")))
        assertEquals(
            Command.PublishPaths(File("p.ndjson"), gauges = File("g.json")),
            parse(listOf("publish-paths", "p.ndjson", "--gauges", "g.json")),
        )
    }

    private val fake = FakeServices()
    private val clients = Clients(fake.http, fake.settings)
    private val clock =
        object : Clock {
            override fun now() = Instant.parse("2026-12-15T12:00:00Z")
        }
    private val repo = mutableMapOf<Pair<String, String>, JsonObject>()

    private fun services() {
        val segment = GetSegmentLines.SegmentLine(AtUri("at://did:plc:alice/${Nsid.FEED_SEGMENT}/3ka"), sport = "paddle", line = line)
        fake.on(Nsid.IMPORTER_GET_SEGMENT_LINES) {
            json(AtJson.encodeToString(GetSegmentLines.Output.serializer(), GetSegmentLines.Output(listOf(segment))))
        }
        fake.on("com.atproto.repo.listRecords") { call ->
            val records =
                repo
                    .filterKeys { it.first == call.params["collection"] }
                    .entries
                    .joinToString(",") { (key, value) ->
                        """{"uri":"at://${FakeServices.DID}/${key.first}/${key.second}","cid":"bafy${key.second}","value":$value}"""
                    }
            json("""{"records":[$records]}""")
        }
        fake.serveRepo(repo)
    }

    private fun record(): PathRecord = AtJson.decodeFromJsonElement(PathRecord.serializer(), repo.getValue(Nsid.FEED_PATH to "westwater"))

    @Test
    fun aRepublishWritesAChangedGaugeAndDropsARemovedEntry() = runTest {
        services()
        val gauged = link(entry(range = GaugeRange(1_500.0, 12_000.0, "cfs"))).byPath.getValue("westwater")
        assertEquals(listOf("westwater"), publishPaths(clients, listOf(westwater.copy(river = gauged)), "us-utah", clock).published)
        assertEquals(gauged, record().river)

        val raised = link(entry(range = GaugeRange(1_500.0, 14_000.0, "cfs"))).byPath.getValue("westwater")
        val changed = publishPaths(clients, listOf(westwater.copy(river = raised)), "us-utah", clock)
        assertEquals(listOf("westwater"), changed.refreshed)
        assertEquals(396_436, record().river?.runnableToLps)

        assertEquals(emptyList(), publishPaths(clients, listOf(westwater.copy(river = raised)), "us-utah", clock).refreshed, "unchanged")

        val dropped = publishPaths(clients, listOf(westwater), "us-utah", clock)
        assertEquals(listOf("westwater"), dropped.refreshed, "the entry was removed from the file")
        assertNull(record().river)
        assertTrue("river" !in repo.getValue(Nsid.FEED_PATH to "westwater"))
    }

    @Test
    fun onlyARiverPathsRecordCarriesAGauge() {
        val record = pathRecord(daily.copy(river = RiverGauge("USGS-09163500")), clock)
        assertTrue("river" !in record)
    }

    private companion object {
        const val SOURCE = "https://example.org/westwater-flows"
    }
}
