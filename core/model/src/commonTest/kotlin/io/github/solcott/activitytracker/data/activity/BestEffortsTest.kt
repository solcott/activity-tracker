package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.BestEffort
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.measureTime

/** goals/goal-marks: "Best efforts are saved with the activity". */
class BestEffortsTest {
    /** A run sampled each second at [cmPerSecond] centimeters a second, piece by piece: (seconds, speed). */
    private fun run(vararg pieces: Pair<Int, Int>): ActivityStreamData {
        val time = ArrayList<Int>()
        val distance = ArrayList<Int?>()
        var t = 0
        var d = 0
        time += 0
        distance += 0
        for ((seconds, cmPerSecond) in pieces) {
            repeat(seconds) {
                t++
                d += cmPerSecond
                time += t
                distance += d
            }
        }
        return ActivityStreamData(time = time, distance = distance)
    }

    @Test
    fun aTwelveKilometerRun() {
        // 2 km easy at 3.33 m/s, 5 km hard at 3.876 m/s (21:30), then 5 km easy.
        val efforts = BestEfforts.of(run(600 to 333, 1_290 to 388, 1_500 to 333))!!
        assertEquals(listOf(400, 1_000, 1_609, 5_000, 10_000), efforts.map { it.distance })
        val fiveK = efforts.single { it.distance == 5_000 }.seconds
        assertTrue(fiveK in 1_287..1_292, "the 5 km best is the hard stretch: $fiveK")
        assertEquals(103, efforts.single { it.distance == 400 }.seconds)
    }

    @Test
    fun aStopCountsInTheElapsedTime() {
        // 1 km at 4 m/s, a 60 s stop, then 1 km at 4 m/s: the best 1 km is 250 s, the best 2 km includes the stop.
        val stopped = run(250 to 400, 60 to 0, 250 to 400)
        val efforts = BestEfforts.of(stopped)!!
        assertEquals(BestEffort(distance = 1_000, seconds = 250), efforts.single { it.distance == 1_000 })
        assertEquals(BestEffort(distance = 1_609, seconds = 462), efforts.single { it.distance == 1_609 })
    }

    @Test
    fun aRunShorterThanTheShortestDistanceHasNone() {
        assertNull(BestEfforts.of(run(90 to 400)))
    }

    @Test
    fun noDistanceStreamHasNone() {
        assertNull(BestEfforts.of(ActivityStreamData(time = listOf(0, 1, 2))))
        assertNull(BestEfforts.of(null))
    }

    @Test
    fun aTenHourStreamIsQuick() {
        val long = run(36_000 to 300)
        val took = measureTime { BestEfforts.of(long) }
        assertTrue(took.inWholeMilliseconds < 2_000, "took $took")
    }
}
