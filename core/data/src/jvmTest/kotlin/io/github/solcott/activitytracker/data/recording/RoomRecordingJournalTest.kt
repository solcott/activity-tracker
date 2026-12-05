package io.github.solcott.activitytracker.data.recording

import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.location.LocationSample
import io.github.solcott.activitytracker.location.ReadingChannel
import io.github.solcott.activitytracker.location.RecordedSport
import io.github.solcott.activitytracker.location.RecordingEvent
import io.github.solcott.activitytracker.location.RecordingPhoto
import io.github.solcott.activitytracker.location.SensorDevice
import io.github.solcott.activitytracker.location.SensorKind
import io.github.solcott.activitytracker.location.SensorReading
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/** Recordings saved as they happen (record/gps-recording): kept per account, in order, until deleted. */
class RoomRecordingJournalTest {
    private val db = inMemoryDatabase()
    private val journal = RoomRecordingJournal(db)
    private val start = Instant.parse("2026-10-24T07:00:00Z")

    private fun sample(seconds: Int, altitude: Double? = null) =
        LocationSample(45.0, 7.0 + seconds * 0.0001, altitude, speed = 3.0, accuracy = 4.0, time = start + seconds.seconds)

    @Test
    fun eventsComeBackInOrder() = runTest {
        val id = journal.begin("did:plc:alice", start)
        val events =
            listOf(
                RecordingEvent.Sample(sample(0, altitude = 120.5)),
                RecordingEvent.Sample(sample(1)),
                RecordingEvent.Paused(start + 2.seconds),
                RecordingEvent.Resumed(start + 60.seconds),
                RecordingEvent.Sample(sample(61)),
            )
        events.forEach { journal.append(id, it) }

        val saved = journal.unfinished("did:plc:alice")!!
        assertEquals(id, saved.id)
        assertEquals(start, saved.startedAt)
        assertEquals(events, saved.events)
    }

    @Test
    fun theSportComesBackAsLastKept() = runTest {
        val id = journal.begin("did:plc:alice", start)
        assertNull(journal.unfinished("did:plc:alice")!!.sport, "none kept yet")

        journal.useSport(id, RecordedSport("running"))
        journal.useSport(id, RecordedSport("cycling", "gravelCycling"))

        assertEquals(RecordedSport("cycling", "gravelCycling"), journal.unfinished("did:plc:alice")!!.sport)
    }

    @Test
    fun anotherAccountsRecordingIsntTheirs() = runTest {
        journal.begin("did:plc:alice", start)
        assertNull(journal.unfinished("did:plc:bob"))
    }

    @Test
    fun deletingLeavesNothing() = runTest {
        val id = journal.begin("did:plc:alice", start)
        journal.append(id, RecordingEvent.Sample(sample(0)))
        journal.delete(id)

        assertNull(journal.unfinished("did:plc:alice"))
        assertEquals(emptyList(), db.recordings().events(id))
    }

    @Test
    fun lapsAndPhotosAreKeptUntilDeleted() = runTest {
        val id = journal.begin("did:plc:alice", start)
        journal.append(id, RecordingEvent.Lap(start + 90.seconds))
        val photoId = journal.addPhoto(id, RecordingPhoto(start + 60.seconds, byteArrayOf(9, 8, 7), "image/webp", 4, 3, 45.0, 7.0))
        journal.addPhoto(id, RecordingPhoto(start + 70.seconds, byteArrayOf(1), "image/webp", 1, 1))

        val saved = journal.unfinished("did:plc:alice")!!
        assertEquals(listOf(RecordingEvent.Lap(start + 90.seconds)), saved.events)
        assertEquals(2, saved.photos.size)
        assertTrue(saved.photos.first().bytes.contentEquals(byteArrayOf(9, 8, 7)))
        assertEquals(45.0, saved.photos.first().latitude)

        journal.removePhoto(photoId)
        assertEquals(1, journal.unfinished("did:plc:alice")!!.photos.size)

        journal.delete(id)
        assertEquals(emptyList(), db.recordings().photos(id))
    }

    @Test
    fun readingsAndSensorsComeBackUntilDeleted() = runTest {
        val strap = SensorDevice(SensorKind.HeartRate, "AA:BB", "Polar H10", "Polar", "H10", "A1B2C3D4", "5.0", 80)
        val other = SensorDevice(SensorKind.HeartRate, "CC:DD", "HRM-Pro")
        val id = journal.begin("did:plc:alice", start)
        journal.useSensor(id, strap)
        journal.append(id, RecordingEvent.Sample(sample(1)))
        journal.append(id, RecordingEvent.Reading(SensorReading(start + 1.seconds, ReadingChannel.HeartRate, 131)))
        journal.useSensor(id, other)
        journal.useSensor(id, strap.copy(batteryPercent = 75))

        val saved = journal.unfinished("did:plc:alice")!!
        assertEquals(listOf(SensorReading(start + 1.seconds, ReadingChannel.HeartRate, 131)), saved.readings)
        assertEquals(1, saved.samples.size)
        assertEquals(listOf(strap.copy(batteryPercent = 75), other), saved.sensors, "first connected first, updated in place")

        journal.delete(id)
        assertEquals(emptyList(), db.recordings().sensors(id))
    }
}
