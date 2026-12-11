package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.Nsid
import java.io.File
import kotlin.io.path.createTempFile
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Boundary datasets (clubs/organization-accounts): mappings, how features become boundaries, and `stage-boundaries`' run. */
class BoundaryDatasetsTest {
    private val counties =
        BoundaryMapping(
            id = "us-ut-counties",
            title = "Utah County Boundaries",
            license = "CC-BY-4.0",
            attribution = "UGRC",
            kind = "county",
            name = BoundaryMapping.NameRule("NAME", case = "title", suffix = " County"),
            keyField = "FIPS_STR",
        )

    private fun square(west: Double, south: Double, size: Double) =
        "[[[$west,$south],[${west + size},$south],[${west + size},${south + size}],[$west,${south + size}],[$west,$south]]]"

    private fun feature(properties: String, geometry: String?) =
        """{"type":"Feature","properties":{$properties},"geometry":${geometry ?: "null"}}"""

    @Test
    fun theRepositorysMappingsAreOpenAndRead() {
        val mappings =
            File(repoRoot(), "scripts/boundary-datasets").listFiles { f -> f.extension == "json" }!!.map { BoundaryMapping.read(it) }
        assertEquals(setOf("us-ut-counties", "us-ut-municipalities", "usfs-r4-forests"), mappings.map { it.id }.toSet())
        mappings.forEach { assertEquals("arcgis", it.service?.type, it.id) }
    }

    @Test
    fun aMappingWithAClosedLicenceIsRefused() {
        val file = createTempFile(suffix = ".json")
        file.writeText(Json.encodeToString(BoundaryMapping.serializer(), counties.copy(license = "proprietary")))
        assertFailsWith<BoundaryMapping.Invalid> { BoundaryMapping.read(file.toFile()) }
    }

    @Test
    fun featuresBecomeNamedKeyedBoundariesAndPartsSharingAKeyAreJoined() {
        val read =
            readBoundaries(
                counties,
                sequenceOf(
                    feature(
                        """"NAME":"SALT LAKE","FIPS_STR":"49035"""",
                        """{"type":"Polygon","coordinates":${square(-112.2, 40.4, 0.5)}}""",
                    ),
                    feature(
                        """"NAME":"BOX ELDER","FIPS_STR":"49003"""",
                        """{"type":"Polygon","coordinates":${square(-114.0, 41.0, 1.0)}}""",
                    ),
                    feature(
                        """"NAME":"BOX ELDER","FIPS_STR":"49003"""",
                        """{"type":"Polygon","coordinates":${square(-112.0, 41.0, 0.5)}}""",
                    ),
                    feature(""""NAME":"NOWHERE"""", null),
                    feature(""""FIPS_STR":"49999"""", """{"type":"Polygon","coordinates":${square(0.0, 0.0, 1.0)}}"""),
                ),
            )
        assertEquals(listOf("49035" to "Salt Lake County", "49003" to "Box Elder County"), read.boundaries.map { it.key to it.name })
        val saltLake = Json.parseToJsonElement(read.boundaries[0].geometry).jsonObject
        assertEquals("Polygon", saltLake.getValue("type").jsonPrimitive.content)
        assertEquals(
            setOf("-112.2,40.4", "-111.7,40.4", "-111.7,40.9", "-112.2,40.9"),
            saltLake
                .getValue("coordinates")
                .jsonArray[0]
                .jsonArray
                .map { p -> p.jsonArray.joinToString(",") { it.jsonPrimitive.content } }
                .toSet(),
        )
        val boxElder = Json.parseToJsonElement(read.boundaries[1].geometry).jsonObject
        assertEquals("MultiPolygon", boxElder.getValue("type").jsonPrimitive.content)
        assertEquals(2, boxElder.getValue("coordinates").jsonArray.size)
        assertEquals(listOf("feature 4: no polygon", "feature 5: no NAME"), read.skipped)
    }

    @Test
    fun aKeyWithoutAKeyFieldIsTheNamesSlug() {
        assertEquals("salt-lake-city", keyOf("Salt Lake City"))
        assertEquals("uinta-wasatch-cache-national-forest", keyOf("Uinta-Wasatch-Cache National Forest"))
        assertEquals("St. George", nameOf("St. George", BoundaryMapping.NameRule("NAME")))
        assertEquals("Manti-La Sal", nameOf("MANTI-LA SAL", BoundaryMapping.NameRule("NAME", case = "title")))
    }

    @Test
    fun anOutlineIsSimplifiedToAboutTwentyMetres() {
        // A square edge with 200 points 1 m off a straight line: simplified, only its corners are left.
        val wobbly = (0..200).joinToString(",") { i -> "[${-112.0 + i * 0.0005},${40.0 + (i % 2) * 0.00001}]" }
        val ring = "[$wobbly,[-111.9,40.1],[-112.0,40.1],[-112.0,40.0]]"
        val read =
            readBoundaries(counties, sequenceOf(feature(""""NAME":"X","FIPS_STR":"1"""", """{"type":"Polygon","coordinates":[$ring]}""")))
        val positions = Json.parseToJsonElement(read.boundaries.single().geometry).jsonObject.getValue("coordinates").jsonArray[0].jsonArray
        assertTrue(positions.size <= 6, "${positions.size} positions")
    }

    @Test
    fun aBoundaryOfManyIslandsThatNeverFitsIsSkippedNotLoopedOn() {
        // Simplifying never drops a ring, so 40 islands stay over a 500-character limit however coarse the tolerance.
        val islands = (0 until 40).joinToString(",", "[", "]") { square(-112.0 + it * 0.1, 40.0, 0.01) }
        val read =
            readBoundaries(
                counties,
                sequenceOf(
                    feature(""""NAME":"ISLES","FIPS_STR":"1"""", """{"type":"MultiPolygon","coordinates":$islands}"""),
                    feature(""""NAME":"SMALL","FIPS_STR":"2"""", """{"type":"Polygon","coordinates":${square(-111.0, 41.0, 0.5)}}"""),
                ),
                maxGeometry = 500,
            )
        assertEquals(listOf("2"), read.boundaries.map { it.key })
        assertEquals(listOf("boundary 1: over 500 characters however simplified"), read.skipped)
    }

    @Test
    fun aDatasetIsStagedInBatchesUnderOneRevisionThenFinished() = runTest {
        val fake = FakeServices()
        fake.on(Nsid.IMPORTER_PUT_BOUNDARIES) { json("""{"rejected":[{"id":"k3","reason":"Not a valid Polygon or MultiPolygon"}]}""") }
        fake.on(Nsid.IMPORTER_FINISH_BOUNDARIES) { json("""{"removed":4}""") }
        val clock =
            object : Clock {
                override fun now() = Instant.parse("2026-12-10T12:00:00Z")
            }
        val features =
            (1..25).map {
                feature(""""NAME":"C$it","FIPS_STR":"k$it"""", """{"type":"Polygon","coordinates":${square(-112.0, 40.0 + it, 0.5)}}""")
            }
        val result = stageBoundaries(Clients(fake.http, fake.settings), counties, readBoundaries(counties, features.asSequence()), clock)
        val puts = fake.calls(Nsid.IMPORTER_PUT_BOUNDARIES)
        assertEquals(listOf(20, 5), puts.map { it.body!!.getValue("boundaries").jsonArray.size })
        assertEquals(setOf("20261210T120000Z"), puts.map { it.body!!.getValue("revision").jsonPrimitive.content }.toSet())
        assertEquals("UGRC", puts.first().body!!.getValue("attribution").jsonPrimitive.content)
        assertEquals(
            "us-ut-counties",
            fake.calls(Nsid.IMPORTER_FINISH_BOUNDARIES).single().body!!.getValue("dataset").jsonPrimitive.content,
        )
        assertEquals(
            BoundaryStageResult("us-ut-counties", "20261210T120000Z", staged = 23, rejected = result.rejected, removed = 4),
            result,
        )
    }

    @Test
    fun theCommandTakesMappingsWithTheirFiles() {
        val root = repoRoot()
        val command = parse(listOf("stage-boundaries", "$root/scripts/boundary-datasets/us-ut-counties.json=counties.geojsonl"))
        val dataset = (command as Command.StageBoundaries).datasets.single()
        assertEquals("us-ut-counties" to File("counties.geojsonl"), dataset.mapping.id to dataset.file)
        assertEquals(null, parse(listOf("stage-boundaries")))
    }

    private fun repoRoot(): File =
        generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "scripts/boundary-datasets").isDirectory }
}
