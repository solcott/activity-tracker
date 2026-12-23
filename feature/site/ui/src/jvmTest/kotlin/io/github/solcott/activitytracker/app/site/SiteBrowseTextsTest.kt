package io.github.solcott.activitytracker.app.site

import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.fixtures.fakeCaveSite
import io.github.solcott.activitytracker.app.fixtures.fakeDiveSite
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
    private val site = fakeDiveSite()

    @Test
    fun aSelectedSitesCardReadsItsKindAndHowFarAway() {
        val card = SiteBrowseTexts.selection(site, 3_100, units)
        assertTrue(card.isSite)
        assertNull(card.rating)
        assertEquals(AppText.written(site.currentName), card.name)
        assertEquals(AppText.named("dive_site_kind"), card.line)
        assertEquals(listOf(MapBrowseTexts.awayFigure(3_100, units)), card.shownFigures)
        assertEquals(AppText.named("map_browse_open_dive_site"), card.openLabel)
        assertEquals(emptyList(), SiteBrowseTexts.selection(site, null, units).shownFigures, "found by name, it doesn't say how far")
    }

    /** A summit or pass in a mixed list reads its kind and takes the granite mark, never a dive site's ring and radius (sites/summits). */
    @Test
    fun aSummitOrPassRowReadsItsKindUnderTheGraniteMark() {
        val summit = fakeSummit()
        assertEquals(AppText.named("summit_site_kind"), SiteBrowseTexts.line(summit))
        assertEquals(BrowseMark.Summit(pass = false), SiteBrowseTexts.mark(summit))
        val pass = fakeSummit(record = fakeSummitRecord(name = "Guardsman Pass", kind = SiteKind.PASS))
        assertEquals(AppText.named("pass_site_kind"), SiteBrowseTexts.line(pass))
        assertEquals(BrowseMark.Summit(pass = true), SiteBrowseTexts.mark(pass))
    }

    @Test
    fun aCaveRowReadsItsTypeAndItsRingHoldsTheLineArrow() {
        val cave = fakeCaveSite()
        assertEquals(AppText.named("dive_site_kind_cave"), SiteBrowseTexts.line(cave))
        assertEquals(BrowseMark.Site(overhead = true), SiteBrowseTexts.mark(cave))
        assertEquals(AppText.named("dive_site_kind"), SiteBrowseTexts.line(site))
        assertEquals(BrowseMark.Site(overhead = false), SiteBrowseTexts.mark(site))
    }

    @Test
    fun everyNameTheCardChoosesHasItsString() {
        val card = SiteBrowseTexts.selection(site, 3_100, units)
        val texts = listOf(card.line, card.openLabel) + card.shownFigures.map { it.label }
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
