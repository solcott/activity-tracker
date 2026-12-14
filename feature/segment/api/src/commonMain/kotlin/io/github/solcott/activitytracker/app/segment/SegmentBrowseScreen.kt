package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.MapSegmentLine
import io.github.solcott.activitytracker.app.browse.BrowseSelection
import io.github.solcott.activitytracker.app.browse.MapBrowseState
import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.PagedState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Trails and roads around a place on a map and in a list, and those found by name (segments/segment-browse), each with the segments on it;
 * a segment group on no trail or road is a row of its own. The Search tab shows it as its Trails & roads mode. Web has no map, so it
 * browses by name only.
 */
@CircuitSerializable(SessionScope::class) data object SegmentBrowseScreen : Screen

/** A row of the area's list, and how far its nearest segment in the area comes to the map's centre, in metres. */
@Immutable data class BrowsedRow(val row: BrowseRow, val metersAway: Int)

/**
 * An area's rows, loaded: its trails, roads and loose segment groups ([rows]) nearest the map's centre first, its [lifts] (drawn on the map
 * only), and whether it holds more segments than were read ([capped]).
 */
@Immutable
data class AreaRuns(
    val rows: ImmutableList<BrowsedRow> = persistentListOf(),
    val lifts: ImmutableList<MapSegmentLine> = persistentListOf(),
    val capped: Boolean = false,
)

@Immutable
data class SegmentBrowseState(
    /** The search box, the name search's scope, the map and where browsing started, as dive site browse has them too. */
    val browse: MapBrowseState,
    /** The sport chip: only its groups; null (All) for every group. */
    val sport: BrowseSport? = null,
    /** Under [BrowseSport.SNOW], only this kind of snow; null for all three. */
    val snow: SnowKind? = null,
    /** Under a sport the surface row shows for, only trails of this surface; null for any, trails of unknown surface included. */
    val surface: SurfaceClass? = null,
    /** The area's segments (ui/content-loading); nothing loads while there's no area, it's too wide, or a name is searched. */
    val area: ContentState<AreaRuns> = ContentState(AreaRuns()),
    /** Trails, roads and loose segment groups found by the query, best match first; nothing loaded while the query is blank. */
    val results: PagedState<BrowseRow, Unit>,
    val eventSink: (SegmentBrowseEvent) -> Unit = {},
) : CircuitUiState {
    /** The area's rows, nearest first: a copy Swift reads as an array, empty or not. */
    val areaRows: List<BrowsedRow>
        get() = area.data.rows.toList()

    /** Whether the area holds more segments than were read. */
    val areaCapped: Boolean
        get() = area.data.capped

    /** The sport chips: All, then each [BrowseSport]. */
    val sportChips: ImmutableList<BrowseChip>
        get() = SPORT_CHIPS

    /** The row of choices under the sport chips. */
    val secondRow: BrowseSecondRow
        get() = sport?.secondRow ?: BrowseSecondRow.SURFACE

    /** The chips of [secondRow]: Any surface and each [SurfaceClass], All and each [SnowKind], or none. */
    val secondChips: ImmutableList<BrowseChip>
        get() =
            when (secondRow) {
                BrowseSecondRow.SURFACE -> SURFACE_CHIPS
                BrowseSecondRow.SNOW -> SNOW_CHIPS
                BrowseSecondRow.NONE -> persistentListOf()
            }

    /** Whether [chip] is the chosen one of its row. */
    fun isChosen(chip: BrowseChip): Boolean =
        when (chip) {
            is BrowseChip.Sport -> chip.sport == sport
            is BrowseChip.Snow -> chip.snow == snow
            is BrowseChip.Surface -> chip.surface == surface
        }

    /** Whether the second row narrows the list, for a native menu chip drawn filled. */
    val secondRowNarrows: Boolean
        get() = if (secondRow == BrowseSecondRow.SNOW) snow != null else surface != null

    /** The Sport chip's label: "Sport" at All, else the chosen sport. */
    val sportChipLabel: AppText
        get() = SegmentBrowseTexts.sportChipLabel(sport)

    /** The Sport chip as a screen reader names it ("Sport: Ride"). */
    val sportChipSpoken: AppText
        get() = SegmentBrowseTexts.chipSpoken(SegmentBrowseTexts.sportFilter, SegmentBrowseTexts.sportChip(sport))

    /** The second chip's label ("Surface", "Paved", "Snow", "Nordic"); null where the chosen sport has none. */
    val secondChipLabel: AppText?
        get() = SegmentBrowseTexts.secondChipLabel(secondRow, snow, surface)

    /** The second chip as a screen reader names it ("Surface: Any surface"); null where there's none. */
    val secondChipSpoken: AppText?
        get() =
            SegmentBrowseTexts.secondFilter(secondRow)?.let { filter ->
                val choice =
                    if (secondRow == BrowseSecondRow.SNOW) SegmentBrowseTexts.snowChoice(snow)
                    else SegmentBrowseTexts.surfaceChoice(surface)
                SegmentBrowseTexts.chipSpoken(filter, choice)
            }

    /** Whether the Sport chip narrows the list, drawn filled. */
    val sportChipNarrows: Boolean
        get() = sport != null

    /** The list's heading: "In this area · 12" over the area's rows, "Results" over name results, else none. */
    val heading: AppText?
        get() = MapBrowseTexts.heading(browse.listShows(), area.data.rows.size)

    /** The card pinned over the list while a loaded row or an amenity is selected; null with none. */
    // An amenity tapped on the map pins the card's amenity form (places/amenities).
    fun selection(units: UnitSystem): BrowseSelection? = browse.amenitySelection ?: rowSelection(units)

    private fun rowSelection(units: UnitSystem): BrowseSelection? {
        val selected = browse.selected ?: return null
        return if (browse.searchingNames) {
            results.items.firstOrNull { it.key == selected }?.let { SegmentBrowseTexts.selection(it, null, units) }
        } else {
            area.data.rows.firstOrNull { it.row.key == selected }?.let { SegmentBrowseTexts.selection(it.row, it.metersAway, units) }
        }
    }

    /** The `SegmentSportGroup`s browsed, in order; null for every group. */
    val groups: List<String>?
        get() = groupsOf(sport, snow)

    companion object {
        private val SPORT_CHIPS = (listOf(null) + BrowseSport.entries).map(BrowseChip::Sport).toImmutableList()
        private val SNOW_CHIPS = (listOf(null) + SnowKind.entries).map(BrowseChip::Snow).toImmutableList()
        private val SURFACE_CHIPS = (listOf(null) + SurfaceClass.entries).map(BrowseChip::Surface).toImmutableList()

        /** The `SegmentSportGroup`s [sport] and, under snow, [snow] browse; null for every group. */
        fun groupsOf(sport: BrowseSport?, snow: SnowKind?): List<String>? =
            if (sport == BrowseSport.SNOW && snow != null) listOf(snow.group) else sport?.groups
    }

    /** Whether [row] is the one selected ([BrowseRow.key]), marked in the list. */
    fun isSelected(row: BrowseRow): Boolean = browse.isSelected(row.key)

    /** The event for a tap on [row] on a touch screen: it selects the row, or opens it when it's selected. */
    fun tapRowEvent(row: BrowseRow): SegmentBrowseEvent = SegmentBrowseEvent.TapRow(row.key)

    /** The event for a click on [row] with a pointer: opens its Trail page, or its segment group's segment. */
    fun openEvent(row: BrowseRow): SegmentBrowseEvent = SegmentBrowseEvent.Open(row.key)

    /** The pinned card's Open: opens the selected row, as a second tap on it does; null with none selected. */
    val openSelectedEvent: SegmentBrowseEvent?
        get() = browse.selected?.let(SegmentBrowseEvent::Open)
}

sealed interface SegmentBrowseEvent {
    data object Back : SegmentBrowseEvent

    /** Opens a row ([BrowseRow.key]): a path's Trail page, or a segment's page. A click on its row with a pointer. */
    data class Open(val uri: AtUri) : SegmentBrowseEvent

    /**
     * A tap on a row on a touch screen: opens it when it's selected, else selects it, moving the map to show its line when none of it is in
     * view.
     */
    data class TapRow(val uri: AtUri) : SegmentBrowseEvent

    /** Only segments of [sport]'s groups, or every group when null. Leaves the surface where the new sport has no surface row. */
    data class SportChanged(val sport: BrowseSport?) : SegmentBrowseEvent

    /** Under snow, only [snow]'s kind, or all three when null. */
    data class SnowChanged(val snow: SnowKind?) : SegmentBrowseEvent

    /** Only trails of [surface], or any surface when null. */
    data class SurfaceChanged(val surface: SurfaceClass?) : SegmentBrowseEvent

    /** Loads the next page of name results; ignored while a page is loading, after a failed page, or when there are no more. */
    data object LoadMore : SegmentBrowseEvent

    /** Loads again what failed: the area, the name search, or the page of results that failed. */
    data object Retry : SegmentBrowseEvent
}
