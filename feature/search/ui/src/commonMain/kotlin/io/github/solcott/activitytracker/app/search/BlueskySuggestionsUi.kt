package io.github.solcott.activitytracker.app.search

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.people.PeopleTexts
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.PersonFollowButton
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.pagedPeople
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.bluesky_suggestions_empty
import io.github.solcott.activitytracker.composeApp.resources.bluesky_suggestions_title
import io.github.solcott.activitytracker.data.di.SessionScope
import org.jetbrains.compose.resources.stringResource

/**
 * Everyone the athlete follows on Bluesky who uses the app (graph/bluesky-suggestions): one card of person rows, paged, each with Follow.
 */
@CircuitInject(BlueskySuggestionsScreen::class, SessionScope::class)
@Composable
fun BlueskySuggestionsUi(state: BlueskySuggestionsState, modifier: Modifier = Modifier) {
    ListScreen(
        title = stringResource(Res.string.bluesky_suggestions_title),
        onBack = { state.eventSink(BlueskySuggestionsEvent.Back) },
        modifier = modifier,
        canLoadMore = state.suggestions.canLoadMore,
        onLoadMore = { state.eventSink(BlueskySuggestionsEvent.LoadMore) },
        edgeToEdge = true,
    ) {
        errorItem(state.actionError, key = "action-error")
        pagedPeople(
            state.suggestions,
            UiError.Kind.LoadBlueskySuggestions,
            onRetry = { state.eventSink(BlueskySuggestionsEvent.Retry) },
            empty = { EmptyListText(stringResource(Res.string.bluesky_suggestions_empty)) },
        ) { account ->
            PersonRow(
                account,
                onClick = { state.eventSink(BlueskySuggestionsEvent.Open(account.did)) },
                activity = PeopleTexts.latestActivity(account, LocalClock.current.now(), LocalUnitSystem.current),
            ) {
                PersonFollowButton(account, state.follows)
            }
        }
    }
}
