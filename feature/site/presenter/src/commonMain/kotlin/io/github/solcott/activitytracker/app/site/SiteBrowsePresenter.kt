package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.MapSegmentLine
import io.github.solcott.activitytracker.app.MapViewport
import io.github.solcott.activitytracker.app.browse.BrowseAmenityKinds
import io.github.solcott.activitytracker.app.browse.areaAmenities
import io.github.solcott.activitytracker.app.browse.areaContent
import io.github.solcott.activitytracker.app.browse.nameResults
import io.github.solcott.activitytracker.app.browse.rememberMapBrowse
import io.github.solcott.activitytracker.app.browse.retry
import io.github.solcott.activitytracker.data.amenities.AmenityRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.app.SearchSiteNames
import io.github.solcott.activitytracker.lexicon.app.SearchSites
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.location.PlaceLocator
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.pointE7
import io.github.solcott.activitytracker.location.siteOutline
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.dataresult.mapData
import kotlin.math.roundToInt
import kotlinx.collections.immutable.toImmutableList

@CircuitInject(SiteBrowseScreen::class, SessionScope::class)
@Composable
fun SiteBrowsePresenter(
    navigator: Navigator,
    sites: SiteRepository,
    feed: FeedRepository,
    locator: PlaceLocator,
    units: UnitsRepository,
    amenities: AmenityRepository,
): SiteBrowseState {
    // Saveable, so the query (and with it the results) is still there on coming back from a site.
    val query = rememberTextFieldState()
    val trimmed = query.text.trim().toString()
    // Where to open, once: the athlete's location, else where their latest activity with a map started, else nowhere.
    val browse = rememberMapBrowse(locator) { feed.latestOwnStart() }

    // The area's sites, while no name is searched and the map is close enough. A new area keeps the last one's outlines until it answers.
    val area =
        browse.areaContent(SiteArea(), searching = trimmed.isNotEmpty()) { request ->
            sites.areaSites(request.toSearchBox()).mapData { siteAreaOf(it.sites, request, it.capped) }
        }

    // Name results: a new query keeps the last results until it answers; a new scope drops them.
    val results =
        browse.nameResults(trimmed, idOf = SiteView::uri) { box, viewport, cursor ->
            sites.namesPage(siteNameParams(trimmed, box, viewport, cursor))
        }

    val searching = trimmed.isNotEmpty()
    val mapLines =
        remember(searching, results.state.items, area.data) {
            val shown = if (searching) results.state.items else area.data.sites.map { it.site }
            shown.map { it.mapOutline() }.toImmutableList()
        }

    // The area's dive centres and slipways at street zoom (places/amenities): marks only, never rows or counted in the heading.
    val unitSystem by units.units.collectAsState()
    val amenityRows = browse.areaAmenities(amenities, BrowseAmenityKinds.diveSites, unitSystem)

    return SiteBrowseState(browse = browse.state(query, mapLines, amenityRows), area = area, results = results.state) { event ->
        when (event) {
            SiteBrowseEvent.Back -> navigator.pop()
            is SiteBrowseEvent.Open -> navigator.goTo(SiteScreen(event.uri.value))
            is SiteBrowseEvent.TapRow ->
                browse.tapRow(
                    event.uri,
                    points = {
                        // Only a name result can lie off the map: every site an area lists is in it.
                        val site = if (searching) results.state.items.find { it.uri == event.uri } else null
                        site?.let { listOf(pointE7(it.record.lat, it.record.lng)) }
                    },
                    open = { navigator.goTo(SiteScreen(event.uri.value)) },
                )
            SiteBrowseEvent.LoadMore -> results.loadMore()
            SiteBrowseEvent.Retry -> browse.retry(searching, results)
        }
    }
}

/** The viewport's box, as `feed.searchDiveSites` asks for it. */
private fun MapViewport.toSearchBox() = SearchSites.Params(minLat = minLat, minLng = minLng, maxLat = maxLat, maxLng = maxLng)

/**
 * A name search's parameters: the [box] it covers (This area's, or none for everywhere), and the map's centre to order by when there is
 * one. Without a map (web), everywhere and by match alone.
 */
internal fun siteNameParams(q: String, box: MapViewport?, viewport: MapViewport?, cursor: String?) =
    SearchSiteNames.Params(
        q = q,
        minLat = box?.minLat,
        minLng = box?.minLng,
        maxLat = box?.maxLat,
        maxLng = box?.maxLng,
        nearLat = viewport?.centerLat,
        nearLng = viewport?.centerLng,
        cursor = cursor,
    )

/** The area's sites, nearest the viewport's centre first (sites/site-browse). */
internal fun siteAreaOf(found: List<SiteView>, viewport: MapViewport, capped: Boolean): SiteArea {
    val centre = pointE7(viewport.centerLat, viewport.centerLng)
    return SiteArea(
        sites =
            found
                .map { site ->
                    val at = pointE7(site.record.lat, site.record.lng)
                    BrowsedSite(site, SegmentGeometry.distanceMeters(at, centre).roundToInt())
                }
                .sortedWith(compareBy(BrowsedSite::metersAway).thenBy { it.site.currentName })
                .toImmutableList(),
        capped = capped,
    )
}

/** [this] site as the browse map draws it: its radius as a closed outline, with the line arrow at a cave's or cavern's centre. */
internal fun SiteView.mapOutline(): MapSegmentLine =
    MapSegmentLine(
        uri.value,
        siteOutline(record.lat, record.lng, record.radius),
        trail = false,
        lineArrowAt = SiteTexts.lineArrowAt(this),
    )
