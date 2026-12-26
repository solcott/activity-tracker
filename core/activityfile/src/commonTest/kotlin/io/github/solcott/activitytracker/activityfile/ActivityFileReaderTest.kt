package io.github.solcott.activitytracker.activityfile

import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

class ActivityFileReaderTest {
    private val start = Instant.parse("2026-09-20T07:00:00Z")

    private val fitRun =
        DecodedActivity(
            fileId = null,
            sessions =
                listOf(
                    DecodedSummary(
                        "running",
                        null,
                        start.toEpochMilliseconds(),
                        60.0,
                        60.0,
                        200.0,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                    ),
                ),
            laps = emptyList(),
            records = emptyList(),
        )

    /** Only what the reader looks at: a FIT header with ".FIT" at byte 8. */
    private val fitHeader = byteArrayOf(14, 16, 0, 0, 0, 0, 0, 0) + ".FIT".encodeToByteArray()

    /** A two-point running GPX, gzipped (by Python's gzip, so not by any of our gunzip actuals). */
    private val gzippedGpx =
        Base64.decode(
            "H4sIAAAAAAAC/42QTWvDMAyG7/0VRvf4q6NfxO5tu+7QQuktpG4amtjG0Zb031cuPRS6w0BIr5B4XqFyO/Ud+3VpaIM3oLgE5nwd" +
                "Tq1vDOx3n8UKtnZWNnF63VLA6uQqDMkAugGBEcYPBi6IcSPEOI4cQwxNqs7txOvQi6/vg1BCgS0xXSndorPpx3syKsWjy4PBNeRG" +
                "IiLrKjTwseQLYF22LZTWfJ4Bbe+slnpRyHWh5U4uN1JSHAmUR1Qy4B0k1f9Q8z9Q4nndQ1Cmj9g7X2gjvD4BAAA=",
        )

    private val reader = ActivityFileReader { fitRun }

    @Test fun picksFitByItsSignature() = runTest { assertEquals(200.0, reader.read(fitHeader + ByteArray(4)).single().distanceMeters) }

    /**
     * A FIT file's start: its header with its two checksum bytes, then a `file_id` of [type] behind a serial number, in either byte order.
     */
    private fun fitOfType(type: Int, bigEndian: Boolean = false): ByteArray {
        val definition = byteArrayOf(0x40, 0, if (bigEndian) 1 else 0, 0, 0, 2, 3, 4, 0x8C.toByte(), 0, 1, 0)
        return fitHeader + ByteArray(2) + definition + byteArrayOf(0, 1, 2, 3, 4, type.toByte())
    }

    @Test
    fun passesAnotherKindOfFitFileFromItsFirstMessage() = runTest {
        for (bigEndian in listOf(false, true)) {
            assertEquals("monitoring_b", assertFailsWith<NotAnActivityFileException> { reader.read(fitOfType(32, bigEndian)) }.type)
            // One the profile doesn't name is still not an activity.
            assertEquals("44", assertFailsWith<NotAnActivityFileException> { reader.read(fitOfType(44, bigEndian)) }.type)
            for (decodedInFull in listOf(4, 0xFF)) assertEquals(1, reader.read(fitOfType(decodedInFull, bigEndian)).size)
        }
    }

    @Test
    fun picksGpxAndTcxByContent() = runTest {
        val gpx =
            """<gpx version="1.1"><trk><type>walking</type><trkseg><trkpt lat="47.6" lon="-122.3"><time>2026-09-20T07:00:00Z</time></trkpt>
              </trkseg></trk></gpx>"""
        assertEquals(Sport.WALK, reader.read(gpx.encodeToByteArray()).single().type.sport)

        val tcx =
            """<?xml version="1.0"?><TrainingCenterDatabase><Activities><Activity Sport="Running"><Id>2026-09-20T07:00:00Z</Id>
              <Lap StartTime="2026-09-20T07:00:00Z"><TotalTimeSeconds>60</TotalTimeSeconds><DistanceMeters>250</DistanceMeters></Lap>
              </Activity></Activities></TrainingCenterDatabase>"""
        val activity = reader.read(tcx.encodeToByteArray()).single()
        assertEquals(Sport.RUN, activity.type.sport)
        assertEquals(250.0, activity.distanceMeters)
    }

    @Test
    fun unzipsGzippedFiles() = runTest {
        val activity = reader.read(gzippedGpx).single()
        assertEquals(Sport.RUN, activity.type.sport)
        assertEquals(start, activity.startedAt)
        assertEquals(111.2, activity.distanceMeters!!, 0.5)
    }

    @Test fun stopsAtTheUnzippedSizeCap() = runTest { assertFailsWith<ActivityFileException> { gunzip(gzippedGpx, maxBytes = 100) } }

    @Test
    fun rejectsATruncatedGzip() = runTest {
        assertFailsWith<ActivityFileException> { reader.read(gzippedGpx.copyOf(gzippedGpx.size - 30)) }
    }

    @Test
    fun picksShearwaterDivesByContent() = runTest {
        val activity = reader.read(ShearwaterFixtures.dive().encodeToByteArray()).single()
        assertEquals(Sport.DIVE, activity.type.sport)
        assertEquals("Shearwater Peregrine TX", activity.device)
        assertFailsWith<ActivityFileException> { reader.read("""<dive version="3"/>""".encodeToByteArray()) }
    }

    @Test
    fun readsEveryDiveInALogbook() = runTest {
        assertEquals(listOf(12, 13), reader.read(UddfFixtures.logbook().encodeToByteArray()).map { it.dive?.header?.diveNumber })
        assertEquals(listOf(41, 42), reader.read(SubsurfaceFixtures.logbook().encodeToByteArray()).map { it.dive?.header?.diveNumber })
    }

    @Test
    fun readsXmlAfterLeadingBlankSpace() = runTest {
        // Strava's account exports write some TCX files with spaces before the XML declaration, which XML itself doesn't allow.
        val tcx =
            """          <?xml version="1.0" encoding="UTF-8"?>
              <TrainingCenterDatabase><Activities><Activity Sport="Running"><Id>2026-09-20T07:00:00Z</Id>
              <Lap StartTime="2026-09-20T07:00:00Z"><TotalTimeSeconds>60</TotalTimeSeconds></Lap></Activity></Activities>
              </TrainingCenterDatabase>"""
        assertEquals(Sport.RUN, reader.read(tcx.encodeToByteArray()).single().type.sport)
    }

    @Test
    fun readsUtf16WithAByteOrderMark() = runTest {
        val xml = ShearwaterFixtures.dive()
        fun utf16(bigEndian: Boolean): ByteArray {
            val bom = if (bigEndian) byteArrayOf(-2, -1) else byteArrayOf(-1, -2)
            return bom +
                xml.flatMap { c ->
                    val high = (c.code shr 8).toByte()
                    val low = c.code.toByte()
                    if (bigEndian) listOf(high, low) else listOf(low, high)
                }
        }
        assertEquals(Sport.DIVE, reader.read(utf16(bigEndian = false)).single().type.sport)
        assertEquals(Sport.DIVE, reader.read(utf16(bigEndian = true)).single().type.sport)
    }

    @Test
    fun reportsEachFilesFormatAndWhetherItCameGzipped() = runTest {
        val fit = fitHeader + ByteArray(4)
        val gpx =
            """<gpx version="1.1"><trk><trkseg><trkpt lat="47.6" lon="-122.3"><time>2026-09-20T07:00:00Z</time></trkpt></trkseg></trk></gpx>"""
        val tcx =
            """<TrainingCenterDatabase><Activities><Activity Sport="Running"><Id>2026-09-20T07:00:00Z</Id>
              <Lap StartTime="2026-09-20T07:00:00Z"><TotalTimeSeconds>60</TotalTimeSeconds></Lap></Activity></Activities>
              </TrainingCenterDatabase>"""
        val cases =
            listOf(
                fit to (ActivityFileFormat.FIT to false),
                gzip(fit) to (ActivityFileFormat.FIT to true),
                gzippedGpx to (ActivityFileFormat.GPX to true),
                gpx.encodeToByteArray() to (ActivityFileFormat.GPX to false),
                tcx.encodeToByteArray() to (ActivityFileFormat.TCX to false),
                ShearwaterFixtures.dive().encodeToByteArray() to (ActivityFileFormat.SHEARWATER to false),
                UddfFixtures.logbook().encodeToByteArray() to (ActivityFileFormat.UDDF to false),
                SubsurfaceFixtures.logbook().encodeToByteArray() to (ActivityFileFormat.SUBSURFACE to false),
            )
        for ((bytes, expected) in cases) {
            val file = reader.readFile(bytes)
            assertEquals(expected, file.format to file.gzipped)
            assertEquals(reader.read(bytes).size, file.activities.size)
        }
        assertEquals(2, reader.readFile(UddfFixtures.logbook().encodeToByteArray()).activities.size)
    }

    @Test
    fun rejectsOtherFiles() = runTest {
        assertFailsWith<UnsupportedActivityFileException> { reader.read("hello".encodeToByteArray()) }
        assertFailsWith<UnsupportedActivityFileException> { reader.read("<html><body/></html>".encodeToByteArray()) }
        assertFailsWith<UnsupportedActivityFileException> { reader.read(byteArrayOf(0, 1, 2, -1, -2, 7)) }
    }
}
