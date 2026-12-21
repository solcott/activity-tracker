package io.github.solcott.activitytracker.app.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.people.BlueskyGlimpse
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.profile.rememberBlueskyGlimpse
import io.github.solcott.activitytracker.app.profile.rememberRowFollows
import io.github.solcott.activitytracker.app.rememberSearchPaging
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.profile.AthleteSearchRepository
import io.github.solcott.activitytracker.data.profile.BlueskyFollows
import io.github.solcott.activitytracker.data.profile.BlueskySuggestionsDismissal
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.data.profile.RecentSearches
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import kotlinx.collections.immutable.toImmutableList

/** A recent search's write, keyed by account. */
private data class RecordKey(val did: Did)

/** A recent search's removal, keyed by account apart from its write, so a remove isn't dropped while the write runs. */
private data class RemoveKey(val did: Did)

@CircuitInject(AthleteSearchScreen::class, SessionScope::class)
@Composable
fun AthleteSearchPresenter(
    navigator: Navigator,
    athletes: AthleteSearchRepository,
    profiles: ProfileRepository,
    recentSearches: RecentSearches,
    handoff: SearchHandoff,
    bluesky: BlueskyFollows,
    blueskyDismissal: BlueskySuggestionsDismissal,
): AthleteSearchState {
    // Saveable, so the query (and with it the results) is still there on coming back from an athlete's profile.
    val query = rememberTextFieldState()
    val trimmed = query.text.trim().toString()
    // A new query keeps the last results until its first page answers; the debounce is part of that first page, so typing again cancels it.
    val results =
        rememberSearchPaging(trimmed, idOf = ProfileViewBasic::did) { cursor ->
            // Offset paging can repeat an athlete when the index changes between pages; the paging drops the repeat.
            athletes.searchPage(trimmed, cursor)
        }

    // Saveable like both search boxes, so a restored Segments search isn't hidden under Athletes.
    var modeIndex by rememberSaveable { mutableIntStateOf(SearchMode.Athletes.ordinal) }
    val mode = SearchMode.entries[modeIndex]
    // A query typed in desktop's toolbar field searches athletes here (ui/app-shell).
    val handed = handoff.pending
    SideEffect(handed) {
        if (handed != null) {
            query.setTextAndPlaceCursorAtEnd(handed)
            modeIndex = SearchMode.Athletes.ordinal
            handoff.taken(handed)
        }
    }

    val recent by remember { recentSearches.recent }.collectAsState(emptyList())
    var actionError by rememberRetained { mutableStateOf<UiError?>(null) }
    val loadedFollows = rememberRowFollows(profiles) { actionError = it }
    // A follow from a row clears the last one's failure.
    val follows =
        loadedFollows.copy(
            eventSink = { event ->
                actionError = null
                loadedFollows.eventSink(event)
            },
        )
    val flights = rememberSingleFlight()
    val blueskyGlimpse =
        rememberBlueskyGlimpse(
            navigator,
            bluesky,
            blueskyDismissal,
            follows,
            limit = BlueskyGlimpse.IN_SEARCH,
            enabled = trimmed.isEmpty() && mode == SearchMode.Athletes,
        )

    return AthleteSearchState(
        query = query,
        results = results.state,
        mode = mode,
        recent = recent.toImmutableList(),
        follows = follows,
        actionError = actionError,
        bluesky = blueskyGlimpse,
    ) { event ->
        when (event) {
            AthleteSearchEvent.Back -> {
                navigator.pop()
            }

            AthleteSearchEvent.LoadMore -> {
                results.loadMore()
            }

            AthleteSearchEvent.Retry -> {
                results.retry()
            }

            is AthleteSearchEvent.Open -> {
                // Recorded as it was found: from the results while typing, else from Recent, which moves it to the top.
                val opened = results.state.items.firstOrNull { it.did == event.did } ?: recent.firstOrNull { it.did == event.did }
                if (opened != null) flights.launch(RecordKey(opened.did)) { runSuspendCatching { recentSearches.record(opened) } }
                navigator.goTo(ProfileScreen(event.did.value))
            }

            is AthleteSearchEvent.RemoveRecent -> {
                flights.launch(RemoveKey(event.did)) { runSuspendCatching { recentSearches.remove(event.did) } }
            }

            AthleteSearchEvent.ClearRecent -> {
                flights.launch(AthleteSearchEvent.ClearRecent) { runSuspendCatching { recentSearches.clear() } }
            }

            is AthleteSearchEvent.ModeChanged -> {
                modeIndex = event.mode.ordinal
            }

            is AthleteSearchEvent.GoTo -> {
                navigator.goTo(event.screen)
            }
        }
    }
}
