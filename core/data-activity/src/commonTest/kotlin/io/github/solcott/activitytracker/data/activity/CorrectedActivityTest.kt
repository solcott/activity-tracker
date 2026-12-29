package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.Lap
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TypedFigure
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** What typing figures into a recording does to it (feed/figure-corrections). */
class CorrectedActivityTest {
    private val time = (0..2712 step 6).toList()

    /** 8.2 km on a treadmill in 45:12, a little uneven, in four laps, with heart rate and no calories. */
    private val data =
        ActivityStreamData(
            time = time,
            distance = time.map { (it * 820_000L / 2712).toInt() },
            speed = time.map { 3000 + it % 47 },
            heartRate = time.map { 140 },
            cadence = time.map { 85 },
            laps =
                (0..3).map { Lap(start = it * 678, elapsed = 678, distance = 2050, avgSpeed = 3024, maxSpeed = 3046, avgHeartRate = 140) },
        )
    private val run =
        ActivityRecord(
            sport = Sport.RUN,
            subSport = "treadmill",
            startedAt = Instant.parse("2026-12-08T13:00:00Z"),
            elapsedTime = 2712,
            movingTime = 2712,
            createdAt = Instant.parse("2026-12-08T14:00:00Z"),
            distance = 8200,
            avgSpeed = 3024,
            maxSpeed = 3046,
            avgHeartRate = 140,
            maxHeartRate = 140,
            calories = 0,
            lapSpeeds = CardPreviewData.lapSpeeds(data),
            bestEfforts = BestEfforts.of(data),
        )

    private fun distance(meters: Long?) = FiguresChange(distance = FigureEdit(meters))

    private fun CorrectedActivity.then(change: FiguresChange) = record.corrected(change, hasTrack = false, this.data)

    @Test
    fun fillingChangingAndClearingAFigureMarksItOnlyWhileItsThere() {
        val filled = run.corrected(FiguresChange(calories = FigureEdit(480)), hasTrack = false, data)
        assertEquals(480, filled.record.calories)
        assertEquals(listOf(TypedFigure.CALORIES), filled.record.typedFigures)
        assertEquals(data, filled.data)
        val changed = filled.then(FiguresChange(calories = FigureEdit(500)))
        assertEquals(500 to listOf(TypedFigure.CALORIES), changed.record.calories to changed.record.typedFigures)
        val cleared = changed.then(FiguresChange(calories = FigureEdit(null)))
        assertEquals(run.copy(calories = null), cleared.record)
    }

    @Test
    fun whatTheDeviceRecordedStays() {
        val change =
            FiguresChange(
                avgHeartRate = FigureEdit(99),
                elapsedTime = 60,
                startedAt = run.startedAt.minus(kotlin.time.Duration.parse("1h")),
            )
        assertEquals(run, run.corrected(change, hasTrack = false, data).record)
        assertEquals(run, run.corrected(distance(9000), hasTrack = true, data).record, "a track says how far")
    }

    @Test
    fun aCorrectedDistanceTakesEverythingFromDistanceWithIt() {
        val corrected = run.corrected(distance(8500), hasTrack = false, data)
        val record = corrected.record
        val charts = corrected.data!!
        assertEquals(listOf(8500L, 8200L), listOf(record.distance, record.recordedDistance))
        assertEquals(listOf(TypedFigure.DISTANCE), record.typedFigures)
        assertEquals(3134, record.avgSpeed, "5:19 /km")
        assertEquals(850_000, charts.distance?.last())
        assertEquals(8500, charts.laps?.sumOf { it.distance ?: 0 })
        assertEquals(BestEfforts.of(charts), record.bestEfforts)
        assertTrue(record.bestEfforts!!.last().seconds < run.bestEfforts!!.last().seconds)
        assertEquals(CardPreviewData.lapSpeeds(charts), record.lapSpeeds)
        // Nothing measured by time moves.
        assertEquals(data.time, charts.time)
        assertEquals(listOf(data.heartRate, data.cadence), listOf(charts.heartRate, charts.cadence))
        assertEquals(data.laps?.map { it.start to it.elapsed }, charts.laps?.map { it.start to it.elapsed })
        assertEquals(listOf(run.elapsedTime, run.movingTime), listOf(record.elapsedTime, record.movingTime))
    }

    @Test
    fun restoringByButtonOrByTypingItBringsBackTheRecordedTotal() {
        val corrected = run.corrected(distance(8500), hasTrack = false, data)
        val again = corrected.then(distance(8400))
        assertEquals(8200, again.record.recordedDistance, "still what the device said")
        for (restore in listOf(distance(null), distance(8200))) {
            val restored = again.then(restore)
            assertEquals(8200, restored.record.distance)
            assertNull(restored.record.recordedDistance)
            assertNull(restored.record.typedFigures)
            assertEquals(3024, restored.record.avgSpeed)
        }
        assertEquals(run, run.corrected(distance(null), hasTrack = false, data).record, "a recorded distance can't be cleared")
    }

    @Test
    fun tenCorrectionsThenRestoreEndWhereTheyBegan() {
        val steps = listOf(8500L, 8400, 7000, 9100, 8210, 6000, 8333, 8201, 9999, 8300)
        var now = CorrectedActivity(run, data, null)
        for (meters in steps) now = now.then(distance(meters))
        now = now.then(distance(null))
        assertEquals(8200, now.record.distance)
        val charts = now.data!!
        val drift = charts.distance!!.zip(data.distance!!) { a, b -> abs(a!! - b!!) }.max()
        val speeds = charts.speed!!.zip(data.speed!!) { a, b -> abs(a!! - b!!) }.max()
        assertTrue(drift <= 1 && speeds <= 1, "$drift cm, $speeds mm/s")
        assertEquals(8200, charts.laps!!.sumOf { it.distance!! })
    }

    @Test
    fun anAddedDistanceHasNothingToScale() {
        val ride = run.copy(distance = null, avgSpeed = null, maxSpeed = null, bestEfforts = null, lapSpeeds = null)
        val noDistance = data.copy(distance = null, speed = null, laps = null)
        val added = ride.corrected(distance(30_000), hasTrack = false, noDistance)
        assertEquals(noDistance, added.data)
        assertNull(added.record.recordedDistance)
        assertTrue(added.record.isAdded(TypedFigure.DISTANCE))
        assertEquals(11_062, added.record.avgSpeed)
        assertEquals(ride, added.then(distance(null)).record)
    }

    @Test
    fun totalsAloneChangeWithoutCharts() {
        val record = run.corrected(distance(8500), hasTrack = false, null).record
        assertEquals(8500, record.distance)
        assertEquals(3157, record.maxSpeed)
        assertEquals(run.bestEfforts, record.bestEfforts)
    }

    @Test
    fun aRunCorrectedPastItsGoalMeetsIt() {
        val even = (0..1520 step 10).toList()
        val streams = ActivityStreamData(time = even, distance = even.map { it * 500_000 / 1520 })
        val fiveK = run.copy(distance = 5000, elapsedTime = 1520, movingTime = 1520, bestEfforts = BestEfforts.of(streams))
        fun CorrectedActivity.best() = record.bestEfforts!!.single { it.distance == 5000 }.seconds
        val corrected = fiveK.corrected(distance(5200), hasTrack = false, streams)
        assertEquals(1520, CorrectedActivity(fiveK, streams, null).best())
        assertTrue(abs(corrected.best() - 1462) <= 1, "24:22, not ${corrected.best()} s")
        assertTrue(abs(corrected.then(distance(null)).best() - 1520) <= 1)
    }
}
