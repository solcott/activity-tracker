package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.data.activity.CardPreviewData
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.Lap
import io.github.solcott.activitytracker.lexicon.app.LapIntensity
import io.github.solcott.activitytracker.lexicon.app.MAX_PREVIEW
import io.github.solcott.activitytracker.lexicon.app.SkiRun
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** feed/feed-cards: the previews a saved activity's record carries for its feed card, built from its streams. */
class CardPreviewDataTest {
    private fun streams(laps: List<Lap>? = null, time: List<Int> = listOf(0, 10), depth: List<Int?>? = null) =
        ActivityStreamData(time = time, laps = laps, depth = depth)

    @Test
    fun lapSpeedsLeaveOutRestLapsAndFallBackToDistanceOverTime() {
        val laps =
            listOf(
                Lap(start = 0, elapsed = 300, avgSpeed = 3_300),
                Lap(start = 300, elapsed = 60, intensity = LapIntensity.REST),
                Lap(start = 360, elapsed = 400, moving = 250, distance = 1_000),
            )
        assertEquals(listOf(3_300L, 4_000L), CardPreviewData.lapSpeeds(streams(laps)))
    }

    @Test
    fun aLapStoodStillStillHasItsSpeedFromItsDistance() {
        // Moving 0 s, as an auto-paused lap reads: its distance over at least a second, as the lap table reads it, so the splits stay.
        val laps = listOf(Lap(start = 0, elapsed = 300, avgSpeed = 3_000), Lap(start = 300, elapsed = 20, moving = 0, distance = 3))
        assertEquals(listOf(3_000L, 3_000L), CardPreviewData.lapSpeeds(streams(laps)))
    }

    @Test
    fun oneLapOrALapWithoutASpeedIsNoSplits() {
        assertNull(CardPreviewData.lapSpeeds(streams(listOf(Lap(start = 0, elapsed = 300, avgSpeed = 3_000)))))
        assertNull(
            CardPreviewData.lapSpeeds(streams(listOf(Lap(start = 0, elapsed = 300, avgSpeed = 3_000), Lap(start = 300, elapsed = 0)))),
        )
    }

    @Test
    fun theDepthProfileSpansTheDiveAtTheLexiconsLength() {
        val profile = CardPreviewData.depthProfile(streams(time = listOf(0, 100, 200, 300), depth = listOf(0, 1_500, null, 0)), 300)!!
        assertEquals(ActivityRecord.MAX_PREVIEW, profile.size)
        assertEquals(0L, profile.first())
        assertEquals(0L, profile.last())
        assertEquals(1_500L, profile.max())
    }

    @Test
    fun theDepthProfileSpansTheWholeActivityNotJustItsReadings() {
        // Readings from 100 s to 200 s of a 400 s activity: the surface before them, the last reading after.
        val profile = CardPreviewData.depthProfile(streams(time = listOf(100, 200), depth = listOf(1_000, 2_000)), 400)!!
        assertEquals(0L, profile.first())
        assertEquals(2_000L, profile.last())
        // The first reading lands a quarter of the way in.
        assertEquals(0L, profile[ActivityRecord.MAX_PREVIEW / 4 - 1])
        assertEquals(1_000L, profile[ActivityRecord.MAX_PREVIEW / 4 + 1])
    }

    @Test fun noDepthStreamIsNoProfile() = assertNull(CardPreviewData.depthProfile(streams(), 300))

    @Test
    fun skiRunsAreTheRunLapsOfASkiDayOnly() {
        val laps =
            listOf(
                Lap(start = 0, elapsed = 120, descent = 400),
                Lap(start = 120, elapsed = 400, intensity = LapIntensity.REST),
                Lap(start = 520, elapsed = 90),
            )
        assertEquals(listOf(SkiRun(120, descent = 400), SkiRun(90, descent = 0)), CardPreviewData.skiRuns(Sport.SKI, null, streams(laps)))
        assertEquals(2, CardPreviewData.skiRuns(Sport.SNOWBOARD, null, streams(laps))?.size)
        assertNull(CardPreviewData.skiRuns(Sport.RUN, null, streams(laps)))
        // A backcountry day's laps are climbs and descents of its own, not a resort's runs.
        assertNull(CardPreviewData.skiRuns(Sport.SKI, SubSport.BACKCOUNTRY, streams(laps)))
    }
}
