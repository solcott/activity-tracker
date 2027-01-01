package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.record.HeartSensorStatus
import io.github.solcott.activitytracker.app.record.RecordEvent
import io.github.solcott.activitytracker.app.record.RecordPhase
import io.github.solcott.activitytracker.app.record.RecordPresenter
import io.github.solcott.activitytracker.app.record.RecordScreen
import io.github.solcott.activitytracker.app.record.RecordState
import io.github.solcott.activitytracker.app.sensors.SensorsSheet
import io.github.solcott.activitytracker.data.activity.trim.TrimDrafts
import io.github.solcott.activitytracker.data.segments.LiveSegmentSource
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.GearAutoAssignRecord
import io.github.solcott.activitytracker.lexicon.app.GearItemRecord
import io.github.solcott.activitytracker.lexicon.app.GearSensorLink
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.SensorKey
import io.github.solcott.activitytracker.location.ActivityRecorder
import io.github.solcott.activitytracker.location.LocationSample
import io.github.solcott.activitytracker.location.LocationTracker
import io.github.solcott.activitytracker.location.ReadingChannel
import io.github.solcott.activitytracker.location.RecordingState
import io.github.solcott.activitytracker.location.SensorDevice
import io.github.solcott.activitytracker.location.SensorKind
import io.github.solcott.activitytracker.location.SensorReading
import io.github.solcott.activitytracker.sensors.SensorLink
import io.github.solcott.activitytracker.sensors.SensorSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject

/** Record's heart rate (record/sensors): the pill's states, the Sensors sheet, and Heart rate offered once there are readings. */
class RecordHeartPresenterTest {
    private val fixture = SessionTestFixture()

    private val tracker =
        object : LocationTracker {
            override fun hasPermission() = true

            override fun updates(): Flow<LocationSample> = emptyFlow()
        }

    private val strap =
        SensorDevice(SensorKind.HeartRate, "AA:BB", "H10", manufacturer = "Polar Electro Oy", model = "H10", serialNumber = "A1B2C3D4")
    private val created = Instant.parse("2026-01-01T00:00:00Z")

    /** The strap's one connection, which the test drives. */
    private val link = MutableSharedFlow<SensorLink>(replay = 8)

    private fun TestScope.session(paired: List<SensorDevice> = listOf(strap)) =
        SensorSession(TestSensorHub { link }, TestPairedSensors(paired), StandardTestDispatcher(testScheduler))

    private suspend fun TestScope.presenter(
        session: SensorSession,
        recorder: ActivityRecorder = recorderOf(session),
    ): @Composable () -> RecordState {
        val repos = fixture.repos()
        return {
            RecordPresenter(
                FakeNavigator(RecordScreen),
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
                session,
                repos.newDeviceChoices,
                repos.auth,
                repos.photoReminder,
                repos.mentions,
            )
        }
    }

    private fun TestScope.recorderOf(session: SensorSession) =
        ActivityRecorder(tracker, Clock.System, dispatcher = StandardTestDispatcher(testScheduler), sensorFeed = session)

    private fun reading(bpm: Int) = SensorLink.Reading(SensorReading(Clock.System.now(), ReadingChannel.HeartRate, bpm))

    @Test
    fun withNoStrapThePillSaysNoneIsPaired() = runTest {
        presenterTestOf(presenter(NoSensors)) {
            val state = awaitItem()
            assertEquals(HeartSensorStatus.NotPaired, state.heart.status)
            assertNull(state.heart.zones)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aPairedStrapConnectsWhileRecordIsOpenAndShowsItsRate() = runTest {
        presenterTestOf(presenter(session())) {
            awaitUntil { it.heart.status == HeartSensorStatus.Connecting }
            link.emit(SensorLink.Connected(strap))
            link.emit(reading(142))
            val connected = awaitUntil { it.heart.bpm == 142 }
            assertEquals(HeartSensorStatus.Connected, connected.heart.status)
            link.emit(SensorLink.Lost)
            val lost = awaitUntil { it.heart.status == HeartSensorStatus.Lost }
            assertNull(lost.heart.bpm, "A lost strap shows no rate")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun thePillOpensAndClosesTheSensorsSheet() = runTest {
        presenterTestOf(presenter(session())) {
            awaitItem().eventSink(RecordEvent.OpenSensors)
            awaitUntil { it.sensorsSheet == SensorsSheet }.eventSink(RecordEvent.CloseSensors)
            awaitUntil { it.sensorsSheet == null }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun heartRateIsOfferedOnlyOnceTheRecordingHasReadings() = runTest {
        presenterTestOf(presenter(session())) {
            val first = awaitItem()
            assertFalse(DetailCategory.HEART_RATE in first.visibility.categories.map { it.category })
            first.eventSink(RecordEvent.StartWithoutGps)
            awaitUntil { it.status == RecordingState.Status.Recording }
            link.emit(SensorLink.Connected(strap))
            link.emit(reading(120))
            val read = awaitUntil { it.heart.average != null && !it.visibility.mustChoose }
            assertTrue(DetailCategory.HEART_RATE in read.visibility.categories.map { it.category })
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Records a while with the strap connected, then asks to save. */
    private suspend fun app.cash.turbine.ReceiveTurbine<RecordState>.recordWithStrapAndSave(): RecordState {
        awaitItem().eventSink(RecordEvent.StartWithoutGps)
        awaitUntil { it.status == RecordingState.Status.Recording }
        link.emit(SensorLink.Connected(strap))
        link.emit(reading(130))
        awaitUntil { it.heart.average != null }.eventSink(RecordEvent.Finish)
        awaitUntil { it.phase == RecordPhase.Finishing }.eventSink(RecordEvent.SaveRide)
        return awaitUntil { it.phase == RecordPhase.Save }
    }

    @Test
    fun aStrapLinkedToGearChoosesIt() = runTest {
        val bike = AtUri("at://${fixture.did.value}/${Nsid.GEAR_ITEM}/3tarmac")
        fixture.gear.getOrPut("repo") { mutableMapOf() }["3tarmac"] =
            AtJson.encodeToJsonElement(GearItemRecord.serializer(), GearItemRecord("Tarmac", type = GearType.BIKE, createdAt = created))
                as JsonObject
        fixture.gearAutoAssign =
            AtJson.encodeToString(
                GearAutoAssignRecord.serializer(),
                GearAutoAssignRecord(
                    created,
                    sensors = listOf(GearSensorLink(SensorKey(manufacturer = "Polar Electro Oy", serialNumber = "A1B2C3D4"), gear = bike)),
                ),
            )
        presenterTestOf(presenter(session())) {
            recordWithStrapAndSave()
            val linked = awaitUntil { bike in it.gear.selected }
            assertEquals(0, linked.newDevices.cards.size, "a linked strap isn't offered again")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anUnlinkedStrapIsOfferedAsGearOnSave() = runTest {
        presenterTestOf(presenter(session())) {
            val saving = recordWithStrapAndSave()
            val offered = if (saving.newDevices.cards.isNotEmpty()) saving else awaitUntil { it.newDevices.cards.isNotEmpty() }
            assertEquals("H10", offered.newDevices.cards.single().model)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
