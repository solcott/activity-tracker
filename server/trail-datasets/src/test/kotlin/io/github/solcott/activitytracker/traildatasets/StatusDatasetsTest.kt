package io.github.solcott.activitytracker.traildatasets

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StatusDatasetsTest {
    private val draper =
        DatasetStatus(
            field = "Condition",
            source = "Draper City",
            values = mapOf("Open" to "open", "Closed" to "closed", "Not City Maintained" to "unknown"),
            intervalMinutes = 15,
        )

    @Test
    fun `values map ignoring case and spaces`() {
        assertEquals(OfficialState.CLOSED, draper.stateOf("Closed"))
        assertEquals(OfficialState.OPEN, draper.stateOf("  open "))
        assertEquals(OfficialState.UNKNOWN, draper.stateOf("Not City Maintained"))
    }

    @Test
    fun `unlisted and blank values are unknown`() {
        assertEquals(OfficialState.UNKNOWN, draper.stateOf("Seasonal"))
        assertEquals(OfficialState.UNKNOWN, draper.stateOf(""))
        assertEquals(OfficialState.UNKNOWN, draper.stateOf(null))
    }

    @Test
    fun `a block's problems`() {
        assertNull(draper.problem())
        assertTrue(draper.copy(intervalMinutes = 1).problem()!!.contains("interval"))
        assertTrue(draper.copy(intervalMinutes = 24 * 60 + 1).problem()!!.contains("interval"))
        assertTrue(draper.copy(values = mapOf("Shut" to "shut")).problem()!!.contains("shut"))
        assertTrue(draper.copy(source = " ").problem()!!.contains("source"))
        assertTrue(draper.copy(source = "x".repeat(101)).problem()!!.contains("graphemes"))
        assertNull(draper.copy(org = "did:plc:drapercity").problem())
        assertTrue(draper.copy(org = "drapercity").problem()!!.contains("DID"))
    }

    @Test
    fun `the repo's Draper mapping is polled every 15 minutes`() {
        val read = StatusDatasets.read(repoDatasets())
        val dataset = read.datasets.single { it.id == "us-ut-draper" }
        assertEquals("ID", dataset.key)
        assertEquals(15, dataset.status.intervalMinutes)
        assertEquals("Draper City", dataset.status.source)
        assertTrue(dataset.layerUrl.endsWith("/FeatureServer/1"))
        assertEquals(emptyList(), read.refused)
    }

    @Test
    fun `refuses a bad dataset and polls the others`() {
        val dir = createTempDirectory().toFile()
        fun write(id: String, body: String) = File(dir, "$id.json").writeText(body)
        val service = """"service": {"type": "arcgis", "url": "https://example.org/FeatureServer/0"}"""
        fun status(minutes: Int) =
            """"status": {"field": "Condition", "source": "Town", "values": {"Open": "open"}, "intervalMinutes": $minutes}"""
        write("fast", """{"id": "fast", "license": "CC0-1.0", "key": "ID", $service, ${status(1)}}""")
        write("good", """{"id": "good", "license": "CC0-1.0", "key": "ID", "name": "Name", $service, ${status(30)}}""")
        write("closed", """{"id": "closed", "license": "proprietary", "key": "ID", $service, ${status(30)}}""")
        write("plain", """{"id": "plain", "license": "CC0-1.0", "key": "ID", $service}""")
        write("broken", "{")
        val read = StatusDatasets.read(dir)
        assertEquals(listOf("good"), read.datasets.map { it.id })
        assertEquals(listOf("broken.json", "closed.json", "fast.json"), read.refused.map { it.file })
        assertTrue(read.refused.single { it.file == "fast.json" }.reason.contains("interval"))
    }

    private fun repoDatasets(): File =
        generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "scripts/segment-datasets") }.first { it.isDirectory }
}
