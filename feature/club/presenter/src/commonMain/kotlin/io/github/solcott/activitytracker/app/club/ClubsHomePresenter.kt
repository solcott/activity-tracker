package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.mapContent
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlinx.collections.immutable.toImmutableList

@CircuitInject(ClubsHomeScreen::class, SessionScope::class)
@Composable
fun ClubsHomePresenter(navigator: Navigator, clubs: ClubRepository): ClubsHomeState {
    val reload = rememberReload()
    // Retained, so coming back from a club shows the list at once; a retry reloads under it.
    val loaded = produceRetainedContentState<List<ClubViewBasic>?>(null, reload.key) { clubs.myClubsOutcome() }
    val mine = loaded.data.orEmpty().toImmutableList()
    return ClubsHomeState(content = loaded.mapContent { ClubsHomeContent(mine) }) { event ->
        when (event) {
            is ClubsHomeEvent.Open -> navigator.goTo(ClubScreen(event.club))
            ClubsHomeEvent.Retry -> reload.retry()
        }
    }
}
