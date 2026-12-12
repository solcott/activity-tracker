package io.github.solcott.activitytracker.app.site

import io.github.solcott.activitytracker.app.fixtures.fakeDiveSiteConditions
import io.github.solcott.activitytracker.app.fixtures.fakeRegularEntry
import io.github.solcott.activitytracker.app.names.PlaceNameTexts
import io.github.solcott.activitytracker.app.segment.PlaceSignLook
import io.github.solcott.activitytracker.app.segment.PlaceTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.app.ui.StatusKind
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a dive site's page says in the trail page's anatomy, for both UIs (sites/site-records, dev/shared-display-text). */
class SitePageTextsTest {
    private val site = checkNotNull(SiteSamples.loaded.site)
    private val conditions = fakeDiveSiteConditions()
    private val metric = UnitSystem.Metric

    @Test
    fun anActiveSiteSignsItsDeepestDivesAndWater() {
        assertEquals(AppText.named("dive_site_kind"), SitePageTexts.eyebrow(site))
        val figures = SitePageTexts.signFigures(conditions, metric)
        assertEquals(
            listOf("dive_site_figure_deepest", "dive_site_figure_dives", "dive_site_figure_water").map(AppText::named),
            figures.map { it.label },
        )
        assertEquals(
            listOf(StatText.elevation(31.0, metric), AppText.whole(42), StatText.temperature(conditions.medianTemperature, metric)),
            figures.map { it.value },
        )
        assertEquals(
            listOf("dive_site_figure_water", "dive_site_figure_visibility", "dive_site_figure_typical").map(AppText::named),
            SitePageTexts.conditionFigures(conditions, metric).map { it.label },
        )
        assertEquals(
            AppText.dotted(
                AppText.named("dive_site_summary_water", StatText.temperature(265, metric)),
                AppText.named("dive_site_summary_visibility", StatText.elevation(25.0, metric)),
                AppText.named("dive_site_summary_depth", StatText.elevation(18.0, metric)),
            ),
            SitePageTexts.conditionsSummary(conditions, metric),
        )
        assertEquals(
            AppText.dotted(SiteTexts.createdBy(site), checkNotNull(PlaceTexts.license("CC0-1.0"))),
            SitePageTexts.aboutSummary(site),
        )
    }

    @Test
    fun aProposedOsmSiteSaysSoAndCreditsOpenStreetMap() {
        val proposed = checkNotNull(SiteSamples.proposed.site)
        assertEquals(
            AppText.dotted(AppText.named("dive_site_kind"), AppText.named("segment_status_proposed")),
            SitePageTexts.eyebrow(proposed),
        )
        assertEquals(
            AppText.dotted(PlaceTexts.osmCredit, checkNotNull(PlaceTexts.license("ODbL-1.0"))),
            SitePageTexts.aboutSummary(proposed),
        )
    }

    @Test
    fun aSiteWithNoConditionsLeavesThemOutAndDoesNotOpen() {
        assertEquals(emptyList(), SitePageTexts.signFigures(null, metric))
        assertEquals(emptyList(), SitePageTexts.conditionFigures(null, metric))
        assertEquals(SitePageTexts.conditionsNone, SitePageTexts.conditionsSummary(null, metric))
    }

    @Test
    fun anImperialViewerReadsFahrenheitAndFeet() {
        val imperial = UnitSystem.Imperial
        assertEquals(StatText.elevation(31.0, imperial), SitePageTexts.signFigures(conditions, imperial).first().value)
        val summary = SitePageTexts.conditionsSummary(conditions, imperial).toString()
        assertTrue("unit_temperature_f" in summary && "unit_elevation_ft" in summary, summary)
        assertEquals(2, SitePageTexts.months(conditions, imperial).size)
        assertTrue(SitePageTexts.months(conditions.copy(months = conditions.months.take(1)), imperial).isEmpty())
    }

    @Test
    fun yourDivesReadsTheCountAndPlaceOrNoneYet() {
        val viewer = fakeRegularEntry(rank = 4, visits = 6)
        assertEquals(SiteRegularsTexts.visits(6), SitePageTexts.regularValue(viewer, SiteKind.DIVE))
        assertEquals(SiteRegularsTexts.visits(6, SiteKind.SUMMIT), SitePageTexts.regularValue(viewer, SiteKind.SUMMIT))
        assertEquals(AppText.named("dive_site_your_rank", AppText.whole(4)), SitePageTexts.yourRank(viewer))
        assertNull(SitePageTexts.regularValue(null, SiteKind.DIVE))
        assertNull(SitePageTexts.yourRank(null))
    }

    @Test
    fun theNamesSummaryCountsOpenProposalsOrOffersOne() {
        val name = AppText.written("Blue Hole")
        assertEquals(AppText.dotted(name, AppText.count("place_names_open", 2)), PlaceNameTexts.summary("Blue Hole", 2, canPropose = true))
        assertEquals(AppText.dotted(name, PlaceNameTexts.propose), PlaceNameTexts.summary("Blue Hole", 0, canPropose = true))
        assertEquals(name, PlaceNameTexts.summary("Blue Hole", 0, canPropose = false))
    }

    @Test
    fun theDiveSignReadsDiveSiteWithItsStatus() {
        val sign = assertNotNull(SiteSamples.loaded.sign(metric))
        assertEquals(PlaceSignLook.Dive, sign.look)
        assertEquals(AppText.named("dive_site_kind"), sign.kicker)
        assertNull(sign.status)
        assertEquals(StatusKind.Proposed, assertNotNull(SiteSamples.proposed.sign(metric)).status?.kind)
    }

    @Test
    fun thePhotoStripShowsEightAndCountsTheRest() {
        // The samples' two dives carry eleven photos.
        assertEquals(MAX_PHOTOS, SiteSamples.loaded.photos.size)
        assertEquals(AppText.named("dive_site_more_photos", AppText.whole(3)), SiteSamples.loaded.morePhotos)
        assertTrue(SiteSamples.noPhotos.photos.isEmpty())
        assertNull(SiteSamples.noPhotos.morePhotos)
    }
}
