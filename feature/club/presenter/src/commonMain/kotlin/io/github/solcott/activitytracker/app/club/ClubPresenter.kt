package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.uistate.circuit.produceRetainedContentState

@CircuitInject(ClubScreen::class, SessionScope::class)
@Composable
fun ClubPresenter(screen: ClubScreen, navigator: Navigator, clubs: ClubRepository): ClubState {
    val reload = rememberReload()
    val content = produceRetainedContentState<ClubView?>(null, reload.key) { clubs.clubOutcome(screen.club) }
    return ClubState(screen.club, content) { event ->
        when (event) {
            ClubEvent.Back -> navigator.pop()
            ClubEvent.Retry -> reload.retry()
        }
    }
}
