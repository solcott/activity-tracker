package io.github.solcott.activitytracker.activityfile

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/** A FIT file's kind read from its first message (feed/batch-import), on files Garmin's encoder wrote. */
class FitFileTypeTest {
    private val run = FitFixtures.run(Instant.parse("2026-09-01T07:00:00Z"))
    private val wellness = FitFixtures.monitoring(Instant.parse("2026-09-01T00:00:00Z"))

    /** Counts the files decoded in full. */
    private class Counting : FitDecoder {
        var decoded = 0

        override fun decode(bytes: ByteArray): DecodedActivity {
            decoded++
            return GarminJavaFitDecoder().decode(bytes)
        }
    }

    /** [bytes] with its first message's definition naming another message than `file_id`. */
    private fun damaged(bytes: ByteArray): ByteArray = bytes.copyOf().also { it[it[0] + 3] = 99 }

    @Test
    fun aWellnessFileIsPassedWithoutDecodingIt() = runTest {
        assertEquals("monitoring_b", FitFileType.otherThanActivity(wellness))
        val decoder = Counting()
        val error = assertFailsWith<NotAnActivityFileException> { ActivityFileReader(decoder).readFile(wellness) }
        assertEquals("monitoring_b", error.type)
        assertEquals(0, decoder.decoded)
    }

    @Test
    fun anActivityIsDecodedAsBefore() = runTest {
        assertNull(FitFileType.otherThanActivity(run))
        val decoder = Counting()
        assertEquals(listOf(DecodedActivityMapper.map(GarminJavaFitDecoder().decode(run))), ActivityFileReader(decoder).read(run))
        assertEquals(1, decoder.decoded)
    }

    @Test
    fun aFileWithADamagedFirstMessageIsDecodedToFindOut() = runTest {
        for (file in listOf(damaged(run), damaged(wellness), run.copyOf(16), run.copyOf(20))) {
            assertNull(FitFileType.otherThanActivity(file))
            val decoder = Counting()
            assertFailsWith<ActivityFileException> { ActivityFileReader(decoder).readFile(file) }
            assertEquals(1, decoder.decoded)
        }
    }
}
