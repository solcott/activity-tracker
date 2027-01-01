package io.github.solcott.activitytracker.app.explore

import io.github.solcott.activitytracker.app.browse.BrowseList
import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.browse.BrowseSelection
import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.browse.PlaceLineEnd
import io.github.solcott.activitytracker.app.browse.ValueParts
import io.github.solcott.activitytracker.app.segment.SegmentBrowseTexts
import io.github.solcott.activitytracker.app.site.SiteBrowseTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.currentName

/**
 * What Explore says (places/explore, dev/shared-display-text), chosen here for the shared and the native UI. How a trail or a site reads in
 * its row and on its card is its own feature's ([SegmentBrowseTexts], [SiteBrowseTexts]).
 */
object ExploreTexts {
    /** The chip that opens a menu of every kind of place. */
    val kindMenu: AppText
        get() = AppText.named("explore_kind_menu")

    val searchLabel: AppText = AppText.named("explore_search_label")

    /** A kind's chip, or All (null). */
    fun kind(kind: ExploreKind?): AppText =
        AppText.named(
            when (kind) {
                null -> "explore_kind_all"
                ExploreKind.TRAILS -> "explore_kind_trails"
                ExploreKind.DIVE_SITES -> "explore_kind_dive_sites"
                ExploreKind.CRAGS -> "explore_kind_crags"
                ExploreKind.SUMMITS -> "explore_kind_summits"
                ExploreKind.WATER -> "explore_kind_water"
                ExploreKind.VENUES -> "explore_kind_venues"
            },
        )

    /** What the list says in place of places or results ([BrowseList.Names] and [BrowseList.Area] show those); null for those two. */
    fun message(list: BrowseList): AppText? =
        when (list) {
            BrowseList.Locating -> MapBrowseTexts.locating
            BrowseList.Nowhere -> AppText.named("explore_nowhere")
            BrowseList.TooWide -> AppText.named("explore_zoom_in")
            BrowseList.Names,
            BrowseList.Area -> null
        }

    /** Over the area's places when it holds more than were read. */
    val capped: AppText = AppText.named("segment_browse_capped")

    /** The area has no place of [kind]. */
    fun noneHere(kind: ExploreKind?): AppText =
        AppText.named(
            when (kind) {
                null -> "explore_none_here"
                ExploreKind.TRAILS -> "segment_browse_none_here"
                ExploreKind.DIVE_SITES -> "dive_site_browse_none_here"
                ExploreKind.CRAGS -> "explore_none_crags"
                ExploreKind.SUMMITS -> "explore_none_summits"
                ExploreKind.WATER -> "explore_none_water"
                ExploreKind.VENUES -> "explore_none_venues"
            },
        )

    /** No place matches the searched name: here, when This area was searched, or anywhere. */
    fun noResults(state: ExploreState): AppText =
        AppText.named(
            if (state.browse.offersSearchEverywhere) "explore_no_results_here" else "explore_no_results",
            AppText.written(state.browse.nameQuery),
        )

    fun name(place: ExplorePlace): AppText =
        when (place) {
            is ExplorePlace.Trail -> SegmentBrowseTexts.name(place.row)
            is ExplorePlace.Site -> AppText.written(place.site.currentName)
        }

    /** What leads a place's row and card, and marks a site on the map. */
    fun mark(place: ExplorePlace): BrowseMark =
        when (place) {
            is ExplorePlace.Trail -> SegmentBrowseTexts.mark(place.row)
            is ExplorePlace.Site -> SiteBrowseTexts.mark(place.site)
        }

    /** A row's muted line: what the place is. */
    fun line(place: ExplorePlace, units: UnitSystem): AppText =
        when (place) {
            is ExplorePlace.Trail -> SegmentBrowseTexts.details(place.row, units)
            is ExplorePlace.Site -> SiteBrowseTexts.line(place.site)
        }

    /** What ends a row's line: a winter trail's "Winter only"; null for any other place. */
    fun lineEnd(place: ExplorePlace): PlaceLineEnd? = (place as? ExplorePlace.Trail)?.let { SegmentBrowseTexts.lineEnd(it.row) }

    /** What trails a row: how far an area's place is, a crag's grades for one found by name, else nothing. */
    fun value(place: ExplorePlace, metersAway: Int?, units: UnitSystem): ValueParts? =
        metersAway?.let { MapBrowseTexts.awayParts(it, units) } ?: (place as? ExplorePlace.Site)?.let { SiteBrowseTexts.cragValue(it.site) }

    /** The card of [place] while it is chosen: its mark, name, line, up to three figures and the action naming its page. */
    fun selection(place: ExplorePlace, metersAway: Int?, units: UnitSystem): BrowseSelection =
        when (place) {
            is ExplorePlace.Trail -> SegmentBrowseTexts.selection(place.row, metersAway, units)
            is ExplorePlace.Site -> SiteBrowseTexts.selection(place.site, metersAway, units)
        }
}
