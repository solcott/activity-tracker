package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMeasure
import io.github.solcott.activitytracker.lexicon.app.GoalMet
import io.github.solcott.activitytracker.lexicon.app.MarkSubject
import kotlinx.collections.immutable.persistentSetOf

/**
 * The words of a goal met mark (goals/goal-met-marks), which the feed card, the activity page's story and the goal form all show: how often
 * the goal repeats, its measure and "goal met" ("Weekly distance goal met"), never more.
 */
object GoalMetText {
    /**
     * One mark: "Weekly distance goal met", "Distance goal met" for one span, "Event goal met"; "Goal met" for parts this version doesn't
     * know.
     */
    fun of(mark: GoalMet): AppText =
        when (mark.kind) {
            GoalKind.EVENT -> AppText.named("goal_met_event")
            // A mark reads as its subject alone, never its segment or distance (goals/goal-marks).
            GoalKind.MARK -> AppText.named(mark.subject?.takeIf { it in MARKED_SUBJECTS }?.let { "goal_met_mark_$it" } ?: "goal_met")
            else -> spanOrEvery(mark)
        }

    private fun spanOrEvery(mark: GoalMet): AppText {
        val measure =
            when (mark.kind) {
                GoalKind.SESSIONS -> "sessions"
                GoalKind.VOLUME -> mark.measure?.takeIf { it in GoalMeasure.all }
                else -> null
            }
        val every = if (mark.every == null) "span" else mark.every.takeIf { it in GoalEvery.all }
        return if (measure == null || every == null) AppText.named("goal_met") else AppText.named("goal_met_${every}_$measure")
    }

    /**
     * The mark a goal of [kind], [measure] and [every] (a mark goal's [subject]) would show, for the goal form's Say when it's met line.
     */
    fun of(kind: String, measure: String?, every: String?, subject: String? = null): AppText =
        of(GoalMet(kind = kind, measure = measure, every = every, subject = subject))

    /** The mark subjects a met mark names: an FTP's entries name no activity. */
    private val MARKED_SUBJECTS = persistentSetOf(MarkSubject.SEGMENT_TIME, MarkSubject.DISTANCE_TIME)

    /** A feed card's line: one mark's words, "2 goals met" for more, or none. */
    fun line(marks: List<GoalMet>?): AppText? {
        val met = marks.orEmpty()
        return when (met.size) {
            0 -> null
            1 -> of(met.single())
            else -> AppText.count("goal_met_count", met.size)
        }
    }
}
