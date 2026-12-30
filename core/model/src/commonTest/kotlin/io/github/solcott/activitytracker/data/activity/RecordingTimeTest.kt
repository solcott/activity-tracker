package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.CombinedActivity
import io.github.solcott.activitytracker.lexicon.app.RecordedStart
import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** The rules for a recording's corrected start (feed/time-correction). */
class RecordingTimeTest {
    private val denver = TimeZone.of("America/Denver")
    private val now = Instant.parse("2026-12-29T16:00:00Z")

    private fun ride(at: String, offset: Int? = MST, elapsed: Long = 6126) =
        ActivityRecord(
            sport = Sport.RIDE,
            startedAt = Instant.parse(at),
            elapsedTime = elapsed,
            createdAt = now,
            utcOffset = offset,
        )

    private fun time(record: ActivityRecord, zone: TimeZone = denver) = RecordingTime(record, zone)

    /** [record] saved with [change] of its start. */
    private fun saved(record: ActivityRecord, change: RecordingTime.() -> RecordingStart) =
        time(record).let { record.withStart(it.correction(it.change())) }

    @Test
    fun aPickedTimeKeepsTheRecordedSeconds() {
        val reset = ride("2000-01-01T07:10:37Z")
        val moved = saved(reset) { picked(saved, LocalDate(2025, 12, 26), LocalTime(7, 10)) }
        assertEquals(Instant.parse("2025-12-26T14:10:37Z"), moved.startedAt)
        assertEquals(MST, moved.utcOffset)
        assertEquals(RecordedStart(at = reset.startedAt, utcOffset = MST), moved.recordedStart)
        assertTrue(moved.isMoved)
    }

    @Test
    fun nothingChangedIsNoCorrection() {
        val time = time(ride("2026-12-26T14:10:37Z"))
        assertNull(time.correction(time.saved))
        assertNull(time.correction(time.picked(time.saved, LocalDate(2026, 12, 26), LocalTime(7, 10))))
    }

    @Test
    fun anAmountIsFromTheRecordedStartHoweverOftenItIsChanged() {
        val dive = ride("2026-12-20T09:10:00Z")
        val seven = saved(dive) { movedBy(saved, 7.hours) }
        assertEquals(LocalDateTime(2026, 12, 20, 9, 10), time(seven).saved.local)
        assertEquals(7.hours, time(seven).shiftOf(time(seven).saved))
        val eight = saved(seven) { movedBy(saved, 8.hours) }
        assertEquals(dive.startedAt + 8.hours, eight.startedAt)
        assertEquals(dive.startedAt, eight.recordedStart?.at)
        assertEquals(dive.startedAt - 90.minutes, saved(dive) { movedBy(saved, -90.minutes) }.startedAt)
    }

    @Test
    fun aZoneKeepsTheMomentOrTheClock() {
        val run = ride("2026-12-20T16:00:00Z")
        val time = time(run)
        val tokyo = TimeZone.of("Asia/Tokyo")
        assertTrue(time.asksWhichWasRight(time.saved, tokyo))
        val moment = time.inZone(time.saved, tokyo, keepsClock = false)
        assertEquals(LocalDateTime(2026, 12, 21, 1, 0), moment.local)
        val stored = run.withStart(time.correction(moment))
        assertEquals(run.startedAt to 540, stored.startedAt to stored.utcOffset)
        assertEquals(RecordedStart(at = run.startedAt, utcOffset = MST), stored.recordedStart)
        assertFalse(stored.isMoved, "only its zone was corrected")
        val clock = time.inZone(time.saved, tokyo, keepsClock = true)
        assertEquals(LocalDateTime(2026, 12, 20, 9, 0), clock.local)

        val cancun = TimeZone.of("America/Cancun")
        val dive = run.withStart(time.correction(time.inZone(time.saved, cancun, keepsClock = true)))
        assertEquals(-300, dive.utcOffset)
        assertEquals(-2 * 60L, (dive.startedAt - run.startedAt).inWholeMinutes)
        assertFalse(time.asksWhichWasRight(time.saved, TimeZone.of("America/Phoenix")), "the same clock that day")
    }

    @Test
    fun theDevicesOwnOffsetFollowsTheNewDateBothWays() {
        val july = saved(ride("2026-01-01T19:00:00Z")) { picked(saved, LocalDate(2026, 7, 12), LocalTime(7, 10)) }
        assertEquals(Instant.parse("2026-07-12T13:10:00Z") to MDT, july.startedAt to july.utcOffset)
        val january = saved(ride("2026-07-12T13:10:00Z", MDT)) { picked(saved, LocalDate(2026, 1, 1)) }
        assertEquals(Instant.parse("2026-01-01T14:10:00Z") to MST, january.startedAt to january.utcOffset)
        // Moved on from there, it's still the device's own.
        assertEquals(MST, saved(july) { picked(saved, LocalDate(2026, 12, 1)) }.utcOffset)
    }

    @Test
    fun anotherZonesOffsetAndNoneStayAsTheyAre() {
        val abroad = saved(ride("2026-01-01T19:00:00Z", 60)) { picked(saved, LocalDate(2026, 7, 12)) }
        assertEquals(60, abroad.utcOffset)
        val none = saved(ride("2026-01-01T19:00:00Z", offset = null)) { movedBy(saved, 1.hours) }
        assertNull(none.utcOffset)
        assertEquals(RecordedStart(at = Instant.parse("2026-01-01T19:00:00Z"), utcOffset = null), none.recordedStart)
    }

    @Test
    fun aTimeTheClocksSkippedMovesForward() {
        val skipped = saved(ride("2026-03-01T19:00:00Z")) { picked(saved, LocalDate(2026, 3, 8), LocalTime(2, 30)) }
        assertEquals(LocalDateTime(2026, 3, 8, 3, 30), time(skipped).saved.local)
    }

    @Test
    fun aStartMustBeOverByNowAndNotBefore1970() {
        val time = time(ride("2026-12-20T16:00:00Z", elapsed = 7200))
        fun problem(start: RecordingStart) = time.problem(start, now)
        assertEquals(StartProblem.EndsLaterThanNow, problem(time.picked(time.saved, LocalDate(2026, 12, 29), LocalTime(8, 0))))
        assertNull(problem(time.picked(time.saved, LocalDate(2026, 12, 29), LocalTime(7, 0))), "over by now, to the minute")
        assertEquals(StartProblem.TooEarly, problem(time.movedBy(time.saved, -(58 * 365).days)))
        assertNull(problem(time.movedBy(time.saved, -(50 * 365).days)), "no other limit")
    }

    @Test
    fun aRecordedStartInTheFutureCanAlwaysBeRestored() {
        val future = ride("2030-01-01T12:00:00Z")
        val moved = saved(future) { picked(saved, LocalDate(2026, 12, 20)) }
        val time = time(moved)
        assertNull(time.problem(time.recorded, now))
        assertEquals(future, moved.withStart(time.correction(time.recorded)))
    }

    @Test
    fun restoringByButtonOrByPickingLeavesNoMark() {
        val ride = ride("2026-12-26T07:10:37.250Z")
        val moved = saved(ride) { picked(saved, time = LocalTime(7, 10)) }
        assertEquals(ride, saved(moved) { recorded })
        assertEquals(ride, saved(moved) { picked(saved, time = LocalTime(0, 10)) })
        assertEquals(ride, saved(moved) { movedBy(saved, Duration.ZERO) })
    }

    @Test
    fun theSecondPassOfARepeatedHourIsRestoredExactly() {
        // 1:30 AM at UTC-7, an hour after 1:30 AM at UTC-6.
        val ride = ride("2026-11-01T08:30:00Z")
        val moved = saved(ride) { movedBy(saved, 5.hours) }
        assertEquals(ride, saved(moved) { picked(saved, time = LocalTime(1, 30)) })
    }

    @Test
    fun movedTwiceStillSaysWhenItWasRecorded() {
        val ride = ride("2026-12-26T07:10:37Z")
        val once = saved(ride) { picked(saved, time = LocalTime(7, 10)) }
        val twice = saved(once) { picked(saved, time = LocalTime(7, 40)) }
        assertEquals(ride.startedAt, twice.recordedStart?.at)
    }

    @Test
    fun appliedTwiceItMovesOnceAndKeepsATrim() {
        val ride = ride("2026-12-26T07:10:37Z")
        val change = assertNotNull(time(ride).let { it.correction(it.movedBy(it.saved, 7.hours)) })
        assertEquals(ride.withStart(change), ride.withStart(change).withStart(change))
        val trimmed = ride.copy(startedAt = ride.startedAt + 5.minutes)
        assertEquals(ride.startedAt + 7.hours + 5.minutes, trimmed.withStart(change).startedAt)
        assertEquals(trimmed.startedAt, trimmed.withStart(change).recordedStart?.at)
    }

    @Test
    fun movedAgainItKeepsWhatAnotherAppWroteInTheMark() {
        val other = JsonObject(mapOf("source" to JsonPrimitive("chip")))
        val at = Instant.parse("2026-12-08T07:12:34Z")
        val ride = ActivityRecord(sport = Sport.RIDE, startedAt = at, elapsedTime = 1_200, createdAt = at)
        val moved = ride.copy(recordedStart = RecordedStart(at = at, unknownFields = other))
        assertEquals(other, moved.withStart(StartCorrection(60_000, null, null)).recordedStart?.unknownFields)
    }

    @Test
    fun aCombinedActivityIsMovedByItsMembersOnly() {
        val member = AtUri("at://did:plc:a/app.activitytracker.feed.activity/1")
        val both = ride("2026-12-26T07:10:37Z").copy(combined = CombinedActivity(members = listOf(member)), recordedStart = RecordedStart())
        assertEquals(both, both.withStart(StartCorrection(1000, MST, MST)))
        assertTrue(both.isMoved)
        assertEquals(Duration.ZERO, both.startShift)
    }

    private companion object {
        const val MST = -420
        const val MDT = -360
    }
}
