package io.github.solcott.activitytracker.segmentimporter

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import kotlin.io.path.createTempFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * `extract` end to end on the PBF fixture, alone and with the agency fixtures, against `expected-candidates.ndjson` and
 * `expected-candidates-agency.ndjson`. After a deliberate change to the output, regenerate the expected files with `UPDATE_EXPECTED=1
 * ./gradlew :server-segment-importer:test --tests "*.ExtractTest"` and review its diff.
 */
class ExtractTest {
    @Test
    fun extractsTheFixturesCandidates() {
        val out = createTempFile("candidates", ".ndjson").toFile()
        extract(fixture(), emptyList(), "test-region", out)
        matches("expected-candidates.ndjson", out)
    }

    @Test
    fun extractsOsmAndAgencyCandidatesTogether() {
        val out = createTempFile("candidates", ".ndjson").toFile()
        extractWithAgencies(out)
        matches("expected-candidates-agency.ndjson", out)
    }

    @Test
    fun anAgencyClosureLeavesOutTheOsmCandidatesAlongIt() {
        // The Forest Service's Oak Trail restricts bikes all year, along the whole of OSM's Oak Trail.
        val out = createTempFile("candidates", ".ndjson").toFile()
        val report = extractWithAgencies(out)
        val oak =
            out.readLines()
                .drop(1)
                .map { Json.parseToJsonElement(it).jsonObject }
                .filter {
                    it.getValue("source").jsonPrimitive.content == "osm" && it.getValue("name").jsonPrimitive.content.startsWith("Oak (")
                }
                .map { "${it.getValue("sport").jsonPrimitive.content} ${it.getValue("name").jsonPrimitive.content}" }
        assertEquals(
            listOf("hike Oak (part 1)", "hike Oak (part 2)", "run Oak (part 1)", "run Oak (part 2)"),
            oak.distinct().sorted(),
            "no rides; the whole trail's runs and hikes are the agency's",
        )
        assertTrue("Left out 6 ride candidates along agency closures" in report, report)
        assertFalse("Left out" in captured { extract(fixture(), emptyList(), "test-region", out) })
    }

    private val draper by lazy { MappedRules(DatasetMapping.read(resource("datasets/test-draper.json"))) }

    @Test
    fun extractsOsmAndAMappedDatasetTogether() {
        val out = createTempFile("candidates", ".ndjson").toFile()
        val report = captured { extract(fixture(), listOf(AgencyDataset(draper, resource("draper-trails.geojsonl"))), "test-region", out) }
        matches("expected-candidates-draper.ndjson", out)
        val entries = out.readLines().drop(1).map { Json.parseToJsonElement(it).jsonObject }
        fun JsonObject.text(key: String) = get(key)?.jsonPrimitive?.content
        val draperEntries = entries.filter { it.text("source") == "agency" }
        assertTrue(draperEntries.isNotEmpty())
        for (entry in draperEntries) {
            assertEquals("CC-BY-4.0" to "Draper City GIS Division", entry.text("license") to entry.text("attribution"))
        }
        assertTrue(draperEntries.any { "test-draper:TC_7" in it.getValue("agencyFeatures").toString() })
        // Lone Peak Summit, closed to bikes, runs along OSM's Plunge.
        assertTrue(
            entries.none { it.text("source") == "osm" && it.text("sport") == "ride" && it.text("name") == "Plunge" },
            "Bikes not allowed",
        )
        assertTrue(Regex("Left out \\d+ ride candidates along agency closures").containsMatchIn(report), report)
        assertTrue("Skipped 1 test-draper features with no feature id or no line" in report, report)
        assertTrue("Unmatched test-draper DogsAllowed values: Seasonal (1)" in report, report)
        // Every candidate lists the mapped features it lies along, whatever its source (segments/trail-candidates).
        assertTrue(entries.any { it.text("source") == "osm" && "test-draper:" in it["features"].toString() }, "OSM candidates on Draper")
        assertTrue(draperEntries.all { entry -> entry.getValue("features").toString().contains("test-draper:") })
    }

    @Test
    fun pathsListTheirMappedFeatures() {
        val out = createTempFile("candidates", ".ndjson").toFile()
        val paths = createTempFile("paths", ".ndjson").toFile()
        captured {
            extract(fixture(), listOf(AgencyDataset(draper, resource("draper-trails.geojsonl"))), "test-region", out, paths = paths)
        }
        val read = paths.bufferedReader().useLines { readPaths(it) }
        val featured = read.paths.filter { !it.features.isNullOrEmpty() }
        assertTrue(featured.isNotEmpty(), "paths on Draper trails list them")
        assertTrue(featured.all { path -> path.features.orEmpty().all { it.startsWith("test-draper:") } })
        assertTrue(
            read.paths.any { it.source == "osm" && !it.features.isNullOrEmpty() },
            "an OSM path keeps an absorbed Draper trail's features",
        )
    }

    /** Runs [extract] on the PBF fixture and every agency fixture into [out], returning what it printed. */
    @Test
    fun aRunWritesItsQualityReportWithASectionPerDataset() {
        val out = createTempFile("us-utah", ".ndjson").toFile()
        val report = extractWithAgencies(out)
        val quality = assertNotNull(QualityReport.read(QualityReport.fileFor(out)))
        assertEquals(listOf("osm", "usfs", "nps", "blm"), quality.datasets.map { it.dataset })
        for (dataset in quality.datasets) assertTrue("Quality ${dataset.dataset}: " in report, report)
        // Each candidate names its dataset.
        val datasets = out.readLines().drop(1).map { Json.parseToJsonElement(it).jsonObject.getValue("dataset").jsonPrimitive.content }
        assertEquals(setOf("osm", "usfs", "nps", "blm"), datasets.toSet())
    }

    private fun extractWithAgencies(out: File): String = captured {
        extract(
            fixture(),
            listOf(
                AgencyDataset(AgencyRules.USFS, resource("usfs-trails.geojsonl")),
                AgencyDataset(AgencyRules.NPS, resource("nps-trails.geojsonl")),
                AgencyDataset(AgencyRules.BLM, resource("blm-trails.geojsonl")),
            ),
            "test-region",
            out,
        )
    }

    private fun captured(block: () -> Unit): String {
        val original = System.out
        val buffer = ByteArrayOutputStream()
        System.setOut(PrintStream(buffer, true))
        try {
            block()
        } finally {
            System.setOut(original)
        }
        return buffer.toString()
    }

    @Test
    fun extractTakesAnyMixOfInputs() {
        val pbf = File("region.osm.pbf")
        val out = File("out.ndjson")
        fun extract(vararg args: String) = parse(listOf("extract", *args))
        assertEquals(
            Command.Extract(pbf, emptyList(), "us-vermont", out),
            extract("region.osm.pbf", "--region", "us-vermont", "--out", "out.ndjson"),
        )
        assertEquals(
            Command.Extract(
                null,
                listOf(AgencyDataset(AgencyRules.USFS, File("usfs.geojsonl")), AgencyDataset(AgencyRules.NPS, File("nps.geojsonl"))),
                "us-vermont",
                out,
            ),
            extract("--agency", "usfs=usfs.geojsonl", "--region", "us-vermont", "--agency", "nps=nps.geojsonl", "--out", "out.ndjson"),
        )
        assertEquals(
            Command.Extract(pbf, listOf(AgencyDataset(AgencyRules.USFS, File("usfs.geojsonl"))), "us-vermont", out),
            extract("region.osm.pbf", "--agency", "usfs=usfs.geojsonl", "--region", "us-vermont", "--out", "out.ndjson"),
        )
        assertEquals(
            Command.Extract(null, listOf(AgencyDataset(AgencyRules.BLM, File("blm.geojsonl"))), "us-utah", out),
            extract("--agency", "blm=blm.geojsonl", "--region", "us-utah", "--out", "out.ndjson"),
        )
        val mapping = resource("datasets/test-draper.json")
        assertEquals(
            Command.Extract(pbf, listOf(AgencyDataset(draper, File("draper.geojsonl"))), "us-utah", out),
            extract("region.osm.pbf", "--dataset", "${mapping.path}=draper.geojsonl", "--region", "us-utah", "--out", "out.ndjson"),
        )
        assertEquals(
            Command.Extract(null, listOf(AgencyDataset(draper, File("draper.geojsonl"))), "us-utah", out),
            extract("--dataset", "${mapping.path}=draper.geojsonl", "--region", "us-utah", "--out", "out.ndjson"),
            "a mapped dataset alone is an input",
        )
        assertNull(extract("--dataset", mapping.path, "--region", "us-utah", "--out", "out.ndjson"), "no file")
        val missing =
            assertFailsWith<DatasetMapping.Invalid> {
                extract("--dataset", "missing/us-ut-sandy.json=sandy.geojsonl", "--region", "us-utah", "--out", "out.ndjson")
            }
        assertTrue("missing/us-ut-sandy.json" in missing.message.orEmpty())
        val nonCommercial = kotlin.io.path.createTempDirectory("mappings").toFile().resolve("test-draper.json")
        nonCommercial.writeText(mapping.readText().replace("\"CC-BY-4.0\"", "\"CC-BY-NC-4.0\""))
        val refused =
            assertFailsWith<DatasetMapping.Invalid> {
                extract("--dataset", "${nonCommercial.path}=draper.geojsonl", "--region", "us-utah", "--out", "out.ndjson")
            }
        assertTrue("CC-BY-NC-4.0 isn't an open licence" in refused.message.orEmpty())
        assertNull(extract("--agency", "fws=fws.geojsonl", "--region", "us-vermont", "--out", "out.ndjson"), "unknown kind")
        assertNull(extract("--agency", "usfs", "--region", "us-vermont", "--out", "out.ndjson"), "no file")
        assertNull(extract("--region", "us-vermont", "--out", "out.ndjson"), "no input")
        assertNull(extract("a.osm.pbf", "b.osm.pbf", "--region", "us-vermont", "--out", "out.ndjson"), "two extracts")
        assertNull(extract("a.osm.pbf", "--region", "us-vermont", "--region", "us-maine", "--out", "out.ndjson"), "two regions")
    }

    @Test
    fun extractTakesTerrainAndItsZoom() {
        fun extract(vararg args: String) = parse(listOf("extract", "a.osm.pbf", "--region", "us-utah", "--out", "o.ndjson", *args))
        val plain = extract("--terrain", "build/terrain") as Command.Extract
        assertEquals(File("build/terrain") to 12, plain.terrain to plain.terrainZoom)
        assertEquals(14, (extract("--terrain", "t", "--terrain-zoom", "14") as Command.Extract).terrainZoom)
        assertEquals(null, extract("--terrain-zoom", "14"), "a zoom needs tiles")
        assertEquals(null, extract("--terrain", "t", "--terrain-zoom", "99"))
    }

    @Test
    fun extractTakesTheRefBridgeLimit() {
        fun extract(vararg args: String) = parse(listOf("extract", "a.osm.pbf", "--region", "us-utah", "--out", "o.ndjson", *args))
        assertEquals(1000, (extract() as Command.Extract).refBridgeM)
        assertEquals(500, (extract("--ref-bridge-m", "500") as Command.Extract).refBridgeM)
        for (bad in listOf("-5", "0", "abc", "1.5")) assertNull(extract("--ref-bridge-m", bad), bad)
    }

    @Test
    fun extractTakesTheRegionsLanguage() {
        fun extract(vararg args: String) = parse(listOf("extract", *args))
        assertEquals("en", (extract("a.osm.pbf", "--region", "us-utah", "--out", "out.ndjson") as Command.Extract).language)
        assertEquals(
            "de",
            (extract("a.osm.pbf", "--region", "de-bayern", "--lang", "de", "--out", "out.ndjson") as Command.Extract).language,
        )
        assertNull(extract("a.osm.pbf", "--region", "us-utah", "--lang", "english", "--out", "out.ndjson"), "not a two-letter code")
        assertNull(extract("a.osm.pbf", "--region", "us-utah", "--lang", "EN", "--out", "out.ndjson"), "upper case")
    }

    @Test
    fun aLanguageWithNoWordListKeepsNamesAndSaysSo() {
        val out = createTempFile("candidates", ".ndjson").toFile()
        val report = captured { extract(fixture(), emptyList(), "test-region", out, GenericWords.forLanguage("de")) }
        assertTrue("No generic words for the language 'de'" in report, report)
        assertTrue(out.readLines().any { "\"name\":\"Oak Trail (part 1)\"" in it }, "names kept")
        val english = createTempFile("candidates", ".ndjson").toFile()
        assertFalse("No generic words" in captured { extract(fixture(), emptyList(), "test-region", english) })
    }

    private fun resource(name: String) = File(requireNotNull(javaClass.getResource("/$name")).toURI())

    /** [out] matches the expected file [name], or replaces it with `UPDATE_EXPECTED=1`. */
    private fun matches(name: String, out: File) {
        if (System.getenv("UPDATE_EXPECTED") == "1") out.copyTo(File("src/test/resources/$name"), overwrite = true)
        else assertEquals(resource(name).readText(), out.readText())
    }
}
