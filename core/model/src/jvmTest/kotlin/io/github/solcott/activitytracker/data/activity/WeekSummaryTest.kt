package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.CombinedActivity
import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.goalPeriodStart
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

/** goals/athlete-week: "The athlete's week" and "What counts toward the week". */
class WeekSummaryTest {
    private val zone = TimeZone.of("America/Denver")
    private val did = Did("did:plc:alice")

    // Wednesday 9 December 2026; the week runs from Monday the 7th.
    private val wednesday = LocalDate(2026, 12, 9)

    private fun uri(rkey: String) = AtUri.of(did, Nsid.FEED_ACTIVITY, rkey)

    @Suppress("LongParameterList") // Each case sets the few it needs by name.
    private fun activity(
        rkey: String,
        day: LocalDate,
        moving: Duration?,
        elapsed: Duration = moving ?: 1.hours,
        metres: Long? = null,
        hour: Int = 7,
        combinedInto: String? = null,
        members: List<String>? = null,
    ): WeekActivity {
        val start = LocalDateTime(day.year, day.month, day.day, hour, 0).toInstant(zone)
        val record =
            ActivityRecord(
                sport = Sport.RUN,
                startedAt = start,
                elapsedTime = elapsed.inWholeSeconds,
                movingTime = moving?.inWholeSeconds,
                distance = metres,
                createdAt = start,
                combined = members?.let { CombinedActivity(it.map(::uri)) },
            )
        return WeekActivity(uri(rkey), record, combinedInto?.let(::uri))
    }

    @Test
    fun aWednesdayWithTwoRuns() {
        val monday = LocalDate(2026, 12, 7)
        val week =
            WeekSummary.build(
                wednesday,
                zone,
                listOf(activity("a", monday, 40.minutes, metres = 8_000), activity("b", wednesday, 30.minutes, metres = 6_000)),
            )

        assertEquals(7, week.thisWeek.size)
        assertEquals(DayOfWeek.MONDAY, week.thisWeek.first().date.dayOfWeek)
        assertEquals(WeekDay(monday, 40.minutes, 8_000, 1), week.thisWeek[0])
        assertEquals(WeekDay(LocalDate(2026, 12, 8)), week.thisWeek[1])
        assertEquals(WeekDay(wednesday, 30.minutes, 6_000, 1), week.thisWeek[2])
        assertEquals(wednesday, week.today)
        assertEquals((3..6).map { WeekDay(LocalDate(2026, 12, 7 + it)) }, week.thisWeek.drop(3))
        assertEquals(WeekTotals(1.hours + 10.minutes, 14_000, 2), week.thisWeekTotals)
    }

    @Test
    fun anActivityCountsOnTheDayItStartedInTheDevicesZone() {
        // 11 PM on Tuesday in Denver is Wednesday in UTC.
        val week = WeekSummary.build(wednesday, zone, listOf(activity("a", LocalDate(2026, 12, 8), 20.minutes, hour = 23)))

        assertEquals(1, week.thisWeek[1].activities)
        assertEquals(0, week.thisWeek[2].activities)
    }

    @Test
    fun aCombinedRideCountsOnce() {
        val day = LocalDate(2026, 12, 8)
        val served =
            listOf(
                activity("watch", day, 1.hours, metres = 30_000, combinedInto = "both"),
                activity("computer", day, 1.hours, metres = 31_000, combinedInto = "both"),
                activity("both", day, 1.hours + 5.minutes, metres = 31_500, members = listOf("watch", "computer")),
            )
        // Pending: the members aren't marked yet, only the combined activity lists them.
        val pending = served.map { it.copy(combinedInto = null) }

        for (activities in listOf(served, pending)) {
            val week = WeekSummary.build(wednesday, zone, activities)
            assertEquals(WeekTotals(1.hours + 5.minutes, 31_500, 1), week.thisWeekTotals)
        }
    }

    @Test
    fun aGymSessionAddsTimeButNoDistance() {
        val week = WeekSummary.build(wednesday, zone, listOf(activity("gym", wednesday, moving = null, elapsed = 45.minutes)))

        assertEquals(WeekDay(wednesday, 45.minutes, 0, 1), week.thisWeek[2])
    }

    @Test
    fun timeIsMovingTimeWhenThereIsOne() {
        val week = WeekSummary.build(wednesday, zone, listOf(activity("a", wednesday, 50.minutes, elapsed = 1.hours)))

        assertEquals(50.minutes, week.thisWeekTotals.movingTime)
    }

    @Test
    fun noActivitiesGiveTwoEmptyWeeks() {
        val week = WeekSummary.build(wednesday, zone, emptyList())

        assertEquals(7, week.thisWeek.size)
        assertEquals(7, week.lastWeek.size)
        assertEquals(WeekTotals(Duration.ZERO, 0, 0), week.thisWeekTotals)
        assertEquals(WeekTotals(Duration.ZERO, 0, 0), week.lastWeekTotals)
    }

    @Test
    fun theWeekTurnsOverOnMonday() {
        val sunday = LocalDate(2026, 12, 13)
        val nextMonday = LocalDate(2026, 12, 14)
        val runs = listOf(activity("a", wednesday, 30.minutes, metres = 6_000))

        val before = WeekSummary.build(sunday, zone, runs)
        val after = WeekSummary.build(nextMonday, zone, runs)

        assertEquals(1, before.thisWeekTotals.activities)
        assertEquals(before.thisWeek, after.lastWeek)
        assertEquals(WeekTotals(Duration.ZERO, 0, 0), after.thisWeekTotals)
        assertEquals(nextMonday, after.thisWeek.first().date)
    }

    @Test
    fun theWeekCoversTheSameDaysAsAWeeklyGoal() {
        for (offset in 0..6) {
            val today = LocalDate(2026, 12, 7 + offset)
            assertEquals(goalPeriodStart(GoalEvery.WEEK, today), WeekSummary.build(today, zone, emptyList()).thisWeek.first().date)
        }
    }
}
