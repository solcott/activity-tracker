package io.github.solcott.activitytracker.app.record

import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.test.CircuitReceiveTurbine
import com.slack.circuit.test.presenterTestOf
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.FigureEdit
import io.github.solcott.activitytracker.data.activity.FiguresChange
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.CombinedActivity
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TypedFigure
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

/** The rules of a manual entry's fields (record/manual-entry), one test per scenario, over the fields' own state. */
class EntryEditorTest {
    private data class Form(val fields: EntryFields, val editor: EntryEditor, val change: FiguresChange?) : CircuitUiState

    private val denver = TimeZone.of("America/Denver")

    // Saturday December 26, 2026, 6:30 PM in Denver.
    private var now = Instant.parse("2026-12-27T01:30:00Z")
    private val clock =
        object : Clock {
            override fun now() = this@EntryEditorTest.now
        }
    private val saved =
        ActivityRecord(
            sport = Sport.RUN,
            startedAt = Instant.parse("2026-12-26T00:41:23Z"),
            elapsedTime = 3_000,
            movingTime = 3_000,
            distance = 10_000,
            avgTemperature = 55,
            utcOffset = -420,
            createdAt = Instant.parse("2026-12-26T02:00:00Z"),
        )

    private lateinit var scheduler: TestCoroutineScheduler
    private var last: Form? = null

    @Suppress("LongParameterList") // What the form is over, each with a default.
    private fun form(
        record: ActivityRecord? = null,
        units: UnitSystem = UnitSystem.Metric,
        zone: TimeZone = denver,
        sport: String = Sport.RUN,
        correctable: Set<String>? = null,
        block: suspend CircuitReceiveTurbine<Form>.() -> Unit,
    ) = runTest {
        scheduler = testScheduler
        last = null
        presenterTestOf({
            val editor = rememberEntryEditor(clock, zone, units)
            androidx.compose.runtime.SideEffect {
                if (record != null && last == null) {
                    if (correctable == null) editor.seed(record, refill = false)
                    else editor.seedRecording(record, correctable, refill = false)
                }
            }
            Form(editor.fields(ActivityType(sport)), editor, editor.change)
        }) {
            block()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun CircuitReceiveTurbine<Form>.settled(): Form {
        scheduler.runCurrent()
        val next = runCatching { expectMostRecentItem() }.getOrNull() ?: last
        last = next
        return checkNotNull(next)
    }

    private fun CircuitReceiveTurbine<Form>.after(vararg events: EntryEvent): Form {
        events.forEach { settled().fields.eventSink(it) }
        return settled()
    }

    private fun CircuitReceiveTurbine<Form>.type(field: EntryFields.() -> TextFieldState, text: String): Form {
        settled().fields.field().setTextAndPlaceCursorAtEnd(text)
        return settled()
    }

    private fun Form.draft() =
        editor.applyTo(ActivityDraft(type = ActivityType(Sport.RUN), title = null, description = null, now, elapsed = Duration.ZERO))

    private fun EntryFields.start() = "$date $hour:${minute.toString().padStart(2, '0')}"

    @Test
    fun aNewEntryEndsWhenItIsSaved() = form {
        assertEquals("2026-12-26 18:30", settled().fields.start())
        val typed = type({ minutes }, "45")
        assertEquals("2026-12-26 17:45", typed.fields.start(), "the start shown moves back")
        assertTrue(typed.fields.endsNow)
        now += 5.minutes
        assertEquals(Instant.parse("2026-12-27T00:50:00Z"), typed.draft().startedAt, "and is fixed as it's saved")
    }

    @Test
    fun aPickedStartStays() = form {
        after(EntryEvent.DatePicked(LocalDate(2026, 12, 25)), EntryEvent.TimePicked(7, 10))
        type({ minutes }, "52")
        val typed = type({ seconds }, "30")
        assertEquals("2026-12-25 7:10", typed.fields.start())
        assertFalse(typed.fields.endsNow)
        assertEquals(Instant.parse("2026-12-25T14:10:00Z"), typed.draft().startedAt)
        assertEquals(3_150, typed.draft().elapsed.inWholeSeconds)
    }

    @Test
    fun pickingTheDateAloneFixesTheTimeShown() = form {
        val picked = after(EntryEvent.DatePicked(LocalDate(2026, 12, 25)))
        assertEquals("2026-12-25 18:30", picked.fields.start())
        assertEquals("2026-12-25 18:30", type({ minutes }, "90").fields.start())
    }

    @Test
    fun aStartThatHasNotHappenedHoldsSaveBack() = form {
        type({ minutes }, "10")
        val later = after(EntryEvent.TimePicked(18, 50))
        assertEquals(EntryTexts.startInFuture, later.fields.startProblem)
        assertFalse(later.fields.complete)
        assertTrue(after(EntryEvent.TimePicked(18, 30)).fields.complete, "only the start is checked, not the end")
    }

    @Test
    fun aDayOutsideTheCalendarIsHeldToIt() = form {
        assertEquals(LocalDate(2026, 12, 26), after(EntryEvent.DatePicked(LocalDate(2027, 1, 1))).fields.date)
        assertEquals(LocalDate(1970, 1, 1), after(EntryEvent.DatePicked(LocalDate(1960, 1, 1))).fields.date)
    }

    @Test
    fun aSummerDayGetsSummerTime() = form {
        type({ minutes }, "30")
        val july = after(EntryEvent.DatePicked(LocalDate(2026, 7, 4)), EntryEvent.TimePicked(7, 0))
        assertEquals("2026-07-04 7:00", july.fields.start())
        assertEquals(-360, july.draft().utcOffsetMinutes)
        assertEquals(Instant.parse("2026-07-04T13:00:00Z"), july.draft().startedAt)
    }

    @Test
    fun aTimeTheClocksSkippedMovesForwardByTheGap() = form {
        val skipped = after(EntryEvent.DatePicked(LocalDate(2026, 3, 8)), EntryEvent.TimePicked(2, 30))
        assertEquals("2026-03-08 3:30", skipped.fields.start())
        assertEquals(-360, skipped.draft().utcOffsetMinutes)
    }

    @Test
    fun minutesAndSecondsCarryOver() = form {
        assertEquals(4_500, type({ minutes }, "75").fields.durationSeconds)
        assertEquals(4_590, type({ seconds }, "90").fields.durationSeconds)
        val picked = after(EntryEvent.DurationPicked(3_661))
        assertEquals(listOf(1, 1, 1), listOf(picked.fields.wholeHours, picked.fields.minutesLeft, picked.fields.secondsLeft))
        assertEquals("1", picked.fields.hours.text.toString())
    }

    @Test
    fun aDurationIsRequiredAndLimited() = form {
        val none = type({ distance.text }, "5")
        assertTrue(none.fields.needsDuration)
        assertEquals(EntryTexts.needsDuration, none.fields.blocked)
        assertTrue(type({ hours }, "720").fields.complete)
        assertEquals(EntryTexts.wrongDuration, type({ seconds }, "1").fields.durationProblem)
        assertNotNull(type({ hours }, "1.5").fields.durationProblem)
        assertNotNull(type({ hours }, "99999999999999999999").fields.durationProblem)
        assertTrue(type({ hours }, "").fields.complete, "one second is enough")
    }

    @Test
    fun optionalFiguresAreSavedInTheRecordsUnits() =
        form(units = UnitSystem.Imperial) {
            type({ minutes }, "30")
            type({ distance.text }, "3,1")
            type({ elevationGain.text }, "100")
            type({ temperature.text }, "50")
            type({ avgHeartRate.text }, "142")
            type({ maxHeartRate.text }, "171")
            type({ avgPower.text }, "210")
            val typed = type({ calories.text }, "380")
            assertTrue(typed.fields.complete)
            val draft = typed.draft()
            assertEquals(4_989.0, draft.distanceMeters)
            assertEquals(30.0, draft.elevationGainMeters)
            assertEquals(10.0, draft.avgTemperatureCelsius)
            assertEquals(listOf(142, 171, 210, 380), listOf(draft.avgHeartRate, draft.maxHeartRate, draft.avgPowerWatts, draft.calories))
            assertEquals(
                setOf(
                    DetailCategory.START_TIME,
                    DetailCategory.HEART_RATE,
                    DetailCategory.POWER,
                    DetailCategory.CALORIES,
                    DetailCategory.SPEED,
                ),
                draft.heldCategories(),
            )
        }

    @Test
    fun anEmptyOrZeroFigureIsNone() = form {
        type({ minutes }, "30")
        type({ elevationGain.text }, "0")
        val draft = type({ distance.text }, "0").also { assertTrue(it.fields.complete) }.draft()
        assertNull(draft.distanceMeters)
        assertNull(draft.elevationGainMeters)
        assertNull(draft.avgHeartRate)
        assertEquals(0.0, type({ temperature.text }, "0").draft().avgTemperatureCelsius, "0 °C is a temperature")
    }

    @Test
    fun eachFigureHasItsLimits() = form {
        type({ minutes }, "30")
        val allowed =
            listOf(
                Triple(EntryFigure.Distance, "10000", "10000.1"),
                Triple(EntryFigure.ElevationGain, "100000", "100001"),
                Triple(EntryFigure.Temperature, "-100", "100.1"),
                Triple(EntryFigure.AvgHeartRate, "20", "19"),
                Triple(EntryFigure.MaxHeartRate, "300", "301"),
                Triple(EntryFigure.AvgPower, "5000", "0"),
                Triple(EntryFigure.Calories, "50000", "50001"),
            )
        for ((figure, most, past) in allowed) {
            assertTrue(type({ field(figure).text }, most).fields.complete, "$figure takes $most")
            for (wrong in listOf(past, "abc", "-101")) {
                val refused = type({ field(figure).text }, wrong)
                assertEquals(EntryTexts.wrong(figure, UnitSystem.Metric), refused.fields.field(figure).problem, "$figure refuses $wrong")
                assertFalse(refused.fields.complete)
            }
            type({ field(figure).text }, "")
        }
    }

    @Test
    fun maxHeartRateIsNotBelowTheAverage() = form {
        type({ minutes }, "30")
        type({ avgHeartRate.text }, "172")
        val below = type({ maxHeartRate.text }, "165")
        assertEquals(EntryTexts.maxBelowAverage, below.fields.maxHeartRate.problem)
        assertNull(below.fields.avgHeartRate.problem)
        assertTrue(type({ maxHeartRate.text }, "172").fields.complete)
    }

    @Test
    fun paceFollowsTheFields() = form {
        type({ minutes }, "52")
        assertNull(type({ seconds }, "30").fields.rate)
        assertEquals(StatText.pace(10_200.0, 3_150, UnitSystem.Metric), type({ distance.text }, "10.2").fields.rate)
        assertNull(type({ distance.text }, "").fields.rate)
    }

    @Test
    fun aSportWithNoRateShowsNone() =
        form(sport = Sport.YOGA) {
            type({ minutes }, "52")
            assertNull(type({ distance.text }, "10.2").fields.rate)
        }

    @Test
    fun anUntouchedEntryChangesNothing() =
        form(saved) {
            val opened = settled()
            assertEquals("2026-12-25 17:41", opened.fields.start())
            assertEquals("10", opened.fields.distance.text.text.toString())
            assertEquals(listOf("0", "50", "0"), with(opened.fields) { listOf(hours, minutes, seconds).map { it.text.toString() } })
            assertNull(opened.change)
            assertFalse(opened.editor.whenChanged || opened.editor.figuresChanged || opened.fields.endsNow)
        }

    @Test
    fun aStartPutBackKeepsItsSeconds() =
        form(saved) {
            val moved = after(EntryEvent.TimePicked(7, 10))
            assertEquals(FiguresChange(startedAt = Instant.parse("2026-12-25T14:10:00Z")), moved.change)
            assertTrue(moved.editor.whenChanged && !moved.editor.figuresChanged)
            assertNull(after(EntryEvent.TimePicked(17, 41)).change)
        }

    @Test
    fun anEntryKeepsItsOwnOffset() =
        form(saved.copy(startedAt = Instant.parse("2026-12-19T21:00:00Z"), utcOffset = 540)) {
            assertEquals("2026-12-20 6:00", settled().fields.start())
            val moved = after(EntryEvent.DatePicked(LocalDate(2026, 12, 18)))
            assertEquals(Instant.parse("2026-12-17T21:00:00Z"), moved.change?.startedAt)
            assertEquals(540, moved.fields.utcOffsetMinutes)
        }

    @Test
    fun anEntryWithNoOffsetIsReadInTheDevicesZone() =
        form(saved.copy(utcOffset = null)) { assertEquals("2026-12-25 17:41", settled().fields.start()) }

    @Test
    fun aLongerDurationMovesTheEnd() =
        form(saved) {
            val longer = type({ minutes }, "55")
            assertEquals(FiguresChange(elapsedTime = 3_300), longer.change)
            assertEquals("2026-12-25 17:41", longer.fields.start())
            assertTrue(longer.editor.figuresChanged && !longer.editor.whenChanged)
            assertNull(type({ minutes }, "50").change)
        }

    @Test
    fun aDurationMayCrossMidnight() =
        form(saved) {
            val late = type({ hours }, "8")
            val end = AppText.Time(late.fields.startSeconds + late.fields.durationSeconds, -420)
            assertTrue(EntryTexts.endsLine(late.fields).toString().contains("page_start_value"), "it names the day it ends")
            assertTrue(EntryTexts.endsLine(late.fields).toString().contains(end.epochSeconds.toString()))
        }

    @Test
    fun unchangedFiguresKeepTheirStoredValue() =
        form(saved, units = UnitSystem.Imperial) {
            assertEquals("6.21", settled().fields.distance.text.text.toString())
            val typed = type({ temperature.text }, "40")
            assertEquals(FiguresChange(avgTemperature = FigureEdit(44)), typed.change, "the distance is still exactly 10,000 m")
        }

    @Test
    fun switchingUnitsRedrawsOnlyUnchangedFigures() =
        form(saved) {
            type({ temperature.text }, "40")
            val imperial = after(EntryEvent.UnitsChanged(UnitSystem.Imperial))
            assertEquals("6.21", imperial.fields.distance.text.text.toString())
            assertEquals("40", imperial.fields.temperature.text.text.toString())
            assertEquals(FiguresChange(avgTemperature = FigureEdit(44)), imperial.change)
            val back = after(EntryEvent.UnitsChanged(UnitSystem.Metric))
            assertEquals("10", back.fields.distance.text.text.toString())
        }

    @Test
    fun aClearedFigureIsRemovedAndPutBackIsUnchanged() =
        form(saved) {
            val cleared = type({ distance.text }, "")
            assertEquals(FiguresChange(distance = FigureEdit()), cleared.change)
            assertNull(cleared.fields.rate)
            assertNull(type({ distance.text }, "10.0").change)
        }

    @Test
    fun aStoredValueOutsideItsLimitIsKeptUntilChanged() =
        form(saved.copy(avgHeartRate = 9, maxHeartRate = 5)) {
            val opened = settled()
            assertTrue(opened.fields.complete)
            assertNull(opened.change)
            assertFalse(type({ avgHeartRate.text }, "8").fields.complete)
        }

    @Test
    fun paceIsOverTheStoredMovingTimeUntilChanged() =
        form(saved.copy(movingTime = 2_400)) {
            assertEquals(StatText.pace(10_000.0, 2_400, UnitSystem.Metric), settled().fields.rate)
            assertEquals(StatText.pace(10_000.0, 3_300, UnitSystem.Metric), type({ minutes }, "55").fields.rate)
        }

    /** A treadmill run of 8,214 m in 45:12, its calories left at the 0 its device wrote. */
    private val treadmill = saved.copy(distance = 8_214, elapsedTime = 2_712, movingTime = 2_700, calories = 0)
    private val gaps = setOf(TypedFigure.DISTANCE, TypedFigure.CALORIES)

    private fun recording(
        record: ActivityRecord = treadmill,
        units: UnitSystem = UnitSystem.Metric,
        block: suspend CircuitReceiveTurbine<Form>.() -> Unit,
    ) = form(record, units, correctable = gaps, block = block)

    @Test
    fun aRecordingOffersOnlyItsFigures() = recording {
        val fields = settled().fields
        assertFalse(fields.offersTimes)
        assertEquals(listOf(EntryFigure.Distance, EntryFigure.Calories), fields.figures)
        assertEquals("", fields.calories.text.text.toString(), "a recorded 0 is a gap")
        assertNull(fields.correction?.recordedDistance)
        assertNull(settled().change)
        assertNull(EntryTexts.endsLine(fields))
    }

    @Test
    fun aCorrectedDistanceShowsTheRecordedOneAndItsPaceOverTheMovingTime() = recording {
        val typed = type({ distance.text }, "9")
        assertEquals(8_214, typed.fields.correction?.recordedDistance)
        assertEquals(FigureEdit(9_000), typed.change?.distance)
        assertEquals(StatText.pace(9_000.0, 2_700, UnitSystem.Metric), typed.fields.rate)
    }

    @Test
    fun aFigureLeftAloneKeepsItsStoredValue() = recording {
        val typed = type({ calories.text }, "540")
        assertNull(typed.change?.distance, "8.21 shown of 8,214 m isn't a change")
        assertEquals(FigureEdit(540), typed.change?.calories)
        assertNull(type({ calories.text }, "").change)
    }

    /** Restore and typing what it says both end at the recorded meter, not at the digits shown of it. */
    @Test
    fun restoringEndsAtExactlyWhatWasRecorded() {
        val corrected = treadmill.copy(distance = 9_000, recordedDistance = 8_214, typedFigures = listOf(TypedFigure.DISTANCE))
        for (units in UnitSystem.entries) {
            recording(corrected, units) {
                assertEquals(8_214, settled().fields.correction?.recordedDistance)
                val restored = after(EntryEvent.RestoreDistance)
                assertEquals(FigureEdit(8_214), restored.change?.distance, "$units")
                assertNull(restored.fields.correction?.recordedDistance)
                val text = restored.fields.distance.text.text.toString()
                type({ distance.text }, "3")
                assertEquals(FigureEdit(8_214), type({ distance.text }, text).change?.distance, "typed, $units")
            }
        }
    }

    /** 8,210 m reads "8.21" as 8,214 m does: Restore still puts the recorded one back, in either unit. */
    @Test
    fun restoringADistanceThatReadsTheSameStillRestoresIt() =
        recording(treadmill.copy(distance = 8_210, recordedDistance = 8_214, typedFigures = listOf(TypedFigure.DISTANCE))) {
            assertNull(settled().change)
            assertEquals(FigureEdit(8_214), after(EntryEvent.RestoreDistance).change?.distance)
            assertEquals(FigureEdit(8_214), after(EntryEvent.UnitsChanged(UnitSystem.Imperial)).change?.distance)
        }

    @Test
    fun aRecordedDistanceCantBeTakenAway() = recording {
        for (text in listOf("", "0")) {
            val none = type({ distance.text }, text)
            assertEquals(EntryTexts.wrong(EntryFigure.Distance, UnitSystem.Metric), none.fields.distance.problem, "'$text'")
            assertFalse(none.fields.complete)
        }
    }

    /** With no distance recorded, one typed is added, and can be cleared again. */
    @Test
    fun anAddedDistanceCanBeCleared() =
        recording(treadmill.copy(distance = 5_000, typedFigures = listOf(TypedFigure.DISTANCE))) {
            assertNull(settled().fields.correction?.recordedDistance)
            val cleared = type({ distance.text }, "")
            assertNull(cleared.fields.distance.problem)
            assertEquals(FigureEdit(null), cleared.change?.distance)
        }

    /** Recorded at [saved]'s start with 37 seconds on it, so a pick can be seen to keep them. */
    private val clocked = treadmill.copy(startedAt = saved.startedAt + 37.seconds, utcOffset = -360)

    private fun assertMoved(by: Duration, form: Form) = assertEquals(by.inWholeMilliseconds, form.change?.start?.shiftMillis)

    /** feed/time-correction: a picked time keeps the recorded seconds, and Restore leaves no change. */
    @Test
    fun aPickedStartIsAShiftFromTheRecordedOne() =
        recording(clocked) {
            val fields = settled().fields
            assertNull(fields.move?.recorded)
            val moved = after(EntryEvent.TimePicked((fields.hour + 23) % 24, fields.minute))
            assertEquals(3600L, abs(moved.fields.startSeconds - fields.startSeconds) % 82_800)
            assertEquals(fields.startSeconds, moved.fields.move?.recorded?.epochSeconds)
            assertNull(moved.change?.startedAt, "a recording's start goes as a shift")
            assertNull(after(EntryEvent.RestoreStart).change)
        }

    @Test
    fun anAmountMovesItEarlierOrLater() =
        recording(clocked) {
            settled()
            after(EntryEvent.ByAmountChanged(true))
            after(EntryEvent.LaterChanged(false))
            assertMoved(-(7.hours + 30.minutes), type({ move!!.hours }, "7").let { type({ move!!.minutes }, "30") })
            val picking = after(EntryEvent.ByAmountChanged(false))
            assertMoved(-(7.hours + 30.minutes), picking)
            val again = after(EntryEvent.ByAmountChanged(true)).fields.move!!
            assertEquals(listOf("7", "30", "false"), listOf(again.hours.text, again.minutes.text, again.later).map { it.toString() })
        }

    @Test
    fun anAmountPastItsLimitsHoldsSaveBack() =
        recording(clocked) {
            settled()
            after(EntryEvent.ByAmountChanged(true))
            for (hours in listOf("100", "x")) {
                val wrong = type({ move!!.hours }, hours)
                assertEquals(StartMoveTexts.wrongAmount, wrong.fields.startProblem, hours)
                assertFalse(wrong.fields.complete)
            }
            assertNull(after(EntryEvent.RestoreStart).fields.startProblem)
        }

    /** Another zone keeps the moment until the athlete says the clock was right; the question goes once the start is picked. */
    @Test
    fun aZoneAsksWhichWasRight() =
        recording(clocked) {
            val recorded = settled().fields
            val zoned = after(EntryEvent.ZonePicked("Asia/Tokyo"))
            assertEquals(recorded.startSeconds, zoned.fields.startSeconds)
            assertEquals(540, zoned.change?.start?.utcOffset)
            assertEquals(0L, zoned.change?.start?.shiftMillis)
            assertEquals(false, zoned.fields.move?.question?.keepsClock)
            val kept = after(EntryEvent.KeepsClockChanged(true))
            assertMoved(-15.hours, kept)
            assertEquals(recorded.hour to recorded.minute, kept.fields.hour to kept.fields.minute)
            val another = after(EntryEvent.ZonePicked("America/Cancun"))
            assertMoved(-1.hours, another)
            assertNull(after(EntryEvent.TimePicked(5, 0)).fields.move?.question)
        }

    /** A combined activity's start is its recordings', and a manual entry's is just its own. */
    @Test
    fun onlyARecordingHasAMove() {
        recording(clocked.copy(combined = CombinedActivity(members = emptyList()))) { assertNull(settled().fields.move) }
        form(saved) { assertNull(settled().fields.move) }
    }
}
