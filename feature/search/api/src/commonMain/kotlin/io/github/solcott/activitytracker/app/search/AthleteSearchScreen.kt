package io.github.solcott.activitytracker.app.search

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.people.BlueskyGlimpse
import io.github.solcott.activitytracker.app.people.PeopleGroup
import io.github.solcott.activitytracker.app.people.PeopleSections
import io.github.solcott.activitytracker.app.people.RowFollows
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.uistate.PagedState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Find athletes: other athletes of this app by display name, handle or DID, a page opened over the feed, the athlete's own profile or
 * desktop's toolbar. Trails and places are Explore's (places/explore).
 */
@CircuitSerializable(SessionScope::class) data object AthleteSearchScreen : Screen

@Immutable
data class AthleteSearchState(
    /** The search box. The search runs once typing pauses. */
    val query: TextFieldState,
    /**
     * Matches for the last query searched, which lag [query] while the athlete types: kept under a refresh until the new query's first page
     * answers (ui/content-loading). Nothing loaded and nothing loading while the query is blank.
     */
    val results: PagedState<ProfileViewBasic, Unit>,
    /** Accounts the athlete opened from Find athletes lately, newest first, kept on this device (graph/recent-searches). */
    val recent: ImmutableList<ProfileViewBasic> = persistentListOf(),
    /** Each result's follow action (graph/people-lists, Following from a row). */
    val follows: RowFollows = RowFollows(),
    /** Why the last follow from a row failed; the next one clears it. */
    val actionError: UiError? = null,
    /** People the athlete follows on Bluesky who use the app, after Recent before typing (graph/bluesky-suggestions). */
    val bluesky: BlueskyGlimpse = BlueskyGlimpse(),
    val eventSink: (AthleteSearchEvent) -> Unit,
) : CircuitUiState {
    /** Whether the query is blank, so the page shows [recent] (or its prompt) instead of results. */
    val beforeTyping: Boolean
        get() = query.text.isBlank()

    /** Whether Recent shows: before typing, while there are recent searches. */
    val showsRecent: Boolean
        get() = beforeTyping && recent.isNotEmpty()

    /** The loaded results under You follow, then Others, each in the search's order; empty sections left out. */
    val sections: ImmutableList<PeopleGroup>
        get() = PeopleSections.search(results.items, follows.viewer)
}

sealed interface AthleteSearchEvent {
    data object Back : AthleteSearchEvent

    /** Loads the next page; ignored while a page is loading, after a failed page, or when there are no more. */
    data object LoadMore : AthleteSearchEvent

    /** Loads again what failed to load, and only that: the search, or the page of results that failed. */
    data object Retry : AthleteSearchEvent

    /** Opens [did]'s profile, recording them as the newest recent search. */
    data class Open(val did: Did) : AthleteSearchEvent

    /** Takes [did] out of the recent searches. */
    data class RemoveRecent(val did: Did) : AthleteSearchEvent

    /** Clears every recent search. */
    data object ClearRecent : AthleteSearchEvent
}
