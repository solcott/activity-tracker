package io.github.solcott.activitytracker.app.divesite

import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.browse.ValueParts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.currentName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The card a selected dive site pins, its row's line and distance, and the list's heading (dive-sites/site-browse). */
class DiveSiteBrowseTextsTest {
    private val units = UnitSystem.Metric

    @Test
    fun aSelectedSitesCardReadsItsRadiusAndHowFarAway() {
        val state = DiveSiteBrowseSamples.selected
        val shag = DiveSiteBrowseSamples.sites[1]
        val card = checkNotNull(state.selection(units))
        assertTrue(card.isSite)
        assertNull(card.rating)
        assertEquals(AppText.written(shag.site.currentName), card.name)
        assertEquals(DiveSiteTexts.radius(shag.site, units), card.line)
        assertEquals(listOf(MapBrowseTexts.awayFigure(3_100, units)), card.shownFigures)
        assertEquals(AppText.named("map_browse_open_dive_site"), card.openLabel)
        assertNull(DiveSiteBrowseSamples.loaded.selection(units))
    }

    @Test
    fun aNameResultsCardHasNoFigures() {
        val names = DiveSiteBrowseSamples.nameResults
        val state = names.copy(browse = names.browse.copy(selected = names.results.items.first().uri))
        assertEquals(emptyList(), checkNotNull(state.selection(units)).shownFigures)
    }

    @Test
    fun theRowTrailsItsDistanceAndTheHeadingCountsTheSites() {
        val site = DiveSiteBrowseSamples.sites.first().site
        assertEquals(DiveSiteTexts.radius(site, units), DiveSiteBrowseTexts.line(site, units))
        assertEquals(ValueParts(AppText.written("0.12"), AppText.named("map_browse_km_away")), DiveSiteBrowseTexts.awayParts(120, units))
        assertEquals(AppText.named("map_browse_heading_area", AppText.whole(3)), DiveSiteBrowseSamples.loaded.heading)
        assertEquals(AppText.named("map_browse_heading_results"), DiveSiteBrowseSamples.nameResults.heading)
    }

    @Test
    fun everyNameTheCardChoosesHasItsString() {
        val card = checkNotNull(DiveSiteBrowseSamples.selected.selection(units))
        val texts = listOfNotNull(card.line, card.openLabel, DiveSiteBrowseSamples.loaded.heading) + card.shownFigures.map { it.label }
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
