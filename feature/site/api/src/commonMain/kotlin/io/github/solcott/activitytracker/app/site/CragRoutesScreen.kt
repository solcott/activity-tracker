package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.segment.RouteBand
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.RouteView
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteClimbing
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.pagedStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Every route at the crag [crag] (climbing/route-records), easiest first under grade-band headings, a page at a time, with a name search
 * and, at a crag of two or more styles, style chips. [cragName] titles it until the crag loads; a link leaves it out.
 */
@CircuitSerializable(SessionScope::class) data class CragRoutesScreen(val crag: String, val cragName: String? = null) : Screen

@Immutable
data class CragRoutesState(
    /** The crag's routes of the chosen [style], a page at a time, with its style counts and total as metadata. */
    val routes: PagedState<RouteView, CragRoutesSummary> = pagedStateOf(),
    /** The crag's climbing, whose grade system the bands follow; null until the crag loads. */
    val climbing: SiteClimbing? = null,
    /** The crag's name. */
    val cragName: String = "",
    /** The style chosen by a chip; null for All. */
    val style: String? = null,
    /** The name search; at 2 characters or more it lists matches at the crag in place of the bands. */
    val query: TextFieldState = textFieldStateOf(),
    /** The search's matches at the crag, or null while the query is too short to search. */
    val results: ContentState<ImmutableList<RouteView>>? = null,
    val eventSink: (CragRoutesEvent) -> Unit = {},
) : CircuitUiState {
    /** "Routes at Left Flank". */
    val title: AppText
        get() = CragRouteTexts.title(cragName)

    /** The loaded routes under their grade bands. */
    val bands: ImmutableList<RouteBand>
        get() = CragRouteTexts.bands(routes.items, climbing)

    /** The style chips, empty at a crag of one style. */
    val chips: ImmutableList<StyleChip>
        get() = routes.meta?.chips ?: persistentListOf()

    fun isChosen(chip: StyleChip): Boolean = chip.style == style

    /** The served route a band's row came from, for its best result and ascents. */
    fun viewOf(route: RouteViewBasic): RouteView? = CragRouteTexts.viewOf(routes.items, route)

    /** Whether the search's results show in place of the bands. */
    val searching: Boolean
        get() = results != null

    /** [results]' routes, empty until they load. */
    val shownResults: ImmutableList<RouteView>
        get() = results?.data ?: persistentListOf()

    /** [shownResults] as a plain list, a copy, for Swift. */
    val shownResultList: List<RouteView>
        get() = shownResults.toList()

    /** Whether the search answered with nothing: "No routes match", once it isn't loading. */
    val noResults: Boolean
        get() = results?.let { it.data.isEmpty() && it.status !is LoadStatus.Loading } == true

    companion object {
        /** The fewest characters a search is sent with. */
        const val MIN_QUERY = 2

        /** Only [routes] at [crag], in their order. */
        fun atCrag(routes: List<RouteView>, crag: String): ImmutableList<RouteView> =
            routes.filter { it.crag.uri.value == crag }.toImmutableList()
    }
}

sealed interface CragRoutesEvent {
    data object Back : CragRoutesEvent

    /** Loads the routes again after they failed. */
    data object Retry : CragRoutesEvent

    /** Sends the name search again after it failed. */
    data object RetrySearch : CragRoutesEvent

    data object LoadMore : CragRoutesEvent

    /** Shows [style]'s routes, or every style's for null. */
    data class StyleChosen(val style: String?) : CragRoutesEvent

    data class OpenRoute(val route: RouteViewBasic) : CragRoutesEvent
}
