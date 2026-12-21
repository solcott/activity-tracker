package io.github.solcott.activitytracker.app.search

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.people.RowFollows
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.uistate.PagedState

/** Everyone the athlete follows on Bluesky who uses this app (graph/bluesky-suggestions), in Bluesky's order, newest follow first. */
@CircuitSerializable(SessionScope::class) data object BlueskySuggestionsScreen : Screen

@Immutable
data class BlueskySuggestionsState(
    val suggestions: PagedState<ProfileViewBasic, Unit>,
    /** Each row's follow action. */
    val follows: RowFollows = RowFollows(),
    /** Why the last follow from a row failed; the next one clears it. */
    val actionError: UiError? = null,
    val eventSink: (BlueskySuggestionsEvent) -> Unit,
) : CircuitUiState

sealed interface BlueskySuggestionsEvent {
    data object Back : BlueskySuggestionsEvent

    /** A row: the athlete's profile. */
    data class Open(val did: Did) : BlueskySuggestionsEvent

    /** Loads the next page; ignored while one is loading, after a failed one, or at the end. */
    data object LoadMore : BlueskySuggestionsEvent

    /** Loads again what failed. */
    data object Retry : BlueskySuggestionsEvent
}
