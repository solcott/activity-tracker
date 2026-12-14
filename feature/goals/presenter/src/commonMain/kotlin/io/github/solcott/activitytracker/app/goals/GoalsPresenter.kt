package io.github.solcott.activitytracker.app.goals

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubPrefsRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.goals.ClubGoalRepository
import io.github.solcott.activitytracker.data.goals.GoalRepository
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.map

/** How many weeks This week's chart shows. */
internal const val RECENT_WEEKS = 8

/**
 * An athlete's Goals page (goals/goals-page), read again on Retry or Refresh and after every change to the athlete's own goals this session
 * ([GoalRepository.changes]), which lays queued changes over what the AppView serves. This week's chart reads its goal's last 8 weeks once
 * the page knows which goal that is, and each one-span goal's card its running total.
 */
@Suppress("CyclomaticComplexMethod") // One event handler for the page's own goals, marks and club goals.
@CircuitInject(GoalsScreen::class, SessionScope::class)
@Composable
fun GoalsPresenter(
    screen: GoalsScreen,
    navigator: Navigator,
    goals: GoalRepository,
    unitsRepository: UnitsRepository,
    clubPrefs: ClubPrefsRepository,
    clubGoals: ClubGoalRepository,
): GoalsState {
    val reload = rememberReload()
    val changes by goals.changes.collectAsState()
    val units by unitsRepository.units.collectAsState()
    val choices by clubPrefs.current.collectAsState()
    val isOwn = goals.isOwn(screen.actor)
    // Whether the athlete left every club's stats, which List me doesn't change.
    LaunchedEffect(isOwn) { if (isOwn && clubPrefs.canUse) runSuspendCatching { clubPrefs.load() } }
    val today = goals.today()
    val content =
        produceRetainedContentState<GoalsPage?>(null, reload.key to changes) {
            goals.goalsOutcome(screen.actor).map { outcome -> outcome.mapData { GoalsPage.of(it, today) } }
        }
    val chartGoal = content.data?.weekChartGoal?.uri
    val recent by
        produceState(emptyList<GoalPeriodView>(), chartGoal, changes, reload.key) {
            val uri = chartGoal ?: return@produceState
            value = runSuspendCatching { goals.goal(uri, RECENT_WEEKS).periods.reversed() }.getOrDefault(value)
        }
    val charted = content.data?.chartedGoals?.map { it.uri }.orEmpty()
    val series by
        produceState(emptyList<GoalSeries>(), charted, changes, reload.key) {
            value = charted.mapNotNull { uri ->
                runSuspendCatching { goals.goal(uri, limit = 1).series }.getOrNull()?.let { GoalSeries(uri.value, it.toImmutableList()) }
                    ?: value.firstOrNull { it.uri == uri.value }
            }
        }
    val emptyOwn = isOwn && content.data?.isEmpty == true
    val fromClubs by
        produceState(emptyList<ClubGoalView>(), emptyOwn, changes, reload.key) {
            if (!emptyOwn) return@produceState
            value = runSuspendCatching { clubGoals.toJoin() }.getOrDefault(value)
        }
    val flights = rememberSingleFlight()
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    val shown =
        content.copy(
            data =
                content.data?.let { page ->
                    val withSeries =
                        page.copy(series = series.toImmutableList(), fromClubs = fromClubs.takeIf { emptyOwn }.orEmpty().toImmutableList())
                    withSeries.week?.let { withSeries.copy(week = it.copy(recent = recent.toImmutableList())) } ?: withSeries
                },
        )

    return GoalsState(
        content = shown,
        isOwn = isOwn,
        units = units,
        today = today,
        statsHiddenEverywhere = choices?.statsHidden == true,
        error = error,
    ) { event ->
        when (event) {
            GoalsEvent.Back -> navigator.pop()
            GoalsEvent.Retry,
            GoalsEvent.Refresh -> reload.retry()
            is GoalsEvent.Open -> navigator.goTo(GoalDetailScreen(event.uri))
            is GoalsEvent.OpenClubGoal -> navigator.goTo(ClubGoalScreen(event.uri))
            is GoalsEvent.OpenActivity -> navigator.goTo(ActivityDetailScreen(event.uri))
            is GoalsEvent.New -> navigator.goTo(NewGoalScreen(kind = event.kind))
            GoalsEvent.PauseSeveral -> navigator.goTo(GoalPausesScreen)
            is GoalsEvent.Skip -> {
                val goal = content.data?.allGoals?.firstOrNull { it.uri == AtUri(event.uri) } ?: return@GoalsState
                error = null
                flights.launchAction(event.uri, UiError.Kind.SaveGoal, { error = it }) { goals.skip(goal, undo = event.undo) }
            }
            GoalsEvent.DismissError -> error = null
            is GoalsEvent.ListMe -> {
                val club = content.data?.allGoals?.firstOrNull { it.uri == AtUri(event.uri) }?.clubGoal?.club?.did ?: return@GoalsState
                error = null
                flights.launchAction(event, UiError.Kind.SaveGoal, { error = it }) {
                    clubPrefs.listInClubStats(club)
                    reload.retry()
                }
            }
            is GoalsEvent.JoinClubGoal -> {
                val clubGoal = fromClubs.firstOrNull { it.uri == AtUri(event.uri) } ?: return@GoalsState
                error = null
                flights.launchAction(event, UiError.Kind.SaveGoal, { error = it }) { goals.join(clubGoal) }
            }
            is GoalsEvent.DeleteGone -> {
                val goal = content.data?.allGoals?.firstOrNull { it.uri == AtUri(event.uri) } ?: return@GoalsState
                error = null
                flights.launchAction(event, UiError.Kind.SaveGoal, { error = it }) { goals.delete(goal) }
            }
        }
    }
}
