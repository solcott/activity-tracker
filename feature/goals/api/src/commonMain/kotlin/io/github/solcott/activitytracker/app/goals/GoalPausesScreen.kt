package io.github.solcott.activitytracker.app.goals

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.goalDate
import io.github.solcott.activitytracker.lexicon.app.neverPauses
import io.github.solcott.activitytracker.lexicon.app.repeats
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.hasLoaded
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.LocalDate

/** Pause several of the athlete's own goals at once, from the Goals page's menu (goals/goal-pauses). */
@CircuitSerializable(SessionScope::class) data object GoalPausesScreen : Screen

/** The athlete's own goals in progress or upcoming; events among them are listed unavailable, since they never pause. */
@Immutable data class GoalPauseList(val goals: ImmutableList<GoalView>)

/** Whether a goal is listed on Pause goals: in progress or upcoming. */
val GoalView.listedForPause: Boolean
    get() = state == GoalState.ACTIVE || state == GoalState.UPCOMING

/** Whether a goal can be paused from the sheet: listed, and not an event or a mark ([neverPauses]). */
val GoalView.pausable: Boolean
    get() = listedForPause && !record.neverPauses

@Immutable
data class GoalPausesState(
    val content: ContentState<GoalPauseList?>,
    /** The URIs of the goals ticked; all of them at first. */
    val chosen: ImmutableList<String> = persistentListOf(),
    /** When they count again; null until resumed. */
    val until: LocalDate? = null,
    /** A note for the athlete alone ("Knee"), kept in Only me. */
    val note: TextFieldState,
    val units: UnitSystem,
    val today: LocalDate,
    val saving: Boolean = false,
    val error: UiError? = null,
    val eventSink: (GoalPausesEvent) -> Unit = {},
) : CircuitUiState {
    val title: AppText
        get() = AppText.named("goal_pauses_title")

    /** The goals listed, typed for Swift (the content's data is erased). */
    val goals: List<GoalView>
        get() = (content.data?.goals ?: persistentListOf()).toList()

    fun isChosen(goal: GoalView): Boolean = goal.uri.value in chosen

    fun name(goal: GoalView): AppText = GoalTexts.name(goal.record, units)

    /** Whether a goal's switch can be turned: an event's can't. */
    fun isAvailable(goal: GoalView): Boolean = goal.pausable

    /**
     * The line under a goal: an event's "Can't pause · change its date instead", a one-span goal's "Pausing doesn't move Dec 31", none for
     * a repeating goal.
     */
    fun help(goal: GoalView): AppText? =
        when {
            !goal.pausable -> AppText.named("goal_pause_event")
            !goal.record.repeats -> goalDate(goal.record.end)?.let { AppText.named("goal_pause_span_end", GoalTexts.shortDate(it, today)) }
            else -> null
        }

    /** Under the list: what a paused period counts as. */
    val explanation: AppText
        get() = AppText.named("goal_pause_counts")

    /** "Pause 2 goals". */
    val pauseLabel: AppText
        get() = AppText.count("goal_pause_count", chosen.size)

    val canPause: Boolean
        get() = content.hasLoaded && chosen.isNotEmpty() && !saving && (until == null || until > today)

    /** Under Until: "Until you resume them", or the date they count again. */
    /** The Until date as shown in its row; null while unset. */
    val untilShown: AppText?
        get() = until?.let { DateText.of(it) }

    /** The save bar's action. */
    val saveLabel: AppText
        get() = AppText.named("goal_pauses_save")

    val untilSummary: AppText
        get() = until?.let { AppText.named("goal_pause_until", DateText.of(it)) } ?: AppText.named("goal_pause_until_resumed")
}

sealed interface GoalPausesEvent {
    data object Back : GoalPausesEvent

    data object Retry : GoalPausesEvent

    data class Toggle(val uri: String) : GoalPausesEvent

    data class UntilChanged(val until: LocalDate?) : GoalPausesEvent

    data object Pause : GoalPausesEvent

    data object DismissError : GoalPausesEvent
}
