package io.github.solcott.activitytracker.app.goals

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.goals.GoalRepository
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.app.repeats
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

/**
 * Pause several of the athlete's goals at once (goals/goal-pauses): every repeating goal is ticked at first, one-span goals aren't, and
 * events are listed unavailable; Pause queues one pause per goal from today, until the chosen date or until resumed, with the note kept in
 * Only me, and leaves.
 */
@CircuitInject(GoalPausesScreen::class, SessionScope::class)
@Composable
fun GoalPausesPresenter(navigator: Navigator, goals: GoalRepository, unitsRepository: UnitsRepository): GoalPausesState {
    val reload = rememberReload()
    val units by unitsRepository.units.collectAsState()
    val today = goals.today()
    val content =
        produceRetainedContentState<GoalPauseList?>(null, reload.key) {
            goals.goalsOutcome(goals.did.value).map { outcome ->
                outcome.mapData { list -> GoalPauseList(list.filter { it.listedForPause }.toImmutableList()) }
            }
        }
    // Null until the athlete ticks or unticks one: until then every repeating goal is chosen.
    var chosen by rememberRetained { mutableStateOf<Set<String>?>(null) }
    var until by rememberRetained { mutableStateOf<LocalDate?>(null) }
    val note = rememberTextFieldState()
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    val flights = rememberSingleFlight()
    val listed = content.data?.goals.orEmpty()
    val shownChosen = chosen ?: listed.filter { it.pausable && it.record.repeats }.map { it.uri.value }.toSet()

    return GoalPausesState(
        content = content,
        chosen = listed.map { it.uri.value }.filter { it in shownChosen }.toImmutableList(),
        until = until,
        note = note,
        units = units,
        today = today,
        saving = flights.isRunning(GoalPausesEvent.Pause),
        error = error,
    ) { event ->
        when (event) {
            GoalPausesEvent.Back -> navigator.pop()
            GoalPausesEvent.Retry -> reload.retry()
            is GoalPausesEvent.Toggle -> {
                // An event never pauses, whatever a stale tap sends.
                if (listed.none { it.uri.value == event.uri && it.pausable }) return@GoalPausesState
                chosen = if (event.uri in shownChosen) shownChosen - event.uri else shownChosen + event.uri
            }
            is GoalPausesEvent.UntilChanged -> until = event.until
            GoalPausesEvent.Pause -> {
                val picked = listed.filter { it.uri.value in shownChosen }
                if (picked.isEmpty()) return@GoalPausesState
                error = null
                flights.launchAction(GoalPausesEvent.Pause, UiError.Kind.SaveGoal, { error = it }) {
                    goals.pause(picked, until = until, note = note.text.toString())
                    navigator.pop()
                }
            }
            GoalPausesEvent.DismissError -> error = null
        }
    }
}
