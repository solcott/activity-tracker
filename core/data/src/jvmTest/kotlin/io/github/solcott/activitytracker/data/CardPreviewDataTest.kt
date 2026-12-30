package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.data.activity.CardPreviewData
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.CardSet
import io.github.solcott.activitytracker.lexicon.app.Lap
import io.github.solcott.activitytracker.lexicon.app.LapIntensity
import io.github.solcott.activitytracker.lexicon.app.Length
import io.github.solcott.activitytracker.lexicon.app.MAX_PREVIEW
import io.github.solcott.activitytracker.lexicon.app.SkiRun
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.WorkoutSet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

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

    private fun sets(vararg sets: WorkoutSet) = ActivityStreamData(time = listOf(0), sets = sets.toList())

    @Test
    fun setsLeaveOutRestsAndAddUpWhatWasLifted() {
        val streams =
            sets(
                WorkoutSet(0, elapsed = 40, category = "squat", exercise = "barbell_back_squat", reps = 10, weight = 80_000),
                WorkoutSet(40, elapsed = 60, rest = true),
                WorkoutSet(100, elapsed = 40, category = "squat", reps = 10, weight = 90_000),
                WorkoutSet(140, elapsed = 40, category = "plank"),
            )
        assertEquals(
            listOf(
                CardSet(category = "squat", exercise = "barbell_back_squat", reps = 10, weight = 80_000),
                CardSet(category = "squat", reps = 10, weight = 90_000),
                CardSet(category = "plank"),
            ),
            CardPreviewData.setPreview(streams),
        )
        assertEquals(3, CardPreviewData.setCount(streams))
        assertEquals(1_700_000, CardPreviewData.setVolume(streams))
    }

    @Test
    fun bodyweightSetsHaveNoVolumeAndOnlyRestsAreNoSets() {
        assertNull(CardPreviewData.setVolume(sets(WorkoutSet(0, elapsed = 40, reps = 20))))
        val rests = sets(WorkoutSet(0, elapsed = 40, rest = true))
        assertNull(CardPreviewData.setPreview(rests))
        assertNull(CardPreviewData.setCount(rests))
    }

    @Test
    fun setsPastTheLimitStillCount() {
        val streams = sets(*Array(75) { WorkoutSet(it * 60, elapsed = 30, reps = 10, weight = 100_000) })
        assertEquals(ActivityRecord.MAX_SET_PREVIEW, CardPreviewData.setPreview(streams)?.size)
        assertEquals(75, CardPreviewData.setCount(streams))
        assertEquals(75_000_000, CardPreviewData.setVolume(streams))
    }

    private fun lengths(count: Int, restAfter: Set<Int> = emptySet()) =
        ActivityStreamData(
            time = listOf(0),
            lengths =
                (1..count).flatMap { n ->
                    listOfNotNull(Length(n * 30, elapsed = 20 + n % 2), Length(n * 30, elapsed = 10, rest = true).takeIf { n in restAfter })
                },
        )

    @Test
    fun lengthsMarkTheOnesRestedAfter() {
        val swim = lengths(6, restAfter = setOf(2, 4, 6))
        assertEquals(listOf(21, 20, 21, 20, 21, 20), CardPreviewData.lengthTimes(swim))
        assertEquals(listOf(1, 3), CardPreviewData.lengthRests(swim), "a rest at the end parts nothing")
        assertEquals(6, CardPreviewData.lengthCount(swim))
        assertNull(CardPreviewData.lengthRests(lengths(6)))
    }

    @Test
    fun aLongSwimIsAveragedEvenlyAndKeepsItsCount() {
        val swim = lengths(400, restAfter = setOf(200))
        assertEquals(ActivityRecord.MAX_LENGTH_TIMES, CardPreviewData.lengthTimes(swim)?.size)
        assertEquals(listOf(99), CardPreviewData.lengthRests(swim), "halfway, as in the swim")
        assertEquals(400, CardPreviewData.lengthCount(swim))
        assertEquals(ActivityRecord.MAX_LENGTH_TIMES, CardPreviewData.lengthTimes(lengths(201))?.size)
    }

    private val typedSwim =
        ActivityRecord(
            sport = "swim",
            startedAt = Instant.fromEpochSeconds(1_767_000_000),
            elapsedTime = 1_950,
            createdAt = Instant.fromEpochSeconds(1_767_000_000),
            poolLength = 2_286,
            lengthCount = 64,
        )

    @Test
    fun aTypedCountStaysWhereNothingCountsTheLengths() {
        assertEquals(64, CardPreviewData.summarized(typedSwim, null).lengthCount)
        assertEquals(64, CardPreviewData.summarized(typedSwim, sets(WorkoutSet(reps = 5))).lengthCount)
        assertEquals(64, CardPreviewData.withCore(typedSwim, null).lengthCount)
        assertEquals(64, CardPreviewData.withoutCore(typedSwim).lengthCount)
    }

    @Test
    fun aRecordedCountFollowsItsLengths() {
        val recorded = CardPreviewData.summarized(typedSwim, lengths(6))
        assertEquals(6, recorded.lengthCount)
        assertNull(CardPreviewData.summarized(recorded, null).lengthCount, "a trim that leaves no length")
        assertNull(CardPreviewData.withoutCore(recorded).lengthCount, "lengths narrower than the swim")
        assertEquals(6, CardPreviewData.withCore(CardPreviewData.withoutCore(recorded), lengths(6)).lengthCount)
    }

    @Test
    fun heartRateIsAveragedOverSixtyPartsAndBreaksWhereTheStrapDroppedOut() {
        // An hour with a sample every 10 s, none from 20 to 30 minutes.
        val time = (0..<3_600 step 10).toList()
        val rates = time.map { t -> if (t in 1_200..<1_800) null else if (t < 1_200) 100 else 150 }
        val profile = CardPreviewData.heartRateProfile(ActivityStreamData(time = time, heartRate = rates), 3_600)!!
        assertEquals(ActivityRecord.MAX_HEART_RATE_PROFILE, profile.size)
        assertEquals(List(20) { 100 } + List(10) { 0 } + List(30) { 150 }, profile)
    }

    @Test
    fun aFileThatSkipsSecondsHasNoHolesAndAPauseDoes() {
        // Parts of 5 s, a sample every 20 s, then three minutes with none.
        val time = (0..100 step 20).toList() + listOf(280, 299)
        val profile = CardPreviewData.heartRateProfile(ActivityStreamData(time = time, heartRate = time.map { 120 }), 300)!!
        assertEquals(List(26) { 120 }, profile.take(26))
        assertEquals(List(30) { 0 }, profile.subList(26, 56))
        assertEquals(120, profile[56])
    }

    @Test
    fun coastingIsNotAGapButAStrapReadingZeroIs() {
        val time = (0..<120).toList()
        val values = time.map { if (it < 60) 0 else 200 }
        assertEquals(1, CardPreviewData.powerProfile(ActivityStreamData(time = time, power = values), 120)!!.first())
        assertEquals(0, CardPreviewData.heartRateProfile(ActivityStreamData(time = time, heartRate = values), 120)!!.first())
    }

    @Test
    fun aSingleReadingOrNoneAboveZeroIsNoProfile() {
        assertNull(CardPreviewData.heartRateProfile(ActivityStreamData(time = listOf(0, 600), heartRate = listOf(120, null)), 3_600))
        assertNull(CardPreviewData.powerProfile(ActivityStreamData(time = (0..99).toList(), power = List(100) { 0 }), 100))
        assertNull(CardPreviewData.powerProfile(streams(), 100))
    }
}
