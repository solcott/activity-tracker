package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

/** What an edit of a typed swim's pool and lengths does to its record (record/manual-entry). */
class PoolChangeTest {
    private val start = Instant.parse("2026-12-28T13:05:23Z")
    private val swim =
        ActivityRecord(
            sport = Sport.SWIM,
            startedAt = start,
            elapsedTime = 1_950,
            movingTime = 1_950,
            distance = 1_463,
            avgSpeed = 750,
            poolLength = 2_286,
            lengthCount = 64,
            createdAt = start,
        )

    @Test
    fun eachIsSetAndClearedAloneAndTheRestStay() {
        assertEquals(swim.copy(poolLength = 2_500), swim.withFigures(FiguresChange(poolLength = FigureEdit(2_500))))
        assertEquals(swim.copy(poolLength = null), swim.withFigures(FiguresChange(poolLength = FigureEdit(null))))
        assertEquals(swim.copy(lengthCount = 66), swim.withFigures(FiguresChange(lengthCount = FigureEdit(66))))
        assertEquals(swim.copy(lengthCount = null), swim.withFigures(FiguresChange(lengthCount = FigureEdit(null))))
    }

    @Test
    fun theSpeedFollowsTheDistanceTheyGive() {
        val change = FiguresChange(distance = FigureEdit(1_600), poolLength = FigureEdit(2_500))
        val corrected = swim.withFigures(change)
        assertEquals(listOf(1_600L, UnitConversions.averageSpeed(1_600.0, 1_950)), listOf(corrected.distance, corrected.avgSpeed))
    }

    @Test
    fun timesOfOtherLengthsGoAndStayWithAnyOtherEdit() {
        val timed = swim.copy(lengthTimes = listOf(30, 31), lengthRests = listOf(0))
        for (change in listOf(FiguresChange(poolLength = FigureEdit(2_500)), FiguresChange(lengthCount = FigureEdit(66)))) {
            val edited = timed.withFigures(change)
            assertNull(edited.lengthTimes)
            assertNull(edited.lengthRests)
        }
        assertEquals(listOf(30, 31), timed.withFigures(FiguresChange(calories = FigureEdit(5))).lengthTimes)
    }

    @Test
    fun twoChangesMergeAndReadBack() {
        val first = FiguresChange(poolLength = FigureEdit(2_500), lengthCount = FigureEdit(66))
        val both = first.then(FiguresChange(lengthCount = FigureEdit(null), distance = FigureEdit(900)))
        assertEquals(FiguresChange(distance = FigureEdit(900), poolLength = FigureEdit(2_500), lengthCount = FigureEdit(null)), both)
        assertEquals(both, AtJson.decodeFromString<FiguresChange>(AtJson.encodeToString(both)))
    }
}
