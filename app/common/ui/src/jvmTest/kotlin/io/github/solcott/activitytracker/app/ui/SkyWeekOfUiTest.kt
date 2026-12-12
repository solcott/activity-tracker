package io.github.solcott.activitytracker.app.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.adaptive.SkyWeek
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.week.YourWeekSamples
import io.github.solcott.activitytracker.data.activity.WeekSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The athlete's week resolved for the web sky's ranges (ui/web-shell). */
@OptIn(ExperimentalTestApi::class)
class SkyWeekOfUiTest {
    private fun resolve(summary: WeekSummary?, expects: Boolean = true): SkyWeek? {
        var week: SkyWeek? = null
        runComposeUiTest {
            setContent { AppPreview(width = null) { week = skyWeekOf(summary, expects) } }
            waitForIdle()
        }
        return week
    }

    @Test
    fun fridaysRideResolvesEachDayAndTheDescription() {
        val week = checkNotNull(resolve(YourWeekSamples.fridaysRide))
        assertEquals(listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"), week.thisWeek.map { it.label })
        assertEquals("Fri · 1 h 35 m", week.thisWeek[4].text)
        assertEquals(listOf(45, 72, 0, 50, 95, 0, 0), week.thisWeek.map { it.minutes })
        assertEquals(listOf(false, false, false, false, false, true, true), week.thisWeek.map { it.toCome })
        assertEquals("This week: 4 activities, 4 h 22 m. Last week: 4 activities, 5 h 51 m", week.description)
    }

    @Test
    fun twoEmptyWeeksOrAPageWithoutAWeekKeepTheDefaultRanges() {
        assertNull(resolve(YourWeekSamples.empty))
        assertNull(resolve(null, expects = false))
    }

    @Test
    fun aWeekStillLoadingIsFlatGroundToRiseFrom() {
        assertEquals(SkyWeek.Pending, resolve(null))
    }
}
