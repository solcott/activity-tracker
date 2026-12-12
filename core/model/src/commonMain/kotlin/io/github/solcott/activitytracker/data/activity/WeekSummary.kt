package io.github.solcott.activitytracker.data.activity

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.goalPeriodStart
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/** One day of the athlete's week (goals/athlete-week): its moving time, distance in metres and number of activities. */
@Immutable
data class WeekDay(val date: LocalDate, val movingTime: Duration = Duration.ZERO, val distance: Long = 0, val activities: Int = 0)

/** A week's [WeekDay]s summed. */
@Immutable data class WeekTotals(val movingTime: Duration, val distance: Long, val activities: Int)

/**
 * The signed-in athlete's training this week and last week (goals/athlete-week), each seven [WeekDay]s from Monday, in the device's time
 * zone, the days after [today] present and empty. Figures are SI integers, as the lexicons' are; units are applied where it's drawn.
 */
@Immutable
data class WeekSummary(val today: LocalDate, val thisWeek: List<WeekDay>, val lastWeek: List<WeekDay>) {
    val thisWeekTotals: WeekTotals = thisWeek.totals()
    val lastWeekTotals: WeekTotals = lastWeek.totals()

    companion object {
        /**
         * The week holding [today] and the one before, from [activities] (each counted on the day it started in [zone]): a member of a
         * combined activity is skipped, whether the view says so ([WeekActivity.combinedInto]) or another activity lists it, so the
         * combined one counts once; time is the moving time, else the elapsed time; an activity with no distance adds none.
         */
        fun build(today: LocalDate, zone: TimeZone, activities: List<WeekActivity>): WeekSummary {
            val thisMonday = weekStart(today)
            val lastMonday = thisMonday.plus(DatePeriod(days = -DAYS))
            val members = activities.flatMap { it.record.combined?.members.orEmpty() }.toSet()
            val byDay =
                activities
                    .filter { it.combinedInto == null && it.uri !in members }
                    .groupBy { it.record.startedAt.toLocalDateTime(zone).date }
            fun week(monday: LocalDate) =
                List(DAYS) { offset ->
                    val date = monday.plus(DatePeriod(days = offset))
                    val counted = byDay[date].orEmpty()
                    WeekDay(
                        date = date,
                        movingTime = counted.fold(Duration.ZERO) { sum, activity -> sum + activity.time },
                        distance = counted.sumOf { it.record.distance ?: 0 },
                        activities = counted.size,
                    )
                }
            return WeekSummary(today, thisWeek = week(thisMonday), lastWeek = week(lastMonday))
        }

        /** The Monday the week holding [day] starts on: goals' weekly period (`goalPeriodStart`), so the two always cover the same days. */
        fun weekStart(day: LocalDate): LocalDate = goalPeriodStart(GoalEvery.WEEK, day)

        /** Days in a week. */
        const val DAYS = 7
    }
}

/**
 * One of the athlete's activities as the week counts it: its [record] with every detail laid over, and the combined activity it's a member
 * of, if the AppView says so.
 */
@Immutable data class WeekActivity(val uri: AtUri, val record: ActivityRecord, val combinedInto: AtUri? = null)

/** What the week counts of an activity's time: its moving time, else its elapsed time. */
private val WeekActivity.time: Duration
    get() = (record.movingTime ?: record.elapsedTime).seconds

private fun List<WeekDay>.totals() =
    WeekTotals(
        movingTime = fold(Duration.ZERO) { sum, day -> sum + day.movingTime },
        distance = sumOf { it.distance },
        activities = sumOf { it.activities },
    )
