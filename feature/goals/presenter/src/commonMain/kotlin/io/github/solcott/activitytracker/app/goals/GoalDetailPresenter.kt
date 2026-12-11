package io.github.solcott.activitytracker.app.goals

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.GoalState as GoalStates
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

/** How many past periods a goal's page shows. */
internal const val HISTORY_PERIODS = 12

/**
 * One goal's page (goals/goals-page), read again on Retry or Refresh and after every change to the athlete's goals this session. Its owner
 * changes who sees it, pauses, skips or resumes it, and ends it; each change is queued and laid over the page at once.
 */
@CircuitInject(GoalDetailScreen::class, SessionScope::class)
@Composable
@Suppress("CyclomaticComplexMethod") // One branch per event.
fun GoalDetailPresenter(
    screen: GoalDetailScreen,
    navigator: Navigator,
    goals: GoalRepository,
    unitsRepository: UnitsRepository,
): GoalDetailState {
    val uri = AtUri(screen.uri)
    val isOwn = uri.authority == goals.did.value
    val reload = rememberReload()
    val changes by goals.changes.collectAsState()
    val units by unitsRepository.units.collectAsState()
    val today = goals.today()
    val saveWaiting by remember(uri) { uri.rkey?.takeIf { isOwn }?.let(goals::saveWaiting) ?: flowOf(false) }.collectAsState(false)
    val loaded =
        produceRetainedContentState<GoalHistory?>(null, reload.key to changes) {
            goals.goalOutcome(uri, HISTORY_PERIODS).map { outcome ->
                outcome.mapData {
                    GoalHistory(
                        goal = it.goal,
                        periods = it.periods.reversed().toImmutableList(),
                        summary = it.summary,
                        series = it.series.orEmpty().toImmutableList(),
                    )
                }
            }
        }
    val content = loaded.copy(data = loaded.data?.copy(saveWaiting = saveWaiting))
    var choosingPause by rememberRetained { mutableStateOf(false) }
    var pauseUntil by rememberRetained { mutableStateOf<LocalDate?>(null) }
    var choosingVisibility by rememberRetained { mutableStateOf(false) }
    var confirmingEnd by rememberRetained { mutableStateOf(false) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    val flights = rememberSingleFlight()

    fun save(key: Any, after: () -> Unit = {}, change: suspend (GoalView) -> Unit) {
        val goal = content.data?.goal ?: return
        error = null
        flights.launchAction(key, UiError.Kind.SaveGoal, { error = it }) {
            change(goal)
            after()
        }
    }

    return GoalDetailState(
        content = content,
        isOwn = isOwn,
        units = units,
        today = today,
        choosingPause = choosingPause,
        pauseUntil = pauseUntil,
        choosingVisibility = choosingVisibility,
        confirmingEnd = confirmingEnd,
        saving = flights.isRunning(PAUSE) || flights.isRunning(VISIBILITY) || flights.isRunning(END) || flights.isRunning(SAY_WHEN_MET),
        error = error,
    ) { event ->
        when (event) {
            GoalDetailEvent.Back -> navigator.pop()
            GoalDetailEvent.Retry,
            GoalDetailEvent.Refresh -> reload.retry()
            GoalDetailEvent.ChoosePause -> choosingPause = true
            is GoalDetailEvent.PauseUntilChanged -> pauseUntil = event.until
            is GoalDetailEvent.PauseChosen ->
                save(PAUSE, after = { choosingPause = false }) { goal ->
                    when (event.choice) {
                        GoalPauseChoice.KeepCounting ->
                            when {
                                goal.state == GoalStates.PAUSED -> goals.resume(goal)
                                goal.isSkipped -> goals.skip(goal, undo = true)
                            }
                        GoalPauseChoice.Skip -> if (!goal.isSkipped) goals.skip(goal)
                        GoalPauseChoice.Pause -> goals.pause(listOf(goal), until = pauseUntil)
                    }
                }
            GoalDetailEvent.ChooseVisibility -> choosingVisibility = true
            is GoalDetailEvent.VisibilityChosen ->
                save(VISIBILITY, after = { choosingVisibility = false }) { goal -> goals.setVisibility(goal, event.visibility) }
            is GoalDetailEvent.SayWhenMetChanged -> if (isOwn) save(SAY_WHEN_MET) { goal -> goals.setSayWhenMet(goal, event.on) }
            GoalDetailEvent.Edit -> navigator.goTo(NewGoalScreen(uri = screen.uri))
            GoalDetailEvent.End -> confirmingEnd = true
            GoalDetailEvent.ConfirmEnd ->
                save(
                    END,
                    after = {
                        confirmingEnd = false
                        navigator.pop()
                    },
                ) { goal ->
                    goals.end(goal)
                }
            GoalDetailEvent.Dismiss -> {
                choosingPause = false
                choosingVisibility = false
                confirmingEnd = false
            }
            GoalDetailEvent.DismissError -> error = null
        }
    }
}

private const val PAUSE = "pause"
private const val VISIBILITY = "visibility"
private const val END = "end"
private const val SAY_WHEN_MET = "sayWhenMet"
