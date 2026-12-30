package io.github.solcott.activitytracker.app.detail

import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveGas
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveRecorded
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTankRecorded
import io.github.solcott.activitytracker.lexicon.app.TypedDiveFigure
import io.github.solcott.activitytracker.lexicon.app.TypedTankFigure
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.persistentListOf

/** A switch of gas is drawn as the gas its athlete says it was (feed/dive-data). */
class ChartsBuilderGasesTest {
    private val air = ActivityDiveGas(21, helium = 0)
    private val ean32 = ActivityDiveGas(32, helium = 0)
    private val ean50 = ActivityDiveGas(50, helium = 0)
    private val charts =
        ActivityCharts(
            visibility = "public",
            durationSeconds = 600,
            lines = persistentListOf(),
            heartRateZones = null,
            powerZones = null,
            normalizedPower = null,
            powerCurve = persistentListOf(),
            gears = persistentListOf(),
            gasSwitches = persistentListOf(GasSwitchPoint(0, 21, 0), GasSwitchPoint(300, 50, 0)),
        )
    private val corrected =
        ActivityDive(
            gases = listOf(ean32, ean50),
            tanks =
                listOf(
                    ActivityDiveTank(
                        gas = ean32,
                        typedFigures = listOf(TypedTankFigure.GAS),
                        recorded = ActivityDiveTankRecorded(gas = air),
                    ),
                    ActivityDiveTank(gas = ean50),
                ),
            typedFigures = listOf(TypedDiveFigure.GASES),
            recorded = ActivityDiveRecorded(gases = listOf(air, ean50)),
        )

    private fun oxygenOf(dive: ActivityDive?) = ChartsBuilder.withGasesOf(dive, charts).gasSwitches.map { it.oxygen }

    @Test
    fun aCorrectedGasIsShownAtItsSwitch() {
        assertEquals(listOf(32, 50), oxygenOf(corrected))
        assertEquals(listOf(21, 50), oxygenOf(null))
        assertEquals(listOf(21, 50), oxygenOf(ActivityDive(gases = listOf(air, ean50))))
    }

    /** Two tanks of one recorded gas, only one corrected: nothing says which was breathed. */
    @Test
    fun oneOfTwoTanksCorrectedKeepsTheRecordedGas() =
        assertEquals(listOf(21, 50), oxygenOf(corrected.copy(tanks = corrected.tanks.orEmpty() + ActivityDiveTank(gas = air))))
}
