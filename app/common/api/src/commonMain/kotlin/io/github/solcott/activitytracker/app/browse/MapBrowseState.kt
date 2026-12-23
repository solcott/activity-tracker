package io.github.solcott.activitytracker.app.browse

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.MapCameraRequest
import io.github.solcott.activitytracker.app.MapSegmentLine
import io.github.solcott.activitytracker.app.MapViewport
import io.github.solcott.activitytracker.app.SegmentsMap
import io.github.solcott.activitytracker.app.amenity.AmenityMark
import io.github.solcott.activitytracker.app.amenity.AmenityRow
import io.github.solcott.activitytracker.app.amenity.AmenityTexts
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.textfield.TextFieldState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Where a name search looks: only what crosses the map's area, or everywhere. */
enum class NameScope {
    ThisArea,
    Everywhere,
}

/** How browsing starts before the athlete moves the map. */
enum class BrowseStart {
    /** Finding where to open: asking for or waiting on a location, or reading the latest activity. */
    Locating,

    /** The map was moved where it should open, or the athlete moved it. */
    Placed,

    /** No location and no activity with a map: the screen asks the athlete to move the map or search. */
    Nowhere,
}

/** What a map browse screen's list shows: name results, why there is nothing in the area yet, or the area's items. */
enum class BrowseList {
    /** A name is searched: its results. */
    Names,

    /** Finding where to open. */
    Locating,

    /** No location and no activity with a map: move the map or search. */
    Nowhere,

    /** The map shows more than is searched over. */
    TooWide,

    /** The area's items. */
    Area,
}

/**
 * What Explore (places/explore) shows of its map and name search, whatever it lists: the search box, the name search's scope, the map's
 * area and lines, where browsing started, the item tapped on the map and where the map should move. A sub-state of the screen's state with
 * its own sink, which the presenter's `MapBrowse` fills.
 */
@Immutable
data class MapBrowseState(
    /** The search box. A name search runs once typing pauses; blank browses the area. */
    val query: TextFieldState,
    /** Where a name search looks; only offered while [hasArea]. */
    val scope: NameScope = NameScope.ThisArea,
    /** Whether a map reported an area; until one has, a name search looks everywhere. */
    val hasArea: Boolean = false,
    /** The map shows more than is searched over, so nothing is listed until the athlete zooms in. */
    val tooWide: Boolean = false,
    /** How browsing started; [BrowseStart.Locating] until the map has somewhere to be. */
    val start: BrowseStart = BrowseStart.Locating,
    /** The lines the map draws: the area's items, or the name results. */
    val mapLines: ImmutableList<MapSegmentLine> = persistentListOf(),
    /** The marks the map draws at its places that have one, a site's kind on its swatch; the [selected] one always shows. */
    val placeMarks: ImmutableList<MapPlaceMark> = persistentListOf(),
    /** The item tapped on the map, or its row on a touch screen, marked in the list. */
    val selected: AtUri? = null,
    /** Where the map should move (a place to open at, or a selected row's line to frame); a new [MapCameraRequest.id] moves it once. */
    val camera: MapCameraRequest? = null,
    /**
     * The platform has a location and its permission hasn't been asked for yet: the UI asks, then sends [MapBrowseEvent.PermissionResult].
     */
    val askLocation: Boolean = false,
    /** The location may be read, so the map offers Recenter ([MapBrowseEvent.Recenter]) on its trailing edge. */
    val offersRecenter: Boolean = false,
    /**
     * The area's amenities of the screen's kinds while the map shows at most 0.05 degrees a side (places/amenities): drawn as marks only,
     * never listed or counted. Empty when zoomed out, before they load or when they failed to.
     */
    val amenities: ImmutableList<AmenityRow> = persistentListOf(),
    /** The amenity tapped on the map ([AmenityRow.id]), pinned in the card's amenity form; never at once with [selected]. */
    val selectedAmenity: String? = null,
    val eventSink: (MapBrowseEvent) -> Unit = {},
) {
    /** Whether a name is being searched rather than the area browsed. */
    val searchingNames: Boolean
        get() = query.text.isNotBlank()

    /** The searched name as the results' messages quote it. */
    val nameQuery: String
        get() = query.text.trim().toString()

    /** Whether This area and Everywhere are offered: while a name is searched over a map's area. */
    val offersScope: Boolean
        get() = hasArea && searchingNames

    /**
     * Whether no name match offers Search everywhere: when This area was searched. Zoomed out too far, This area already searched
     * everywhere, so there's nowhere wider to offer.
     */
    val offersSearchEverywhere: Boolean
        get() = hasArea && scope == NameScope.ThisArea && !tooWide

    /** What the list shows. */
    fun listShows(): BrowseList =
        when {
            searchingNames -> BrowseList.Names
            start == BrowseStart.Locating -> BrowseList.Locating
            start == BrowseStart.Nowhere -> BrowseList.Nowhere
            tooWide -> BrowseList.TooWide
            else -> BrowseList.Area
        }

    /** Whether [uri] is the item tapped on the map (or its row on a touch screen), marked in the list. */
    fun isSelected(uri: AtUri): Boolean = uri == selected

    /** The event for a tap on the map that found the item [uri] (a line's URI as the map holds it), or none. */
    fun selectEvent(uri: String?): MapBrowseEvent = MapBrowseEvent.Select(uri?.let(::AtUri))

    /** The pinned card's clear button: nothing selected, in the list or on the map. */
    val clearSelectionEvent: MapBrowseEvent
        get() = MapBrowseEvent.Select(null)

    /** The amenity marks the map draws, the pinned one flagged ([AmenityMark.drawnAtZoom] says which show at a zoom). */
    val amenityMarks: ImmutableList<AmenityMark> =
        amenities.map { AmenityMark(it.id, it.glyph, it.point, it.id == selectedAmenity, it.numeral, it.whitewaterClass) }.toImmutableList()

    /** [amenityMarks] as a list Swift reads. */
    val shownAmenityMarks: List<AmenityMark>
        get() = amenityMarks.toList()

    /** [placeMarks] as a list Swift reads. */
    val shownPlaceMarks: List<MapPlaceMark>
        get() = placeMarks.toList()

    /** The amenity pinned, or null with none. */
    val pinnedAmenity: AmenityRow?
        get() = selectedAmenity?.let { id -> amenities.firstOrNull { it.id == id } }

    /** The pinned card in its amenity form while an amenity is pinned; null otherwise. A screen's own selection comes after it. */
    val amenitySelection: BrowseSelection?
        get() = pinnedAmenity?.let(AmenityTexts::selection)

    /** The event for a tap on the amenity mark [id], or null for a tap away from every mark: pins it, or unpins it when pinned. */
    fun selectAmenityEvent(id: String?): MapBrowseEvent = MapBrowseEvent.SelectAmenity(id)

    /** The map's lines in drawing order with the selected one highlighted, and what a tap selects. */
    val segmentsMap: SegmentsMap
        get() = SegmentsMap.of(mapLines, selected?.value)

    /** [segmentsMap] with [hovered], the line under the pointer in a row or on the map (a UI's own state), highlighted too. */
    fun segmentsMap(hovered: String?): SegmentsMap = SegmentsMap.of(mapLines, selected?.value, hovered)
}

/** A place's [mark] on the map at [point] (places/explore), chosen by its [uri] as its line is. */
@Immutable data class MapPlaceMark(val uri: String, val point: GeoPoint, val mark: BrowseMark)

/** What a map browse screen's map and search controls change, which `MapBrowse` handles alone. */
sealed interface MapBrowseEvent {
    /** The map stopped moving and shows [viewport]. */
    data class ViewportChanged(val viewport: MapViewport) : MapBrowseEvent

    /** The answer to the location permission request [MapBrowseState.askLocation] asked for. */
    data class PermissionResult(val granted: Boolean) : MapBrowseEvent

    /** A tap on an item's line on the map, or null for a tap away from every line (which also unpins an amenity). */
    data class Select(val uri: AtUri?) : MapBrowseEvent

    /** A tap on an amenity's mark ([AmenityRow.id]): pins it, unpinning any row; again, or null, unpins it (places/amenities). */
    data class SelectAmenity(val id: String?) : MapBrowseEvent

    data class ScopeChanged(val scope: NameScope) : MapBrowseEvent

    /** Searches the same name everywhere after nothing matched in this area. */
    data object SearchEverywhere : MapBrowseEvent

    /** Moves the map to where the athlete is now ([MapBrowseState.offersRecenter]). */
    data object Recenter : MapBrowseEvent
}
