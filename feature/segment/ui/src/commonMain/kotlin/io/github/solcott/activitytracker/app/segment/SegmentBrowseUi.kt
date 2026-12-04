package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.browse.ValueParts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.BrowseSelectionCard
import io.github.solcott.activitytracker.app.ui.LoadMoreAtEnd
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MapBrowseAreaList
import io.github.solcott.activitytracker.app.ui.MapBrowseHeader
import io.github.solcott.activitytracker.app.ui.MapBrowseHeading
import io.github.solcott.activitytracker.app.ui.MapBrowseHover
import io.github.solcott.activitytracker.app.ui.MapBrowseLayout
import io.github.solcott.activitytracker.app.ui.MapBrowseListPosition
import io.github.solcott.activitytracker.app.ui.MapBrowseLocationRequest
import io.github.solcott.activitytracker.app.ui.MapBrowseMap
import io.github.solcott.activitytracker.app.ui.MapBrowseNameResults
import io.github.solcott.activitytracker.app.ui.MapBrowseRows
import io.github.solcott.activitytracker.app.ui.PlaceRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.areaRowsBefore
import io.github.solcott.activitytracker.app.ui.mapBrowseAreaRows
import io.github.solcott.activitytracker.app.ui.rememberMapBrowseHover
import io.github.solcott.activitytracker.app.ui.selectablePlace
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * Trails and roads around a place, and those found by name (segments/segment-browse), laid out by [MapBrowseLayout]. It has no bar of its
 * own: the Search tab hosts it. The row under a mouse pointer, in the list or as its line on the map, is this UI's own: highlighted on the
 * map and marked in the list while it's there.
 */
@CircuitInject(SegmentBrowseScreen::class, SessionScope::class)
@Composable
fun SegmentBrowseUi(state: SegmentBrowseState, modifier: Modifier = Modifier) {
    val browse = state.browse
    MapBrowseLocationRequest(browse)
    val listState = rememberLazyListState()
    val hover = rememberMapBrowseHover()
    val retry = { state.eventSink(SegmentBrowseEvent.Retry) }
    LoadMoreAtEnd(listState, browse.searchingNames && state.results.canLoadMore) { state.eventSink(SegmentBrowseEvent.LoadMore) }
    MapBrowseListPosition(
        browse,
        listState,
        firstResult = if (browse.searchingNames) state.results.items.firstOrNull()?.key?.value else null,
    ) { selected ->
        if (browse.searchingNames) state.results.items.indexOfFirst { it.key == selected }
        else
            state.area.data.rows
                .indexOfFirst { it.row.key == selected }
                .takeIf { it >= 0 }
                ?.let { it + areaRowsBefore(state.area.data.capped) } ?: -1
    }
    MapBrowseLayout(
        header = { MapBrowseHeader(browse, SegmentBrowseTexts.searchLabel) },
        heading = { BrowseHeading(state) },
        selection = {
            BrowseSelectionCard(
                state.selection(LocalUnitSystem.current),
                onClear = { browse.eventSink(browse.clearSelectionEvent) },
                onOpen = { state.openSelectedEvent?.let(state.eventSink) },
            )
        },
        map = { MapBrowseMap(browse, hover, it) },
        rows = { rowsModifier ->
            MapBrowseRows(
                browse,
                message = SegmentBrowseTexts::message,
                names = {
                    MapBrowseNameResults(
                        browse,
                        state.results,
                        UiError.Kind.SearchSegments,
                        onRetry = retry,
                        noResults = SegmentBrowseTexts.noResults(state),
                        listState = listState,
                        key = { it.key.value },
                    ) { row ->
                        BrowseRowItem(state, hover, row, SegmentBrowseTexts.details(row, LocalUnitSystem.current), away = null)
                    }
                },
                area = {
                    MapBrowseAreaList(state.area, UiError.Kind.LoadAreaSegments, retry, listState) { area ->
                        mapBrowseAreaRows(
                            area.rows,
                            area.capped,
                            SegmentBrowseTexts.capped,
                            SegmentBrowseTexts.noneHere,
                            key = { it.row.key.value },
                        ) { run ->
                            val units = LocalUnitSystem.current
                            BrowseRowItem(
                                state,
                                hover,
                                run.row,
                                SegmentBrowseTexts.line(run, units),
                                SegmentBrowseTexts.awayParts(run.metersAway, units),
                            )
                        }
                    }
                },
                modifier = rowsModifier,
            )
        },
        modifier = modifier,
    )
}

/**
 * The list's heading ("In this area · 12", "Results") with the Sport menu chip and, under the sports that have one, the Surface or Snow
 * menu chip trailing on its line, each saying its value and filled while it narrows the list (segments/segment-browse).
 */
@Composable
private fun BrowseHeading(state: SegmentBrowseState) {
    MapBrowseHeading(state.heading) {
        MenuChip(state, state.sportChipLabel, state.sportChipSpoken, state.sportChipNarrows, state.sportChips)
        val second = state.secondChipLabel
        val spoken = state.secondChipSpoken
        if (second != null && spoken != null && state.secondChips.isNotEmpty()) {
            MenuChip(state, second, spoken, state.secondRowNarrows, state.secondChips)
        }
    }
}

/** A menu chip labelled [label], read as [spoken], filled while it [narrows], whose menu holds [chips], the chosen one checked. */
@Composable
private fun MenuChip(state: SegmentBrowseState, label: AppText, spoken: AppText, narrows: Boolean, chips: ImmutableList<BrowseChip>) {
    AppMenuChip(
        label.string(),
        selected = narrows,
        contentDescription = spoken.string(),
        items =
            chips
                .map { chip -> AppMenuItem(chip.label.string(), checked = state.isChosen(chip)) { state.eventSink(chip.event) } }
                .toImmutableList(),
    )
}

/**
 * A row (segments/segment-browse): a trail or road, or a segment group on none, as a place row (DESIGN.md "Place row"): its swatch, name,
 * the [line] of what it is, and how far [away] an area row is trailing, selected, hovered and opened by its key ([selectablePlace]).
 */
@Composable
private fun BrowseRowItem(state: SegmentBrowseState, hover: MapBrowseHover, row: BrowseRow, line: AppText, away: ValueParts?) {
    PlaceRow(
        SegmentBrowseTexts.name(row),
        line,
        Modifier.selectablePlace(
            key = row.key.value,
            selected = state.isSelected(row),
            hover = hover,
            onTap = { state.eventSink(state.tapRowEvent(row)) },
            onOpen = { state.eventSink(state.openEvent(row)) },
        ),
        mark = BrowseMark.Line(row.rating),
        value = away,
    )
}
