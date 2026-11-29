package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.HIKE
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.RIDE
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.RUN
import io.github.solcott.activitytracker.lexicon.app.TrailDifficulty
import io.github.solcott.activitytracker.lexicon.app.TrailHorse
import io.github.solcott.activitytracker.lexicon.app.TrailSurfaces
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import kotlin.io.path.createTempFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * UGRC's Utah Trails and Pathways (segments/trail-candidates, segments/trail-datasets, segments/path-import) through the shipped mapping,
 * `scripts/segment-datasets/us-ut-ugrc.json`, and `ugrc-trails.geojsonl`, whose rows sit apart but for one along Draper's Oak Vista Trail.
 */
class UgrcImportTest {
    private fun resource(name: String) = File(requireNotNull(javaClass.getResource("/$name")).toURI())

    private val mappingFile: File =
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "scripts/segment-datasets/us-ut-ugrc.json") }
            .first { it.isFile }

    private val ugrc = MappedRules(DatasetMapping.read(mappingFile))
    private val draper = MappedRules(DatasetMapping.read(resource("datasets/test-draper.json")))
    private val ugrcFile = resource("ugrc-trails.geojsonl")

    /** A UGRC row's properties as [AgencyReader] passes them: field names lower-cased. */
    private fun row(vararg fields: Pair<String, String?>): Map<String, String?> =
        (mapOf("Unique_ID" to "{u}", "PrimaryName" to "Trail", "DataSource" to "Emery County", "Status" to "EXISTING") + fields).mapKeys {
            it.key.lowercase()
        }

    /** The facts a row's way gives a candidate of [group]. */
    private fun facts(group: String?, vararg fields: Pair<String, String?>): WayFacts {
        val properties = row(*fields)
        val tags =
            ugrc.attributeFields.mapNotNull { f ->
                properties[f]?.trim()?.takeIf { it.isNotEmpty() }?.let { "${AgencyRules.FIELD}$f" to it }
            }
        return ugrc.facts(tags.toMap(), group)
    }

    @Test
    fun theShippedMapping() {
        val mapping = DatasetMapping.read(mappingFile)
        assertEquals("CC-BY-4.0" to "UGRC, WFRC", mapping.license to mapping.attribution)
        assertEquals("Unique_ID" to "PrimaryName", mapping.key to mapping.name)
        assertTrue("TrailsAndPathways/FeatureServer/0" in mapping.service?.url.orEmpty())
        // The fetch asks the service for the same rows the importer keeps.
        val where = mapping.service?.where.orEmpty()
        for (term in mapping.exclude.getValue("DataSource").containing) {
            assertTrue("NOT LIKE '%${term.uppercase()}%'" in where, "the where leaves out $term")
        }
        assertTrue("DataSource IS NOT NULL" in where)
    }

    // UGRC rows other sources give are left out

    @Test
    fun rowsFromOtherSourcesAreLeftOut() {
        for (source in listOf("OSM [MMP]", "OrbitalView, USFS", "TrailNFS_Centerline", "BLM, San Juan County", "Forest Service [MMP]")) {
            assertTrue(ugrc.excludes(row("DataSource" to source)), source)
        }
        for (source in listOf("Manti-La Sal National Forest", "Orem, Trailforks", null, "", " ")) {
            assertTrue(ugrc.excludes(row("DataSource" to source)), "'$source'")
        }
        for (source in listOf("Emery County", "OrbitalView", "Draper [MMP]", "Utah State Parks")) {
            assertFalse(ugrc.excludes(row("DataSource" to source)), source)
        }
    }

    @Test
    fun leftOutRowsGiveNothingAndAreReported() {
        val data = AgencyReader.read(listOf(AgencyDataset(ugrc, ugrcFile)))
        assertEquals(mapOf<AgencyRules, Int>(ugrc to 4), data.leftOut)
        val names = data.ways.mapNotNull { it.tags[AgencyRules.NAME] }.toSet()
        for (name in listOf("Copied Path", "Shared Forest Trail", "Unknown Path")) assertFalse(name in names, name)
        // Of the two closed rows, only the county's closes anything: OSM's copy is left out first.
        assertEquals(1, data.lines.count { it.closed.isNotEmpty() })
        assertTrue(data.unmatched[ugrc].orEmpty().keys.none { it.field == "DataSource" })
    }

    @Test
    fun aCountyRowIsATrailForEveryGroup() {
        assertEquals(setOf(RIDE, RUN, HIKE), ugrc.groupsOf(row("DesignatedUses" to "Multiuse")))
    }

    // UGRC features qualify by status and designated use

    @Test
    fun designatedUsesOpenGroups() {
        assertEquals(setOf(RIDE), ugrc.groupsOf(row("DesignatedUses" to "Bike")))
        assertEquals(setOf(RUN, HIKE), ugrc.groupsOf(row("DesignatedUses" to "Pedestrian")))
        assertEquals(emptySet(), ugrc.groupsOf(row("DesignatedUses" to " ")))
    }

    @Test
    fun onlyExistingRowsAreTrails() {
        for (status in listOf("PROPOSED", "UNCERTAIN", "UNOFFICIAL", "Active", null)) {
            assertEquals(emptySet(), ugrc.groupsOf(row("Status" to status, "DesignatedUses" to "Multiuse")), "$status")
            assertEquals(emptySet(), ugrc.closedTo(row("Status" to status, "DesignatedUses" to "Multiuse")), "$status closes nothing")
        }
    }

    @Test
    fun aClosedRowClosesEveryGroup() {
        val closed = row("Status" to "CLOSED", "DesignatedUses" to "Multiuse")
        assertEquals(emptySet(), ugrc.groupsOf(closed))
        assertEquals(setOf(RIDE, RUN, HIKE), ugrc.closedTo(closed))
    }

    // UGRC fields give trail attributes

    @Test
    fun pavedPathWithHorses() {
        val facts = facts(RIDE, "SurfaceType" to "Paved", "HorseAllowed" to "Yes", "OwnerSteward" to "Lehi")
        assertEquals(TrailSurfaces.PAVED, facts.surface)
        assertEquals(TrailHorse.YES, facts.horse)
        assertEquals("Lehi", facts.operator)
        assertEquals("dirt", facts(RIDE, "SurfaceType" to "Unpaved").surface)
    }

    @Test
    fun blankHorseAccess() {
        assertNull(facts(HIKE, "HorseAllowed" to " ").horse)
        assertNull(facts(HIKE, "HorseAllowed" to "es").horse, "a truncated value isn't guessed")
    }

    // UGRC ratings give difficulty by sport group

    @Test
    fun separateRatings() {
        val fields = arrayOf("PrimaryName" to "Precipice", "BikeDifficulty" to "Expert", "HikeDifficulty" to "Intermediate")
        assertEquals(TrailDifficulty.VERY_DIFFICULT, facts(RIDE, *fields).difficulty)
        assertEquals(TrailDifficulty.MODERATE, facts(HIKE, *fields).difficulty)
        assertEquals(TrailDifficulty.MODERATE, facts(RUN, *fields).difficulty)
    }

    @Test
    fun misspeltRatings() {
        assertEquals(TrailDifficulty.EASY, facts(RIDE, "BikeDifficulty" to "Beginer").difficulty)
        assertEquals(TrailDifficulty.MODERATE, facts(RIDE, "BikeDifficulty" to "Intermedaite").difficulty)
        assertEquals(TrailDifficulty.DIFFICULT, facts(HIKE, "HikeDifficulty" to "Advanced").difficulty)
    }

    @Test
    fun truncatedValue() {
        assertNull(facts(RIDE, "BikeDifficulty" to "nner").difficulty)
    }

    // Extract end to end, and a preset's datasets take precedence in order

    @Test
    fun extractsUgrcAfterDraper() {
        val out = createTempFile("candidates", ".ndjson").toFile()
        val paths = createTempFile("paths", ".ndjson").toFile()
        val datasets = listOf(AgencyDataset(draper, resource("draper-trails.geojsonl")), AgencyDataset(ugrc, ugrcFile))
        val report = captured { extract(null, datasets, "us-utah", out, paths = paths) }
        assertTrue("Left out 4 us-ut-ugrc features by their mapping" in report, report)
        val candidates = out.readLines().drop(1).map { CandidateLine.of(it) }
        val ugrcNames = candidates.filter { it.dataset == "us-ut-ugrc" }.groupBy({ it.name.substringBefore(" (") }, { it.sport })
        assertEquals(
            mapOf(
                "Emery Wash" to setOf(RIDE, RUN, HIKE),
                "Precipice" to setOf(RIDE, RUN, HIKE),
                "Jordan River Parkway" to setOf(RIDE),
                "Riverside Walk" to setOf(RUN, HIKE),
            ),
            ugrcNames.mapValues { (_, sports) -> sports.toSet() },
            "no left-out, proposed, unofficial or closed row, and Oak Vista is Draper's",
        )
        assertEquals(setOf("test-draper"), candidates.filter { it.name.startsWith("Oak Vista") }.map { it.dataset }.toSet())
        for (c in candidates.filter { it.dataset == "us-ut-ugrc" }) assertEquals("CC-BY-4.0" to "UGRC, WFRC", c.license to c.attribution)
        val oakPaths = readPaths(paths.readLines().asSequence()).paths.filter { it.name.startsWith("Oak Vista") }
        assertEquals(listOf("Draper City GIS Division"), oakPaths.map { it.attribution })
    }

    @Test
    fun theOrderDatasetsAreGivenInDecides() {
        val out = createTempFile("candidates", ".ndjson").toFile()
        val datasets = listOf(AgencyDataset(ugrc, ugrcFile), AgencyDataset(draper, resource("draper-trails.geojsonl")))
        captured { extract(null, datasets, "us-utah", out) }
        val oak = out.readLines().drop(1).map { CandidateLine.of(it) }.filter { it.name.startsWith("Oak Vista") }
        assertEquals(setOf("us-ut-ugrc"), oak.map { it.dataset }.toSet())
    }

    @Test
    fun ugrcOpensAGroupDrapersPathLacks() {
        // Draper's Sadler Trail is open on foot and says nothing of bikes; UGRC's along it is multi-use.
        val coordinates = (0..30).joinToString(",") { "[-72.2,${north(44.4, it * 100.0)}]" }
        val nudged = (0..30).joinToString(",") { "[-72.20003,${north(44.4, it * 100.0)}]" }
        val draperFile = kotlin.io.path.createTempFile("draper", ".geojsonl").toFile()
        draperFile.writeText(
            """{"type":"Feature","properties":{"ID":"S1","Name":"Sadler Trail","HikingAllowed":"Yes"},""" +
                """"geometry":{"type":"LineString","coordinates":[$coordinates]}}""" +
                "\n",
        )
        val ugrcSadler = kotlin.io.path.createTempFile("ugrc", ".geojsonl").toFile()
        ugrcSadler.writeText(
            """{"type":"Feature","properties":{"Unique_ID":"{s}","PrimaryName":"Sadler Trail","Status":"EXISTING",""" +
                """"DesignatedUses":"Multiuse","DataSource":"Draper"},"geometry":{"type":"LineString","coordinates":[$nudged]}}""" +
                "\n",
        )
        val datasets = listOf(AgencyDataset(draper, draperFile), AgencyDataset(ugrc, ugrcSadler))
        val data = OsmData(emptyList(), emptyList(), NodeCoords(LongArray(0))) + AgencyReader.read(datasets)
        val kept = pathsOf(data, precedence = DatasetPrecedence.of(datasets)).single()
        assertEquals("Sadler Trail" to "Draper City GIS Division", kept.name to kept.attribution)
        assertEquals(listOf(RIDE, RUN, HIKE), kept.sports)
        assertEquals(2, pathsOf(data).size, "without precedence both stand")
    }

    /** The fields of a candidates line these tests read. */
    private data class CandidateLine(
        val name: String,
        val sport: String,
        val dataset: String?,
        val license: String,
        val attribution: String?,
    ) {
        companion object {
            private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

            fun of(line: String): CandidateLine {
                val entry = json.decodeFromString(CandidateEntry.serializer(), line)
                val dataset = entry.agencyFeatures?.firstOrNull()?.substringBefore(':')
                return CandidateLine(entry.name, entry.sport, dataset, entry.license, entry.attribution)
            }
        }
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
}
