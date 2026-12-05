package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import com.slack.circuit.subcircuit.SubCircuitOuterEvent
import com.slack.circuit.subcircuit.SubCircuitUiState
import com.slack.circuit.subcircuit.SubScreen
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.uistate.PagedState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * Club search as a page of its own (clubs/club-search), for its link and anywhere that opens search directly: the same Discover sub-screen
 * the Clubs tab draws ([ClubDiscoverSubScreen]), under a back bar.
 */
@CircuitSerializable(SessionScope::class) data object ClubSearchScreen : Screen

@Immutable
data class ClubSearchState(
    /** The search itself, which this page only places. */
    val discover: ClubDiscoverSubScreen = ClubDiscoverSubScreen(focusOnOpen = true),
    val eventSink: (ClubSearchEvent) -> Unit = {},
) : CircuitUiState

sealed interface ClubSearchEvent {
    data object Back : ClubSearchEvent

    /** Opens [club]'s page, from a result. */
    data class Open(val club: String) : ClubSearchEvent

    /** Opens Create club, from the end of the results. */
    data object Create : ClubSearchEvent
}

/**
 * Club search (clubs/club-search, design D5 of redesign-clubs-home): public, listed clubs by name or handle, narrowed to a sport, nearest
 * first with Near me. The Clubs tab's Discover view and [ClubSearchScreen] both draw it, so search has one presenter and one UI. Its field
 * takes the focus when first shown if [focusOnOpen].
 */
@Immutable data class ClubDiscoverSubScreen(val focusOnOpen: Boolean = false) : SubScreen<ClubDiscoverOuterEvent>

/** What Discover asks of the page around it: to open a club, or Create club. */
sealed interface ClubDiscoverOuterEvent : SubCircuitOuterEvent {
    data class Open(val club: String) : ClubDiscoverOuterEvent

    data object Create : ClubDiscoverOuterEvent
}

@Immutable
data class ClubDiscoverState(
    /** The search box. The search runs once typing pauses. */
    val query: TextFieldState,
    /** Matches for what was last searched, kept under a refresh while a new search's first page loads (ui/content-loading). */
    val results: PagedState<ClubViewBasic, Unit>,
    /** The one sport group the results are narrowed to, or null for any. */
    val sport: String? = null,
    /** Results nearest first, from where the athlete's latest mapped activity started. On by default when it's offered. */
    val nearMe: Boolean = false,
    /** Whether Near me is offered: the app knows where the athlete goes. */
    val offersNearMe: Boolean = false,
    /** Whether Create club follows the results: not for a session that must sign in again first. */
    val canCreate: Boolean = true,
    /** Whether the field takes the focus when first shown. */
    val focusOnOpen: Boolean = false,
    val eventSink: (ClubDiscoverEvent) -> Unit = {},
) : SubCircuitUiState {
    /** The sport chips, in the app's order, as sport-group tokens. */
    val sports: ImmutableList<String>
        get() = SegmentSportGroup.all.toImmutableList()

    /** Whether anything is searched (a name, a sport or Near me); with nothing, the view says what it searches. */
    val searching: Boolean
        get() = query.text.isNotBlank() || sport != null || nearMe

    /** Whether the results are ranked by distance, so each row says how far away its club is. */
    val ranked: Boolean
        get() = nearMe
}

sealed interface ClubDiscoverEvent {
    data object LoadMore : ClubDiscoverEvent

    data object Retry : ClubDiscoverEvent

    data class Open(val club: String) : ClubDiscoverEvent

    data object Create : ClubDiscoverEvent

    /** Narrows to [sport]. */
    data class SportChosen(val sport: String) : ClubDiscoverEvent

    /** Back to any sport. */
    data object ClearSport : ClubDiscoverEvent

    data class NearMeChanged(val on: Boolean) : ClubDiscoverEvent
}

/** What club search says (dev/shared-display-text). */
object ClubSearchTexts {
    /** The place chip's label: Near me, or Anywhere when it doesn't narrow by place. */
    fun place(nearMe: Boolean): AppText = AppText.named(if (nearMe) "club_search_near" else "club_search_anywhere")

    /** A sport chip's label. */
    fun sport(sport: String): AppText = AppText.Named("segment_sport_$sport", fallback = AppText.written(sport))

    /** A sport choice's name: the sport's ([sport]), or "Any sport" for null, which doesn't narrow by sport. */
    fun sportChoice(sport: String?): AppText = sport?.let(::sport) ?: AppText.named("club_search_any_sport")

    /** What the view says before anything is searched; null once something is. */
    fun prompt(state: ClubDiscoverState): AppText? = if (state.searching) null else AppText.named("club_search_prompt")

    /** What an empty answer says, once something is searched. */
    fun empty(state: ClubDiscoverState): AppText? = if (state.searching) AppText.named("club_search_empty") else null

    /**
     * The results' heading with their count of what's loaded: "Near you (n)" with Near me and no query, else "Clubs (n)"; null before
     * anything is searched and while nothing is listed.
     */
    fun heading(state: ClubDiscoverState): AppText? {
        val count = state.results.items.size
        if (!state.searching || count == 0) return null
        val name = if (state.nearMe && state.query.text.isBlank()) "club_search_near_heading" else "club_search_clubs_heading"
        return AppText.named(name, AppText.whole(count))
    }

    /** A result's muted line: its sports, its distance when ranked by it, its member count and how to join (`ClubRowTexts.rowLine`). */
    fun rowLine(state: ClubDiscoverState, club: ClubViewBasic, units: UnitSystem): AppText =
        ClubRowTexts.rowLine(club, ClubRowKind.Result, units, state.ranked)
}
