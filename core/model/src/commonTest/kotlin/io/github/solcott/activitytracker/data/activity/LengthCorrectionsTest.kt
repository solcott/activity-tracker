package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.CombinedActivity
import io.github.solcott.activitytracker.lexicon.app.Lap
import io.github.solcott.activitytracker.lexicon.app.Leg
import io.github.solcott.activitytracker.lexicon.app.Length
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class LengthCorrectionsTest {
    /** 40 lengths of 36 s and 18 strokes, ten to a lap, with 20 s at the wall after each lap but the last. */
    private val lengths = buildList {
        var start = 0
        repeat(4) { lap ->
            repeat(10) {
                add(Length(start = start, elapsed = 36, stroke = "freestyle", strokes = 18))
                start += 36
            }
            if (lap < 3) add(Length(start = start, elapsed = 20, rest = true)).also { start += 20 }
        }
    }

    private val data =
        List(151) { it * 10 }
            .let { time ->
                ActivityStreamData(
                    time = time,
                    distance = time.map { it * 70 },
                    speed = time.map { 700 },
                    heartRate = time.map { 140 },
                    laps = List(4) { Lap(start = it * 380, elapsed = 380, moving = 360, distance = 250, avgSpeed = 694, maxSpeed = 700) },
                    lengths = lengths,
                )
            }

    private val swim =
        ActivityRecord(
            sport = Sport.SWIM,
            subSport = SubSport.POOL,
            startedAt = Instant.parse("2026-12-01T07:00:00Z"),
            elapsedTime = 1_500,
            movingTime = 1_440,
            distance = 1_000,
            avgSpeed = 694,
            poolLength = 2_500,
            cycles = 720,
            avgStrokeDistance = 139,
            avgHeartRate = 140,
            calories = 300,
            createdAt = Instant.parse("2026-12-01T08:00:00Z"),
        )

    private fun corrected(from: CorrectedLengths, pool: Int? = from.record.poolLength, change: (List<Length>) -> List<Length> = { it }) =
        LengthCorrections.apply(from.record, from.data, SwimLengths(change(from.data.lengths.orEmpty()), pool))

    private val recorded = CorrectedLengths(swim, data)

    @Test
    fun aSplitAddsALengthInTheSameTime() {
        val split = corrected(recorded) { LengthEdits.split(it, 13, 2) }
        val record = split.record
        assertEquals(1_025, record.distance)
        assertEquals(1_000, record.recordedDistance)
        assertEquals(listOf("lengths"), record.typedFigures)
        assertNull(record.recordedPoolLength)
        assertEquals(
            listOf<Any?>(1_440L, 1_500L, 720, 140, 300),
            record.run { listOf(movingTime, elapsedTime, cycles, avgHeartRate, calories) },
        )
        assertEquals(712, record.avgSpeed)
        assertEquals(41, record.lengthCount)
        assertEquals(41, record.lengthTimes?.size)
        assertEquals(142, record.avgStrokeDistance)
        assertEquals(1_389, record.maxSpeed, "a half took 18 s")
        assertEquals(lengths, split.data.recordedLengths)
        assertEquals(data.heartRate, split.data.heartRate)
    }

    @Test
    fun lapsAddUpAndOnlyTheOneChangedIsLonger() {
        val split = corrected(recorded) { LengthEdits.split(it, 13, 2) }
        val laps = split.data.laps.orEmpty()
        assertEquals(listOf(250, 275, 250, 250), laps.map { it.distance })
        assertEquals(data.laps!!.map { it.elapsed to it.moving }, laps.map { it.elapsed to it.moving })
        assertEquals(listOf(694, 764, 694, 694), laps.map { it.avgSpeed })
        assertEquals(listOf(694L, 764L, 694L, 694L), split.record.lapSpeeds)
        // In yards no lap is whole meters, and they still add up.
        val yards = corrected(recorded, pool = 2_286)
        assertEquals(914, yards.data.laps.orEmpty().sumOf { it.distance ?: 0 })
        assertEquals(914, yards.record.distance)
        assertEquals(2_500, yards.record.recordedPoolLength)
        assertNull(yards.data.recordedLengths)
    }

    @Test
    fun chartsClimbBetweenTheWallsAndRestAtThem() {
        val charts = corrected(recorded) { LengthEdits.split(it, 13, 2) }.data
        val at = charts.time.zip(charts.distance.orEmpty()).toMap()
        assertEquals(0, at[0])
        assertEquals(25_000, at[360])
        assertEquals(25_000, at[370], "still at the wall")
        assertEquals(0, charts.speed.orEmpty()[37])
        assertEquals(102_500, at[1_500])
        assertEquals(694, charts.speed.orEmpty()[1])
        assertTrue(charts.distance.orEmpty().zipWithNext().all { (a, b) -> requireNotNull(a) <= requireNotNull(b) })
        assertEquals(1_389, charts.speed.orEmpty().maxOf { it ?: 0 })
    }

    @Test
    fun aRemovedLengthLeavesTheMovingTimeAndItsStrokes() {
        val removed = corrected(recorded) { LengthEdits.remove(it, 13) }
        assertEquals(975, removed.record.distance)
        assertEquals(1_440L - 36, removed.record.movingTime)
        assertEquals(720 - 18, removed.record.cycles)
        assertEquals(139, removed.record.avgStrokeDistance)
        assertEquals(listOf(360, 324, 360, 360), removed.data.laps.orEmpty().map { it.moving })
        assertEquals(listOf(250, 225, 250, 250), removed.data.laps.orEmpty().map { it.distance })
        val back = corrected(removed) { LengthEdits.putBack(it, 13, lengths) }
        assertEquals(lengths, back.data.lengths)
        assertEquals(1_440, back.record.movingTime)
        assertNull(back.record.typedFigures)
    }

    @Test
    fun aStrokeAloneLeavesTheDistanceAndTheCharts() {
        // A watch's drill distance that no length holds.
        val odd = CorrectedLengths(swim.copy(distance = 1_050), data)
        val drill = corrected(odd) { LengthEdits.withStroke(it, setOf(1, 2), "drill") }
        assertEquals(1_050, drill.record.distance)
        assertNull(drill.record.recordedDistance)
        assertEquals(listOf("lengths"), drill.record.typedFigures)
        assertEquals(data.distance, drill.data.distance)
        assertEquals(data.laps, drill.data.laps)
        assertEquals(694, drill.record.avgSpeed)
        // Its number changed, the extra goes; put back, it returns.
        val split = corrected(drill) { LengthEdits.split(it, 0, 2) }
        assertEquals(1_025, split.record.distance)
        assertEquals(1_050, split.record.recordedDistance)
        assertEquals(1_050, restored(split).record.distance)
    }

    private fun restored(from: CorrectedLengths) =
        LengthCorrections.apply(from.record, from.data, LengthCorrections.recorded(from.record, from.data))

    @Test
    fun tenCorrectionsThenRestoreGiveWhatWasRecorded() {
        var now = recorded
        repeat(10) { i ->
            now =
                corrected(now, pool = if (i % 3 == 0) 2_286 else 5_000) { all ->
                    when (i % 4) {
                        0 -> LengthEdits.split(all, i, 3)
                        1 -> LengthEdits.join(all, i)
                        2 -> LengthEdits.remove(all, i + 1)
                        else -> LengthEdits.withStroke(all, setOf(i, i + 3), "drill")
                    }
                }
        }
        assertTrue(now.record.hasCorrectedLengths)
        val back = restored(now)
        assertEquals(lengths, back.data.lengths)
        assertNull(back.data.recordedLengths)
        val record = back.record
        assertEquals(listOf<Any?>(2_500, 1_000L, 1_440L, 720), record.run { listOf(poolLength, distance, movingTime, cycles) })
        assertEquals(listOf<Any?>(694L, 139, 40), record.run { listOf(avgSpeed, avgStrokeDistance, lengthCount) })
        assertEquals(listOf<Any?>(null, null, null), record.run { listOf(typedFigures, recordedDistance, recordedPoolLength) })
        assertEquals(data.laps!!.map { it.distance to it.moving }, back.data.laps.orEmpty().map { it.distance to it.moving })
    }

    @Test
    fun whatTheDeviceDidNotRecordComesBackAsNothing() {
        val bare = CorrectedLengths(swim.copy(distance = null, poolLength = null, movingTime = null, cycles = null), data)
        val pool = corrected(bare, pool = 2_500)
        assertEquals(
            listOf<Any?>(1_000L, 0L, 0, null),
            pool.record.run { listOf(distance, recordedDistance, recordedPoolLength, movingTime) },
        )
        val back = restored(pool).record
        assertEquals(listOf<Any?>(null, null, null, null), back.run { listOf(distance, poolLength, recordedDistance, recordedPoolLength) })
    }

    @Test
    fun aRecordAndStreamsFromTwoAttemptsGiveTheSame() {
        val target = SwimLengths(LengthEdits.remove(lengths, 13), 2_286)
        val swum = LengthCorrections.recordedSwim(swim, data)
        val once = LengthCorrections.apply(swim, data, target, swum)
        // Cut short after the record, then after the streams.
        for ((record, streams) in listOf(once.record to data, swim to once.data, once.record to once.data)) {
            val again = LengthCorrections.apply(record, streams, target, swum)
            assertEquals(once.record, again.record)
            assertEquals(once.data, again.data)
        }
    }

    @Test
    fun onlyAWholeSwimWithLengthsIsOffered() {
        assertTrue(LengthCorrections.offered(swim, data))
        assertFalse(LengthCorrections.offered(swim, null))
        assertFalse(LengthCorrections.offered(swim, data.copy(lengths = null)))
        assertFalse(LengthCorrections.offered(swim.copy(combined = CombinedActivity(members = emptyList())), data))
        val legs = List(2) { Leg(start = it, elapsed = 1, sport = Sport.SWIM) }
        assertFalse(LengthCorrections.offered(swim, data.copy(legs = legs)))
        assertFalse(LengthCorrections.offered(swim.copy(sport = Sport.RUN), data))
    }

    @Test
    fun lengthsStoredNarrowerTakeTheMarkWithThem() {
        val split = corrected(recorded, pool = 2_286) { LengthEdits.split(it, 13, 2) }
        val typed = split.record.copy(typedFigures = listOf("lengths", "calories"))
        val without = CardPreviewData.withoutCore(typed)
        assertEquals(listOf("calories"), without.typedFigures)
        assertEquals(2_500, without.recordedPoolLength, "beside the pool, which stays too")
        assertEquals(setOf("lengths", "calories"), CardPreviewData.withCore(without, split.data).typedFigures?.toSet())
        val pool = corrected(recorded, pool = 2_286)
        assertEquals(listOf("lengths"), CardPreviewData.withCore(CardPreviewData.withoutCore(pool.record), pool.data).typedFigures)
        assertNull(CardPreviewData.withCore(CardPreviewData.withoutCore(swim), data).typedFigures)
    }
}
