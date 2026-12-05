package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.data.di.SessionScope

/** Club search as a page (clubs/club-search): the Discover sub-screen, its field focused, opening what it asks for on this stack. */
@CircuitInject(ClubSearchScreen::class, SessionScope::class)
@Composable
fun ClubSearchPresenter(navigator: Navigator): ClubSearchState {
    val discover = rememberRetained { ClubDiscoverSubScreen(focusOnOpen = true) }
    return ClubSearchState(discover) { event ->
        when (event) {
            ClubSearchEvent.Back -> navigator.pop()
            is ClubSearchEvent.Open -> navigator.goTo(ClubScreen(event.club))
            ClubSearchEvent.Create -> navigator.goTo(CreateClubScreen)
        }
    }
}
