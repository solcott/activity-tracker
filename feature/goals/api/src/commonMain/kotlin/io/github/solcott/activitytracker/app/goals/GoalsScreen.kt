package io.github.solcott.activitytracker.app.goals

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.calendar.WeekDay
import io.github.solcott.activitytracker.app.calendar.WeekStrip
import io.github.solcott.activitytracker.app.chart.LineChart
import io.github.solcott.activitytracker.app.chart.PeriodBarChart
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.GoalMetText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.GoalDayValue
import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMetBy
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.goalDate
import io.github.solcott.activitytracker.lexicon.app.goalPeriodEnd
import io.github.solcott.activitytracker.lexicon.app.goalPeriodStart
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.lexicon.app.repeats
import io.github.solcott.uistate.ContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number

/** An athlete's Goals page (goals/goals-page); [actor] is a DID or handle. Only the athlete's own page offers New goal and its menus. */
@CircuitSerializable(SessionScope::class) data class GoalsScreen(val actor: String) : Screen

/** The cards a longer goal is listed under, in the page's order. */
enum class GoalCardKind {
    /** Volume, and sessions over a month or longer. */
    Volume,
    Events,
    /** Mark goals: a segment time, an FTP, a distance time (goals/goal-marks). */
    Marks,
}

/** One card of longer goals. */
@Immutable data class GoalCard(val kind: GoalCardKind, val goals: ImmutableList<GoalView>)

/** The This week card: the week from [start] to [end], its weekly [goals], and the last periods of the first one, oldest first. */
@Immutable
data class GoalWeek(
    val start: LocalDate,
    val end: LocalDate,
    val goals: ImmutableList<GoalView>,
    /** The first counting goal's last 8 weeks, this one last; empty until they load. */
    val recent: ImmutableList<GoalPeriodView> = persistentListOf(),
    /** The days of the week with an activity that counted toward any of [goals]. */
    val countedDays: ImmutableList<LocalDate> = persistentListOf(),
)

/** A one-span goal's running total by day, which its card charts. */
@Immutable data class GoalSeries(val uri: String, val days: ImmutableList<GoalDayValue>)

/** The page's goals, sorted into This week, a card per kind and the Paused strip. */
@Immutable
data class GoalsPage(
    val week: GoalWeek?,
    val cards: ImmutableList<GoalCard>,
    /** Goals paused with no end date, folded at the foot. */
    val paused: ImmutableList<GoalView>,
    /** The cards' one-span goals' running totals, as they load. */
    val series: ImmutableList<GoalSeries> = persistentListOf(),
) {
    /** The goals whose cards chart a running total: one-span, not events. */
    val chartedGoals: List<GoalView>
        get() = cards.flatMap { it.goals }.filter { it.cardKind == GoalCardKind.Volume && !it.record.repeats && !it.isPaused }

    /** No goals at all: the page shows Set your first goal. */
    val isEmpty: Boolean
        get() = week == null && cards.isEmpty() && paused.isEmpty()

    /** Every goal the page lists. */
    val allGoals: List<GoalView>
        get() = week?.goals.orEmpty() + cards.flatMap { it.goals } + paused

    /** The goal This week's chart is of. */
    val weekChartGoal: GoalView?
        get() = week?.goals?.firstOrNull { it.counts }

    companion object {
        /** Sorts [goals] for the page on [today] (goals/goals-page). Goals of kinds this version doesn't know are left out. */
        fun of(goals: List<GoalView>, today: LocalDate): GoalsPage {
            val listed = goals.filter { it.record.known && it.state != GoalState.ENDED }
            val (pausedOpen, shown) = listed.partition { it.state == GoalState.PAUSED && it.pausedUntil == null }
            val weekly = shown.filter { it.record.repeats && it.record.every == GoalEvery.WEEK && it.state != GoalState.UPCOMING }
            val longer = shown - weekly.toSet()
            val week =
                weekly
                    .takeIf { it.isNotEmpty() }
                    ?.let {
                        val start = goalPeriodStart(GoalEvery.WEEK, today)
                        GoalWeek(
                            start = start,
                            end = goalPeriodEnd(GoalEvery.WEEK, start),
                            goals = it.toImmutableList(),
                            countedDays =
                                it.flatMap { goal -> goal.current?.countedDays.orEmpty() }
                                    .mapNotNull(::goalDate)
                                    .distinct()
                                    .sorted()
                                    .toImmutableList(),
                        )
                    }
            val cards =
                GoalCardKind.entries.mapNotNull { kind ->
                    longer.filter { it.cardKind == kind }.takeIf { it.isNotEmpty() }?.let { GoalCard(kind, it.toImmutableList()) }
                }
            return GoalsPage(week, cards.toImmutableList(), pausedOpen.toImmutableList())
        }
    }
}

/** The card a longer goal is listed under. */
val GoalView.cardKind: GoalCardKind
    get() =
        when (record.kind) {
            GoalKind.EVENT -> GoalCardKind.Events
            GoalKind.MARK -> GoalCardKind.Marks
            else -> GoalCardKind.Volume
        }

/** Whether this period counts toward This week's sentence: not skipped or paused. */
val GoalView.counts: Boolean
    get() = current?.outcome.let { it != GoalOutcome.SKIPPED && it != GoalOutcome.PAUSED } && state != GoalState.PAUSED

/** This period was skipped. */
val GoalView.isSkipped: Boolean
    get() = current?.outcome == GoalOutcome.SKIPPED

/** Paused, with or without an end date. */
val GoalView.isPaused: Boolean
    get() = state == GoalState.PAUSED || current?.outcome == GoalOutcome.PAUSED

@Immutable
@Suppress("TooManyFunctions") // The page's text and chart choices, which both UIs ask.
data class GoalsState(
    val content: ContentState<GoalsPage?>,
    /** The page is the signed-in athlete's own: New goal, Skip, Pause several. */
    val isOwn: Boolean,
    val units: UnitSystem,
    val today: LocalDate,
    /** A skip or undo that failed. */
    val error: UiError? = null,
    val eventSink: (GoalsEvent) -> Unit = {},
) : CircuitUiState {
    val title: AppText
        get() = GoalTexts.title

    /** Whether New goal is in the bar. */
    val offersNew: Boolean
        get() = isOwn

    /** Whether the menu offers Pause goals: own, with something to pause. */
    fun offersPauseSeveral(page: GoalsPage): Boolean = isOwn && (page.week != null || page.cards.isNotEmpty())

    /** Whether a goal's row offers Skip or its Undo: own weekly goals. */
    fun offersSkip(goal: GoalView): Boolean = isOwn && goal.record.repeats

    /** This week's sentence, so the card always opens on one: what's left, or why nothing counts ("Paused until Dec 24"). */
    fun weekSentence(week: GoalWeek): AppText =
        GoalTexts.weekSentence(week.goals.filter { it.counts }, today, week.end, units) ?: GoalTexts.weekSetAside(week.goals)

    /** Whether [goal]'s card draws a running total, so its row keeps the chart's height while it loads. */
    fun chartsTotal(page: GoalsPage, goal: GoalView): Boolean = goal in page.chartedGoals

    fun weekKicker(week: GoalWeek): AppText = GoalTexts.weekKicker(week.start, week.end)

    /** A weekly row's figure, "22 of 40 km". */
    fun progress(goal: GoalView): AppText? = goal.current?.let { GoalTexts.progress(goal.record, it, units) }

    fun name(goal: GoalView): AppText = GoalTexts.name(goal.record, units)

    /** A longer goal's line: "248 km · 3 days ahead", an event's weeks to go, "Starts Jan 4", or "Paused until Jan 4". */
    fun line(goal: GoalView): AppText? =
        when {
            goal.state == GoalState.PAUSED -> GoalTexts.paused(goal.pausedUntil)
            goal.state == GoalState.UPCOMING -> GoalTexts.starts(goal.record)
            goal.cardKind == GoalCardKind.Events -> GoalTexts.eventLine(goal.record, today, units)
            goal.cardKind == GoalCardKind.Marks -> MarkTexts.line(goal)
            else -> GoalTexts.spanLine(goal, today, units)
        }

    /**
     * Whether This week shows its week strip: only on the athlete's own page, since the AppView serves the days that counted to them alone,
     * and an unmarked strip would tell anyone else nothing was done.
     */
    val showsWeekStrip: Boolean
        get() = isOwn

    /** The days of This week, those that counted ringed. */
    fun weekDays(week: GoalWeek): ImmutableList<WeekDay> =
        WeekStrip.days(today, week.countedDays.associateWith { AppText.named("goal_day_counted") })

    /** What a screen reader reads for the week strip: "Counted on 3 days". */
    fun weekStripSpoken(week: GoalWeek): AppText = AppText.count("goal_days_counted", week.countedDays.size)

    /** A weekly row's bar: its value as a share of the target, and even pace's. */
    fun share(goal: GoalView): Double =
        goal.current?.let { if (it.target > 0) (it.value.toDouble() / it.target).coerceIn(0.0, 1.0) else 0.0 } ?: 0.0

    fun paceShare(goal: GoalView): Double? = goal.current?.let { GoalTexts.paceShare(it, today) }

    /** A mark's trailing figure on its card: its best, or a dash with none (goals/goal-marks). */
    fun markFigure(goal: GoalView): AppText = MarkTexts.figure(goal)

    /** Whether this period is met: the row shows a check. */
    fun isMet(goal: GoalView): Boolean = goal.current?.outcome == GoalOutcome.MET

    /** The activity showing a met goal's mark, to its athlete alone (goals/goal-met-marks); null otherwise. */
    fun markedBy(goal: GoalView): GoalMetBy? = goal.current?.metBy?.takeIf { isOwn && isMet(goal) && goal.record.sayWhenMet == true }

    /** "Saturday's run said so". */
    fun saidSo(goal: GoalView): AppText? =
        markedBy(goal)?.let { by ->
            val day = goalDate(by.startedOn) ?: return@let null
            AppText.named("goal_said_so", AppText.named("weekday_long_${day.dayOfWeek.isoDayNumber}"), markSport(by))
        }

    /**
     * Where the mark shows and to whom: ""Weekly distance goal met" shows on Frosty river loop to whoever can see that run. The goal and
     * its numbers stay Only me."
     */
    fun markLine(goal: GoalView): AppText? =
        markedBy(goal)?.let { by ->
            AppText.named(
                "goal_mark_shows",
                GoalMetText.of(goal.record.kind, goal.record.measure, goal.record.every, goal.record.mark?.subject),
                by.title?.let { AppText.written(it) } ?: AppText.named("goal_mark_untitled"),
                markSport(by),
                LabelText.visibility(goal.visibility ?: Visibility.SELF),
            )
        }

    private fun markSport(by: GoalMetBy): AppText =
        AppText.named("goal_mark_sport_${by.sport?.takeIf { it in ClubStatSport.all } ?: ClubStatSport.OTHER}")

    /** Whether [goal]'s current period is skipped: its row dims and offers Undo. Swift reads it here, not as the extension. */
    fun isSkipped(goal: GoalView): Boolean = goal.isSkipped

    /** Whether [goal] is paused: its card row dims. */
    fun isPaused(goal: GoalView): Boolean = goal.isPaused

    /** Whether a weekly row is dimmed: skipped or paused, so it leaves the sentence. */
    fun isSetAside(goal: GoalView): Boolean = goal.isSkipped || goal.isPaused

    /**
     * A dimmed weekly row's badge: "Paused until Dec 24" once paused, which outranks a skip of the same week, else "Skipped this week";
     * null while it counts.
     */
    fun setAsideBadge(goal: GoalView): AppText? =
        when {
            goal.state == GoalState.PAUSED -> GoalTexts.paused(goal.pausedUntil)
            goal.isSkipped -> GoalTexts.skipped(goal.record.every)
            else -> null
        }

    /** Whether a weekly row offers Undo: its week is skipped and not paused over, since Undo takes back only the skip. */
    fun offersUndoSkip(goal: GoalView): Boolean = offersSkip(goal) && goal.isSkipped && goal.state != GoalState.PAUSED

    /** What a screen reader reads for a weekly row or a tile. */
    fun spoken(goal: GoalView): AppText = GoalTexts.barDescription(goal, units)

    /** The last 8 weeks tile's bars. */
    fun recentBars(page: GoalsPage): PeriodBarChart? {
        val goal = page.weekChartGoal ?: return null
        return GoalCharts.bars(goal.record, page.week?.recent.orEmpty(), units, today)
    }

    /** A one-span goal's chart once its running total loads. */
    fun paceChart(page: GoalsPage, goal: GoalView): LineChart? =
        page.series.firstOrNull { it.uri == goal.uri.value }?.let { GoalCharts.pace(goal, it.days, today, units) }

    /** An event's date block: "MAY" over "3". */
    fun eventMonth(goal: GoalView): AppText? = goalDate(goal.record.event?.date)?.let { AppText.named("month_short_${it.month.number}") }

    fun eventDay(goal: GoalView): AppText? = goalDate(goal.record.event?.date)?.let { AppText.whole(it.day.toLong()) }

    fun cardTitle(card: GoalCard): AppText = GoalTexts.cardTitle(card.kind)

    /** The Paused strip's summary: the goals' names. */
    fun pausedLine(page: GoalsPage): AppText? = AppText.joined(page.paused.map { name(it) })

    /** The empty page's kinds as their example goals. */
    fun kindExample(kind: String): AppText = GoalTexts.kindExample(kind, units)

    /**
     * The empty page: the athlete's own says to set a first goal and lists the kinds; anyone else's says there is nothing to show, since
     * the goals they aren't served may still exist.
     */
    val emptyTitle: AppText
        get() = if (isOwn) GoalTexts.emptyTitle else GoalTexts.othersEmptyTitle

    val emptyLine: AppText
        get() = if (isOwn) GoalTexts.emptyLine else GoalTexts.othersEmptyLine

    /** Whether the empty page lists the kinds of goal to set. */
    val offersKinds: Boolean
        get() = isOwn

    fun kindName(kind: String): AppText = GoalTexts.kindName(kind)

    /** What a screen reader reads for the last 8 weeks tile. */
    @Suppress("ReturnCount") // Each missing part returns as soon as it shows.
    fun recentChart(page: GoalsPage): AppText? {
        val goal = page.weekChartGoal ?: return null
        val recent = page.week?.recent ?: return null
        return recent.takeIf { it.isNotEmpty() }?.let { GoalTexts.recentChart(goal.record, it, units) }
    }
}

sealed interface GoalsEvent {
    data object Back : GoalsEvent

    data object Retry : GoalsEvent

    data object Refresh : GoalsEvent

    data class Open(val uri: String) : GoalsEvent

    /** Opens the activity showing a met goal's mark. */
    data class OpenActivity(val uri: String) : GoalsEvent

    /** New goal, at [kind] when chosen from the empty page. */
    data class New(val kind: String? = null) : GoalsEvent

    /** Skip this period of the goal at [uri], or undo the skip. */
    data class Skip(val uri: String, val undo: Boolean = false) : GoalsEvent

    /** Opens the Pause goals sheet. */
    data object PauseSeveral : GoalsEvent

    data object DismissError : GoalsEvent
}

/** The kinds the empty page and the form offer, in order. */
val goalKinds: ImmutableList<String> = persistentListOf(GoalKind.VOLUME, GoalKind.SESSIONS, GoalKind.EVENT, GoalKind.MARK)
