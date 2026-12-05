package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.produceRetainedState
import com.slack.circuit.subcircuit.SubCircuitInject
import com.slack.circuit.subcircuit.SubPresenter
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.app.rememberSearchPaging
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.textfield.rememberTextFieldState

/**
 * Club search (clubs/club-search), for the Clubs tab's Discover view and the search page: by name, narrowed to one sport, and nearest first
 * with Near me, which ranks from where the athlete's latest mapped activity started, is offered only when there is one, and starts on. With
 * nothing searched, nothing loads. Opening a club and Create go to the page around it, which holds the navigator.
 */
@SubCircuitInject(ClubDiscoverSubScreen::class, SessionScope::class)
@Inject
class ClubDiscoverPresenter(
    private val screen: ClubDiscoverSubScreen,
    private val clubs: ClubRepository,
    private val feed: FeedRepository,
) : SubPresenter<ClubDiscoverOuterEvent, ClubDiscoverState> {
    @Composable
    override fun present(outerEventSink: (ClubDiscoverOuterEvent) -> Unit): ClubDiscoverState {
        val query = rememberTextFieldState()
        val trimmed = query.text.trim().toString()
        var sport by rememberSaveable { mutableStateOf<String?>(null) }
        // On by default (design D5): it takes effect once the app knows where the athlete goes.
        var nearMe by rememberSaveable { mutableStateOf(true) }
        val home by produceRetainedState<GeoPoint?>(null) { value = feed.latestOwnStart() }
        val near = home.takeIf { nearMe }
        val enabled = trimmed.isNotEmpty() || sport != null || near != null
        // A new search keeps the last results until its first page answers; only typing waits for the debounce.
        val results =
            rememberSearchPaging(trimmed, sport, near, idOf = ClubViewBasic::did, enabled = enabled) { cursor ->
                clubs.searchPage(trimmed, sport, near, cursor)
            }
        return ClubDiscoverState(
            query = query,
            results = results.state,
            sport = sport,
            nearMe = nearMe && home != null,
            offersNearMe = home != null,
            canCreate = !clubs.needsSignIn,
            focusOnOpen = screen.focusOnOpen,
        ) { event ->
            when (event) {
                ClubDiscoverEvent.LoadMore -> results.loadMore()
                ClubDiscoverEvent.Retry -> results.retry()
                is ClubDiscoverEvent.Open -> outerEventSink(ClubDiscoverOuterEvent.Open(event.club))
                ClubDiscoverEvent.Create -> if (!clubs.needsSignIn) outerEventSink(ClubDiscoverOuterEvent.Create)
                is ClubDiscoverEvent.SportChosen -> sport = event.sport
                ClubDiscoverEvent.ClearSport -> sport = null
                is ClubDiscoverEvent.NearMeChanged -> nearMe = event.on
            }
        }
    }
}
