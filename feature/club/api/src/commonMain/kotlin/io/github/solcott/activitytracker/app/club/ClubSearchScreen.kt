package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.uistate.PagedState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Club search (clubs/club-search): public, listed clubs by name or handle, narrowed to a sport, nearest first with Near me. */
@CircuitSerializable(SessionScope::class) data object ClubSearchScreen : Screen

@Immutable
data class ClubSearchState(
    /** The search box. The search runs once typing pauses. */
    val query: TextFieldState,
    /** Matches for what was last searched, kept under a refresh while a new search's first page loads (ui/content-loading). */
    val results: PagedState<ClubViewBasic, Unit>,
    /** The one sport group the results are narrowed to, or null for any. */
    val sport: String? = null,
    /** Results nearest first, from where the athlete's latest mapped activity started. */
    val nearMe: Boolean = false,
    /** Whether Near me is offered: the app knows where the athlete goes. */
    val offersNearMe: Boolean = false,
    val eventSink: (ClubSearchEvent) -> Unit = {},
) : CircuitUiState {
    /** The sport chips, in the app's order, as sport-group tokens. */
    val sports: ImmutableList<String>
        get() = SegmentSportGroup.all.toImmutableList()

    /** Whether anything is searched (a name, a sport or Near me); with nothing, the page says what it searches. */
    val searching: Boolean
        get() = query.text.isNotBlank() || sport != null || nearMe
}

sealed interface ClubSearchEvent {
    data object Back : ClubSearchEvent

    data object LoadMore : ClubSearchEvent

    data object Retry : ClubSearchEvent

    data class Open(val club: String) : ClubSearchEvent

    /** Narrows to [sport], or back to any sport when it's the one already chosen or null. */
    data class SportChosen(val sport: String?) : ClubSearchEvent

    data class NearMeChanged(val on: Boolean) : ClubSearchEvent
}

/** What club search says (dev/shared-display-text). */
object ClubSearchTexts {
    /** The place chip's label: Near me, or Anywhere when it doesn't narrow by place. */
    fun place(nearMe: Boolean): AppText = AppText.named(if (nearMe) "club_search_near" else "club_search_anywhere")

    /** A sport chip's label. */
    fun sport(sport: String): AppText = AppText.Named("segment_sport_$sport", fallback = AppText.written(sport))

    /** What the page says before anything is searched; null once something is. */
    fun prompt(state: ClubSearchState): AppText? = if (state.searching) null else AppText.named("club_search_prompt")

    /** What an empty answer says, once something is searched. */
    fun empty(state: ClubSearchState): AppText? = if (state.searching) AppText.named("club_search_empty") else null

    /** How far a result's home is, for a search ranked Near me; null when it has no distance. */
    fun distance(club: ClubViewBasic, units: UnitSystem): AppText? = club.distance?.let { StatText.distance(it.toDouble(), units) }
}
