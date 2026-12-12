package io.github.solcott.activitytracker.app.goals

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ClubGoalStatus
import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.goalPeriodEnd
import io.github.solcott.activitytracker.lexicon.app.goalPeriodStart
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.lexicon.app.repeats
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate

/** A placeholder [GoalGlance.today] for the default glance, which shows nothing. */
private val NO_DAY = LocalDate.fromEpochDays(0)

/**
 * An athlete's goals in progress at a glance (goals/goals-page, profile/profile-page): the feed's goal tiles and the profile's Goals card.
 * [isOwn] when they are the viewer's own, which adds this week's sentence and who may see each.
 */
@Immutable
data class GoalGlance(
    val goals: ImmutableList<GoalView> = persistentListOf(),
    val isOwn: Boolean = false,
    val today: LocalDate = NO_DAY,
    val units: UnitSystem = UnitSystem.Metric,
) {
    /** The goals in progress, this week's first; events and paused goals left out, and club goals in while theirs is in progress. */
    val shown: ImmutableList<GoalView>
        get() =
            goals
                .filter {
                    (it.record.known && it.state == GoalState.ACTIVE && it.current != null && it.counts) ||
                        (it.state == GoalState.ACTIVE && it.clubGoal?.status == ClubGoalStatus.IN_PROGRESS)
                }
                .sortedBy { if (it.isWeekly) 0 else 1 }
                .toImmutableList()

    /** Whether there's anything to show. */
    val showsAny: Boolean
        get() = shown.isNotEmpty()

    /** The profile's rows: at most three. */
    val rows: List<GoalView>
        get() = shown.take(PROFILE_ROWS)

    /** On the athlete's own profile, "This week: 18 km and 1 run to go". */
    val weekLine: AppText?
        get() {
            if (!isOwn) return null
            val weekly = shown.filter { it.isWeekly }.takeIf { it.isNotEmpty() } ?: return null
            val start = goalPeriodStart(GoalEvery.WEEK, today)
            return GoalTexts.weekLeft(weekly, units)?.let { AppText.named("goal_profile_week", it) }
                ?: GoalTexts.weekSentence(weekly, today, goalPeriodEnd(GoalEvery.WEEK, start), units)
        }

    fun name(goal: GoalView): AppText = GoalTexts.name(goal.record, units)

    /**
     * A tile's kicker: the goal's name, "Run 40 km a week", so two goals of one sport and period never read alike; a club goal's club,
     * "Wasatch Riders" (goals/club-goals).
     */
    fun kicker(goal: GoalView): AppText = goal.clubGoal?.let { AppText.written(it.club.displayName) } ?: GoalTexts.name(goal.record, units)

    /**
     * A tile's figure: "18 of 40 km", or a mark's "4:05 for 4:00" and "248 of 260 W" (goals/goal-marks), or a club goal's club total
     * against its target, "3,920 of 10,000 km".
     */
    fun progress(goal: GoalView): AppText? =
        goal.clubGoal?.let { ClubGoalTexts.progress(it, units) }
            ?: if (goal.isMark) MarkTexts.tile(goal) else goal.current?.let { GoalTexts.progress(goal.record, it, units) }

    /** What a tile or row opens: a joined club goal's club goal page, or the goal's own. */
    fun screenFor(uri: String): Screen =
        goals.firstOrNull { it.uri.value == uri }?.clubGoal?.let { ClubGoalScreen(it.uri.value) } ?: GoalDetailScreen(uri)

    /** Whether a tile or row draws its bar: never a mark's, whose best isn't a share of its target. */
    fun showsBar(goal: GoalView): Boolean = !goal.isMark

    fun share(goal: GoalView): Double =
        goal.clubGoal?.period?.let { if (it.target > 0) (it.value.toDouble() / it.target).coerceIn(0.0, 1.0) else 0.0 }
            ?: GoalTexts.share(goal)

    fun paceShare(goal: GoalView): Double? =
        goal.clubGoal?.let { GoalTexts.paceShare(it.period, today) } ?: GoalTexts.paceShare(goal, today)

    /** A sessions goal's tile marks its sessions: how many it needs, at most [MAX_MARKS], and how many are done. */
    fun marks(goal: GoalView): Int = goal.current?.target?.takeIf { goal.isSessions && it <= MAX_MARKS } ?: 0

    fun marksDone(goal: GoalView): Int = goal.current?.value ?: 0

    /** A tile or row as its goal, value and target. */
    fun spoken(goal: GoalView): AppText =
        goal.clubGoal?.let { AppText.dotted(kicker(goal), AppText.written(it.record.name), ClubGoalTexts.progress(it, units)) }
            ?: if (goal.isMark) AppText.dotted(name(goal), MarkTexts.tile(goal)) else GoalTexts.barDescription(goal, units)

    private val GoalView.isMark: Boolean
        get() = record.kind == GoalKind.MARK

    private val GoalView.isWeekly: Boolean
        get() = record.repeats && record.every == GoalEvery.WEEK

    companion object {
        private const val PROFILE_ROWS = 3
        private const val MAX_MARKS = 7
    }
}

/** Whether a goal's [GoalView.record] is a sessions goal, which a tile shows as marks. */
val GoalView.isSessions: Boolean
    get() = record.kind == GoalKind.SESSIONS
