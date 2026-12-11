package io.github.solcott.activitytracker.app.goals

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.formatWhole
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.MarkSubject
import io.github.solcott.activitytracker.lexicon.app.goalDate
import io.github.solcott.activitytracker.lexicon.app.markCanSayWhenMet
import io.github.solcott.activitytracker.lexicon.app.markReached
import kotlin.math.abs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * A mark goal's words (goals/goal-marks), chosen once for the Compose and SwiftUI screens: its subject, its best against its target, and
 * its attempts.
 */
@Suppress("TooManyFunctions") // One per line a mark shows on the Goals page, its goal page, the form, a tile and the segment page.
object MarkTexts {
    private const val SECONDS_PER_MINUTE = 60

    /** The subjects the new goal form offers, in order. */
    val subjects: ImmutableList<String> = MarkSubject.all.toImmutableList()

    /** "Segment time", "FTP", "Distance time"; a subject this version doesn't know is a goal from a newer version. */
    fun subject(subject: String?): AppText = AppText.Named("goal_mark_subject_$subject", fallback = GoalTexts.newerVersion)

    /** The distances a distance time offers ([io.github.solcott.activitytracker.lexicon.app.ActivityRecord.BEST_EFFORT_DISTANCES]). */
    fun distance(meters: Int?): AppText =
        AppText.Named("goal_mark_distance_$meters", fallback = AppText.written(formatWhole(meters?.toLong() ?: 0)))

    /** A mark's figure: a time as a clock ("4:05"), an FTP in watts ("248 W"). */
    fun value(subject: String?, value: Long): AppText =
        if (subject == MarkSubject.FTP) AppText.named("goal_mark_watts", AppText.whole(value))
        else AppText.written(StatText.duration(value))

    /** How far a figure is from the target: "5 s", "1:05", "12 W". */
    fun gap(subject: String?, gap: Long): AppText =
        when {
            subject == MarkSubject.FTP -> AppText.named("goal_mark_watts", AppText.whole(gap))
            gap < SECONDS_PER_MINUTE -> AppText.named("goal_mark_seconds", AppText.whole(gap))
            else -> AppText.written(StatText.duration(gap))
        }

    /** A mark's name built from its fields: "Segment time under 4:00", "5 km under 21:30", "FTP 260 W". */
    fun name(record: GoalRecord): AppText {
        val mark = record.mark
        val target = record.targets?.lastOrNull()?.value?.toLong() ?: 0
        val figure = value(mark?.subject, target)
        return when (mark?.subject) {
            MarkSubject.FTP -> AppText.named("goal_name_mark_ftp", figure)
            MarkSubject.DISTANCE_TIME -> AppText.named("goal_name_mark_under", distance(mark.distance), figure)
            MarkSubject.SEGMENT_TIME -> AppText.named("goal_name_mark_under", subject(mark.subject), figure)
            else -> GoalTexts.newerVersion
        }
    }

    /** Whether [period] has a best yet. */
    fun hasBest(period: GoalPeriodView?): Boolean = period?.attempts.orEmpty().isNotEmpty()

    /** "Best 4:05 · 5 s to go", "Now 248 W · 12 W to go", "Best 3:58" once met, or "No attempt yet". */
    fun progress(record: GoalRecord, period: GoalPeriodView?): AppText {
        if (period == null || !hasBest(period)) return AppText.named("goal_mark_no_attempt")
        val subject = record.mark?.subject
        val best =
            AppText.named(
                if (subject == MarkSubject.FTP) "goal_mark_now" else "goal_mark_best",
                value(subject, period.value.toLong()),
            )
        val left = left(subject, period)
        return if (left == null) best else AppText.dotted(best, AppText.named("goal_to_go", gap(subject, left)))
    }

    /** What's left to the target, or null once reached. */
    private fun left(subject: String?, period: GoalPeriodView): Long? {
        val reached = markReached(subject, period.value.toLong(), period.target.toLong())
        return abs(period.value.toLong() - period.target.toLong()).takeIf { !reached && period.outcome != GoalOutcome.MET }
    }

    /** The Marks card's line: the progress and the date to reach it by, "Best 4:05 · 5 s to go · by Jan 31". */
    fun line(goal: GoalView): AppText {
        val progress = progress(goal.record, goal.current)
        val by = goalDate(goal.record.end)?.let { AppText.named("goal_mark_by", DateText.of(it)) }
        return if (by == null) progress else AppText.dotted(progress, by)
    }

    /**
     * The athlete's current segment time goal on [segment] among their own [goals] (goals/goal-marks), for the segment page; null with
     * none.
     */
    fun segmentGoal(goals: List<GoalView>, segment: String): GoalView? = goals.firstOrNull {
        it.record.kind == GoalKind.MARK &&
            it.record.mark?.subject == MarkSubject.SEGMENT_TIME &&
            it.record.mark?.segment?.uri?.value == segment &&
            it.state == GoalState.ACTIVE
    }

    /** The segment page's line for [goal]: "Your goal: under 4:00 · Best 4:05", or the target alone before an attempt. */
    fun segmentGoalLine(goal: GoalView): AppText {
        val subject = goal.record.mark?.subject
        val target = goal.current?.target ?: goal.record.targets?.lastOrNull()?.value ?: 0
        val line = AppText.named("goal_mark_your_goal", value(subject, target.toLong()))
        val best = goal.current?.takeIf(::hasBest)?.let { AppText.named("goal_mark_best", value(subject, it.value.toLong())) }
        return if (best == null) line else AppText.dotted(line, best)
    }

    /** The segment page's offer when the athlete has no time goal there. */
    val setTimeGoal: AppText = AppText.named("goal_mark_set_time")

    /** The trailing figure on the Marks card and a tile: the best, or a dash with none. */
    fun figure(goal: GoalView): AppText =
        goal.current?.takeIf(::hasBest)?.let { value(goal.record.mark?.subject, it.value.toLong()) } ?: AppText.written("–")

    /** A tile's figure against the target: "248 of 260 W", "4:05 for 4:00". */
    fun tile(goal: GoalView): AppText {
        val subject = goal.record.mark?.subject
        val period = goal.current?.takeIf(::hasBest) ?: return progress(goal.record, goal.current)
        return if (subject == MarkSubject.FTP) {
            AppText.named("goal_progress", AppText.whole(period.value.toLong()), value(subject, period.target.toLong()))
        } else {
            AppText.named("goal_mark_tile_time", value(subject, period.value.toLong()), value(subject, period.target.toLong()))
        }
    }

    /** The attempts chart's headline: "4 attempts · best 4:05"; null with none. */
    fun attemptsHeadline(record: GoalRecord, period: GoalPeriodView?): AppText? {
        val shown = period?.takeIf(::hasBest) ?: return null
        val attempts = shown.attempts.orEmpty()
        val subject = record.mark?.subject
        val best =
            AppText.named(
                if (subject == MarkSubject.FTP) "goal_mark_latest_lower" else "goal_mark_best_lower",
                value(subject, shown.value.toLong()),
            )
        return AppText.dotted(AppText.count("goal_mark_attempts", attempts.size), best)
    }

    /** The form's line under the target: "Your best: 4:12" (for an FTP, the latest entry); null with none. */
    fun yourBest(subject: String?, best: Int?): AppText? = best?.let { AppText.named("goal_mark_your_best", value(subject, it.toLong())) }

    /** Under a distance time's target: "Counts runs saved from now on". */
    val countsFromNow: AppText = AppText.named("goal_mark_counts_from_now")

    /** Whether a mark of [subject] may say when it's met ([markCanSayWhenMet]): a segment time or distance time, never an FTP. */
    fun canSayWhenMet(subject: String?): Boolean = markCanSayWhenMet(subject)
}
