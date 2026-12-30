package io.github.solcott.activitytracker.data.units

import io.github.solcott.activitytracker.data.activity.CommonTank
import io.github.solcott.activitytracker.data.activity.DiveTanks
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveGas
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DiveTanksTest {
    private val air = ActivityDiveGas(21, helium = 0)
    private val ean50 = ActivityDiveGas(50, helium = 0)
    private val al80 = ActivityDiveTank(startPressure = 200_000, endPressure = 60_000, volume = 11_100, gas = air)
    private val al40 = ActivityDiveTank(startPressure = 190_000, endPressure = 120_000, volume = 5_700, gas = ean50)

    @Test
    fun airUseIsEveryTanksGasAtTheSurfaceOverTheTime() {
        assertEquals(16.6, liters(DiveTanks.airUse(listOf(al80, al40), avgDepth = 1450, seconds = 48 * 60)))
        assertEquals(13.3, liters(DiveTanks.airUse(listOf(al80, al40), avgDepth = 1450, seconds = 60 * 60)))
    }

    @Test
    fun airUseNeedsEveryTankWholeADepthAndATime() {
        assertNull(DiveTanks.airUse(listOf(al80, al40.copy(endPressure = null)), 1450, 2880))
        assertNull(DiveTanks.airUse(listOf(al80, al40.copy(startPressure = null)), 1450, 2880))
        assertNull(DiveTanks.airUse(listOf(al80, al40.copy(volume = null)), 1450, 2880))
        assertNull(DiveTanks.airUse(listOf(al80), avgDepth = null, seconds = 2880))
        assertNull(DiveTanks.airUse(listOf(al80), avgDepth = 1450, seconds = null))
        assertNull(DiveTanks.airUse(emptyList(), 1450, 2880))
        assertNull(DiveTanks.airUse(listOf(al80.copy(endPressure = 200_000)), 1450, 2880), "a tank nobody breathed from says nothing")
    }

    @Test
    fun gasesAreTheTanksEachOnce() {
        assertEquals(listOf(ean50, air), DiveTanks.gases(listOf(al40, al80, al40)))
        assertNull(DiveTanks.gases(emptyList()))
        assertNull(DiveTanks.gases(listOf(al80.copy(gas = null))))
    }

    @Test
    fun aCommonTankIsKnownByItsVolume() {
        assertEquals(CommonTank.AL80, CommonTank.of(11_100))
        assertNull(CommonTank.of(11_600))
        assertNull(CommonTank.of(null))
    }

    @Test
    fun aTankNamedByItsGasHoldsItsWater() {
        assertEquals(11.1, DiveConversions.waterVolume(cubicFeet = 80.0, ratedPsi = 3000.0), 0.05)
    }

    @Test
    fun eachConversionComesBack() {
        for (units in UnitSystem.entries) {
            assertEquals(207.0, DiveConversions.fromPressureUnit(DiveConversions.toPressureUnit(207.0, units), units), 1e-9)
            assertEquals(11.1, DiveConversions.fromGasVolumeUnit(DiveConversions.toGasVolumeUnit(11.1, units), units), 1e-9)
        }
        assertEquals(206.84, DiveConversions.fromPressureUnit(3000.0, UnitSystem.Imperial), 0.01)
    }

    private fun liters(milliliters: Long?) = milliliters?.let { kotlin.math.round(it / 100.0) / 10 }
}
