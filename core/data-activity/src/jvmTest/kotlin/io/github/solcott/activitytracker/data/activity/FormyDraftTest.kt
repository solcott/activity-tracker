package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.activityfile.ActivityFileReader
import io.github.solcott.activitytracker.activityfile.DecodedActivity
import io.github.solcott.activitytracker.activityfile.DecodedSummary
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.formy.FormyActivityRecord
import io.github.solcott.activitytracker.lexicon.formy.Metrics
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone

/** Drafts of another app's shared activity (feed/formy-adoption design 1, 8 and 9). */
class FormyDraftTest {
    private val start = Instant.parse("2026-11-02T07:00:00Z")
    private val created = Instant.parse("2026-11-02T08:00:00Z")

    /** A FIT read as a 10 km run; only the header matters to the reader, the rest comes from the fake decoder. */
    private val fitBytes = byteArrayOf(14, 16, 0, 0, 0, 0, 0, 0) + ".FIT".encodeToByteArray() + ByteArray(4)
    private val reader = ActivityFileReader {
        DecodedActivity(
            fileId = null,
            sessions =
                listOf(
                    DecodedSummary(
                        "running",
                        null,
                        start.toEpochMilliseconds(),
                        3000.0,
                        2900.0,
                        10_000.0,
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
    }

    private val record =
        FormyActivityRecord(
            sport = "run",
            startedAt = start,
            createdAt = created,
            utcOffsetMinutes = -420,
            title = "Lunch loop",
            description = "Felt good",
            distance = "9876.4",
            movingTime = 2800,
            elapsedTime = 3000,
            elevationGain = "120",
            maxSpeed = "4.5",
            polyline = "_p~iF~ps|U_ulLnnqC_mqNvxq`@",
            metrics = Metrics(avgHeartRate = 150, calories = 600, totalWork = 300),
        )

    @Test
    fun aFileBackedRecordIsReadAsAnImportWithTheRecordsWords() = runTest {
        val (draft, fallback) = FormyDraft.from(record, "3kshared", fitBytes, reader)

        assertNull(fallback)
        assertEquals(10_000.0, draft.distanceMeters, "the file's figures")
        assertEquals("Lunch loop", draft.title)
        assertEquals("Felt good", draft.description)
        assertEquals("3kshared", draft.rkey)
        assertEquals("3kshared.fit", assertNotNull(draft.source).file.fileName)
    }

    @Test
    fun aSummaryOnlyRecordHasItsFiguresAndRouteButNoTrack() = runTest {
        val (draft, fallback) = FormyDraft.from(record, "3kshared", null, reader)

        assertEquals(FormyFallback.NO_FILE, fallback)
        assertEquals(Sport.RUN, draft.type.sport)
        assertEquals(start, draft.startedAt)
        assertEquals(3000.seconds, draft.elapsed)
        assertEquals(2800L, draft.movingSeconds)
        assertEquals(9876.0, draft.distanceMeters)
        assertEquals(120.0, draft.elevationGainMeters)
        assertEquals(4.5, draft.maxSpeedMps)
        assertEquals(150, draft.avgHeartRate)
        assertEquals(600, draft.calories)
        assertEquals(300_000.0, draft.workJoules)
        assertEquals(-420, draft.utcOffsetMinutes)
        assertEquals(3, draft.route.size, "the polyline's points draw the map")
        assertNull(draft.gpx, "no track, so no segment track either")
        assertNull(draft.streams)
        assertNull(draft.source)
        assertEquals(emptyMap(), draft.categories)
        assertEquals("3kshared", draft.rkey)
    }

    @Test
    fun aDayPrecisionStartIsLocalMidnightWithStartTimeOnlyMe() = runTest {
        val day = record.copy(startedAt = Instant.parse("2026-11-02T00:00:00Z"), startedAtPrecision = "day")
        val (draft, _) = FormyDraft.from(day, "3kday", null, reader)

        assertEquals(Instant.parse("2026-11-02T07:00:00Z"), draft.startedAt, "midnight seven hours west of UTC")
        assertEquals(-420, draft.utcOffsetMinutes)
        assertEquals(mapOf(DetailCategory.START_TIME to Visibility.SELF), draft.categories)

        val noOffset = day.copy(utcOffsetMinutes = null)
        val (inZone, _) = FormyDraft.from(noOffset, "3kday", null, reader, zone = TimeZone.of("Asia/Tokyo"))
        assertEquals(Instant.parse("2026-11-01T15:00:00Z"), inZone.startedAt, "midnight in the device's zone")
        assertEquals(540, inZone.utcOffsetMinutes)
    }

    @Test
    fun anOverCapFileFallsBackToTheSummary() = runTest {
        val (draft, fallback) = FormyDraft.from(record, "3kbig", null, reader, tooLarge = true)
        assertEquals(FormyFallback.TOO_LARGE, fallback)
        assertEquals(9876.0, draft.distanceMeters)

        val (overSized, overFallback) = FormyDraft.from(record, "3kbig", ByteArray(FormyDraft.MAX_FILE_BYTES + 1), reader)
        assertEquals(FormyFallback.TOO_LARGE, overFallback)
        assertNull(overSized.source)
    }

    @Test
    fun anUnreadableFileFallsBackToTheSummary() = runTest {
        val (draft, fallback) = FormyDraft.from(record, "3kbad", "not an activity".encodeToByteArray(), reader)
        assertEquals(FormyFallback.UNREADABLE, fallback)
        assertEquals(9876.0, draft.distanceMeters)
        assertTrue(draft.route.isNotEmpty())
    }
}
