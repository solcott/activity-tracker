package io.github.solcott.activitytracker.app.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberShownName
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.site.RouteScreen
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.data.sites.RouteRepository
import io.github.solcott.activitytracker.lexicon.app.Pyramid
import io.github.solcott.activitytracker.lexicon.app.PyramidKind
import io.github.solcott.activitytracker.lexicon.app.PyramidPeriod
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.map

@CircuitInject(ClimbingPyramidScreen::class, SessionScope::class)
@Composable
fun ClimbingPyramidPresenter(
    screen: ClimbingPyramidScreen,
    navigator: Navigator,
    routes: RouteRepository,
    profiles: ProfileRepository,
): ClimbingPyramidState {
    val reload = rememberReload()
    var period by rememberRetained { mutableStateOf(PyramidPeriod.YEAR) }
    var kind by rememberRetained { mutableStateOf(PyramidKind.ROUTES) }
    var system by rememberRetained { mutableStateOf<String?>(null) }
    var grade by rememberRetained { mutableStateOf<String?>(null) }
    // A new period reads the pyramids again under the same page, as a refresh.
    val content =
        produceRetainedContentState<ImmutableList<Pyramid>>(persistentListOf(), screen.actor, period, reload.key) {
            routes.pyramidsOutcome(screen.actor, period).map { outcome -> outcome.mapData { it.toImmutableList() } }
        }
    val name = rememberShownName(screen.name, screen.actor) { profiles.profile(screen.actor).shownName }
    return ClimbingPyramidState(
        content = content,
        period = period,
        kind = kind,
        system = system,
        grade = grade,
        name = name.ifEmpty { null },
    ) { event ->
        when (event) {
            ClimbingPyramidEvent.Back -> navigator.pop()

            ClimbingPyramidEvent.Retry -> reload.retry()

            is ClimbingPyramidEvent.SelectKind ->
                if (event.kind != kind) {
                    kind = event.kind
                    system = null
                    grade = null
                }

            is ClimbingPyramidEvent.SelectPeriod ->
                if (event.period in ClimbingPyramidState.PERIODS && event.period != period) {
                    period = event.period
                    grade = null
                }

            is ClimbingPyramidEvent.SelectSystem ->
                if (event.system != system) {
                    system = event.system
                    grade = null
                }

            is ClimbingPyramidEvent.SelectGrade -> grade = event.grade.takeUnless { it == grade }

            is ClimbingPyramidEvent.OpenRoute -> navigator.goTo(RouteScreen(event.uri))
        }
    }
}
