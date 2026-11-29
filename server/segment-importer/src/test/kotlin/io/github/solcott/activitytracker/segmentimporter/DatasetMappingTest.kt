package io.github.solcott.activitytracker.segmentimporter

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Mapping files and the licence gate (segments/trail-datasets). */
class DatasetMappingTest {
    private val dir = createTempDirectory("mappings").toFile()

    /** The repository's Draper mapping, from the root's `scripts/segment-datasets`. */
    private val draperFile: File =
        generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "scripts/segment-datasets/us-ut-draper.json") }
            .first { it.isFile }

    /** Draper's mapping written as `<id>.json` with [edit] applied to its text. */
    private fun mapping(id: String = "us-ut-draper", edit: (String) -> String = { it }): File =
        File(dir, "$id.json").apply { writeText(edit(draperFile.readText())) }

    private fun refusal(file: File): String = assertFailsWith<DatasetMapping.Invalid> { DatasetMapping.read(file) }.message.orEmpty()

    @Test
    fun drapersMapping() {
        val draper = DatasetMapping.read(draperFile)
        assertEquals("us-ut-draper", draper.id)
        assertTrue("Draper_City_Trails_view/FeatureServer/1" in draper.service?.url.orEmpty())
        assertEquals("CC-BY-4.0", draper.license)
        assertEquals("Draper City GIS Division", draper.attribution)
        assertEquals("ID" to "Name", draper.key to draper.name)
    }

    @Test
    fun malformedMapping() {
        for ((field, line) in
            listOf(
                "license" to """"license": "CC-BY-4.0",""",
                "attribution" to """"attribution": "Draper City GIS Division",""",
                "key" to """"key": "ID",""",
                "name" to """"name": "Name",""",
            )) {
            val file = mapping { it.replace(line, "") }
            val message = refusal(file)
            assertTrue(file.path in message && "no $field" in message, message)
        }
        assertTrue("not a mapping file" in refusal(mapping { "{ not json" }))
        assertTrue("doesn't match the file's name" in refusal(mapping(id = "us-ut-sandy")))
        assertTrue(
            "unknown sport group" in
                refusal(mapping { it.replace(""""hike": {"HikingAllowed": ["Yes"]}""", """"swim": {"HikingAllowed": ["Yes"]}""") }),
        )
        assertTrue("isn't one of its values" in refusal(mapping { it.replace(""""On-Leash": "leashed"""", """"On-Leash": "sometimes"""") }))
        assertTrue("can't read" in refusal(File(dir, "missing.json")))
    }

    @Test
    fun attributionLicence() {
        assertEquals("CC-BY-4.0", DatasetMapping.read(mapping()).license)
        for (open in DatasetMapping.ALLOWED_LICENSES) {
            assertEquals(open, DatasetMapping.read(mapping { it.replace("\"CC-BY-4.0\"", "\"$open\"") }).license)
        }
    }

    @Test
    fun noLicence() {
        val message = refusal(mapping { it.replace("\"CC-BY-4.0\"", "\"none\"") })
        assertTrue("license none isn't an open licence" in message, message)
    }

    @Test
    fun nonCommercialLicence() {
        val message = refusal(mapping { it.replace("\"CC-BY-4.0\"", "\"CC-BY-NC-4.0\"") })
        assertTrue("license CC-BY-NC-4.0 isn't an open licence" in message, message)
        val shareAlike = refusal(mapping { it.replace("\"CC-BY-4.0\"", "\"ODbL-1.0\"") })
        assertTrue("license ODbL-1.0 isn't an open licence" in shareAlike, "share-alike refused: $shareAlike")
    }
}
