package io.github.solcott.activitytracker.data.units

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DistanceFieldValueTest {
    @Test
    fun writesTheDistanceUngroupedInTheAthletesUnit() {
        assertEquals("1234.50", DistanceFieldValue.format(1_234_500.0, UnitSystem.Metric, decimals = 2, separator = '.'))
        assertEquals("1234,5", DistanceFieldValue.format(1_234_500.0, UnitSystem.Metric, decimals = 1, trimZeros = true, separator = ','))
        assertEquals("1", DistanceFieldValue.format(UnitConversions.METERS_PER_MILE, UnitSystem.Imperial, decimals = 1, trimZeros = true))
    }

    @Test
    fun readsTypedTextBackAsMeters() {
        assertEquals(5_200.0, DistanceFieldValue.parse("5,2", UnitSystem.Metric))
        assertEquals(UnitConversions.METERS_PER_MILE, DistanceFieldValue.parse(" 1 ", UnitSystem.Imperial))
        assertEquals(-1_000.0, DistanceFieldValue.parse("-1", UnitSystem.Metric))
        assertNull(DistanceFieldValue.parse("abc", UnitSystem.Metric))
    }
}
