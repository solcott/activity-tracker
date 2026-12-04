package io.github.solcott.activitytracker.sensors

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HeartRateMeasurementTest {
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    @Test fun eightBitRate() = assertEquals(72, HeartRateMeasurement.bpm(bytes(0x00, 72)))

    @Test fun sixteenBitRateIsLittleEndian() = assertEquals(172, HeartRateMeasurement.bpm(bytes(0x01, 0xAC, 0x00)))

    @Test fun rateAbove127ReadsUnsigned() = assertEquals(200, HeartRateMeasurement.bpm(bytes(0x00, 200)))

    @Test fun contactDetectedIsKept() = assertEquals(140, HeartRateMeasurement.bpm(bytes(0x06, 140)))

    @Test fun noSkinContactIsNoReading() = assertNull(HeartRateMeasurement.bpm(bytes(0x04, 140)))

    @Test fun contactNotSupportedIsKept() = assertEquals(140, HeartRateMeasurement.bpm(bytes(0x00, 140)))

    @Test fun energyAndRrIntervalsAreSkipped() = assertEquals(95, HeartRateMeasurement.bpm(bytes(0x18, 95, 0x10, 0x00, 0x00, 0x04)))

    @Test
    fun implausibleRatesAreNoise() {
        assertNull(HeartRateMeasurement.bpm(bytes(0x00, 0)))
        assertNull(HeartRateMeasurement.bpm(bytes(0x00, 24)))
        assertNull(HeartRateMeasurement.bpm(bytes(0x01, 251, 0)))
        assertEquals(25, HeartRateMeasurement.bpm(bytes(0x00, 25)))
        assertEquals(250, HeartRateMeasurement.bpm(bytes(0x00, 250)))
    }

    @Test
    fun malformedValues() {
        assertNull(HeartRateMeasurement.bpm(bytes()))
        assertNull(HeartRateMeasurement.bpm(bytes(0x00)))
        assertNull(HeartRateMeasurement.bpm(bytes(0x01, 0x50)))
    }
}
