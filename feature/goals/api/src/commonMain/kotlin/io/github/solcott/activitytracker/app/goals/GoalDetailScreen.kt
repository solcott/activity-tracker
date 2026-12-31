package io.github.solcott.activitytracker.app.goals

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.chart.LineChart
import io.github.solcott.activitytracker.app.chart.PeriodBarChart
import io.github.solcott.activitytracker.app.chart.PeriodBarKind
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.GoalDayValue
import io.github.solcott.activitytracker.lexicon.app.GoalHistorySummary
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.goalDate
import io.github.solcott.activitytracker.lexicon.app.goalPeriodEnd
import io.github.solcott.activitytracker.lexicon.app.goalPeriodStart
import io.github.solcott.activitytracker.lexicon.app.repeats
import io.github.solcott.activitytracker.lexicon.app.widestVisibility
import io.github.solcott.uistate.ContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.LocalDate

/** One goal's page (goals/goals-page), at [uri]. */
/** One entry of a repeating goal's legend: a [kind] of bar and its name. */
@Immutable data class GoalLegendEntry(val kind: PeriodBarKind, val label: AppText)

@CircuitSerializable(SessionScope::class) data class GoalDetailScreen(val uri: String) : Screen

/** A goal with its history as the page shows it. */
@Immutable
data class GoalHistory(
    val goal: GoalView,
    /** A repeating goal's past periods, oldest first, this one last. */
    val periods: ImmutableList<GoalPeriodView> = persistentListOf(),
    val summary: GoalHistorySummary? = null,
    /** A one-span goal's or event's running total by day. */
    val series: ImmutableList<GoalDayValue> = persistentListOf(),
    /** A change to it is queued and not sent yet. */
    val saveWaiting: Boolean = false,
)

/** What the Pause or skip strip offers. */
enum class GoalPauseChoice {
    KeepCounting,
    Skip,
    Pause,
}

@Immutable
@Suppress("TooManyFunctions") // One per line of the page the two UIs show.
data class GoalDetailState(
    val content: ContentState<GoalHistory?>,
    val isOwn: Boolean,
    val units: UnitSystem,
    val today: LocalDate,
    /** The Pause or skip list is open. */
    val choosingPause: Boolean = false,
    /** The Until date Pause shows; null for until resumed. */
    val pauseUntil: LocalDate? = null,
    /** The Who sees it list is open. */
    val choosingVisibility: Boolean = false,
    /** Asking whether to end the goal. */
    val confirmingEnd: Boolean = false,
    val saving: Boolean = false,
    val error: UiError? = null,
    val eventSink: (GoalDetailEvent) -> Unit = {},
) : CircuitUiState {
    /** The strips and End: only the athlete's own goal. */
    val offersChanges: Boolean
        get() = isOwn

    /** The pause's Until date as its row shows it; null while unset. */
    val pauseUntilShown: AppText?
        get() = pauseUntil?.let { DateText.of(it) }

    fun name(detail: GoalHistory): AppText = GoalTexts.name(detail.goal.record, units)

    fun kicker(detail: GoalHistory): AppText = GoalTexts.kicker(detail.goal.record)

    fun progress(detail: GoalHistory): AppText? = detail.goal.current?.let { GoalTexts.progress(detail.goal.record, it, units) }

    /** This period as the page's one taller panel; null for an event or a mark, which keep their figure card. */
    fun panel(detail: GoalHistory): GoalPanelContent? = GoalPanels.ofPeriod(detail.goal, today, units)

    /** Whether this period's bar is dimmed: the goal is paused or this period skipped. */
    fun isDimmed(detail: GoalHistory): Boolean = detail.goal.isPaused || detail.goal.isSkipped

    /** This period's bar: the share of the target reached, and where even pace stands on it today. */
    fun share(detail: GoalHistory): Double = GoalTexts.share(detail.goal)

    fun paceShare(detail: GoalHistory): Double? = detail.goal.current?.let { GoalTexts.paceShare(it, today) }

    /** Whether the history is bars (a repeating goal) or a cumulative chart. */
    fun showsBars(detail: GoalHistory): Boolean = detail.goal.record.repeats

    /** A mark goal (goals/goal-marks): its attempts instead of a bar or running total, and no Pause or skip. */
    fun isMark(detail: GoalHistory): Boolean = detail.goal.record.kind == GoalKind.MARK

    /** Whether this period draws its bar: never for a mark, whose best isn't a share of its target. */
    fun showsBar(detail: GoalHistory): Boolean = !isMark(detail)

    /** Whether the owner's strips offer Pause or skip: never for a mark. */
    fun offersPauseOrSkip(detail: GoalHistory): Boolean = !isMark(detail)

    /** Whether the owner's strips offer Say when it's met: every goal but an FTP mark, whose entries name no activity. */
    fun offersSayWhenMet(detail: GoalHistory): Boolean = !isMark(detail) || MarkTexts.canSayWhenMet(detail.goal.record.mark?.subject)

    /** A mark's attempts as dots against its target; null for other goals or with none. */
    fun markChart(detail: GoalHistory): LineChart? = if (isMark(detail)) GoalCharts.marks(detail.goal, today) else null

    /** Over a mark's chart: "4 attempts · best 4:05". */
    fun attemptsHeadline(detail: GoalHistory): AppText? = MarkTexts.attemptsHeadline(detail.goal.record, detail.goal.current)

    /** The history's headline, "Met 7 of 9 counted", over [headlineDetail]. */
    fun headline(detail: GoalHistory): AppText? = GoalTexts.historyHeadline(detail.summary)

    /** The muted line under the headline: "2 skipped · 1 paused · 3 in a row". */
    fun headlineDetail(detail: GoalHistory): AppText? = GoalTexts.historyDetail(detail.summary, detail.goal.run)

    /** The figures under the chart as stat blocks: average, best and when it started, those it has. */
    fun figures(detail: GoalHistory): List<LabeledText> = GoalTexts.figures(detail.goal.record, detail.summary, today, units)

    /** Whether a repeating goal has a finished period to draw; until then History says when the first one ends. */
    fun hasFinishedPeriod(detail: GoalHistory): Boolean = detail.periods.any { it.outcome != GoalOutcome.IN_PROGRESS }

    /** A repeating goal with no finished period: "Your first week ends Sun, Dec 13", in place of bars that would be empty. */
    fun firstPeriodLine(detail: GoalHistory): AppText? =
        goalDate(detail.goal.current?.end)
            ?.takeIf { showsBars(detail) && !hasFinishedPeriod(detail) }
            ?.let { GoalTexts.firstPeriodEnds(detail.goal.record.every, it) }

    /**
     * This period's heading, the period itself: "This week · Dec 7–13", "This month · Dec 2026", or a span's dates; "This period" without
     * dates.
     */
    fun periodTitle(detail: GoalHistory): AppText {
        val period = detail.goal.current
        val start = goalDate(period?.start)
        val end = goalDate(period?.end)
        val fallback = AppText.named("goal_this_period")
        if (start == null || end == null) return fallback
        val dates = GoalTexts.dates(start, end)
        val every = detail.goal.record.every
        return if (detail.goal.record.repeats) AppText.dotted(AppText.Named("goal_this_$every", fallback = fallback), dates) else dates
    }

    /** The skipped and paused periods listed under the bars, with what was done in them: "Skipped · Nov 30–Dec 6 · 14 km". */
    fun setAside(detail: GoalHistory): List<AppText> =
        detail.periods
            .filter { it.outcome == GoalOutcome.SKIPPED || it.outcome == GoalOutcome.PAUSED }
            .mapNotNull { period ->
                val start = goalDate(period.start) ?: return@mapNotNull null
                val end = goalDate(period.end) ?: return@mapNotNull null
                val done = period.value.takeIf { it > 0 }?.let { GoalTexts.value(detail.goal.record, it.toLong(), units) }
                AppText.dotted(listOfNotNull(AppText.named("goal_outcome_${period.outcome}"), GoalTexts.dates(start, end), done))
            }

    /** What a screen reader says for the history bars. */
    fun historyChart(detail: GoalHistory): AppText? =
        if (isMark(detail)) {
            attemptsHeadline(detail)
        } else if (showsBars(detail)) {
            detail.periods.takeIf { it.isNotEmpty() }?.let { GoalTexts.recentChart(detail.goal.record, it, units) }
        } else {
            GoalTexts.paceChart(detail.goal, today, units)
        }

    /** A repeating goal's periods as bars. */
    fun bars(detail: GoalHistory): PeriodBarChart? =
        detail.periods.takeIf { hasFinishedPeriod(detail) }?.let { GoalCharts.bars(detail.goal.record, it, units, today) }

    /** A one-span goal's running total against even pace. */
    fun paceChart(detail: GoalHistory): LineChart? = if (isMark(detail)) null else GoalCharts.pace(detail.goal, detail.series, today, units)

    /** This period's line: what's left and the days to go, or that it's skipped or paused. */
    fun periodLine(detail: GoalHistory): AppText? {
        val goal = detail.goal
        return when {
            isMark(detail) -> goalDate(goal.record.end)?.let { AppText.named("goal_mark_by", DateText.of(it)) }
            goal.isPaused || goal.isSkipped -> pauseSummary(detail)
            else -> goal.current?.end?.let(::goalDate)?.let { GoalTexts.weekSentence(listOf(goal), today, it, units) }
        }
    }

    /** The legend under the bars, each name with the kind of bar it names. */
    val legend: List<GoalLegendEntry>
        get() =
            listOf(PeriodBarKind.Met, PeriodBarKind.Missed, PeriodBarKind.Skipped, PeriodBarKind.Paused).map {
                GoalLegendEntry(it, AppText.named("goal_legend_${it.name.lowercase()}"))
            }

    /** Who sees it's summary. */
    fun visibility(detail: GoalHistory): AppText = LabelText.visibility(GoalTexts.audience(detail.goal))

    /** Who sees it's choices, the widest a joined club goal may be stored at ([widestVisibility]) and no wider (goals/club-goals). */
    fun visibilityOptions(detail: GoalHistory): List<ChoiceOption> =
        VisibilityTexts.options(
            approvesFollowers = false,
            cap = detail.goal.record.widestVisibility,
            cappedReason = AppText.named("goal_club_visibility_capped"),
        )

    /** Whether Say when it's met is on (goals/goal-met-marks), a change not yet sent laid over the goal as read. */
    fun sayWhenMet(detail: GoalHistory): Boolean = detail.goal.record.sayWhenMet == true

    /** The switch's line: where the mark shows, without numbers, and that changing it reaches past periods too. */
    val sayWhenMetLine: AppText
        get() = AppText.named("goal_say_when_met_page_line")

    /** The Pause or skip strip's summary: "Counting", "Skipped this week", "Paused until Jan 4". */
    fun pauseSummary(detail: GoalHistory): AppText =
        when {
            detail.goal.state == GoalState.PAUSED -> GoalTexts.paused(detail.goal.pausedUntil)
            detail.goal.isSkipped -> GoalTexts.skipped(detail.goal.record.every)
            else -> AppText.named("goal_counting")
        }

    /** The Pause or skip list: Keep counting, Skip (repeating goals only, naming the period), Pause; keys are [GoalPauseChoice] names. */
    fun pauseOptions(detail: GoalHistory): List<ChoiceOption> {
        val every = detail.goal.record.every
        val skip =
            every
                ?.takeIf { detail.goal.record.repeats }
                ?.let {
                    val start = goalPeriodStart(it, today)
                    ChoiceOption(
                        GoalPauseChoice.Skip.name,
                        GoalTexts.skipChoice(it),
                        GoalTexts.skipHelp(it, start, goalPeriodEnd(it, start)),
                    )
                }
        return listOfNotNull(
            ChoiceOption(GoalPauseChoice.KeepCounting.name, AppText.named("goal_keep_counting")),
            skip,
            ChoiceOption(GoalPauseChoice.Pause.name, AppText.named("goal_pause"), AppText.named("goal_pause_help")),
        )
    }

    /** Which choice shows as chosen. */
    fun pauseChoice(detail: GoalHistory): GoalPauseChoice =
        when {
            detail.goal.state == GoalState.PAUSED -> GoalPauseChoice.Pause
            detail.goal.isSkipped -> GoalPauseChoice.Skip
            else -> GoalPauseChoice.KeepCounting
        }

    /** [pauseChoice] as the key of its option in [pauseOptions]. */
    fun pauseKey(detail: GoalHistory): String = pauseChoice(detail).name

    /** The choice picked in [pauseOptions] by its [key]. */
    fun pauseChoiceOf(key: String): GoalPauseChoice = GoalPauseChoice.valueOf(key)
}

sealed interface GoalDetailEvent {
    data object Back : GoalDetailEvent

    data object Retry : GoalDetailEvent

    data object Refresh : GoalDetailEvent

    data object ChoosePause : GoalDetailEvent

    /** Keeps counting (resumes, or undoes this period's skip), skips this period, or pauses until [GoalDetailState.pauseUntil]. */
    data class PauseChosen(val choice: GoalPauseChoice) : GoalDetailEvent

    data class PauseUntilChanged(val until: LocalDate?) : GoalDetailEvent

    data object ChooseVisibility : GoalDetailEvent

    data class VisibilityChosen(val visibility: String) : GoalDetailEvent

    /** Say when it's met switched [on] or off; saved at once. */
    data class SayWhenMetChanged(val on: Boolean) : GoalDetailEvent

    /** Change the goal: opens its form. */
    data object Edit : GoalDetailEvent

    data object End : GoalDetailEvent

    data object ConfirmEnd : GoalDetailEvent

    data object Dismiss : GoalDetailEvent

    data object DismissError : GoalDetailEvent
}
