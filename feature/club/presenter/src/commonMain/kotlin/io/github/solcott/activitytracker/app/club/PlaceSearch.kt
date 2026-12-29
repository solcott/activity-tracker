package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.rememberDebouncedSearch
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.lexicon.app.MIN_QUERY_LENGTH
import io.github.solcott.activitytracker.lexicon.app.PlaceView
import io.github.solcott.activitytracker.lexicon.app.SearchPlaces
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import kotlinx.collections.immutable.toImmutableList

/**
 * A place search by name (Create club's home, an event's meeting point): once the box rests with enough typed, while [enabled], the AppView
 * is asked. An AppView with no place search marks it [PlaceSearchFields.unavailable] and calls [onUnavailable], after which it never asks
 * again: the pin is the way. Any other failure goes to [onError]. A chosen place goes to [onChoose].
 */
@Composable
internal fun rememberPlaceSearch(
    clubs: ClubRepository,
    onChoose: (PlaceView) -> Unit,
    onError: (UiError) -> Unit,
    enabled: Boolean = true,
    onUnavailable: () -> Unit = {},
): PlaceSearchFields {
    val query = rememberTextFieldState()
    var attribution by rememberRetained { mutableStateOf<String?>(null) }
    var unavailable by rememberRetained { mutableStateOf(false) }
    val failed by rememberUpdatedState(onError)
    val noSearch by rememberUpdatedState(onUnavailable)
    val chosen by rememberUpdatedState(onChoose)

    val typed = query.text.trim().toString()
    val asked = typed.takeIf { enabled && !unavailable && it.length >= SearchPlaces.MIN_QUERY_LENGTH }
    val search =
        rememberDebouncedSearch(asked) { name ->
            runSuspendCatching { clubs.searchPlaces(name) }
                .onSuccess { attribution = it.attribution }
                .onFailure { e ->
                    if (e is XrpcException && e.error == SearchPlaces.PLACE_SEARCH_UNAVAILABLE) {
                        unavailable = true
                        noSearch()
                    } else {
                        failed(uiErrorOf(UiError.Kind.SearchPlaces, e))
                    }
                }
                .getOrNull()
                ?.places
                .orEmpty()
        }
    val places = search.answer.orEmpty()

    return PlaceSearchFields(
        query = query,
        places = places.toImmutableList(),
        searching = search.searching,
        unavailable = unavailable,
        attribution = attribution,
    ) { event ->
        when (event) {
            is PlaceSearchEvent.Choose -> places.getOrNull(event.index)?.let(chosen)
        }
    }
}
