package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.app.PlaceView
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * A place search by name through the AppView (a club's home, an event's meeting point): the box, what it found, and the credit the names
 * need. The holder that searches fills [eventSink]; the host only places it and hears which place was chosen.
 */
@Immutable
data class PlaceSearchFields(
    /** The search box. */
    val query: TextFieldState = textFieldStateOf(""),
    /** What the search found for [query]; empty before a search. */
    val places: ImmutableList<PlaceView> = persistentListOf(),
    val searching: Boolean = false,
    /** The AppView has no geocoder: the pin is the only way. */
    val unavailable: Boolean = false,
    /** The credit searched names need (`© OpenStreetMap contributors`); null before a search answers. */
    val attribution: String? = null,
    val eventSink: (PlaceSearchEvent) -> Unit = {},
) {
    /** The credit under the results, while there are any. */
    val shownAttribution: String?
        get() = attribution?.takeIf { places.isNotEmpty() }
}

sealed interface PlaceSearchEvent {
    /** The [index]th place found was chosen. */
    data class Choose(val index: Int) : PlaceSearchEvent
}
