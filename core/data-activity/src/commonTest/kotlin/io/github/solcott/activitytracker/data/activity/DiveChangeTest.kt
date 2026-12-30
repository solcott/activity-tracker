package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveGas
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.WaterType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** What an edit of a typed dive's figures does to its record (feed/dive-editor). */
class DiveChangeTest {
    private val start = Instant.parse("2026-12-08T13:12:34Z")
    private val air = ActivityDiveGas(21, helium = 0)
    private val tank = ActivityDiveTank(startPressure = 200_000, endPressure = 60_000, volume = 11_100, gas = air)
    private val dive =
        ActivityDive(
            maxDepth = 3020,
            avgDepth = 1450,
            minTemperature = 260,
            visibility = 2500,
            bottomTime = 2400,
            diveNumber = 212,
            waterType = WaterType.SALT,
            gases = listOf(air),
            tanks = listOf(tank),
            rmv = 12_345,
            sac = 1100,
            otu = 9,
            site = "Blue Hole",
        )

    private fun record(dive: ActivityDive?) =
        ActivityRecord(sport = Sport.DIVE, startedAt = start, elapsedTime = 2880, dive = dive, createdAt = start)

    private fun ActivityDive?.after(change: DiveChange) = record(this).withFigures(FiguresChange(dive = change)).dive

    @Test
    fun eachFigureIsSetAndClearedAloneAndTheRestStay() {
        val seven = FigureEdit(7)
        val none = FigureEdit(null)
        assertEquals(dive.copy(maxDepth = 7), dive.after(DiveChange(maxDepth = seven)))
        assertEquals(dive.copy(maxDepth = null), dive.after(DiveChange(maxDepth = none)))
        assertEquals(dive.copy(minTemperature = 7), dive.after(DiveChange(minTemperature = seven)))
        assertEquals(dive.copy(minTemperature = null), dive.after(DiveChange(minTemperature = none)))
        assertEquals(dive.copy(visibility = 0), dive.after(DiveChange(visibility = FigureEdit(0))))
        assertEquals(dive.copy(bottomTime = 7), dive.after(DiveChange(bottomTime = seven)))
        assertEquals(dive.copy(diveNumber = 7), dive.after(DiveChange(diveNumber = seven)))
        assertEquals(dive.copy(waterType = WaterType.FRESH), dive.after(DiveChange(waterType = TokenEdit(WaterType.FRESH))))
        assertEquals(dive.copy(waterType = null), dive.after(DiveChange(waterType = TokenEdit())))
        assertEquals(ActivityDive(maxDepth = 7), null.after(DiveChange(maxDepth = seven)))
        assertNull(ActivityDive(maxDepth = 7).after(DiveChange(maxDepth = none)), "an empty dive is none")
    }

    @Test
    fun tanksBringTheirGasesAndTheAirUse() {
        val other = tank.copy(gas = ActivityDiveGas(50, helium = 0))
        val changed = dive.after(DiveChange(tanks = listOf(tank, other, tank)))
        assertEquals(listOf(air, ActivityDiveGas(50, helium = 0)), changed?.gases)
        assertEquals(DiveTanks.airUse(listOf(tank, other, tank), 1450, 2880), changed?.rmv)
        assertNull(changed?.sac)
        val none = dive.after(DiveChange(tanks = emptyList()))
        assertEquals(listOf(null, null, null), listOf(none?.tanks, none?.gases, none?.rmv))
    }

    @Test
    fun airUseFollowsWhatItComesFromAndNothingElse() {
        assertEquals(12_345, dive.after(DiveChange(visibility = FigureEdit(1), maxDepth = FigureEdit(4000)))?.rmv, "a computer's own")
        assertEquals(DiveTanks.airUse(listOf(tank), 2000, 2880), dive.after(DiveChange(avgDepth = FigureEdit(2000)))?.rmv)
        assertNull(dive.after(DiveChange(avgDepth = FigureEdit(null)))?.rmv)
        val longer = record(dive).withFigures(FiguresChange(elapsedTime = 3600))
        assertEquals(DiveTanks.airUse(listOf(tank), 1450, 3600), longer.dive?.rmv)
        assertNull(record(null).withFigures(FiguresChange(elapsedTime = 3600)).dive)
    }

    @Test
    fun waterTemperatureTakesTheAveragesPlace() {
        val older = record(null).copy(avgTemperature = 250)
        val changed = older.withFigures(FiguresChange(dive = DiveChange(minTemperature = FigureEdit(260))))
        assertEquals(listOf(null, 260L), listOf(changed.avgTemperature, changed.dive?.minTemperature))
        assertEquals(250, older.withFigures(FiguresChange(dive = DiveChange(maxDepth = FigureEdit(5)))).avgTemperature)
        val cleared = older.withFigures(FiguresChange(dive = DiveChange(minTemperature = FigureEdit(null))))
        assertNull(cleared.avgTemperature)
        assertNull(cleared.dive)
    }

    @Test
    fun twoChangesMerge() {
        val first = FiguresChange(calories = FigureEdit(1), dive = DiveChange(maxDepth = FigureEdit(1), avgDepth = FigureEdit(2)))
        val second = FiguresChange(dive = DiveChange(maxDepth = FigureEdit(3), tanks = listOf(tank)))
        val both = DiveChange(maxDepth = FigureEdit(3), avgDepth = FigureEdit(2), tanks = listOf(tank))
        assertEquals(FiguresChange(calories = FigureEdit(1), dive = both), first.then(second))
        assertEquals(first, first.then(FiguresChange(elapsedTime = null)))
        assertEquals(both, FiguresChange().then(FiguresChange(dive = both)).dive)
        assertTrue(DiveChange().isEmpty)
        assertFalse(DiveChange(tanks = emptyList()).isEmpty)
    }

    @Test
    fun aQueuedChangeReadsBack() {
        val change =
            FiguresChange(dive = DiveChange(maxDepth = FigureEdit(null), tanks = listOf(tank), waterType = TokenEdit(WaterType.SALT)))
        val text = AtJson.encodeToString(change)
        assertEquals(change, AtJson.decodeFromString<FiguresChange>(text))
    }
}
