package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.record.RecordEvent
import io.github.solcott.activitytracker.app.record.RecordPresenter
import io.github.solcott.activitytracker.app.record.RecordScreen
import io.github.solcott.activitytracker.app.record.RecordState
import io.github.solcott.activitytracker.data.activity.trim.TrimDrafts
import io.github.solcott.activitytracker.data.segments.LivePrivacy
import io.github.solcott.activitytracker.data.segments.LiveSegment
import io.github.solcott.activitytracker.data.segments.LiveSegmentSource
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.location.ActivityRecorder
import io.github.solcott.activitytracker.location.FakeLocationTracker
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.InMemoryRecordingJournal
import io.github.solcott.activitytracker.location.LiveTarget
import io.github.solcott.activitytracker.location.LocationSample
import io.github.solcott.activitytracker.location.LocationTracker
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/** Live segments on Record (record/live-segments): the one the athlete is on, those done, and the card at a segment's end. */
class RecordLiveSegmentsTest {
    private val fixture = SessionTestFixture()
    private val start = Instant.parse("2026-12-04T15:00:00Z")

    /** Ninety seconds riding east along the equator at about 11 m/s, a fix a second. */
    private val ride = (0..90).map { LocationSample(0.0, it * 0.0001, null, speed = 11.0, accuracy = 5.0, time = start + it.seconds) }

    /** About 445 m east from 0.002° to 0.006°, passed from the 20th second to the 60th. */
    private val line = listOf(GeoPoint(0.0, 0.002), GeoPoint(0.0, 0.006))
    private val sprint =
        LiveSegment(
            uri = "at://did:plc:carol/app.activitytracker.feed.segment/sprint",
            name = "Equator Sprint",
            line = line,
            kind = SegmentKind.RUN,
            lengthMeters = 445,
            bestSeconds = 44,
            target = LiveTarget("at://did:plc:carol/app.activitytracker.feed.segment/sprint", line, 25.0, 25.0, 30.0),
        )

    private class Source(private val segments: List<LiveSegment>) : LiveSegmentSource {
        override suspend fun near(position: GeoPoint, group: String): List<LiveSegment> = segments

        override suspend fun privacy(): LivePrivacy = LivePrivacy()
    }

    /** About 330 m east from 0.011° to 0.014°, further along a longer ride. */
    private val laterLine = listOf(GeoPoint(0.0, 0.011), GeoPoint(0.0, 0.014))
    private val later =
        sprint.copy(
            uri = "at://did:plc:carol/app.activitytracker.feed.segment/later",
            name = "Later Sprint",
            line = laterLine,
            lengthMeters = 334,
            bestSeconds = null,
            target = LiveTarget("at://did:plc:carol/app.activitytracker.feed.segment/later", laterLine, 25.0, 25.0, 30.0),
        )

    /** The sprint's tiles near the start, and only the later sprint's once the athlete has ridden into new tiles. */
    private inner class MovingSource : LiveSegmentSource {
        override suspend fun near(position: GeoPoint, group: String): List<LiveSegment> =
            if (position.lng < 0.0085) listOf(sprint) else listOf(later)

        override suspend fun privacy(): LivePrivacy = LivePrivacy()
    }

    /** The sprint, with zones that can't be read. */
    private inner class UnreadZones : LiveSegmentSource {
        override suspend fun near(position: GeoPoint, group: String): List<LiveSegment> = listOf(sprint)

        override suspend fun privacy(): LivePrivacy? = null
    }

    private class StepClock(var now: Instant) : Clock {
        override fun now(): Instant = now
    }

    private val noUpdates =
        object : LocationTracker {
            override fun hasPermission() = true

            override fun updates(): Flow<LocationSample> = emptyFlow()
        }

    @Suppress("LongParameterList") // The fakes each test swaps in.
    private suspend fun TestScope.record(
        samples: List<LocationSample>,
        clock: Clock,
        source: LiveSegmentSource = Source(listOf(sprint)),
        navigator: FakeNavigator = FakeNavigator(RecordScreen),
        tracker: LocationTracker = FakeLocationTracker(samples),
        check: suspend app.cash.turbine.ReceiveTurbine<RecordState>.() -> Unit,
    ) {
        val repos = fixture.repos()
        val recorder =
            ActivityRecorder(
                tracker,
                clock,
                InMemoryRecordingJournal(),
                dispatcher = StandardTestDispatcher(testScheduler),
            )
        presenterTestOf({
            RecordPresenter(
                navigator,
                recorder,
                noUpdates,
                repos.activities,
                repos.typeChoices,
                repos.gearChoices,
                repos.defaults,
                clock,
                repos.profiles,
                TrimDrafts(),
                repos.figureTiles,
                repos.recentTypes,
                source,
                NoSensors,
                repos.newDeviceChoices,
                repos.auth,
                repos.photoReminder,
                repos.mentions,
            )
        }) {
            awaitItem().eventSink(RecordEvent.StartWithoutGps)
            check()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun onASegmentItsCardShowsAndItsLineIsHighlighted() = runTest {
        // Stopped 19 s into the sprint, about 210 m along.
        val clock = StepClock(start + 39.seconds)
        record(ride.take(40), clock) {
            val on = awaitUntil { it.segments.current != null }
            val card = assertNotNull(on.segments.current)
            assertEquals("Equator Sprint", card.name)
            assertTrue(abs(card.alongMeters - 210.0) <= 20.0, "along ${card.alongMeters}")
            assertTrue(card.elapsedSeconds in 18..20, "elapsed ${card.elapsedSeconds}")
            assertNotNull(card.gapSeconds, "a best to compare with")
            assertNotNull(on.route?.highlight, "the segment is drawn over the route")
            assertTrue(on.segments.done.isEmpty())
        }
    }

    @Test
    fun aSegmentJustFinishedShowsItsTime() = runTest {
        val clock = StepClock(start + 62.seconds)
        record(ride, clock) {
            val done = awaitUntil { it.segments.justDone != null }
            val row = assertNotNull(done.segments.justDone)
            assertEquals("Equator Sprint", row.name)
            assertEquals(40L, row.seconds)
            assertEquals(44L, row.bestSeconds)
            assertEquals(listOf("Equator Sprint"), done.segments.done.map { it.name })
            assertNull(done.segments.current)
        }
    }

    @Test
    fun catchingUpShowsNoSegmentDoneCard() = runTest {
        // Record comes back ten minutes after the ride passed the segment.
        val clock = StepClock(start + 600.seconds)
        record(ride, clock) {
            val caught = awaitUntil { it.segments.done.isNotEmpty() }
            assertNull(caught.segments.justDone)
            assertEquals(40L, caught.segments.done.single().seconds)
        }
    }

    @Test
    fun segmentsDoneStayAfterRidingIntoNewTiles() = runTest {
        // Two and a half minutes east: the sprint, then new tiles holding only the later sprint, which is done too.
        val long = (0..150).map { LocationSample(0.0, it * 0.0001, null, speed = 11.0, accuracy = 5.0, time = start + it.seconds) }
        val clock = StepClock(start + 150.seconds)
        // The fixes past the sprint wait until it is done, so the sprint's tiles are matched before the new ones load.
        val sprintDone = CompletableDeferred<Unit>()
        val gated =
            object : LocationTracker {
                override fun hasPermission() = true

                override fun updates(): Flow<LocationSample> = flow {
                    long.take(70).forEach { emit(it) }
                    sprintDone.await()
                    long.drop(70).forEach { emit(it) }
                }
            }
        record(long, clock, source = MovingSource(), tracker = gated) {
            awaitUntil { state -> state.segments.done.any { it.name == "Equator Sprint" } }
            sprintDone.complete(Unit)
            val both = awaitUntil { state -> state.segments.done.any { it.name == "Later Sprint" } }
            assertEquals(listOf("Later Sprint", "Equator Sprint"), both.segments.done.map { it.name }, "newest first")
        }
    }

    @Test
    fun nothingIsMatchedUntilTheZonesAreRead() = runTest {
        val clock = StepClock(start + 62.seconds)
        record(ride, clock, source = UnreadZones()) {
            val riding = awaitUntil { it.distanceMeters > 900 }
            testScheduler.runCurrent()
            assertTrue(mostRecentItemOr(riding).segments.isEmpty)
        }
    }

    @Test
    fun withNoSegmentsRecordShowsNone() = runTest {
        val clock = StepClock(start + 62.seconds)
        record(ride, clock, source = Source(emptyList())) {
            val riding = awaitUntil { it.distanceMeters > 900 }
            assertTrue(riding.segments.isEmpty)
            assertNull(riding.route?.highlight)
        }
    }

    @Test
    fun liveResultsAreNeverWritten() = runTest {
        val clock = StepClock(start + 62.seconds)
        val navigator = FakeNavigator(RecordScreen)
        record(ride, clock, navigator = navigator) {
            awaitUntil { it.segments.done.isNotEmpty() && it.canPublish }.eventSink(RecordEvent.Save)
            navigator.awaitPop()
        }
        val saved = fixture.putRecords.first { it["elapsedTime"] != null }
        assertTrue(fixture.putRecords.none { record -> record.toString().contains("segment") }, "nothing names a segment: $saved")
    }
}
