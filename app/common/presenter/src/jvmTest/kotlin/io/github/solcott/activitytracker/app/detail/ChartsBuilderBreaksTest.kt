package io.github.solcott.activitytracker.app.detail

import io.github.solcott.activitytracker.data.activity.TimeGap
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.GetActivityStreams
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.test.Test
import kotlin.test.assertEquals

class ChartsBuilderBreaksTest {
    // One sample a second for 20 minutes, a 5-minute pause, then 20 more; heart rate drops out for 3 minutes in the second half.
    private val time = (0 until 1200).toList() + (1500 until 2700).toList()
    private val heartRate = time.map { if (it in 2000 until 2180) null else 140 }
    private val power = time.map { 200 }

    private fun charts() =
        ChartsBuilder.build(
            GetActivityStreams.Output(
                uri = AtUri("at://did:plc:a/app.activitytracker.feed.activity/1"),
                visibility = Visibility.PUBLIC,
                channels = listOf("time", "heartRate", "power"),
                data = ActivityStreamData(time = time, heartRate = heartRate, power = power),
            ),
        )

    private fun breaksOf(kind: StreamKind) = charts().lines.single { it.kind == kind }.breaks

    @Test
    fun aChannelGapOverAPauseIsPaused() {
        assertEquals(listOf(ChartBreak(1199, 1500, ChartBreakKind.Paused)), breaksOf(StreamKind.Power))
    }

    @Test
    fun aChannelMissingWhileTimeRunsOnHasNoSignal() {
        assertEquals(
            listOf(ChartBreak(1199, 1500, ChartBreakKind.Paused), ChartBreak(1999, 2180, ChartBreakKind.NoSignal)),
            breaksOf(StreamKind.HeartRate),
        )
    }

    @Test
    fun eachBreakIsWhereTheLineBreaks() {
        val line = charts().lines.single { it.kind == StreamKind.HeartRate }
        assertEquals(line.breaks.size, line.points.count { it.gapBefore })
    }

    @Test
    fun aPauseIsLabelledByItsOwnLengthWhenTheChannelStoppedFirst() {
        // Heart rate drops out 100 s before the 301 s pause and comes back with it.
        val gap = ChartsBuilder.breakOf(TimeGap(1099, 1500), listOf(TimeGap(1199, 1500)))
        assertEquals(ChartBreak(1099, 1500, ChartBreakKind.Paused, pausedSeconds = 301), gap)
    }

    @Test
    fun aPairsBreaksAreBothLegs() {
        val time = (0 until 1200).toList()
        val left = time.map { if (it in 300 until 500) null else 40 }
        val right = time.map { if (it in 800 until 1000) null else 40 }
        val charts =
            ChartsBuilder.build(
                GetActivityStreams.Output(
                    uri = AtUri("at://did:plc:a/app.activitytracker.feed.activity/1"),
                    visibility = Visibility.PUBLIC,
                    channels = listOf("time", "pedalSmoothnessLeft", "pedalSmoothnessRight"),
                    data = ActivityStreamData(time = time, pedalSmoothnessLeft = left, pedalSmoothnessRight = right),
                ),
            )
        assertEquals(
            listOf(ChartBreak(299, 500, ChartBreakKind.NoSignal), ChartBreak(799, 1000, ChartBreakKind.NoSignal)),
            charts.lines.single { it.kind == StreamKind.PedalSmoothness }.breaks,
        )
    }

    @Test
    fun overlappingBreaksJoinAsAPause() {
        val merged =
            ChartsBuilder.mergeBreaks(
                listOf(ChartBreak(100, 400, ChartBreakKind.Paused, 290), ChartBreak(90, 400, ChartBreakKind.Paused, 300)),
            )
        assertEquals(listOf(ChartBreak(90, 400, ChartBreakKind.Paused, 300)), merged)
    }

    @Test
    fun aGapMostlyOverAPauseCountsAsPaused() {
        val pause = listOf(TimeGap(1000, 1300))
        assertEquals(ChartBreakKind.Paused, ChartsBuilder.breakOf(TimeGap(950, 1300), pause).kind)
        assertEquals(ChartBreakKind.NoSignal, ChartsBuilder.breakOf(TimeGap(500, 1300), pause).kind)
        assertEquals(ChartBreakKind.NoSignal, ChartsBuilder.breakOf(TimeGap(0, 200), emptyList()).kind)
    }
}
