package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveGas
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTankRecorded
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.CombinedActivity
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TypedDiveFigure
import io.github.solcott.activitytracker.lexicon.app.TypedTankFigure
import io.github.solcott.activitytracker.lexicon.app.WaterType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

/** What a recorded dive's athlete can type, and what its computer said under it (feed/dive-editor, design decisions 2 to 4). */
class DiveCorrectionsTest {
    private val start = Instant.parse("2026-12-08T13:12:34Z")
    private val air = ActivityDiveGas(21, helium = 0)
    private val ean32 = ActivityDiveGas(32, helium = 0)
    private val ean50 = ActivityDiveGas(50, helium = 0)

    private fun record(dive: ActivityDive?) =
        ActivityRecord(sport = Sport.DIVE, startedAt = start, elapsedTime = 2880, dive = dive, createdAt = start)

    private fun offered(dive: ActivityDive?, streams: ActivityStreamData? = null) = DiveCorrections.offered(record(dive), streams)

    @Test
    fun visibilityAndNumberAreAlwaysOfferedAndTheWatersOnlyWhenNotRecorded() {
        val always = setOf(TypedDiveFigure.VISIBILITY, TypedDiveFigure.DIVE_NUMBER)
        assertEquals(always + TypedDiveFigure.MIN_TEMPERATURE + TypedDiveFigure.WATER_TYPE, offered(ActivityDive(maxDepth = 3020)))
        assertEquals(always + TypedDiveFigure.MIN_TEMPERATURE + TypedDiveFigure.WATER_TYPE, offered(null))
        val full = ActivityDive(visibility = 2500, diveNumber = 14, minTemperature = 260, waterType = WaterType.SALT)
        assertEquals(always, offered(full))
        assertEquals(always + TypedDiveFigure.WATER_TYPE, offered(ActivityDive(minTemperature = 0)), "0 degrees is a temperature")
        val typed = ActivityDive(minTemperature = 260, typedFigures = listOf(TypedDiveFigure.MIN_TEMPERATURE))
        assertTrue(TypedDiveFigure.MIN_TEMPERATURE in offered(typed), "a typed one stays the athlete's")
    }

    @Test
    fun aTemperatureChartOrAverageKeepsTheTemperature() {
        val dive = ActivityDive(maxDepth = 3020)
        val charted = ActivityStreamData(time = listOf(0, 1), temperature = listOf(null, 260))
        assertFalse(TypedDiveFigure.MIN_TEMPERATURE in offered(dive, charted))
        assertTrue(TypedDiveFigure.MIN_TEMPERATURE in offered(dive, ActivityStreamData(time = listOf(0, 1))))
        assertFalse(TypedDiveFigure.MIN_TEMPERATURE in DiveCorrections.offered(record(dive).copy(avgTemperature = 260), null))
    }

    @Test
    fun aCombinedDiveAndAnotherSportOfferNothing() {
        val combined = record(ActivityDive(maxDepth = 1)).copy(combined = CombinedActivity(members = emptyList()))
        assertEquals(emptySet(), DiveCorrections.offered(combined, null))
        assertEquals(emptySet(), DiveCorrections.offered(record(null).copy(sport = Sport.RUN), null))
    }

    @Test
    fun recordedTanksComeFirstThenGasesNoneHoldsThenThoseAdded() {
        val back = ActivityDiveTank(startPressure = 200_000, gas = ean32)
        val pony = ActivityDiveTank(gas = air, typedFigures = listOf(TypedTankFigure.TANK))
        val dive = ActivityDive(gases = listOf(ean32, ean50), tanks = listOf(back, pony))
        assertEquals(
            listOf(DiveTankRow(back, back, ean32), DiveTankRow(null, null, ean50), DiveTankRow(pony, null, null)),
            DiveCorrections.rows(dive),
        )
        assertEquals(listOf(false, false, true), DiveCorrections.rows(dive).map { it.isAdded })
        assertEquals(emptyList(), DiveCorrections.rows(null))
    }

    @Test
    fun theOnlyGasIsInATankThatDoesntSay() {
        val tank = ActivityDiveTank(startPressure = 200_000)
        val dive = ActivityDive(gases = listOf(air), tanks = listOf(tank))
        assertEquals(listOf(DiveTankRow(tank, tank, air)), DiveCorrections.rows(dive))
        val two = dive.copy(gases = listOf(air, ean50))
        assertEquals(listOf(null, air, ean50), DiveCorrections.rows(two).map { it.gas }, "nothing says which it holds")
    }

    @Test
    fun aSwitchFollowsACorrectionEveryTankOfItsGasHad() {
        fun held(now: ActivityDiveGas, was: ActivityDiveGas) =
            if (now == was) ActivityDiveTank(gas = was)
            else ActivityDiveTank(gas = now, typedFigures = listOf(TypedTankFigure.GAS), recorded = ActivityDiveTankRecorded(gas = was))

        val one = ActivityDive(gases = listOf(ean32), tanks = listOf(held(ean32, air)))
        assertEquals(ean32, DiveCorrections.switchedTo(air, one))
        assertEquals(ean50, DiveCorrections.switchedTo(ean50, one), "a gas no tank holds")
        val split = ActivityDive(gases = listOf(ean50, air), tanks = listOf(held(ean50, air), held(air, air)))
        assertEquals(air, DiveCorrections.switchedTo(air, split))
        val both = ActivityDive(gases = listOf(ean32), tanks = listOf(held(ean32, air), held(ean32, air)))
        assertEquals(ean32, DiveCorrections.switchedTo(air, both))
        val deco = ActivityDive(gases = listOf(ean32, ean50), tanks = listOf(held(ean32, air), held(ean50, ean50)))
        assertEquals(listOf(ean32, ean50, ean32), listOf(air, ean50, air).map { DiveCorrections.switchedTo(it, deco) })
        assertEquals(listOf(GasCorrection(air, ean32)), DiveCorrections.correctedGases(deco))
        assertEquals(air, DiveCorrections.switchedTo(air, null))
    }
}
