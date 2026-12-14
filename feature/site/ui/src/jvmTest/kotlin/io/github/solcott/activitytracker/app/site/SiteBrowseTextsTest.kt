package io.github.solcott.activitytracker.app.site

import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.browse.ValueParts
import io.github.solcott.activitytracker.app.fixtures.fakeCaveSite
import io.github.solcott.activitytracker.app.fixtures.fakeSummit
import io.github.solcott.activitytracker.app.fixtures.fakeSummitRecord
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.currentName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The card a selected dive site pins, its row's line and distance, and the list's heading (sites/site-browse). */
class SiteBrowseTextsTest {
    private val units = UnitSystem.Metric

    @Test
    fun aSelectedSitesCardReadsItsRadiusAndHowFarAway() {
        val state = SiteBrowseSamples.selected
        val shag = SiteBrowseSamples.sites[1]
        val card = checkNotNull(state.selection(units))
        assertTrue(card.isSite)
        assertNull(card.rating)
        assertEquals(AppText.written(shag.site.currentName), card.name)
        assertEquals(SiteTexts.radius(shag.site, units), card.line)
        assertEquals(listOf(MapBrowseTexts.awayFigure(3_100, units)), card.shownFigures)
        assertEquals(AppText.named("map_browse_open_dive_site"), card.openLabel)
        assertNull(SiteBrowseSamples.loaded.selection(units))
    }

    @Test
    fun aNameResultsCardHasNoFigures() {
        val names = SiteBrowseSamples.nameResults
        val state = names.copy(browse = names.browse.copy(selected = names.results.items.first().uri))
        assertEquals(emptyList(), checkNotNull(state.selection(units)).shownFigures)
    }

    @Test
    fun theRowTrailsItsDistanceAndTheHeadingCountsTheSites() {
        val site = SiteBrowseSamples.sites.first().site
        assertEquals(SiteTexts.radius(site, units), SiteBrowseTexts.line(site, units))
        assertEquals(ValueParts(AppText.written("0.12"), AppText.named("map_browse_km_away")), SiteBrowseTexts.awayParts(120, units))
        assertEquals(AppText.named("map_browse_heading_area", AppText.whole(3)), SiteBrowseSamples.loaded.heading)
        assertEquals(AppText.named("map_browse_heading_results"), SiteBrowseSamples.nameResults.heading)
    }

    /** A summit or pass in a mixed list reads its kind and takes the granite mark, never a dive site's ring and radius (sites/summits). */
    @Test
    fun aSummitOrPassRowReadsItsKindUnderTheGraniteMark() {
        val summit = fakeSummit()
        assertEquals(AppText.named("summit_site_kind"), SiteBrowseTexts.line(summit, units))
        assertEquals(BrowseMark.Summit(pass = false), SiteBrowseTexts.mark(summit))
        val pass = fakeSummit(record = fakeSummitRecord(name = "Guardsman Pass", kind = SiteKind.PASS))
        assertEquals(AppText.named("pass_site_kind"), SiteBrowseTexts.line(pass, units))
        assertEquals(BrowseMark.Summit(pass = true), SiteBrowseTexts.mark(pass))
    }

    @Test
    fun aCaveRowReadsItsTypeAndItsRingHoldsTheLineArrow() {
        val cave = fakeCaveSite()
        assertEquals(AppText.named("dive_site_kind_cave"), SiteBrowseTexts.line(cave, units))
        assertEquals(BrowseMark.Site(overhead = true), SiteBrowseTexts.mark(cave))
        val ordinary = SiteBrowseSamples.sites.first().site
        assertEquals(BrowseMark.Site(overhead = false), SiteBrowseTexts.mark(ordinary))
    }

    @Test
    fun everyNameTheCardChoosesHasItsString() {
        val card = checkNotNull(SiteBrowseSamples.selected.selection(units))
        val texts = listOfNotNull(card.line, card.openLabel, SiteBrowseSamples.loaded.heading) + card.shownFigures.map { it.label }
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
