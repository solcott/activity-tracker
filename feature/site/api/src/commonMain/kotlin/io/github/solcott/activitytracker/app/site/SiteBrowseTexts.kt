package io.github.solcott.activitytracker.app.site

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

/**
 * What a site of any kind reads in a list or on its card (places/explore, dev/shared-display-text), chosen here for the shared and the
 * native UI. Explore's own words are `ExploreTexts`.
 */
object SiteBrowseTexts {
    /**
     * A site's line in its row or card, without the distance: what it is, as its sign's kicker says it ("Dive site", "Cave · Dive site",
     * "Summit"), with a crag's, spot's or venue's own details. How far it reaches is its page's About.
     */
    fun line(site: SiteView): AppText =
        when {
            site.kind == SiteKind.CRAG -> CragTexts.rowLine(site.record.climbing)
            SiteKind.isWater(site.kind) -> SpotTexts.rowLine(site.kind, site.record.water)
            site.kind == SiteKind.VENUE -> VenueTexts.rowLine(site.record.venue)
            else -> SiteTexts.kicker(site)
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

    /** The card of [site] while it is chosen: its mark, name and line, how far away it is when known, and the action naming its page. */
    fun selection(site: SiteView, metersAway: Int?, units: UnitSystem): BrowseSelection =
        BrowseSelection(
            mark(site),
            AppText.written(site.currentName),
            line(site),
            listOfNotNull(metersAway?.let { MapBrowseTexts.awayFigure(it, units) }).toImmutableList(),
            AppText.named(openLabel(site.kind)),
        )

    private fun openLabel(kind: String): String =
        when (kind) {
            SiteKind.CRAG -> "map_browse_open_crag"
            SiteKind.SUMMIT -> "map_browse_open_summit"
            SiteKind.PASS -> "map_browse_open_pass"
            SiteKind.SURF -> "map_browse_open_surf_spot"
            SiteKind.SWIM -> "map_browse_open_swim_spot"
            SiteKind.VENUE -> "map_browse_open_venue"
            else -> "map_browse_open_dive_site"
        }
}
