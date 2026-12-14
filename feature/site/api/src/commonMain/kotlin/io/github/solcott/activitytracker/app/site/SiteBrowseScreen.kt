package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.browse.BrowseSelection
import io.github.solcott.activitytracker.app.browse.MapBrowseState
import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.PagedState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Dive sites around a place on a map and in a list, and sites found by name (sites/site-browse). The Search tab shows it as its Dive sites
 * mode. Web has no map, so it finds sites by name only.
 */
@CircuitSerializable(SessionScope::class) data object SiteBrowseScreen : Screen

/** A site in the area's list: the site, and how far its centre is from the map's centre, in metres. */
@Immutable data class BrowsedSite(val site: SiteView, val metersAway: Int)

/** An area's sites, loaded: nearest the map's centre first, and whether it holds more than were read ([capped]). */
@Immutable data class SiteArea(val sites: ImmutableList<BrowsedSite> = persistentListOf(), val capped: Boolean = false)

@Immutable
data class SiteBrowseState(
    /** The search box, the name search's scope, the map and where browsing started, as segment browse has them too. */
    val browse: MapBrowseState,
    /** The area's sites (ui/content-loading); nothing loads while there's no area, it's too wide, or a name is searched. */
    val area: ContentState<SiteArea> = ContentState(SiteArea()),
    /** Sites named like the query, best match first; nothing loaded while the query is blank. */
    val results: PagedState<SiteView, Unit>,
    val eventSink: (SiteBrowseEvent) -> Unit = {},
) : CircuitUiState {
    /** The area's sites, nearest first: a copy Swift reads as an array, empty or not. */
    val areaSites: List<BrowsedSite>
        get() = area.data.sites.toList()

    /** Whether the area holds more sites than were read. */
    val areaCapped: Boolean
        get() = area.data.capped

    /** The list's heading: "In this area · 3" over the area's sites, "Results" over name results, else none. */
    val heading: AppText?
        get() = MapBrowseTexts.heading(browse.listShows(), area.data.sites.size)

    /** The card pinned over the list while a loaded site or an amenity is selected; null with none. */
    // An amenity tapped on the map pins the card's amenity form (places/amenities).
    fun selection(units: UnitSystem): BrowseSelection? = browse.amenitySelection ?: rowSelection(units)

    private fun rowSelection(units: UnitSystem): BrowseSelection? {
        val selected = browse.selected ?: return null
        return if (browse.searchingNames) {
            results.items.firstOrNull { it.uri == selected }?.let { SiteBrowseTexts.selection(it, null, units) }
        } else {
            area.data.sites.firstOrNull { it.site.uri == selected }?.let { SiteBrowseTexts.selection(it.site, it.metersAway, units) }
        }
    }

    /** Whether [site] is the one tapped on the map, or its row on a touch screen, marked in the list. */
    fun isSelected(site: SiteView): Boolean = browse.isSelected(site.uri)

    /** The event for a tap on [site]'s row on a touch screen: it selects the row, or opens it when it's selected. */
    fun tapRowEvent(site: SiteView): SiteBrowseEvent = SiteBrowseEvent.TapRow(site.uri)

    /** The event for a click on [site]'s row with a pointer: opens it. */
    fun openEvent(site: SiteView): SiteBrowseEvent = SiteBrowseEvent.Open(site.uri)

    /** The pinned card's Open: opens the selected site, as a second tap on its row does; null with none selected. */
    val openSelectedEvent: SiteBrowseEvent?
        get() = browse.selected?.let(SiteBrowseEvent::Open)
}

sealed interface SiteBrowseEvent {
    data object Back : SiteBrowseEvent

    /** Opens the site's page: a click on its row with a pointer. */
    data class Open(val uri: AtUri) : SiteBrowseEvent

    /**
     * A tap on a site's row on a touch screen: opens its page when it's selected, else selects it, moving the map to show it when it's out
     * of view.
     */
    data class TapRow(val uri: AtUri) : SiteBrowseEvent

    /** Loads the next page of name results; ignored while a page is loading, after a failed page, or when there are no more. */
    data object LoadMore : SiteBrowseEvent

    /** Loads again what failed: the area, the name search, or the page of results that failed. */
    data object Retry : SiteBrowseEvent
}
