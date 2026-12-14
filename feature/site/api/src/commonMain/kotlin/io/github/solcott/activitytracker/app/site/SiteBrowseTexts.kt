package io.github.solcott.activitytracker.app.site

import io.github.solcott.activitytracker.app.browse.BrowseList
import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.browse.BrowseSelection
import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.browse.ValueParts
import io.github.solcott.activitytracker.app.segment.CragTexts
import io.github.solcott.activitytracker.app.segment.SpotTexts
import io.github.solcott.activitytracker.app.segment.VenueTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.lexicon.app.isWater
import kotlinx.collections.immutable.toImmutableList

/** What dive site browse says (sites/site-browse, dev/shared-display-text), chosen here for the shared and the native UI. */
object SiteBrowseTexts {
    val searchLabel: AppText = AppText.named("dive_site_browse_search_label")

    /** What the list says in place of sites or results ([BrowseList.Names] and [BrowseList.Area] show those); null for those two. */
    fun message(list: BrowseList): AppText? =
        when (list) {
            BrowseList.Locating -> MapBrowseTexts.locating
            BrowseList.Nowhere -> AppText.named("dive_site_browse_nowhere")
            BrowseList.TooWide -> AppText.named("dive_site_browse_zoom_in")
            BrowseList.Names,
            BrowseList.Area -> null
        }

    /** Over the area's sites when it holds more than were read. */
    val capped: AppText = AppText.named("dive_site_browse_capped")

    /** The area has no sites. */
    val noneHere: AppText = AppText.named("dive_site_browse_none_here")

    /** No site matches the searched name: here, when This area was searched, or anywhere. */
    fun noResults(state: SiteBrowseState): AppText =
        AppText.named(
            if (state.browse.offersSearchEverywhere) "dive_site_browse_no_results_here" else "dive_site_browse_no_results",
            AppText.written(state.browse.nameQuery),
        )

    /**
     * A site's line in its row or card, without the distance: a cave's or cavern's type ("Cave · Dive site", as its sign's kicker), else a
     * summit's or pass's kind ("Summit", "Pass", as its sign's kicker), else its radius ("Within 150 m of its centre").
     */
    fun line(site: SiteView, units: UnitSystem): AppText =
        when {
            site.kind == SiteKind.CRAG -> CragTexts.rowLine(site.record.climbing)
            SiteKind.isWater(site.kind) -> SpotTexts.rowLine(site.kind, site.record.water)
            site.kind == SiteKind.VENUE -> VenueTexts.rowLine(site.record.venue)
            SiteTexts.isOverhead(site) || isSummit(site) -> SiteTexts.kicker(site)
            else -> SiteTexts.radius(site, units)
        }

    /**
     * A site's mark in its row: the ring, holding the line arrow for a cave or cavern; a crag's sandstone swatch (sites/crags); a spot's
     * sea-glass swatch with its glyph (sites/water-spots); a venue's steel swatch with its lead facility's glyph (sites/venues); a summit's
     * or pass's granite mark (sites/summits).
     */
    fun mark(site: SiteView): BrowseMark =
        when {
            site.kind == SiteKind.CRAG -> BrowseMark.Crag(boulder = CragTexts.isBoulderField(site.record.climbing))
            SiteKind.isWater(site.kind) -> BrowseMark.Water(SpotTexts.glyph(site.kind, site.record.water))
            site.kind == SiteKind.VENUE -> BrowseMark.Venue(VenueTexts.leadGlyph(site.record.venue))
            isSummit(site) -> BrowseMark.Summit(pass = site.kind == SiteKind.PASS)
            else -> BrowseMark.Site(overhead = SiteTexts.isOverhead(site))
        }

    private fun isSummit(site: SiteView): Boolean = site.kind == SiteKind.SUMMIT || site.kind == SiteKind.PASS

    /** A crag's trailing value: its grade range over its route or problem count ("5.10a–5.13d" over "64 routes"); null without grades. */
    fun cragValue(site: SiteView): ValueParts? =
        CragTexts.value(site.record.climbing.takeIf { site.kind == SiteKind.CRAG }, site.activeRoutes)

    /** How far an area site is, value and unit apart, trailing its place row: "0.12" over "km away". */
    fun awayParts(metersAway: Int, units: UnitSystem): ValueParts = MapBrowseTexts.awayParts(metersAway, units)

    /**
     * The card pinned over the list while [site] is selected: its ring, name and radius, how far away an area site is, and Open dive site.
     */
    fun selection(site: SiteView, metersAway: Int?, units: UnitSystem): BrowseSelection =
        BrowseSelection(
            mark(site),
            AppText.written(site.currentName),
            line(site, units),
            listOfNotNull(metersAway?.let { MapBrowseTexts.awayFigure(it, units) }).toImmutableList(),
            AppText.named("map_browse_open_dive_site"),
        )
}
