package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.goals.ClubGoalScreen
import io.github.solcott.activitytracker.app.goals.NewClubGoalScreen
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.goals.ClubGoalRepository
import io.github.solcott.activitytracker.data.goals.GoalRepository
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubGoalStatus
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * A club's goals in progress on its page (goals/club-goals): read for its members, and for a Public club's signed-in non-members, from the
 * club's goals again whenever a goal is joined, set or changed. Join on a This week row joins the goal at Only me, shown as Joined until
 * the AppView says so; a row opens the goal's page, and New club goal opens the form.
 */
internal class ClubGoals(
    val goals: List<ClubGoalView>,
    /** Whether the goals have been read: only then may the page say there are none. */
    val read: Boolean,
    /** Why they couldn't be read, while they haven't been. */
    val failure: UiError?,
    val joined: ImmutableList<String>,
    private val onEvent: (ClubEvent) -> Boolean,
) {
    /** Handles [event] if it's a club goal's; false for any other. */
    fun on(event: ClubEvent): Boolean = onEvent(event)
}

@Composable
@Suppress("LongParameterList") // The club, who's looking, the reload, what it reads and writes through, and where failures go.
internal fun rememberClubGoals(
    club: ClubView?,
    isMember: Boolean,
    reloadKey: Int,
    clubGoals: ClubGoalRepository,
    goals: GoalRepository,
    navigator: Navigator,
    flights: SingleFlight,
    onError: (UiError) -> Unit,
): ClubGoals {
    val basic = club?.basic
    val readable = basic != null && basic.access == ClubAccess.FULL && (isMember || basic.visibility == ClubVisibility.PUBLIC)
    val goalChanges by goals.changes.collectAsState()
    val clubGoalChanges by clubGoals.changes.collectAsState()
    var joined by rememberRetained(basic?.did) { mutableStateOf(emptyList<String>()) }
    var failure by rememberRetained(basic?.did) { mutableStateOf<UiError?>(null) }
    val answered by
        produceState<List<ClubGoalView>?>(null, basic?.did, readable, reloadKey, goalChanges, clubGoalChanges) {
            val did =
                basic?.did?.takeIf { readable }
                    ?: run {
                        value = null
                        return@produceState
                    }
            failure = null
            runSuspendCatching { clubGoals.goals(did) }
                .onSuccess { read -> value = read.filter { it.status == ClubGoalStatus.IN_PROGRESS } }
                // A reread that fails leaves what's shown.
                .onFailure { if (value == null) failure = uiErrorOf(UiError.Kind.LoadGoals, it) }
        }
    val shown = answered.orEmpty()
    return ClubGoals(shown, answered != null, failure, joined.toImmutableList()) { event ->
        when (event) {
            is ClubEvent.OpenGoal -> navigator.goTo(ClubGoalScreen(event.uri))
            is ClubEvent.JoinGoal -> {
                val goal = shown.firstOrNull { it.uri.value == event.uri }
                when {
                    goal == null -> Unit
                    goal.viewer?.joinedGoal != null || event.uri in joined -> navigator.goTo(ClubGoalScreen(event.uri))
                    else ->
                        flights.launchAction(event, UiError.Kind.SaveGoal, onError) {
                            goals.join(goal)
                            joined = joined + event.uri
                        }
                }
            }
            ClubEvent.NewGoal -> basic?.let { navigator.goTo(NewClubGoalScreen(it.did.value)) }
            else -> return@ClubGoals false
        }
        true
    }
}
