package io.github.solcott.activitytracker.app.goals

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ClubGoalStatus
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.goalDate
import io.github.solcott.activitytracker.lexicon.app.metPeriod
import io.github.solcott.activitytracker.lexicon.app.repeats
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/** What a goal's panel says (goals/goals-page), chosen once for the Compose and SwiftUI panels. */
@Immutable
data class GoalPanelContent(
    /** The goal's name; on the goal's own page, the period ("This week, 3 days left"). */
    val name: AppText,
    /** The total so far, the largest text in the panel: "22 km", "2 runs". */
    val figure: AppText,
    /**
     * What's left of a week and its pace ("18 km to go · On pace"), a longer goal's pace, "of 40 km" once met, or why there's no fill; null
     * with nothing to add.
     */
    val trailing: AppText?,
    /** How much of the panel is filled, 0 to 1: 1 once met, 0 set aside or not started. */
    val share: Double,
    /** Where even pace stands, as a share; null once met, set aside or outside the period. */
    val pace: Double?,
    val met: Boolean,
    /** Skipped or paused: an empty panel with its figure muted. */
    val setAside: Boolean,
    /** Who sees it, on the athlete's own longer and club goals; null otherwise. */
    val audience: String?,
    /** Whether the panel holds Undo: the athlete's own skipped week. */
    val offersUndo: Boolean,
    /** The whole panel for a screen reader: goal, value and target, and how it stands. */
    val spoken: AppText,
)

/** Builds [GoalPanelContent]. */
internal object GoalPanels {
    /**
     * [goal]'s panel on the Goals page, null for a goal with no running total: an event, a mark, or a club goal that's gone. [isOwn] adds
     * Undo and who sees a longer goal. A club goal shows no audience: the club's board lists whoever chose to be listed.
     */
    fun of(goal: GoalView, today: LocalDate, units: UnitSystem, isOwn: Boolean): GoalPanelContent? {
        val name = GoalTexts.name(goal.record, units)
        val panel = panel(goal, name, today, units) ?: return null
        val weekly = goal.record.repeats && goal.record.every == GoalEvery.WEEK && goal.state != GoalState.UPCOMING
        val audience = if (isOwn && !weekly && goal.record.kind != GoalKind.CLUB) GoalTexts.audience(goal) else null
        return panel.copy(
            audience = audience,
            offersUndo = isOwn && goal.record.repeats && goal.isSkipped && goal.state != GoalState.PAUSED,
            spoken = audience?.let { AppText.dotted(panel.spoken, LabelText.visibility(it)) } ?: panel.spoken,
        )
    }

    /** The one taller panel on [goal]'s own page, named for its period, with the days left while it counts. */
    fun ofPeriod(goal: GoalView, today: LocalDate, units: UnitSystem): GoalPanelContent? {
        val panel = panel(goal, GoalTexts.name(goal.record, units), today, units) ?: return null
        val period = goal.current
        val start = goalDate(period?.start)
        val end = goalDate(period?.end)
        val label =
            if (goal.record.repeats) AppText.Named("goal_this_${goal.record.every}", fallback = AppText.named("goal_this_period"))
            else if (start != null && end != null) GoalTexts.spanTitle(goal.record) else AppText.named("goal_this_period")
        val counting = !panel.met && !panel.setAside && goal.state != GoalState.UPCOMING
        val daysLeft = end?.takeIf { counting && start != null && today >= start }?.let { today.daysUntil(it) }?.takeIf { it > 0 }
        val title = daysLeft?.let { AppText.named("goal_panel_period", label, AppText.count("goal_days_left", it)) } ?: label
        // The name on screen is said with the panel too, or the days left would be seen and never heard.
        return panel.copy(name = title, spoken = AppText.dotted(panel.spoken, title))
    }

    private fun panel(goal: GoalView, name: AppText, today: LocalDate, units: UnitSystem): GoalPanelContent? {
        val kind = goal.record.kind
        val noTotal = kind == GoalKind.EVENT || kind == GoalKind.MARK || (kind == GoalKind.CLUB && goal.clubGoal == null)
        if (noTotal) return null
        val standing = Standing(goal)
        fun worded(amount: Long): AppText =
            goal.clubGoal?.let { ClubGoalTexts.value(it.record, amount, units) } ?: GoalTexts.value(goal.record, amount, units)
        val trailing = trailing(standing, today, ::worded)
        // What's left follows from the value and target, so only the rest is added to them.
        val leftIsSaid = standing.met || standing.counting && standing.weekly
        val weekPace = weekPace(standing, today)
        val more = listOfNotNull(MarkTexts.met.takeIf { standing.met }, trailing.takeUnless { leftIsSaid }, weekPace)
        return GoalPanelContent(
            name = name,
            figure = worded(standing.value),
            trailing = trailing,
            share = standing.share,
            pace = standing.period?.takeIf { standing.counting }?.let { GoalTexts.paceShare(it, today) },
            met = standing.met,
            setAside = standing.setAside,
            audience = null,
            offersUndo = false,
            spoken = spoken(goal, units, more),
        )
    }

    private fun trailing(standing: Standing, today: LocalDate, worded: (Long) -> AppText): AppText? {
        val goal = standing.goal
        val club = goal.clubGoal
        return when {
            standing.setAside -> setAsideLine(goal)
            standing.upcoming -> starts(goal, club)
            standing.met -> AppText.named("goal_of_target", worded(standing.target.toLong()))
            standing.ended -> club?.let { ClubGoalTexts.outcome(it.status) }
            standing.weekly -> {
                val left = toGo(goal, standing.target - standing.value, worded)
                val pace = weekPace(standing, today)
                if (left != null && pace != null) AppText.dotted(left, pace) else left
            }
            else -> standing.period?.let { GoalTexts.pace(it, today) }
        }
    }

    /** How a week that is counting stands against even pace, which the panel's notches mark; null for any other goal. */
    private fun weekPace(standing: Standing, today: LocalDate): AppText? =
        standing.period?.takeIf { standing.counting && standing.weekly }?.let { GoalTexts.pace(it, today, todayOpen = true) }

    /** Why a set aside goal has no fill: a pause the athlete chose says more than the skip it makes. */
    private fun setAsideLine(goal: GoalView): AppText =
        if (goal.state != GoalState.PAUSED && goal.isSkipped) GoalTexts.skipped(goal.record.every) else GoalTexts.paused(goal.pausedUntil)

    private fun toGo(goal: GoalView, left: Long, worded: (Long) -> AppText): AppText? =
        if (left <= 0) null
        else
            AppText.named(
                "goal_to_go",
                // "1 to go": a count of sessions, whose word the figure above already says.
                if (goal.record.kind == GoalKind.SESSIONS) AppText.whole(left) else worded(left),
            )

    private fun starts(goal: GoalView, club: ClubGoalView?): AppText? =
        goalDate(club?.record?.start ?: goal.record.start)?.let { AppText.named("goal_starts", DateText.of(it)) }

    private fun spoken(goal: GoalView, units: UnitSystem, more: List<AppText>): AppText {
        val line =
            goal.clubGoal?.let { AppText.named("goal_bar_description", AppText.written(it.record.name), ClubGoalTexts.progress(it, units)) }
                ?: GoalTexts.barDescription(goal, units)
        return more.fold(line) { said, part -> AppText.dotted(said, part) }
    }
}

/** Where [goal] stands, worked out once for everything its panel says. A club goal stands as its club does. */
private class Standing(val goal: GoalView) {
    private val club = goal.clubGoal
    val period = club?.period ?: goal.current
    val value = period?.value?.toLong() ?: 0L
    val target = period?.target ?: goal.record.targets?.lastOrNull()?.value ?: 0
    val setAside = goal.isPaused || goal.isSkipped
    val upcoming = goal.state == GoalState.UPCOMING || club?.status == ClubGoalStatus.UPCOMING
    val met = !setAside && !upcoming && goal.metPeriod != null
    // A club goal that ended without being met says how it ended, with no pace.
    val ended = club != null && !met && !upcoming && club.status != ClubGoalStatus.IN_PROGRESS
    val counting = !setAside && !upcoming && !met && !ended
    val weekly = goal.record.repeats && goal.record.every == GoalEvery.WEEK
    val share =
        when {
            met -> 1.0
            setAside || upcoming || period == null -> 0.0
            else -> GoalTexts.share(period)
        }
}
