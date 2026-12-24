package io.github.solcott.activitytracker.app.explore

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.MapSegmentLine
import io.github.solcott.activitytracker.app.browse.BrowseList
import io.github.solcott.activitytracker.app.browse.BrowseSelection
import io.github.solcott.activitytracker.app.browse.MapBrowseState
import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.segment.BrowseFilter
import io.github.solcott.activitytracker.app.segment.BrowseSecondRow
import io.github.solcott.activitytracker.app.segment.BrowseSport
import io.github.solcott.activitytracker.app.segment.SegmentBrowseTexts
import io.github.solcott.activitytracker.app.segment.SnowKind
import io.github.solcott.activitytracker.app.segment.SurfaceClass
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.hasLoaded
import io.github.solcott.uistate.isLoading
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * The Explore tab (places/explore): every trail, road, dive site, crag, summit, pass, water spot and venue around somewhere, on a map that
 * fills the page and in one list over it, and those found by name.
 */
@CircuitSerializable(SessionScope::class) data object ExploreScreen : Screen

/**
 * An area's places, loaded: nearest the map's centre first, its [lifts] (drawn on the map only), and whether it holds more than were read
 * ([capped]).
 */
@Immutable
data class ExploreArea(
    val places: ImmutableList<FoundPlace> = persistentListOf(),
    val lifts: ImmutableList<MapSegmentLine> = persistentListOf(),
    val capped: Boolean = false,
)

@Immutable
data class ExploreState(
    /** The search box, the name search's scope, the map and where browsing started. */
    val browse: MapBrowseState,
    /** The kind chip chosen; null for All. */
    val kind: ExploreKind? = null,
    /** The sport, and its surface or kind of snow; they narrow the places only under [ExploreKind.TRAILS] ([offersFilters]). */
    val filter: BrowseFilter = BrowseFilter(),
    /** The area's places (ui/content-loading); nothing loads while there's no area, it's too wide, or a name is searched. */
    val area: ContentState<ExploreArea> = ContentState(ExploreArea()),
    /** Places named like the query, best match first; nothing loaded while the query is blank. */
    val results: PagedState<ExplorePlace, Unit>,
    /** The place chosen on the map or in the list, kept while the map moves off it; null with none, or with an amenity chosen. */
    val chosen: FoundPlace? = null,
    val eventSink: (ExploreEvent) -> Unit = {},
) : CircuitUiState {
    /** The area's places, nearest first: a copy Swift reads as an array, empty or not. */
    val areaPlaces: List<FoundPlace>
        get() = area.data.places.toList()

    /** Whether the area holds more places than were read. */
    val areaCapped: Boolean
        get() = area.data.capped

    /** The kind chips: All, then each [ExploreKind]. */
    val kindChips: List<ExploreChip.Kind>
        get() = ExploreChip.kinds.toList()

    /** Whether the Sport chip, and the one its sport adds, are offered. */
    val offersFilters: Boolean
        get() = kind == ExploreKind.TRAILS

    /** The Sport chip and, where the sport has one, the Surface or Snow type chip, each opening its choices; none but for trails. */
    val filterMenus: List<ExploreMenu>
        get() =
            if (!offersFilters) emptyList()
            else
                listOfNotNull(
                    ExploreMenu(
                        SegmentBrowseTexts.sportChipLabel(filter.sport),
                        SegmentBrowseTexts.chipSpoken(SegmentBrowseTexts.sportFilter, SegmentBrowseTexts.sportChip(filter.sport)),
                        narrows = filter.sport != null,
                        ExploreChip.sports,
                    ),
                    secondMenu(),
                )

    private fun secondMenu(): ExploreMenu? {
        val row = filter.secondRow
        val label = SegmentBrowseTexts.secondChipLabel(row, filter.snow, filter.surface)
        val name = SegmentBrowseTexts.secondFilter(row)
        if (label == null || name == null) return null
        val snow = row == BrowseSecondRow.SNOW
        val choice = if (snow) SegmentBrowseTexts.snowChoice(filter.snow) else SegmentBrowseTexts.surfaceChoice(filter.surface)
        return ExploreMenu(
            label,
            SegmentBrowseTexts.chipSpoken(name, choice),
            narrows = if (snow) filter.snow != null else filter.surface != null,
            if (snow) ExploreChip.snow else ExploreChip.surfaces,
        )
    }

    /** Whether [chip] is the chosen one of its row. */
    fun isChosen(chip: ExploreChip): Boolean =
        when (chip) {
            is ExploreChip.Kind -> chip.kind == kind
            is ExploreChip.Sport -> chip.sport == filter.sport
            is ExploreChip.Snow -> chip.snow == filter.snow
            is ExploreChip.Surface -> chip.surface == filter.surface
        }

    /**
     * The list's heading: "In this area · 12" over the area's places, with no number until they have loaded, "Results" over name results,
     * else none.
     */
    val heading: AppText?
        get() = MapBrowseTexts.heading(browse.listShows(), area.data.places.size.takeIf { area.hasLoaded })

    /**
     * Whether the listed area is loading again, which every move of the map does. It shows beside the heading, not over the rows, so they
     * stay where they are.
     */
    val areaRefreshing: Boolean
        get() = browse.listShows() == BrowseList.Area && area.hasLoaded && area.isLoading

    /** The card of the chosen place or amenity; null with none. */
    fun selection(units: UnitSystem): BrowseSelection? =
        browse.amenitySelection ?: chosen?.let { ExploreTexts.selection(it.place, it.metersAway, units) }

    /** Whether [place] is the chosen one, marked in the list. */
    fun isSelected(place: ExplorePlace): Boolean = browse.isSelected(place.key)

    /** The event for a tap on [place]'s row on a touch screen: it chooses the place, or opens it when it's chosen. */
    fun tapRowEvent(place: ExplorePlace): ExploreEvent = ExploreEvent.TapRow(place.key)

    /** The event for a click on [place]'s row with a pointer: opens its page. */
    fun openEvent(place: ExplorePlace): ExploreEvent = ExploreEvent.Open(place.key)

    /** The card's Open: opens the chosen place's page; null with none chosen. */
    val openSelectedEvent: ExploreEvent?
        get() = chosen?.let { ExploreEvent.Open(it.place.key) }
}

sealed interface ExploreEvent {
    /** Opens a place's page ([ExplorePlace.key]): a click on its row with a pointer, or its card's action. */
    data class Open(val uri: AtUri) : ExploreEvent

    /** A tap on a row on a touch screen: opens it when it's chosen, else chooses it, moving the map to it when none of it is in view. */
    data class TapRow(val uri: AtUri) : ExploreEvent

    /** Only places of [kind], or every kind when null. Drops the chosen place. */
    data class KindChanged(val kind: ExploreKind?) : ExploreEvent

    /** Only trails and roads of [sport]'s groups, or every group when null. Leaves the surface where the new sport has none. */
    data class SportChanged(val sport: BrowseSport?) : ExploreEvent

    /** Under snow, only [snow]'s kind, or all of them when null. */
    data class SnowChanged(val snow: SnowKind?) : ExploreEvent

    /** Only trails of [surface], or any surface when null. */
    data class SurfaceChanged(val surface: SurfaceClass?) : ExploreEvent

    /** Loads the next page of name results; ignored while a page is loading, after a failed page, or when there are no more. */
    data object LoadMore : ExploreEvent

    /** Loads again what failed: the area, the name search, or the page of results that failed. */
    data object Retry : ExploreEvent
}
