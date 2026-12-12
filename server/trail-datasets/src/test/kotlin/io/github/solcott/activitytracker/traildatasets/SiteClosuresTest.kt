package io.github.solcott.activitytracker.traildatasets

import java.io.File
import java.time.Instant
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SiteClosuresTest {
    private val raptors =
        SiteClosures(
            kind = "crag",
            reason = "Raptor nesting",
            source = "Red River Gorge Climbers' Coalition",
            intervalMinutes = 24 * 60,
            season = ClosureSeason(from = "02-01", to = "08-01", timeZone = "America/New_York"),
        )

    @Test
    fun `a block's problems`() {
        assertNull(raptors.problem())
        assertTrue(raptors.copy(kind = "summit").problem()!!.contains("kind"))
        assertTrue(raptors.copy(reason = "x".repeat(61)).problem()!!.contains("reason"))
        assertTrue(raptors.copy(season = null).problem()!!.contains("exactly one"))
        assertTrue(raptors.copy(status = ClosureStatus("State", mapOf("Closed" to "closed"))).problem()!!.contains("exactly one"))
        assertTrue(raptors.copy(season = ClosureSeason("13-01", "08-01", "UTC")).problem()!!.contains("MM-DD"))
        assertTrue(raptors.copy(season = ClosureSeason("02-01", "08-01", "Mars/Olympus")).problem()!!.contains("time zone"))
        assertTrue(raptors.copy(org = "coalition").problem()!!.contains("DID"))
    }

    @Test
    fun `a season holds its days in its time zone, wrapping past the new year`() {
        val season = assertNotNull(raptors.season)
        val (from, until) = assertNotNull(season.around(Instant.parse("2027-03-30T12:00:00Z")))
        assertEquals(Instant.parse("2027-02-01T05:00:00Z"), from)
        assertEquals(Instant.parse("2027-08-02T03:59:59.999Z"), until)
        assertNull(season.around(Instant.parse("2027-08-02T12:00:00Z")))
        // Still Aug 1 in New York.
        assertNotNull(season.around(Instant.parse("2027-08-02T02:00:00Z")))
        val winter = ClosureSeason("12-01", "03-15", "UTC")
        assertEquals(Instant.parse("2026-12-01T00:00:00Z"), winter.around(Instant.parse("2027-01-10T00:00:00Z"))?.first)
        assertEquals(Instant.parse("2027-12-01T00:00:00Z"), winter.around(Instant.parse("2027-12-10T00:00:00Z"))?.first)
        assertNull(winter.around(Instant.parse("2027-06-10T00:00:00Z")))
    }

    @Test
    fun `reads closure mappings beside status ones and refuses a bad one`() {
        val dir = createTempDirectory().toFile()
        fun write(id: String, body: String) = File(dir, "$id.json").writeText(body)
        val service = """"service": {"type": "arcgis", "url": "https://example.org/FeatureServer/0/"}"""
        write(
            "us-ky-rrg-raptors",
            """{"id":"us-ky-rrg-raptors","license":"CC0-1.0","key":"OBJECTID",$service,"siteClosures":{"kind":"crag",""" +
                """"reason":"Raptor nesting","source":"RRGCC","intervalMinutes":1440,""" +
                """"season":{"from":"02-01","to":"08-01","timeZone":"America/New_York"}}}""",
        )
        write(
            "us-bad",
            """{"id":"us-bad","license":"CC0-1.0","key":"OBJECTID",$service,"siteClosures":{"kind":"crag",""" +
                """"reason":"Nesting","source":"X","intervalMinutes":60}}""",
        )
        val read = StatusDatasets.read(dir)
        val raptorLayer = read.closures.single()
        assertEquals("us-ky-rrg-raptors", raptorLayer.id)
        assertEquals("https://example.org/FeatureServer/0", raptorLayer.layerUrl)
        assertEquals(listOf("us-bad.json"), read.refusedClosures.map { it.file })
        assertTrue(read.datasets.isEmpty() && read.refused.isEmpty())
    }
}
