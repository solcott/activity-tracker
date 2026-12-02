package io.github.solcott.activitytracker.location

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/** record/record-screen-layout: the GPS signal, laps, starting without GPS and photos taken on the way. */
class RecordingRedesignTest {
    private val start = Instant.parse("2026-10-24T07:00:00Z")

    private class TestClock(var now: Instant) : Clock {
        override fun now() = now
    }

    private val clock = TestClock(start)
    private val fixes = MutableSharedFlow<LocationSample>()

    private val tracker =
        object : LocationTracker {
            override fun hasPermission() = true

            override fun updates() = fixes
        }

    private val journal = InMemoryRecordingJournal()

    private fun at(meters: Double, after: Duration, accuracy: Double = 5.0) =
        LocationSample(0.0, meters / METERS_PER_DEGREE, null, speed = null, accuracy = accuracy, time = start + after)

    private fun TestScope.recorder() = ActivityRecorder(tracker, clock, journal, dispatcher = StandardTestDispatcher(testScheduler))

    private fun TestScope.advance(to: Duration) {
        clock.now = start + to
        testScheduler.advanceUntilIdle()
    }

    private fun photo(after: Duration) = RecordingPhoto(start + after, byteArrayOf(1, 2, 3), "image/webp", 4, 3)

    // GPS signal

    @Test
    fun noFixIsSearching() {
        assertEquals(GpsSignal.Searching, GpsSignal.of(null, start))
    }

    @Test
    fun aRecentAccurateFixIsGoodUpToItsEdges() {
        assertEquals(GpsSignal.Good, GpsSignal.of(at(0.0, 0.seconds, accuracy = GpsSignal.GOOD_ACCURACY_M), start + GpsSignal.WEAK_AFTER))
    }

    @Test
    fun aRoughFixIsWeak() {
        assertEquals(GpsSignal.Weak, GpsSignal.of(at(0.0, 0.seconds, accuracy = GpsSignal.GOOD_ACCURACY_M + 0.1), start))
    }

    @Test
    fun anAgingFixIsWeakThenLost() {
        val fix = at(0.0, 0.seconds)
        assertEquals(GpsSignal.Weak, GpsSignal.of(fix, start + GpsSignal.WEAK_AFTER + 1.milliseconds))
        assertEquals(GpsSignal.Weak, GpsSignal.of(fix, start + GpsSignal.LOST_AFTER))
        assertEquals(GpsSignal.Lost, GpsSignal.of(fix, start + GpsSignal.LOST_AFTER + 1.milliseconds))
    }

    @Test
    fun watchingShowsTheFixBeforeRecordingAndRecordsNothing() = runTest {
        val recorder = recorder()
        val watching = launch { recorder.watch() }
        testScheduler.advanceUntilIdle()
        fixes.emit(at(0.0, 20.seconds, accuracy = 80.0))
        testScheduler.advanceUntilIdle()
        assertEquals(80.0, recorder.lastFix.value?.accuracy, "a rough fix still shows, as Weak")
        assertEquals(RecordingState.Status.Idle, recorder.state.value.status)
        assertEquals(0, recorder.state.value.sampleCount)
        watching.cancel()
    }

    @Test
    fun aDroppedRoughFixStillCountsForTheSignal() = runTest {
        val recorder = recorder()
        recorder.start()
        advance(0.seconds)
        recorder.onSample(at(0.0, 1.seconds, accuracy = RecordingState.MAX_ACCURACY_M + 1))
        assertEquals(0, recorder.state.value.sampleCount)
        assertNotNull(recorder.lastFix.value)
    }

    @Test
    fun aFixFromAnEarlierVisitIsDroppedSoTheSignalSearchesAgain() = runTest {
        val recorder = recorder()
        recorder.start()
        advance(0.seconds)
        recorder.onSample(at(0.0, 1.seconds))
        recorder.discard()
        assertNull(recorder.lastFix.value, "a discarded recording leaves no fix behind")

        recorder.onSample(at(0.0, 2.seconds))
        val watching = launch { recorder.watch() }
        testScheduler.advanceUntilIdle()
        assertNull(recorder.lastFix.value, "watching again starts from no fix")
        assertEquals(GpsSignal.Searching, GpsSignal.of(recorder.lastFix.value, start + 10.minutes))
        watching.cancel()
    }

    // Starting without GPS

    @Test
    fun startedWithoutGpsTimeCountsFromStartAndTheRouteFromTheFirstFix() = runTest {
        val recorder = recorder()
        recorder.start()
        advance(0.seconds)
        // The first fix two minutes after Start.
        recorder.onSample(at(0.0, 2.minutes))
        recorder.onSample(at(300.0, 3.minutes))
        clock.now = start + 3.minutes
        val result = assertNotNull(recorder.finish())

        assertEquals(start, result.state.startedAt, "time counts from Start")
        assertEquals(3.minutes, result.state.activeBeforeSegment)
        assertEquals(start + 2.minutes, result.samples.first().time, "the route begins where the first fix was")
        assertEquals(300.0, result.state.distanceMeters, 1.0)
    }

    // Laps

    @Test
    fun lapsAreMarkedWithTheirTimesAndDistances() = runTest {
        val recorder = recorder()
        recorder.start()
        advance(0.seconds)
        recorder.onSample(at(0.0, 0.seconds))
        recorder.onSample(at(400.0, 2.minutes))
        clock.now = start + 2.minutes
        recorder.lap()
        advance(2.minutes)
        recorder.onSample(at(1000.0, 5.minutes))
        clock.now = start + 5.minutes
        recorder.lap()
        advance(5.minutes)

        val laps = recorder.state.value.lapTotals(start + 6.minutes)
        assertEquals(listOf(1, 2, 3), laps.map { it.number })
        assertEquals(listOf(2.minutes, 3.minutes, 1.minutes), laps.map { it.active })
        assertEquals(listOf(400.0, 600.0, 0.0), laps.map { it.distanceMeters }.map { kotlin.math.round(it) })
    }

    @Test
    fun aLapWhilePausedIsNotMarked() = runTest {
        val recorder = recorder()
        recorder.start()
        advance(0.seconds)
        recorder.pause()
        advance(1.minutes)
        recorder.lap()
        advance(1.minutes)
        assertTrue(recorder.state.value.laps.isEmpty())
    }

    @Test
    fun lapsComeBackWithARecoveredRecording() = runTest {
        val first = recorder()
        first.start("did:plc:alice")
        advance(0.seconds)
        clock.now = start + 1.minutes
        first.lap()
        advance(1.minutes)

        val again = recorder()
        again.recover("did:plc:alice")
        assertEquals(listOf(start + 1.minutes), again.state.value.laps.map { it.at })
        assertEquals(2, again.state.value.lapTotals(start + 1.minutes).size)
    }

    // Photos

    @Test
    fun aPhotoIsKeptWithTheRecordingAtTheLastFix() = runTest {
        val recorder = recorder()
        recorder.start("did:plc:alice")
        advance(0.seconds)
        recorder.onSample(at(500.0, 1.minutes))
        assertTrue(recorder.addPhoto(photo(1.minutes), maxPhotos = 10))

        val kept = recorder.photos.value.single()
        assertEquals(500.0 / METERS_PER_DEGREE, assertNotNull(kept.longitude), 1e-9)
        assertEquals(listOf(kept.id), journal.saved.single().photos.map { it.id })
        assertTrue(kept.bytes.contentEquals(byteArrayOf(1, 2, 3)), "the bytes are kept as given, compressed and without metadata")
    }

    @Test
    fun photosSurviveTheAppStopping() = runTest {
        val first = recorder()
        first.start("did:plc:alice")
        advance(0.seconds)
        first.addPhoto(photo(1.minutes), maxPhotos = 10)

        val again = recorder()
        again.recover("did:plc:alice")
        assertEquals(1, again.photos.value.size)
    }

    @Test
    fun discardingDropsThePhotos() = runTest {
        val recorder = recorder()
        recorder.start("did:plc:alice")
        advance(0.seconds)
        recorder.addPhoto(photo(1.minutes), maxPhotos = 10)
        recorder.discard()
        assertTrue(recorder.photos.value.isEmpty())
        assertTrue(journal.saved.isEmpty())
    }

    @Test
    fun savingDropsThePhotos() = runTest {
        val recorder = recorder()
        recorder.start("did:plc:alice")
        advance(0.seconds)
        recorder.addPhoto(photo(1.minutes), maxPhotos = 10)
        recorder.finish()
        recorder.finished()
        assertTrue(recorder.photos.value.isEmpty())
    }

    @Test
    fun noMoreThanTheActivityCanHold() = runTest {
        val recorder = recorder()
        recorder.start("did:plc:alice")
        advance(0.seconds)
        assertTrue(recorder.addPhoto(photo(1.minutes), maxPhotos = 2))
        assertTrue(recorder.addPhoto(photo(2.minutes), maxPhotos = 2))
        assertFalse(recorder.addPhoto(photo(3.minutes), maxPhotos = 2))
        assertEquals(2, recorder.photos.value.size)
    }

    @Test
    fun undoRemovesAPhoto() = runTest {
        val recorder = recorder()
        recorder.start("did:plc:alice")
        advance(0.seconds)
        recorder.addPhoto(photo(1.minutes), maxPhotos = 10)
        recorder.removePhoto(recorder.photos.value.single().id)
        assertTrue(recorder.photos.value.isEmpty())
        assertTrue(journal.saved.single().photos.isEmpty())
    }

    @Test
    fun noPhotoWhileIdle() = runTest {
        val recorder = recorder()
        assertFalse(recorder.addPhoto(photo(0.seconds), maxPhotos = 10))
        assertNull(recorder.photos.value.firstOrNull())
    }

    private companion object {
        const val METERS_PER_DEGREE = 6_371_000.0 * kotlin.math.PI / 180
    }
}
