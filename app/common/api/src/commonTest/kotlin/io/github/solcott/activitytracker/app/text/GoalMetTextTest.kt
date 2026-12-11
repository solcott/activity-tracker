package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.lexicon.app.GoalMet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GoalMetTextTest {
    private fun name(text: AppText?) = (text as AppText.Named).name

    @Test
    fun aMarkNamesItsPeriodAndMeasure() {
        assertEquals("goal_met_week_distance", name(GoalMetText.of(GoalMet(kind = "volume", measure = "distance", every = "week"))))
        assertEquals("goal_met_month_movingTime", name(GoalMetText.of(GoalMet(kind = "volume", measure = "movingTime", every = "month"))))
        assertEquals(
            "goal_met_year_elevationGain",
            name(GoalMetText.of(GoalMet(kind = "volume", measure = "elevationGain", every = "year"))),
        )
        assertEquals("goal_met_week_sessions", name(GoalMetText.of(GoalMet(kind = "sessions", every = "week"))))
    }

    @Test
    fun oneSpanLeavesOutHowOftenAndAnEventIsAnEvent() {
        assertEquals("goal_met_span_distance", name(GoalMetText.of(GoalMet(kind = "volume", measure = "distance"))))
        assertEquals("goal_met_event", name(GoalMetText.of(GoalMet(kind = "event"))))
    }

    @Test
    fun partsFromANewerVersionReadGoalMet() {
        assertEquals("goal_met", name(GoalMetText.of(GoalMet(kind = "streak"))))
        assertEquals("goal_met", name(GoalMetText.of(GoalMet(kind = "mark"))))
        assertEquals("goal_met", name(GoalMetText.of(GoalMet(kind = "mark", subject = "vo2max"))))
        assertEquals("goal_met", name(GoalMetText.of(GoalMet(kind = "mark", subject = "ftp"))))
        assertEquals("goal_met", name(GoalMetText.of(GoalMet(kind = "volume", measure = "pace", every = "week"))))
        assertEquals("goal_met", name(GoalMetText.of(GoalMet(kind = "volume", measure = "distance", every = "fortnight"))))
    }

    @Test
    fun aMarkReadsAsItsSubjectAlone() {
        assertEquals("goal_met_mark_segmentTime", name(GoalMetText.of(GoalMet(kind = "mark", subject = "segmentTime"))))
        assertEquals("goal_met_mark_distanceTime", name(GoalMetText.of(GoalMet(kind = "mark", subject = "distanceTime"))))
    }

    @Test
    fun aCardLineCountsMoreThanOne() {
        assertNull(GoalMetText.line(null))
        assertNull(GoalMetText.line(emptyList()))
        val one = GoalMet(kind = "volume", measure = "distance", every = "week")
        assertEquals("goal_met_week_distance", name(GoalMetText.line(listOf(one))))
        assertEquals(AppText.count("goal_met_count", 2), GoalMetText.line(listOf(one, GoalMet(kind = "sessions", every = "week"))))
    }
}
