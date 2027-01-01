package io.github.solcott.activitytracker.app.week

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.resolve
import io.github.solcott.activitytracker.data.activity.WeekDay
import io.github.solcott.activitytracker.data.activity.WeekSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** What the web sky's ranges say of the athlete's week (ui/web-shell), read in English from `strings.xml`. */
class SkyWeekTextsTest {
    // Monday, December 8, 2025.
    private val monday = LocalDate(2025, 12, 8)

    private fun AppText.read(): String = resolve(EnglishStrings)

    private fun week(today: Int, thisWeek: Map<Int, Pair<Duration, Int>>, lastWeek: Map<Int, Pair<Duration, Int>> = emptyMap()) =
        WeekSummary(monday.plus(DatePeriod(days = today)), days(monday, thisWeek), days(monday.plus(DatePeriod(days = -7)), lastWeek))

    private fun days(start: LocalDate, days: Map<Int, Pair<Duration, Int>>) =
        List(7) { offset ->
            val date = start.plus(DatePeriod(days = offset))
            days[offset]?.let { (time, activities) -> WeekDay(date, time, 0, activities) } ?: WeekDay(date)
        }

    /** Friday's ride: 45 min Monday, 72 min Tuesday, nothing Wednesday, 50 min Thursday and a 95-minute ride today. */
    private val fridaysRide =
        week(
            today = 4,
            thisWeek = mapOf(0 to (45.minutes to 1), 1 to (72.minutes to 1), 3 to (50.minutes to 1), 4 to (95.minutes to 1)),
            lastWeek = mapOf(1 to (2.hours to 2), 5 to (5.hours to 4)),
        )

    @Test
    fun fridaysRideLabelsEachDayAndTheDaysToCome() {
        val days = SkyWeekTexts.thisWeek(fridaysRide)
        assertEquals(listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"), days.map { it.label.read() })
        assertEquals(listOf(45, 72, 0, 50, 95, 0, 0), days.map { it.minutes })
        assertEquals("Fri · 1 h 35 m", days[4].text.read())
        assertEquals("Wed · 0 m", days[2].text.read())
        assertEquals("Tue · 1 h 12 m", days[1].text.read())
        assertEquals(listOf(false, false, false, false, false, true, true), days.map { it.toCome })
        assertTrue(SkyWeekTexts.lastWeek(fridaysRide).none { it.toCome })
        assertTrue(SkyWeekTexts.shows(fridaysRide))
    }

    @Test
    fun theDescriptionReadsBothWeeksCountsAndTimes() {
        assertEquals("This week: 4 activities, 4 h 22 m. Last week: 6 activities, 7 h", SkyWeekTexts.description(fridaysRide).read())
    }

    @Test
    fun theDescriptionsPlurals() {
        val one = week(today = 2, thisWeek = mapOf(0 to (35.minutes to 1)), lastWeek = mapOf(3 to (1.hours to 1)))
        assertEquals("This week: 1 activity, 35 m. Last week: 1 activity, 1 h", SkyWeekTexts.description(one).read())
        val none = week(today = 0, thisWeek = emptyMap(), lastWeek = mapOf(3 to (1.hours to 1)))
        assertEquals("This week: 0 activities, 0 m. Last week: 1 activity, 1 h", SkyWeekTexts.description(none).read())
    }

    @Test
    fun lastWeekIsNamedOnItsTallestDayInSight() {
        // Saturday's five hours stand alone: this week's Saturday is still to come.
        assertEquals(5, SkyWeekTexts.lastWeekDay(fridaysRide))
        // Each of last week's peaks stands behind one of this week's as tall.
        val hidden = week(today = 4, thisWeek = mapOf(1 to (2.hours to 1)), lastWeek = mapOf(1 to (2.hours to 1)))
        assertEquals(null, SkyWeekTexts.lastWeekDay(hidden))
        assertEquals(null, SkyWeekTexts.lastWeekDay(week(today = 4, thisWeek = mapOf(1 to (2.hours to 1)))))
    }

    @Test
    fun twoEmptyWeeksKeepTheDefaultRanges() {
        assertFalse(SkyWeekTexts.shows(week(today = 3, thisWeek = emptyMap())))
        assertTrue(SkyWeekTexts.shows(week(today = 0, thisWeek = emptyMap(), lastWeek = mapOf(6 to (20.minutes to 1)))))
    }
}
