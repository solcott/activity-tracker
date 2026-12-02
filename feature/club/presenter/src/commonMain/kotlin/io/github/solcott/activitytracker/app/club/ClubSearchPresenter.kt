package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.produceRetainedState
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.uistate.OnKeyChange
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow

/** How long typing must pause before a search runs. */
internal val CLUB_SEARCH_DEBOUNCE = 300.milliseconds

/**
 * Club search (clubs/club-search): by name, narrowed to one sport, and nearest first with Near me, which ranks from where the athlete's
 * latest mapped activity started and is offered only when there is one. With nothing searched, nothing loads.
 */
@CircuitInject(ClubSearchScreen::class, SessionScope::class)
@Composable
fun ClubSearchPresenter(navigator: Navigator, clubs: ClubRepository, feed: FeedRepository): ClubSearchState {
    val query = rememberTextFieldState()
    val trimmed = query.text.trim().toString()
    var sport by rememberSaveable { mutableStateOf<String?>(null) }
    var nearMe by rememberSaveable { mutableStateOf(false) }
    val home by produceRetainedState<GeoPoint?>(null) { value = feed.latestOwnStart() }
    val near = home.takeIf { nearMe }
    val enabled = trimmed.isNotEmpty() || sport != null || near != null
    // A new search keeps the last results until its first page answers; only typing waits for the debounce.
    val results =
        rememberRetainedPaging(
            SearchKey(trimmed, sport, near),
            idOf = ClubViewBasic::did,
            onKeyChange = OnKeyChange.KeepItems,
            enabled = enabled,
        ) { cursor ->
            flow {
                if (cursor == null && trimmed.isNotEmpty()) delay(CLUB_SEARCH_DEBOUNCE)
                emit(clubs.searchPage(trimmed, sport, near, cursor))
            }
        }
    return ClubSearchState(query, results.state, sport, nearMe && home != null, offersNearMe = home != null) { event ->
        when (event) {
            ClubSearchEvent.Back -> navigator.pop()
            ClubSearchEvent.LoadMore -> results.loadMore()
            ClubSearchEvent.Retry -> results.retry()
            is ClubSearchEvent.Open -> navigator.goTo(ClubScreen(event.club))
            is ClubSearchEvent.SportChosen -> sport = event.sport.takeIf { it != sport }
            is ClubSearchEvent.NearMeChanged -> nearMe = event.on
        }
    }
}

/** What a search is for: a new one starts the results again. */
private data class SearchKey(val query: String, val sport: String?, val near: GeoPoint?)
