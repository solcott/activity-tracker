package io.github.solcott.activitytracker.app.goals

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubPrefsRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.goals.ClubGoalRepository
import io.github.solcott.activitytracker.data.goals.GoalRepository
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.map

/**
 * A club goal's page (goals/club-goals), read again on Retry and after every change to the athlete's goals or the club's goals this
 * session. A member joins or leaves it as a goal of their own; owners and admins change, end or delete it as the club.
 */
@CircuitInject(ClubGoalScreen::class, SessionScope::class)
@Composable
fun ClubGoalPresenter(
    screen: ClubGoalScreen,
    navigator: Navigator,
    clubGoals: ClubGoalRepository,
    goals: GoalRepository,
    clubPrefs: ClubPrefsRepository,
    unitsRepository: UnitsRepository,
): ClubGoalState {
    val reload = rememberReload()
    val goalChanges by goals.changes.collectAsState()
    val clubChanges by clubGoals.changes.collectAsState()
    val units by unitsRepository.units.collectAsState()
    val choices by clubPrefs.current.collectAsState()
    // Whether the athlete left every club's stats, which List me doesn't change.
    LaunchedEffect(Unit) { if (clubPrefs.canUse) runSuspendCatching { clubPrefs.load() } }
    val uri = AtUri(screen.uri)
    val content =
        produceRetainedContentState<ClubGoalContent?>(null, Triple(reload.key, goalChanges, clubChanges)) {
            clubGoals.goalOutcome(uri).map { outcome ->
                outcome.mapData { ClubGoalContent(it.goal, it.riders.toImmutableList(), it.own?.entry) }
            }
        }
    val flights = rememberSingleFlight()
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    var allRiders by rememberRetained { mutableStateOf(false) }
    var confirmingDelete by rememberRetained { mutableStateOf(false) }
    val saving = ClubGoalFlight.entries.any { flights.isRunning(it) }

    fun act(event: ClubGoalFlight, block: suspend () -> Unit) {
        error = null
        flights.launchAction(event, UiError.Kind.SaveGoal, { error = it }) { block() }
    }

    return ClubGoalState(
        content = content,
        units = units,
        today = clubGoals.today(),
        saving = saving,
        allRiders = allRiders,
        confirmingDelete = confirmingDelete,
        statsHiddenEverywhere = choices?.statsHidden == true,
        error = error,
    ) { event ->
        val goal = content.data?.goal
        when (event) {
            ClubGoalEvent.Back -> navigator.pop()
            ClubGoalEvent.Retry -> reload.retry()
            ClubGoalEvent.Join -> goal?.let { act(ClubGoalFlight.Join) { goals.join(it) } }
            ClubGoalEvent.Leave -> goal?.let { act(ClubGoalFlight.Leave) { goals.leave(it.uri, it.viewer?.joinedGoal) } }
            ClubGoalEvent.Change -> goal?.let { navigator.goTo(NewClubGoalScreen(it.club.did.value, it.uri.value)) }
            ClubGoalEvent.End -> goal?.let { act(ClubGoalFlight.End) { clubGoals.end(it) } }
            ClubGoalEvent.Delete -> confirmingDelete = true
            is ClubGoalEvent.ConfirmDelete -> {
                confirmingDelete = false
                if (event.confirmed && goal != null) {
                    act(ClubGoalFlight.Delete) {
                        clubGoals.delete(goal)
                        navigator.pop()
                    }
                }
            }
            ClubGoalEvent.ListMe ->
                goal?.let { club ->
                    act(ClubGoalFlight.ListMe) {
                        clubPrefs.listInClubStats(club.club.did)
                        reload.retry()
                    }
                }
            ClubGoalEvent.AllRiders -> allRiders = true
            is ClubGoalEvent.OpenRider -> navigator.goTo(ProfileScreen(event.did))
            ClubGoalEvent.DismissError -> error = null
        }
    }
}

/** The page's writes, each its own flight so a repeat tap is dropped while it runs. */
private enum class ClubGoalFlight {
    Join,
    Leave,
    End,
    Delete,
    ListMe,
}
