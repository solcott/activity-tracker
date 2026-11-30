package io.github.solcott.activitytracker.segmentimporter

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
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
        assertEquals(
            mapOf("Easy" to "easy", "Moderate" to "moderate", "Difficult" to "difficult", "Very Difficult" to "very_difficult"),
            draper.attributes.getValue("difficulty").values,
        )
        val status = assertNotNull(draper.status)
        assertEquals("Condition" to "Draper City", status.field to status.source)
        assertEquals(15, status.intervalMinutes)
        assertEquals("unknown", status.stateOf("Not City Maintained"))
    }

    @Test
    fun badStatus() {
        val fast = refusal(mapping { it.replace("\"intervalMinutes\": 15", "\"intervalMinutes\": 1") })
        assertTrue("status interval of 1 minutes" in fast, fast)
        val shut = refusal(mapping { it.replace("\"Closed\": \"closed\"", "\"Closed\": \"shut\"") })
        assertTrue("status maps to shut" in shut, shut)
        val none = DatasetMapping.read(mapping { it.substringBefore(",\n  \"status\"") + "\n}" })
        assertNull(none.status)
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
        val difficulty = """"difficulty": {"field": "Difficulty","""
        assertTrue(
            "needs one of field and fields" in
                refusal(mapping { it.replace(difficulty, """"difficulty": {"field": "Difficulty", "fields": {"ride": "Difficulty"},""") }),
        )
        assertTrue(
            "can't have a field per sport group" in
                refusal(mapping { it.replace(""""dog": {"field": "DogsAllowed",""", """"dog": {"fields": {"ride": "DogsAllowed"},""") }),
        )
        assertTrue(
            "unknown sport group swim" in
                refusal(mapping { it.replace(difficulty, """"difficulty": {"fields": {"swim": "Difficulty"},""") }),
        )
        assertTrue(
            "isn't one of its values" in refusal(mapping { it.replace(""""Moderate": "moderate"""", """"Moderate": "blue"""") }),
        )
        val key = """"key": "ID","""
        assertTrue("require Status needs values" in refusal(mapping { it.replace(key, """$key "require": {"Status": []},""") }))
        assertTrue(
            "exclude Source leaves nothing out" in
                refusal(mapping { it.replace(key, """$key "exclude": {"Source": {"containing": []}},""") }),
        )
        assertTrue("blank text" in refusal(mapping { it.replace(key, """$key "exclude": {"Source": {"containing": [" "]}},""") }))
        val perGroup = DatasetMapping.read(mapping { it.replace(difficulty, """"difficulty": {"fields": {"ride": "BikeDifficulty"},""") })
        assertEquals("BikeDifficulty", perGroup.attributes.getValue("difficulty").fieldFor("ride"))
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

    /** Draper's mapping with its service replaced by [service]'s JSON. */
    private fun withService(service: String): File = mapping { it.replace(Regex(""""service": \{[^}]*\}"""), """"service": $service""") }

    @Test
    fun socrataService() {
        val mapping =
            DatasetMapping.read(
                withService("""{"type": "socrata", "host": "data.colorado.gov", "dataset": "3ka2-m6zm", "where": "a = 'b'"}"""),
            )
        assertEquals(
            DatasetMapping.Service("socrata", host = "data.colorado.gov", dataset = "3ka2-m6zm", where = "a = 'b'"),
            mapping.service,
        )
    }

    @Test
    fun malformedService() {
        val refusals =
            mapOf(
                """{"type": "socrata", "dataset": "3ka2-m6zm"}""" to "socrata service needs a host name",
                """{"type": "socrata", "host": "https://data.colorado.gov/", "dataset": "3ka2-m6zm"}""" to "needs a host name",
                """{"type": "socrata", "host": "data.colorado.gov", "dataset": "3ka2m6zm"}""" to "dataset 3ka2m6zm isn't a Socrata id",
                """{"type": "socrata", "host": "data.colorado.gov"}""" to "isn't a Socrata id",
                """{"type": "arcgis"}""" to "service has no url",
                """{"type": "wfs", "url": "https://example.org/wfs"}""" to "unknown service type wfs",
            )
        for ((service, expected) in refusals) {
            val message = refusal(withService(service))
            assertTrue(expected in message, "$service: $message")
        }
    }

    @Test
    fun mediaOptIn() {
        val draper = DatasetMapping.read(draperFile)
        assertEquals(Triple(true, "Description", "Photo"), Triple(draper.media, draper.description, draper.photo))
        assertTrue(
            "media needs a description or photo field" in
                refusal(mapping { it.replace(""""description": "Description",""", "").replace(""""photo": "Photo",""", "") }),
        )
        assertTrue("can't name a blank field" in refusal(mapping { it.replace(""""photo": "Photo"""", """"photo": " """") }))
        assertEquals(false, DatasetMapping.read(mapping { it.replace(""""media": true,""", "") }).media)
        val rules = MappedRules(DatasetMapping.read(mapping()))
        assertEquals(
            FeatureMedia("A loop.", "https://gisdata.example/oak.jpg"),
            rules.mediaOf(mapOf("description" to "<p>A loop.</p>", "photo" to " https://gisdata.example/oak.jpg ")),
        )
        assertEquals(
            FeatureMedia(null, "https://gisdata.example/Photos/Spring%20Hollow%20Trail.jpg"),
            rules.mediaOf(mapOf("photo" to "https://gisdata.example/Photos/Spring Hollow Trail.jpg")),
            "a photo named by its trail",
        )
        assertEquals(FeatureMedia("A loop.", null), rules.mediaOf(mapOf("description" to "A loop.", "photo" to "ftp://x/oak.jpg")))
        assertEquals(null, rules.mediaOf(mapOf("description" to " ", "photo" to null)))
        val off = MappedRules(DatasetMapping.read(mapping { it.replace(""""media": true,""", "") }))
        assertEquals(null, off.mediaOf(mapOf("description" to "A loop.", "photo" to "https://gisdata.example/oak.jpg")), "no opt-in")
    }

    @Test
    fun widthTakesAUnit() {
        val operator = """"operator": {"field": "Owner"}"""
        val width = DatasetMapping.read(mapping { it.replace(operator, """$operator, "width": {"field": "Width", "unit": "ft"}""") })
        assertEquals("ft", width.attributes.getValue("width").unit)
        assertTrue(
            "only width takes one" in refusal(mapping { it.replace(""""field": "Surface",""", """"field": "Surface", "unit": "m",""") }),
        )
        assertTrue(
            "unknown unit yd" in refusal(mapping { it.replace(operator, """$operator, "width": {"field": "Width", "unit": "yd"}""") }),
        )
    }
}
