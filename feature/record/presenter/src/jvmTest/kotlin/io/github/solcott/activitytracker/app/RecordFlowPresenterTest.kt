package io.github.solcott.activitytracker.app

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.edit.DetailsEvent
import io.github.solcott.activitytracker.app.edit.PhotoDescriptionsEvent
import io.github.solcott.activitytracker.app.edit.PickedPhoto
import io.github.solcott.activitytracker.app.record.FigureKind
import io.github.solcott.activitytracker.app.record.RecordAction
import io.github.solcott.activitytracker.app.record.RecordEvent
import io.github.solcott.activitytracker.app.record.RecordPhase
import io.github.solcott.activitytracker.app.record.RecordPresenter
import io.github.solcott.activitytracker.app.record.RecordScreen
import io.github.solcott.activitytracker.app.record.RecordState
import io.github.solcott.activitytracker.data.activity.trim.TrimDrafts
import io.github.solcott.activitytracker.data.segments.LiveSegmentSource
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.location.ActivityRecorder
import io.github.solcott.activitytracker.location.GpsSignal
import io.github.solcott.activitytracker.location.InMemoryRecordingJournal
import io.github.solcott.activitytracker.location.LocationSample
import io.github.solcott.activitytracker.location.LocationTracker
import io.github.solcott.activitytracker.location.RecordingState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.io.bytestring.ByteString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** record/record-screen-layout: Ready waits for a fix, Finish asks in the sheet, the Save step, laps, photos and figure tiles. */
class RecordFlowPresenterTest {
    private val fixture = SessionTestFixture()

    /** Positions the test sends when it likes, dated now so the signal reads them as fresh. */
    private val fixes = MutableSharedFlow<LocationSample>(replay = 1)

    private val tracker =
        object : LocationTracker {
            override fun hasPermission() = true

            override fun updates(): Flow<LocationSample> = fixes
        }

    private fun fix(east: Int) = LocationSample(0.0, east * 0.0001, null, speed = 3.0, accuracy = 5.0, time = Clock.System.now())

    private fun TestScope.recorder(journal: InMemoryRecordingJournal = InMemoryRecordingJournal()) =
        ActivityRecorder(tracker, Clock.System, journal, dispatcher = StandardTestDispatcher(testScheduler))

    private fun presenter(
        recorder: ActivityRecorder,
        repos: SessionTestFixture.Repos,
        navigator: FakeNavigator = FakeNavigator(RecordScreen),
    ): @Composable () -> RecordState = {
        RecordPresenter(
            navigator,
            recorder,
            tracker,
            repos.activities,
            repos.typeChoices,
            repos.gearChoices,
            repos.defaults,
            Clock.System,
            repos.profiles,
            TrimDrafts(),
            repos.figureTiles,
            repos.recentTypes,
            LiveSegmentSource.None,
            NoSensors,
            repos.newDeviceChoices,
            repos.auth,
            repos.photoReminder,
            repos.mentions,
        )
    }

    private val photo = PickedPhoto(ByteString(byteArrayOf(1, 2, 3)), "image/webp", 4, 3)

    @Test
    fun startIsHeldWhileSearchingAndStartWithoutGpsStartsAnyway() = runTest {
        val repos = fixture.repos()
        val recorder = recorder()
        presenterTestOf(presenter(recorder, repos)) {
            val ready = awaitItem()
            assertEquals(RecordPhase.Ready, ready.phase)
            assertEquals(GpsSignal.Searching, ready.signal)
            assertFalse(ready.enabled(RecordAction.Start))
            ready.eventSink(RecordEvent.Start)
            testScheduler.runCurrent()
            assertEquals(RecordingState.Status.Idle, recorder.state.value.status, "Start waits for a fix")

            ready.eventSink(RecordEvent.StartWithoutGps)
            assertEquals(RecordPhase.Recording, awaitUntil { it.status == RecordingState.Status.Recording }.phase)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFixLetsStartGo() = runTest {
        val repos = fixture.repos()
        presenterTestOf(presenter(recorder(), repos)) {
            awaitItem()
            fixes.emit(fix(0))
            val good = awaitUntil { it.signal == GpsSignal.Good }
            assertTrue(good.enabled(RecordAction.Start))
            assertNotNull(good.position)
            good.eventSink(RecordEvent.Start)
            awaitUntil { it.status == RecordingState.Status.Recording }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun finishAsksAndKeepGoingGoesOn() = runTest {
        val repos = fixture.repos()
        presenterTestOf(presenter(recorder(), repos)) {
            awaitItem().eventSink(RecordEvent.StartWithoutGps)
            awaitUntil { it.phase == RecordPhase.Recording }.eventSink(RecordEvent.Finish)
            val asking = awaitUntil { it.phase == RecordPhase.Finishing }
            assertEquals(RecordingState.Status.Recording, asking.status, "the recording goes on while Finish asks")
            asking.eventSink(RecordEvent.KeepGoing)
            assertEquals(RecordingState.Status.Recording, awaitUntil { it.phase == RecordPhase.Recording }.status)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun saveRideOpensTheSaveStepAndBackReturnsToTheQuestion() = runTest {
        val repos = fixture.repos()
        val navigator = FakeNavigator(RecordScreen)
        presenterTestOf(presenter(recorder(), repos, navigator)) {
            awaitItem().eventSink(RecordEvent.StartWithoutGps)
            awaitUntil { it.phase == RecordPhase.Recording }.eventSink(RecordEvent.Finish)
            awaitUntil { it.phase == RecordPhase.Finishing }.eventSink(RecordEvent.SaveRide)
            val saveStep = awaitUntil { it.phase == RecordPhase.Save && it.status == RecordingState.Status.Paused }
            saveStep.eventSink(RecordEvent.Back)
            val back = awaitUntil { it.phase == RecordPhase.Finishing }
            assertEquals(RecordingState.Status.Paused, back.status, "the recording is kept")
            navigator.expectNoGoToEvents()
            navigator.expectNoPopEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun lapsAreListedNewestFirst() = runTest {
        val repos = fixture.repos()
        presenterTestOf(presenter(recorder(), repos)) {
            awaitItem().eventSink(RecordEvent.StartWithoutGps)
            awaitUntil { it.phase == RecordPhase.Recording }.eventSink(RecordEvent.Lap)
            awaitUntil { it.laps.size == 2 }.eventSink(RecordEvent.Lap)
            val laps = awaitUntil { it.laps.size == 3 }.laps
            assertEquals(listOf(3, 2, 1), laps.map { it.number })
            assertEquals(listOf(true, false, false), laps.map { it.current })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aPhotoIsKeptAndUndoTakesItBack() = runTest {
        val repos = fixture.repos()
        presenterTestOf(presenter(recorder(), repos)) {
            awaitItem().eventSink(RecordEvent.StartWithoutGps)
            val recording = awaitUntil { it.phase == RecordPhase.Recording }
            assertTrue(recording.canTakePhoto)
            recording.eventSink(RecordEvent.PhotoTaken(photo))
            val taken = awaitUntil { it.photoJustTaken != null }
            assertEquals(1, taken.photoCount)
            assertEquals(1, taken.details.media.size, "the Save step starts with it")
            taken.eventSink(RecordEvent.UndoPhoto)
            val undone = awaitUntil { it.photoCount == 0 }
            assertNull(undone.photoJustTaken)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aTileChosenForASportIsKept() = runTest {
        val repos = fixture.repos()
        presenterTestOf(presenter(recorder(), repos)) {
            val ready = awaitItem()
            assertEquals(FigureKind.Climb, ready.tiles[3].kind)
            ready.eventSink(RecordEvent.ChooseTile(3, FigureKind.LapDistance))
            awaitUntil { it.tiles[3].kind == FigureKind.LapDistance }
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals("LapDistance", repos.figureTiles.tiles("run").first()?.get(3))
    }

    /**
     * record/record-screen-layout, Adding a photo on Save and Three laps: the saved ride carries the photo taken on the way and the one
     * added on the Save step, its description and laps; a second Save while the first runs sends nothing more.
     */
    @Test
    fun theSaveStepSavesPhotosDescriptionAndLapsOnce() = runTest {
        val repos = fixture.repos()
        val navigator = FakeNavigator(RecordScreen)
        presenterTestOf(presenter(recorder(), repos, navigator)) {
            awaitItem().eventSink(RecordEvent.StartWithoutGps)
            awaitUntil { it.phase == RecordPhase.Recording }
            (0..20).forEach { fixes.emit(fix(it)) }
            val moving = awaitUntil { it.distanceMeters > 100 }
            moving.eventSink(RecordEvent.PhotoTaken(photo))
            awaitUntil { it.photoCount == 1 }.eventSink(RecordEvent.Lap)
            (21..40).forEach { fixes.emit(fix(it)) }
            awaitUntil { it.laps.size == 2 && it.distanceMeters > 300 }.eventSink(RecordEvent.Finish)
            awaitUntil { it.phase == RecordPhase.Finishing }.eventSink(RecordEvent.SaveRide)
            val saveStep = awaitUntil { it.phase == RecordPhase.Save }
            saveStep.details.description.setTextAndPlaceCursorAtEnd("Dusty climbs, then a tailwind home.")
            // feed/mentions: of a ride not saved yet, only what's typed is sent.
            typeMention(saveStep.details.description, " Up @wig", FakeMentions.WIGGLY_WOODS) { it.details.mentions }
            assertEquals(listOf(mapOf("q" to listOf("wig"))), fixture.mentions.asked)
            saveStep.details.eventSink(DetailsEvent.PhotosPicked(persistentListOf(photo)))
            // feed/photo-descriptions: the photo taken on the way and the one added each keep their own description.
            describe(awaitUntil { it.details.media.size == 2 }, 0, "Ridge at dusk")
            describe(awaitUntil { it.details.descriptions.isDescribed(0) }, 1, "Café stop")
            val ready = awaitUntil { it.details.descriptions.isDescribed(1) && !it.visibility.mustChoose }
            assertEquals(listOf("Ridge at dusk", "Café stop"), ready.details.media.map { it.alt })
            ready.eventSink(RecordEvent.Save)
            ready.eventSink(RecordEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        val record: JsonObject = fixture.putRecords.single { it["\$type"]?.jsonPrimitive?.content == Nsid.FEED_ACTIVITY }
        assertEquals("Dusty climbs, then a tailwind home. Up Wiggly Woods", record.getValue("description").jsonPrimitive.content)
        assertTrue(FakeMentions.WIGGLY_WOODS in record.getValue("descriptionFacets").toString())
        assertEquals(
            listOf("Ridge at dusk", "Café stop"),
            record.getValue("media").jsonArray.map { it.jsonObject["alt"]?.jsonPrimitive?.content },
            "the photo taken on the way and the one added",
        )
        assertEquals(2, record.getValue("lapSpeeds").jsonArray.size, "both laps")
        // Over 400 m recorded, so its best over 400 m is saved with it, for distance time goals (goals/goal-marks).
        assertEquals(400, record.getValue("bestEfforts").jsonArray.first().jsonObject.getValue("distance").jsonPrimitive.int)
    }

    /** Opens the sheet for the photo at [index] in [state]'s form, types [alt] and stores it with Done. */
    private suspend fun app.cash.turbine.ReceiveTurbine<RecordState>.describe(state: RecordState, index: Int, alt: String) {
        state.details.descriptions.eventSink(PhotoDescriptionsEvent.Open(index))
        awaitUntil { it.details.descriptions.editing == index }.details.descriptions.field.setTextAndPlaceCursorAtEnd(alt)
        awaitUntil { it.details.descriptions.count == alt.length }.details.descriptions.eventSink(PhotoDescriptionsEvent.Done)
    }

    @Test
    fun photosStopAtTheActivitysLimit() = runTest {
        val repos = fixture.repos()
        presenterTestOf(presenter(recorder(), repos)) {
            awaitItem().eventSink(RecordEvent.StartWithoutGps)
            var state = awaitUntil { it.phase == RecordPhase.Recording }
            repeat(state.maxPhotos) { index ->
                state.eventSink(RecordEvent.PhotoTaken(photo))
                state = awaitUntil { it.photoCount == index + 1 }
            }
            assertTrue(state.photosFull)
            assertFalse(state.canTakePhoto)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
