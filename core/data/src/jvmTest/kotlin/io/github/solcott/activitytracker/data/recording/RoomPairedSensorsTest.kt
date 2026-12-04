package io.github.solcott.activitytracker.data.recording

import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.location.SensorDevice
import io.github.solcott.activitytracker.location.SensorKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** Sensors paired on the phone (record/sensors, Paired sensors are remembered on the device): one per kind, until forgotten. */
class RoomPairedSensorsTest {
    private val db = inMemoryDatabase()
    private val clock =
        object : Clock {
            override fun now() = Instant.parse("2026-12-04T15:00:00Z")
        }
    private val sensors = RoomPairedSensors(db, clock)
    private val polar = SensorDevice(SensorKind.HeartRate, "AA:BB", "Polar H10", "Polar", "H10", "A1B2C3D4")
    private val garmin = SensorDevice(SensorKind.HeartRate, "CC:DD", "HRM-Pro")

    @Test
    fun pairingASecondStrapReplacesTheFirst() = runTest {
        sensors.pair(polar)
        sensors.pair(garmin)
        assertEquals(listOf(garmin), sensors.paired.first())
    }

    @Test
    fun theSameStrapKeepsNewerInformation() = runTest {
        sensors.pair(polar.copy(serialNumber = null))
        sensors.pair(polar.copy(batteryPercent = 70))
        assertEquals(listOf(polar.copy(batteryPercent = 70)), sensors.paired.first())
    }

    @Test
    fun forgetting() = runTest {
        sensors.pair(polar)
        sensors.forget(SensorKind.HeartRate)
        assertEquals(emptyList(), sensors.paired.first())
    }

    @Test
    fun keptAcrossAccounts() = runTest {
        // No account column: a database for one account is the same table for the next to sign in.
        sensors.pair(polar)
        assertEquals(listOf(polar), RoomPairedSensors(db, clock).paired.first())
    }
}
