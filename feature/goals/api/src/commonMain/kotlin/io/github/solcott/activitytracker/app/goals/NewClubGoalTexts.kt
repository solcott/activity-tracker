package io.github.solcott.activitytracker.app.goals

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.CLUB_GOAL_MAX_DAYS
import io.github.solcott.activitytracker.lexicon.app.ClubGoalMeasure
import io.github.solcott.activitytracker.lexicon.app.ClubStatsTotal
import io.github.solcott.activitytracker.lexicon.app.GetClubSpanTotals
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/** The words of the new club goal form (goals/club-goals) that only it says, shared by the Compose form and the SwiftUI one. */
object NewClubGoalTexts {
    /**
     * Whether [start] to [end] is a span a club goal may have, which the line of what the club did asks for: both set, running forward, at
     * most [CLUB_GOAL_MAX_DAYS] days, both counted.
     */
    fun spanFits(start: LocalDate?, end: LocalDate?): Boolean =
        start != null && end != null && end >= start && start.daysUntil(end) < CLUB_GOAL_MAX_DAYS

    /**
     * What the club did in the two most recent spans as long as the goal's, the earlier first, in [measure] for [sport] (null for every
     * club sport): "In the last two 31-day spans the club did 9,105 km, then 8,240 km."
     */
    fun recentSpans(spans: GetClubSpanTotals.Output, measure: String, sport: String?, units: UnitSystem): AppText =
        AppText.Plural(
            "club_goal_recent_spans",
            spans.days,
            persistentListOf(
                AppText.whole(spans.days),
                total(spans.earlier, measure, sport, units),
                total(spans.recent, measure, sport, units),
            ),
        )

    /** [total]'s figure for [measure]: "8,240 km", "120 h", "96 runs". */
    private fun total(total: ClubStatsTotal, measure: String, sport: String?, units: UnitSystem): AppText =
        when (measure) {
            ClubGoalMeasure.COUNT -> GoalTexts.sessions(listOfNotNull(sport), total.count)
            ClubGoalMeasure.MOVING_TIME -> GoalTexts.amount(measure, total.movingTime, units)
            ClubGoalMeasure.ELEVATION_GAIN -> GoalTexts.amount(measure, total.elevationGain, units)
            else -> GoalTexts.amount(measure, total.distance, units)
        }
}
