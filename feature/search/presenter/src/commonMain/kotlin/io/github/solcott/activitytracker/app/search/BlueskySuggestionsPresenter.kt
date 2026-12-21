package io.github.solcott.activitytracker.app.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.profile.rememberRowFollows
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.profile.BlueskyFollows
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import kotlinx.coroutines.flow.flow

/** See all of the athlete's Bluesky suggestions (graph/bluesky-suggestions): [BlueskyFollows]' pages, each row following on its own. */
@CircuitInject(BlueskySuggestionsScreen::class, SessionScope::class)
@Composable
fun BlueskySuggestionsPresenter(navigator: Navigator, bluesky: BlueskyFollows, profiles: ProfileRepository): BlueskySuggestionsState {
    val suggestions =
        rememberRetainedPaging(Unit, idOf = ProfileViewBasic::did) { cursor -> flow { emit(bluesky.suggestionsPage(cursor)) } }
    var actionError by rememberRetained { mutableStateOf<UiError?>(null) }
    val loadedFollows = rememberRowFollows(profiles) { actionError = it }
    return BlueskySuggestionsState(
        suggestions = suggestions.state,
        follows =
            loadedFollows.copy(
                eventSink = { event ->
                    actionError = null
                    loadedFollows.eventSink(event)
                },
            ),
        actionError = actionError,
    ) { event ->
        when (event) {
            BlueskySuggestionsEvent.Back -> navigator.pop()
            is BlueskySuggestionsEvent.Open -> navigator.goTo(ProfileScreen(event.did.value))
            BlueskySuggestionsEvent.LoadMore -> suggestions.loadMore()
            BlueskySuggestionsEvent.Retry -> suggestions.retry()
        }
    }
}
