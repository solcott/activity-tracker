package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.browse.ValueParts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.BrowseSelectionCard
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MapBrowseAreaList
import io.github.solcott.activitytracker.app.ui.MapBrowseHeader
import io.github.solcott.activitytracker.app.ui.MapBrowseHeading
import io.github.solcott.activitytracker.app.ui.MapBrowseHover
import io.github.solcott.activitytracker.app.ui.MapBrowseLayout
import io.github.solcott.activitytracker.app.ui.MapBrowseMap
import io.github.solcott.activitytracker.app.ui.MapBrowseNameResults
import io.github.solcott.activitytracker.app.ui.MapBrowseRows
import io.github.solcott.activitytracker.app.ui.PlaceRow
import io.github.solcott.activitytracker.app.ui.mapBrowseAreaRows
import io.github.solcott.activitytracker.app.ui.rememberMapBrowseHover
import io.github.solcott.activitytracker.app.ui.rememberMapBrowseList
import io.github.solcott.activitytracker.app.ui.selectablePlace
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.currentName

/**
 * Dive sites around a place and sites found by name (dive-sites/site-browse), laid out by [MapBrowseLayout] as segment browse is. It has no
 * bar of its own: the Search tab hosts it. The site under a mouse pointer, in a row or on the map, is this UI's own: highlighted on the map
 * and marked in the list while it's there.
 */
@CircuitInject(SiteBrowseScreen::class, SessionScope::class)
@Composable
fun SiteBrowseUi(state: SiteBrowseState, modifier: Modifier = Modifier) {
    val browse = state.browse
    val hover = rememberMapBrowseHover()
    val retry = { state.eventSink(SiteBrowseEvent.Retry) }
    val listState =
        rememberMapBrowseList(
            browse,
            state.results,
            resultKey = { it.uri },
            area = state.area.data.sites,
            areaCapped = state.area.data.capped,
            areaKey = { it.site.uri },
        ) {
            state.eventSink(SiteBrowseEvent.LoadMore)
        }
    MapBrowseLayout(
        header = { MapBrowseHeader(browse, SiteBrowseTexts.searchLabel) },
        heading = { MapBrowseHeading(state.heading) },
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
                message = SiteBrowseTexts::message,
                names = {
                    MapBrowseNameResults(
                        browse,
                        state.results,
                        UiError.Kind.SearchDiveSites,
                        onRetry = retry,
                        noResults = SiteBrowseTexts.noResults(state),
                        listState = listState,
                        key = { it.uri.value },
                    ) { site ->
                        SiteRow(state, hover, site, away = null)
                    }
                },
                area = {
                    MapBrowseAreaList(state.area, UiError.Kind.LoadAreaDiveSites, retry, listState) { area ->
                        mapBrowseAreaRows(
                            area.sites,
                            area.capped,
                            SiteBrowseTexts.capped,
                            SiteBrowseTexts.noneHere,
                            key = { it.site.uri.value },
                        ) { browsed ->
                            SiteRow(state, hover, browsed.site, SiteBrowseTexts.awayParts(browsed.metersAway, LocalUnitSystem.current))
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
 * A site as a place row (DESIGN.md "Place row"): its violet ring, current name and radius, and how far [away] an area site is trailing,
 * selected and opened as segment browse's rows are.
 */
@Composable
private fun SiteRow(state: SiteBrowseState, hover: MapBrowseHover, site: SiteView, away: ValueParts?) {
    PlaceRow(
        AppText.written(site.currentName),
        SiteBrowseTexts.line(site, LocalUnitSystem.current),
        Modifier.selectablePlace(
            key = site.uri.value,
            selected = state.isSelected(site),
            hover = hover,
            onTap = { state.eventSink(state.tapRowEvent(site)) },
            onOpen = { state.eventSink(state.openEvent(site)) },
        ),
        mark = BrowseMark.Site,
        value = away,
    )
}
