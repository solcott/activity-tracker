package io.github.solcott.activitytracker.app.goals

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.DiscardsChanges
import io.github.solcott.activitytracker.app.SavesChanges
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.ErrorTexts
import io.github.solcott.activitytracker.app.text.GoalMetText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMeasure
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.hasLoaded
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate

/** The new goal form (goals/goals-page), opened at [kind] from the empty page; with [uri], Change the goal for that goal. */
@CircuitSerializable(SessionScope::class) data class NewGoalScreen(val uri: String? = null, val kind: String? = null) : Screen

/** How long a volume or sessions goal runs: repeating every week, month or year, or once between two dates. */
enum class GoalSpan {
    Repeating,
    Once,
}

@Immutable
data class NewGoalState(
    /** The goal being changed, as first read; loaded at once for a new one. */
    val content: ContentState<Unit>,
    val isNew: Boolean,
    /** A `GoalKind` value. */
    val kind: String,
    /** `Sport` values it counts; empty for every sport. */
    val sports: ImmutableList<String>,
    /** A `GoalMeasure` value, for a volume goal. */
    val measure: String,
    val span: GoalSpan,
    /** A `GoalEvery` value, for a repeating goal. */
    val every: String,
    /** A one-span goal's or an event's dates. */
    val start: LocalDate?,
    val end: LocalDate?,
    val eventDate: LocalDate?,
    /** Kilometers or miles per [units], hours, meters or feet, or a number of sessions: whole numbers. */
    val target: TextFieldState,
    /** An event's distance, in kilometers or miles, to one decimal; empty for none. */
    val eventDistance: TextFieldState,
    /** An event's target time as h:mm:ss; empty for none. */
    val eventTime: TextFieldState,
    /** The goal's own name; empty to use the one built from its fields. */
    val name: TextFieldState,
    /** A `Visibility` value; a new goal starts at Only me. */
    val visibility: String,
    val units: UnitSystem,
    /** Say when it's met (goals/goal-met-marks), off on a new goal. */
    val sayWhenMet: Boolean = false,
    /** The goal as the form stands, or null while a field it needs is missing; the presenter reads the fields as typed. */
    val draft: GoalRecord?,
    /** What the goal would have counted in each of the athlete's last 8 periods, oldest first; empty until it loads or for an event. */
    val history: ImmutableList<Int> = persistentListOf(),
    /** The athlete tried to add it with a field missing. */
    val incomplete: Boolean = false,
    override val saving: Boolean = false,
    override val confirmDiscard: Boolean = false,
    /** Whether anything was entered or changed, which Cancel asks about. */
    val edited: Boolean = false,
    val error: UiError? = null,
    val eventSink: (NewGoalEvent) -> Unit = {},
) : CircuitUiState, SavesChanges, DiscardsChanges {
    override fun back() = eventSink(NewGoalEvent.Back)

    override fun discard() = eventSink(NewGoalEvent.Discard)

    override fun keepEditing() = eventSink(NewGoalEvent.KeepEditing)

    /** "New goal" or "Change goal". */
    /** The start, end and event dates as their rows show them; null while unset. */
    val startShown: AppText?
        get() = start?.let { DateText.of(it) }

    val endShown: AppText?
        get() = end?.let { DateText.of(it) }

    val eventDateShown: AppText?
        get() = eventDate?.let { DateText.of(it) }

    val title: AppText
        get() = AppText.named(if (isNew) "goal_new_title" else "goal_change_title")

    /** The save bar names the goal ("Run 40 km a week"), or asks for its fields. */
    override val changesTitle: AppText
        get() = draft?.let { GoalTexts.name(it, units) } ?: AppText.named("goal_form_incomplete")

    /**
     * And its audience, "Only me", or why the last save failed: the form's own error row sits at its top, out of view of the bar the
     * athlete just tapped.
     */
    override val changesLine: AppText
        get() = error?.let(ErrorTexts::of) ?: LabelText.visibility(visibility)

    override val canSave: Boolean
        get() = content.hasLoaded && !saving && (isNew || edited)

    /** "Add goal", or "Save" when changing one. */
    val saveLabel: AppText
        get() = if (isNew) AppText.named("goal_add") else LabelText.save(saving)

    val kinds: ImmutableList<String>
        get() = goalKinds

    fun kindName(kind: String): AppText = GoalTexts.kindName(kind)

    /** The kind can be changed only on a new goal. */
    val canChangeKind: Boolean
        get() = isNew && !saving

    val showsMeasure: Boolean
        get() = kind == GoalKind.VOLUME

    val showsSpan: Boolean
        get() = kind != GoalKind.EVENT

    val showsEvent: Boolean
        get() = kind == GoalKind.EVENT

    val measures: ImmutableList<String>
        get() = persistentListOf(GoalMeasure.DISTANCE, GoalMeasure.MOVING_TIME, GoalMeasure.ELEVATION_GAIN)

    fun measureName(measure: String): AppText = AppText.named("goal_measure_$measure")

    val everyOptions: ImmutableList<String>
        get() = GoalTexts.everyOptions

    fun everyName(every: String): AppText = AppText.named("goal_every_option_$every")

    /** The target field's label: "Kilometers", "Hours", "Meters", "Sessions". */
    val targetLabel: AppText
        get() = GoalFormTexts.targetLabel(kind, measure, units)

    /** The sports offered as chips: the common ones, then any others the goal already counts. */
    val sportOptions: ImmutableList<String>
        get() = (commonSports + sports.filter { it !in commonSports }).toImmutableList()

    fun isSportChosen(sport: String): Boolean = sport in sports

    fun sportName(sport: String): AppText = LabelText.sport(sport)

    /** Under the sports: "Every sport" while none is chosen. */
    val sportsLabel: AppText
        get() = GoalTexts.sportsWord(sports)

    /** The line comparing the target with the athlete's last periods; null for an event or before both are known. */
    val historyLine: AppText?
        get() = GoalFormTexts.historyLine(draft, history, units)

    val visibilityOptions: ImmutableList<String>
        get() = Visibility.all.toImmutableList()

    /**
     * The Say when it's met switch's line, following the goal as it stands: "The activity that meets it says "Weekly distance goal met",
     * never the numbers."
     */
    val sayWhenMetLine: AppText
        get() =
            AppText.named(
                "goal_say_when_met_form_line",
                GoalMetText.of(kind, measure.takeIf { kind == GoalKind.VOLUME }, every.takeIf { span == GoalSpan.Repeating }),
            )
}

private val commonSports = listOf(Sport.RUN, Sport.RIDE, Sport.SWIM, Sport.WALK, Sport.HIKE)

sealed interface NewGoalEvent {
    data object Back : NewGoalEvent

    data object Discard : NewGoalEvent

    data object KeepEditing : NewGoalEvent

    data object Retry : NewGoalEvent

    data class KindChosen(val kind: String) : NewGoalEvent

    /** Adds the `Sport` to the goal's sports, or takes it out. */
    data class SportToggled(val sport: String) : NewGoalEvent

    data class MeasureChosen(val measure: String) : NewGoalEvent

    data class SpanChosen(val span: GoalSpan) : NewGoalEvent

    data class EveryChosen(val every: String) : NewGoalEvent

    data class StartChanged(val date: LocalDate?) : NewGoalEvent

    data class EndChanged(val date: LocalDate?) : NewGoalEvent

    data class EventDateChanged(val date: LocalDate?) : NewGoalEvent

    data class VisibilityChosen(val visibility: String) : NewGoalEvent

    /** Say when it's met switched [on] or off. */
    data class SayWhenMetChanged(val on: Boolean) : NewGoalEvent

    data object Save : NewGoalEvent

    data object DismissError : NewGoalEvent
}
