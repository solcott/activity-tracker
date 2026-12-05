package io.github.solcott.activitytracker.location

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TimeSource
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/** Heart rate kept with a recording (record/gps-recording, A recording keeps its heart rate readings). */
class ActivityRecorderSensorsTest {
    private val start = Instant.parse("2026-10-24T07:00:00Z")

    private class TestClock(var now: Instant) : Clock {
        override fun now() = now
    }

    private val clock = TestClock(start)

    private val tracker =
        object : LocationTracker {
            override fun hasPermission() = true

            override fun updates() = emptyFlow<LocationSample>()
        }

    private val journal = InMemoryRecordingJournal()

    private val strap = SensorDevice(SensorKind.HeartRate, "AA:BB", "Polar H10", "Polar", "H10", "A1B2C3D4", "5.0", 80)

    private fun TestScope.recorder() = ActivityRecorder(tracker, clock, journal, dispatcher = StandardTestDispatcher(testScheduler))

    private fun TestScope.advance(to: Duration) {
        clock.now = start + to
        testScheduler.advanceUntilIdle()
    }

    private fun bpm(value: Int, after: Duration) = SensorReading(start + after, ReadingChannel.HeartRate, value)

    @Test
    fun readingsWhilePausedArentKept() = runTest {
        val recorder = recorder()
        recorder.start(ALICE)
        advance(0.seconds)
        recorder.onReading(bpm(120, 1.seconds))
        recorder.onReading(bpm(140, 2.seconds))
        clock.now = start + 3.seconds
        recorder.pause()
        advance(3.seconds)
        recorder.onReading(bpm(90, 10.seconds)) // at the café
        clock.now = start + 20.seconds
        recorder.resume()
        advance(20.seconds)
        recorder.onReading(bpm(160, 21.seconds))

        val heart = recorder.state.value.heart
        assertEquals(3, heart.count)
        assertEquals(140, heart.average)
        assertEquals(160, heart.max)
        assertEquals(mapOf(120 to 1_000L, 140 to 1_000L), heart.millisByBpm, "140 counted until the pause, nothing across it")
        clock.now = start + 22.seconds
        val result = assertNotNull(recorder.finish())
        assertEquals(listOf(120, 140, 160), result.readings.map { it.value })
    }

    @Test
    fun aLapStartsItsOwnAverage() = runTest {
        val recorder = recorder()
        recorder.start(ALICE)
        advance(0.seconds)
        recorder.onReading(bpm(100, 1.seconds))
        clock.now = start + 2.seconds
        recorder.lap()
        advance(2.seconds)
        recorder.onReading(bpm(150, 3.seconds))
        recorder.onReading(bpm(160, 4.seconds))
        assertEquals(155, recorder.state.value.heart.lapAverage)
        assertEquals(137, recorder.state.value.heart.average)
    }

    @Test
    fun aReadingCountsUntilTheNextAtMostFiveSecondsIntoItsZone() {
        val heart =
            HeartTotals()
                .add(bpm(100, 0.seconds))
                .add(bpm(150, 2.seconds))
                .add(bpm(170, 30.seconds)) // a dropout: 150 counts 5 s, not 28
                .add(bpm(120, 31.seconds))
        assertEquals(mapOf(100 to 2_000L, 150 to 5_000L, 170 to 1_000L), heart.millisByBpm)
        // Zones from 110, 140 and 160: 100 is below them all, so it counts in the first.
        assertEquals(listOf(2_000L, 5_000L, 1_000L), heart.millisInZones(listOf(110, 140, 160)))
    }

    @Test
    fun anOldReadingCountsAsNone() {
        val heart = HeartTotals().add(bpm(130, 0.seconds))
        assertEquals(130, heart.current(start + 5.seconds))
        assertNull(heart.current(start + 6.seconds))
    }

    @Test
    fun recoveryKeepsTheReadingsAndSensors() = runTest {
        val recorder = recorder()
        recorder.start(ALICE)
        advance(0.seconds)
        recorder.onSensor(strap)
        (1..30).forEach { recorder.onReading(bpm(120 + it, it.seconds)) }
        recorder.onSensor(strap.copy(batteryPercent = 75)) // connected again later, its battery lower
        val shown = recorder.state.value.heart

        val again = recorder()
        again.recover(ALICE)
        assertEquals(shown.average, again.state.value.heart.average)
        assertEquals(shown.max, again.state.value.heart.max)
        assertEquals(shown.millisByBpm, again.state.value.heart.millisByBpm, "time in zones comes back with the readings")
        assertEquals(listOf(strap.copy(batteryPercent = 75)), again.sensors.value)
        clock.now = start + 1.minutes
        val result = assertNotNull(again.finish())
        assertEquals(30, result.readings.size)
        assertEquals(listOf(strap.copy(batteryPercent = 75)), result.sensors)
    }

    @Test
    fun aSensorWhileIdleIsntKept() = runTest {
        val recorder = recorder()
        recorder.onSensor(strap)
        recorder.onReading(bpm(120, 1.seconds))
        assertEquals(emptyList(), recorder.sensors.value)
        assertEquals(0, recorder.state.value.heart.count)
    }

    @Test
    fun aLongJournalReplaysQuickly() = runTest {
        val recorder = recorder()
        recorder.start(ALICE)
        advance(0.seconds)
        val seconds = 4.hours.inWholeSeconds.toInt()
        (1..seconds).forEach { recorder.onReading(bpm(100 + it % 60, it.seconds)) }

        val mark = TimeSource.Monotonic.markNow()
        recorder().recover(ALICE)
        assertEquals(true, mark.elapsedNow() < 5.seconds, "replaying 4 hours of readings took ${mark.elapsedNow()}")
    }

    private companion object {
        const val ALICE = "did:plc:alice"
    }
}
