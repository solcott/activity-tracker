package io.github.solcott.activitytracker.data.activity.trim

import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.BestEfforts
import io.github.solcott.activitytracker.data.activity.LengthEdits
import io.github.solcott.activitytracker.data.activity.trim.TrimFixtures.DEVICE_DISTANCE
import io.github.solcott.activitytracker.data.activity.trim.TrimFixtures.DEVICE_MOVING
import io.github.solcott.activitytracker.data.activity.trim.TrimFixtures.DRIVE_START
import io.github.solcott.activitytracker.data.activity.trim.TrimFixtures.END
import io.github.solcott.activitytracker.data.activity.trim.TrimFixtures.RIDE_END
import io.github.solcott.activitytracker.data.activity.trim.TrimFixtures.STANDING_START
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Lap
import io.github.solcott.activitytracker.lexicon.app.Length
import io.github.solcott.activitytracker.lexicon.app.RecordedStart
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TypedFigure
import io.github.solcott.activitytracker.lexicon.app.WorkoutSet
import io.github.solcott.activitytracker.location.Gpx
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class ActivityTrimmerTest {
    private val record = TrimFixtures.record
    private val input = TrimFixtures.input

    @Test
    fun gpsRideLosesTheCarParkAndTheDrive() {
        val span = KeptSpan(STANDING_START, RIDE_END)
        val trimmed = ActivityTrimmer.record(record, input, span)

        assertEquals(TrimFixtures.start + STANDING_START.seconds, trimmed.startedAt)
        assertEquals((RIDE_END - STANDING_START).toLong(), trimmed.elapsedTime)
        // The device's distance less the measured drive (240 s at 13.6 m/s).
        assertEquals(DEVICE_DISTANCE - 3264, trimmed.distance)
        // Standing counts no moving time and the drive's 240 s does; the device's figure, 20 s over, can't exceed what's kept.
        assertEquals(minOf(DEVICE_MOVING - 240, (RIDE_END - STANDING_START).toLong()), trimmed.movingTime)
        assertEquals(150, trimmed.maxHeartRate)
        assertEquals(150.0, trimmed.avgHeartRate!!.toDouble(), 1.0)
        assertEquals(8000L, trimmed.maxSpeed)
        assertEquals(100L, trimmed.elevationGain)
    }

    @Test
    fun bestEffortsAreWorkedOutAgainFromWhatsKept() {
        val cut = ActivityTrimmer.record(record, input, KeptSpan(STANDING_START, RIDE_END))
        val wholeBest = assertNotNull(BestEfforts.of(TrimFixtures.streams)).associate { it.distance to it.seconds }
        val cutBest = assertNotNull(cut.bestEfforts).associate { it.distance to it.seconds }
        // The drive's fast kilometer is gone with it, so the kept ride's best is slower.
        assertTrue(cutBest.getValue(1_000) > wholeBest.getValue(1_000), "$cutBest vs $wholeBest")
    }

    @Test
    fun aOneMinuteTrimMovesDistanceOnlyByTheCut() {
        val span = KeptSpan(0, RIDE_END - 60)
        val trimmed = ActivityTrimmer.record(record, input, span)
        // 60 s at 8 m/s, plus the stop (no distance) and the drive.
        assertEquals(DEVICE_DISTANCE - 480 - 3264, trimmed.distance)
    }

    @Test
    fun caloriesScaleWithKeptMovingTime() {
        val span = KeptSpan(STANDING_START, RIDE_END)
        val trimmed = ActivityTrimmer.record(record, input, span)
        val share = (RIDE_END - STANDING_START).toDouble() / DEVICE_MOVING
        assertEquals(TrimFixtures.CALORIES * share, trimmed.calories!!.toDouble(), 1.0)
    }

    @Test
    fun streamsAreRebasedToTheKeptStart() {
        val span = KeptSpan(STANDING_START, RIDE_END)
        val streams = ActivityTrimmer.streams(TrimFixtures.streams, span)
        assertEquals(0, streams.time.first())
        assertEquals(RIDE_END - STANDING_START, streams.time.last())
        assertEquals(streams.time.size, streams.heartRate!!.size)
        assertEquals(streams.time.size, streams.altitude!!.size)
        // Distance starts again from 0 at the kept start, as if recorded from there.
        assertEquals(0, streams.distance!!.first())
        val original = TrimFixtures.streams.distance!!
        assertEquals(original[RIDE_END / 10]!! - original[STANDING_START / 10]!!, streams.distance!!.last())
    }

    @Test
    fun wholeSpanChangesNothing() {
        assertSame(record, ActivityTrimmer.record(record, input, KeptSpan.whole(END)))
    }

    @Test
    fun draftKeepsItsRouteAndTrackWithinTheSpan() {
        val span = KeptSpan(STANDING_START, RIDE_END)
        val trimmed = TrimFixtures.draft().trimmed(span)
        assertEquals(TrimFixtures.start + STANDING_START.seconds, trimmed.startedAt)
        assertEquals((RIDE_END - STANDING_START).seconds, trimmed.elapsed)
        assertTrue(trimmed.route.all { it.time >= trimmed.startedAt && it.time <= trimmed.startedAt + trimmed.elapsed })
        val gpx = assertNotNull(trimmed.gpx).decodeToString()
        assertEquals(Gpx.write("Sunday loop", Sport.RIDE, trimmed.route), gpx)
        assertEquals(DEVICE_DISTANCE.toDouble() - 3264, trimmed.distanceMeters!!, 0.5)
    }

    @Test
    fun indoorRideTrimsByItsStreams() {
        val trimmed = TrimFixtures.draft(withRoute = false).trimmed(KeptSpan(STANDING_START, DRIVE_START))
        // Ending where the drive starts cuts it.
        assertEquals(DEVICE_DISTANCE.toDouble() - 3264, trimmed.distanceMeters!!, 0.5)
        assertNull(trimmed.gpx)
        assertEquals(0, trimmed.streams!!.time.first())
    }

    @Test
    fun poolSwimDropsLengthsPastTheEnd() {
        val lengths = (0 until 40).map { Length(start = it * 60, elapsed = 50) }
        val data = ActivityStreamData(time = (0..2400 step 10).toList(), lengths = lengths)
        val trimmed = ActivityTrimmer.streams(data, KeptSpan(0, 2155))
        // The length starting at 2100 ends at 2150, inside; the one starting at 2160 is gone.
        assertEquals(36, trimmed.lengths!!.size)
    }

    @Test
    fun typedSetsAreAllKept() {
        val sets = listOf(WorkoutSet(category = "squat", reps = 10), WorkoutSet(category = "plank", elapsed = 60))
        val data = ActivityStreamData(time = (0..2400 step 10).toList(), sets = sets)
        assertEquals(sets, ActivityTrimmer.streams(data, KeptSpan(600, 1200)).sets)
    }

    @Test
    fun aTrimmedSessionsPictureCoversOnlyWhatsLeft() {
        val time = (0..3600 step 10).toList()
        val streams = ActivityStreamData(time = time, heartRate = time.map { if (it < 1800) 100 else 160 })
        val session =
            ActivityDraft(
                type = ActivityType(Sport.YOGA),
                title = null,
                description = null,
                startedAt = TrimFixtures.start,
                elapsed = 60.minutes,
                streams = streams,
            )
        assertEquals(setOf(100, 160), session.toRecord(TrimFixtures.start).heartRateProfile?.toSet())
        val trimmed = session.trimmed(KeptSpan(0, 1700)).toRecord(TrimFixtures.start)
        assertEquals(setOf(100), trimmed.heartRateProfile?.toSet())
        assertEquals(ActivityRecord.MAX_HEART_RATE_PROFILE, trimmed.heartRateProfile?.size)
    }

    @Test
    fun lapAcrossTheEndIsCutThereAndRecomputed() {
        val laps = listOf(Lap(start = 0, elapsed = 2000, distance = 99_999, calories = 400), Lap(start = 2000, elapsed = END - 2000))
        val data = TrimFixtures.streams.copy(laps = laps)
        val trimmed = ActivityTrimmer.streams(data, KeptSpan(STANDING_START, 1500))
        val lap = trimmed.laps!!.single()
        assertEquals(0, lap.start)
        assertEquals(1500 - STANDING_START, lap.elapsed)
        assertEquals(((1500 - STANDING_START) * TrimFixtures.RIDE_MPS).toInt(), lap.distance)
        assertEquals(1500 - STANDING_START, lap.moving)
        assertEquals(400.0 * (1500 - STANDING_START) / 2000, lap.calories!!.toDouble(), 1.0)
    }

    @Test
    fun aPausedRecordingTrimsOnItsSamplesClockAndKeepsElapsedActive() {
        // Elapsed leaves out the 9 min stop as a pause, while the samples run on to END.
        val active = END - (DRIVE_START - RIDE_END)
        val draft = TrimFixtures.draft().copy(elapsed = active.seconds)

        // Cutting the drive ends before the samples do but after the elapsed time: still a trim.
        val noDrive = KeptSpan(0, DRIVE_START)
        assertTrue(!noDrive.isWhole(draft.trimInput()))
        assertEquals((active - (END - DRIVE_START)).seconds, ActivityTrimmer.draft(draft, noDrive).elapsed)

        // Cutting the start never makes the elapsed time longer.
        val noCarPark = KeptSpan(STANDING_START, END)
        assertEquals((active - STANDING_START).seconds, ActivityTrimmer.draft(draft, noCarPark).elapsed)

        val drafts = TrimDrafts()
        drafts.offer("recording", draft)
        drafts.apply("recording", noDrive)
        assertEquals(noDrive, drafts.draft("recording")?.span)
    }

    @Test
    fun aShortChannelIsCutWithTheRest() {
        val short = input.streams!!.let { it.copy(cadence = List(it.time.size - 5) { 80 }) }
        val span = KeptSpan(STANDING_START, END)
        val streams = ActivityTrimmer.streams(short, span)
        assertEquals(streams.time.size, streams.cadence?.size)
    }

    @Test
    fun gritScalesWithWhatsKept() {
        val half = KeptSpan(0, END / 2)
        val trimmed =
            ActivityTrimmer.record(record.copy(grit = 120, movingTime = null), TrimInput(TrimFixtures.start, END, null, emptyList()), half)
        assertEquals(60, trimmed.grit)
    }

    @Test
    fun aPausedRecordingKeepsOnlyThePausesWithinTheSpan() {
        // 10 min riding, a 10 min pause with no samples, then 50 min riding: 70 min on the clock, 60 min elapsed.
        val times = (0..600 step 10).toList() + (1200..4200 step 10).toList()
        val streams = ActivityStreamData(time = times, distance = times.map { it * 800 }, speed = times.map { 8000 })
        val paused = TrimInput(TrimFixtures.start, 3600, streams, emptyList())

        assertEquals(600, KeptSpan(0, 600).keptElapsed(paused))
        assertEquals(3000, KeptSpan(1200, 4200).keptElapsed(paused))
        assertEquals(1200, KeptSpan(0, 1800).keptElapsed(paused))
    }

    /** An even treadmill run of 40:00, recorded as 8 km and corrected to 9, with typed calories and heart rate. */
    private val corrected =
        ActivityStreamData(time = (0..2400 step 10).toList(), distance = (0..2400 step 10).map { it * 375 }).let { streams ->
            TrimInput(TrimFixtures.start, 2400, streams, emptyList()) to
                ActivityRecord(
                    sport = Sport.RUN,
                    startedAt = TrimFixtures.start,
                    elapsedTime = 2400,
                    movingTime = 2400,
                    createdAt = TrimFixtures.start,
                    distance = 9_000,
                    recordedDistance = 8_000,
                    elevationGain = 120,
                    calories = 600,
                    avgHeartRate = 142,
                    typedFigures =
                        listOf(TypedFigure.DISTANCE, TypedFigure.ELEVATION_GAIN, TypedFigure.CALORIES, TypedFigure.AVG_HEART_RATE),
                )
        }

    @Test
    fun aTrimKeepsACorrectionAndShrinksWhatWasRecordedWithIt() {
        val (input, record) = corrected
        val trimmed = ActivityTrimmer.record(record, input, KeptSpan(0, 2160))
        assertEquals(8_100L, trimmed.distance)
        assertEquals(7_200L, trimmed.recordedDistance)
        assertEquals(540, trimmed.calories?.toInt(), "as a device's are")
        assertEquals(142, trimmed.avgHeartRate?.toInt(), "nothing says how it was spread")
        assertEquals(120L, trimmed.elevationGain)
        assertEquals(record.typedFigures, trimmed.typedFigures)
    }

    @Test
    fun aTrimOfAnUncorrectedRunMarksNothing() {
        val (input, record) = corrected
        val trimmed = ActivityTrimmer.record(record.copy(recordedDistance = null, typedFigures = null), input, KeptSpan(0, 2160))
        assertNull(trimmed.recordedDistance)
        assertNull(trimmed.typedFigures)
    }

    @Test
    fun aMovedStartStaysAsFarFromTheRecordedOne() {
        val moved = record.copy(recordedStart = RecordedStart(at = record.startedAt - 7.hours, utcOffset = 60))
        val cut = ActivityTrimmer.record(moved, input, KeptSpan(STANDING_START, RIDE_END))
        assertEquals(cut.startedAt - 7.hours, cut.recordedStart?.at)
        assertEquals(60, cut.recordedStart?.utcOffset)
        assertEquals(moved.recordedStart, ActivityTrimmer.record(moved, input, KeptSpan(0, RIDE_END)).recordedStart, "only its end was cut")
        assertNull(ActivityTrimmer.record(record, input, KeptSpan(STANDING_START, RIDE_END)).recordedStart)
    }

    /** 40 lengths of 25 m, 30 s each, with the one [at] split in two. */
    private fun splitSwim(at: Int): Pair<ActivityRecord, ActivityStreamData> {
        val recorded = List(40) { Length(start = it * 30, elapsed = 30, strokes = 18) }
        val lengths = LengthEdits.split(recorded, at, 2)
        val time = (0..1200 step 10).toList()
        val swim =
            ActivityRecord(
                sport = Sport.SWIM,
                startedAt = TrimFixtures.start,
                elapsedTime = 1200,
                createdAt = TrimFixtures.start,
                distance = 1025,
                recordedDistance = 1000,
                poolLength = 2500,
                lengthCount = 41,
                typedFigures = listOf(TypedFigure.LENGTHS),
            )
        val streams =
            ActivityStreamData(time = time, distance = time.map { it * 102_500 / 1200 }, lengths = lengths, recordedLengths = recorded)
        return swim to streams
    }

    /** feed/activity-trim, Correction kept: length 14 split, then the last 4 of 40 trimmed off. */
    @Test
    fun aTrimCutsTheCorrectedAndTheRecordedLengths() {
        val (swim, data) = splitSwim(at = 13)
        val span = KeptSpan(0, 1080)
        val left = assertNotNull(ActivityTrimmer.streams(data, span))
        assertEquals(37 to 36, left.lengths?.size to left.recordedLengths?.size)
        val trimmed = ActivityTrimmer.record(swim, TrimInput(TrimFixtures.start, 1200, data, emptyList()), span)
        assertEquals(listOf<Any?>(37, 900L, listOf("lengths")), trimmed.run { listOf(lengthCount, recordedDistance, typedFigures) })
    }

    /** Correction trimmed away: the last length split, and both halves off. */
    @Test
    fun aTrimOfAllThatWasCorrectedMarksNothing() {
        val (swim, data) = splitSwim(at = 39)
        val span = KeptSpan(0, 1170)
        assertNull(ActivityTrimmer.streams(data, span).recordedLengths)
        val trimmed = ActivityTrimmer.record(swim, TrimInput(TrimFixtures.start, 1200, data, emptyList()), span)
        assertEquals(listOf<Any?>(39, null, null), trimmed.run { listOf(lengthCount, recordedDistance, typedFigures) })
    }

    /** The first half is left as a length, the length it was recorded as is not. */
    @Test
    fun aTrimBetweenTwoHalvesKeepsTheFirst() {
        val (swim, data) = splitSwim(at = 39)
        val span = KeptSpan(0, 1185)
        val left = assertNotNull(ActivityTrimmer.streams(data, span))
        assertEquals(40 to 39, left.lengths?.size to left.recordedLengths?.size)
        assertEquals(975L, ActivityTrimmer.record(swim, TrimInput(TrimFixtures.start, 1200, data, emptyList()), span).recordedDistance)
    }

    @Test
    fun aTrimOfAnUncorrectedSwimMarksNothing() {
        val (swim, data) = splitSwim(at = 3)
        val plain = swim.copy(distance = 1000, recordedDistance = null, lengthCount = 40, typedFigures = null)
        val streams = data.copy(lengths = data.recordedLengths, recordedLengths = null)
        val trimmed = ActivityTrimmer.record(plain, TrimInput(TrimFixtures.start, 1200, streams, emptyList()), KeptSpan(0, 1080))
        assertEquals(listOf<Any?>(36, null, null), trimmed.run { listOf(lengthCount, recordedDistance, typedFigures) })
        assertNull(ActivityTrimmer.streams(streams, KeptSpan(0, 1080)).recordedLengths)
    }

    /** Lengths stored narrower than the record, which then has no mark: a trim of all that was corrected leaves nothing recorded there. */
    @Test
    fun aTrimOfAnUnmarkedCorrectionLeavesNoRecordedDistance() {
        val (swim, data) = splitSwim(at = 39)
        val unmarked = swim.copy(typedFigures = null)
        val trimmed = ActivityTrimmer.record(unmarked, TrimInput(TrimFixtures.start, 1200, data, emptyList()), KeptSpan(0, 1170))
        assertNull(trimmed.recordedDistance)
        assertNull(trimmed.typedFigures)
    }

    /** With no pool recorded, the lengths can't say how far was recorded: the device's own distance stays, cut by its share. */
    @Test
    fun aTrimKeepsTheDistanceRecordedWithoutAPool() {
        val (swim, data) = splitSwim(at = 13)
        val noPool = swim.copy(recordedPoolLength = 0, recordedDistance = 990)
        val trimmed = ActivityTrimmer.record(noPool, TrimInput(TrimFixtures.start, 1200, data, emptyList()), KeptSpan(0, 1080))
        assertTrue(assertNotNull(trimmed.recordedDistance) in 870L..910L)
    }
}
