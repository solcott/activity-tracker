package io.github.solcott.activitytracker.app.divesite

import io.github.solcott.activitytracker.app.fixtures.fakeDiveSiteConditions
import io.github.solcott.activitytracker.app.fixtures.fakeRegularEntry
import io.github.solcott.activitytracker.app.names.PlaceNameTexts
import io.github.solcott.activitytracker.app.segment.PlaceSignLook
import io.github.solcott.activitytracker.app.segment.PlaceTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.app.ui.StatusKind
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a dive site's page says in the trail page's anatomy, for both UIs (dive-sites/site-records, dev/shared-display-text). */
class DiveSitePageTextsTest {
    private val site = checkNotNull(DiveSiteSamples.loaded.site)
    private val conditions = fakeDiveSiteConditions()
    private val metric = UnitSystem.Metric

    @Test
    fun anActiveSiteSignsItsDeepestDivesAndWater() {
        assertEquals(
            AppText.dotted(AppText.named("dive_site_kind"), AppText.named("segment_status_active")),
            DiveSitePageTexts.eyebrow(site),
        )
        val figures = DiveSitePageTexts.signFigures(conditions, metric)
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
            DiveSitePageTexts.conditionFigures(conditions, metric).map { it.label },
        )
        assertEquals(
            AppText.dotted(
                AppText.named("dive_site_summary_water", StatText.temperature(265, metric)),
                AppText.named("dive_site_summary_visibility", StatText.elevation(25.0, metric)),
                AppText.named("dive_site_summary_depth", StatText.elevation(18.0, metric)),
            ),
            DiveSitePageTexts.conditionsSummary(conditions, metric),
        )
        assertEquals(
            AppText.dotted(DiveSiteTexts.createdBy(site), checkNotNull(PlaceTexts.license("CC0-1.0"))),
            DiveSitePageTexts.aboutSummary(site),
        )
    }

    @Test
    fun aProposedOsmSiteSaysSoAndCreditsOpenStreetMap() {
        val proposed = checkNotNull(DiveSiteSamples.proposed.site)
        assertEquals(
            AppText.dotted(AppText.named("dive_site_kind"), AppText.named("segment_status_proposed")),
            DiveSitePageTexts.eyebrow(proposed),
        )
        assertEquals(
            AppText.dotted(PlaceTexts.osmCredit, checkNotNull(PlaceTexts.license("ODbL-1.0"))),
            DiveSitePageTexts.aboutSummary(proposed),
        )
    }

    @Test
    fun aSiteWithNoConditionsLeavesThemOutAndDoesNotOpen() {
        assertEquals(emptyList(), DiveSitePageTexts.signFigures(null, metric))
        assertEquals(emptyList(), DiveSitePageTexts.conditionFigures(null, metric))
        assertEquals(DiveSitePageTexts.conditionsNone, DiveSitePageTexts.conditionsSummary(null, metric))
    }

    @Test
    fun anImperialViewerReadsFahrenheitAndFeet() {
        val imperial = UnitSystem.Imperial
        assertEquals(StatText.elevation(31.0, imperial), DiveSitePageTexts.signFigures(conditions, imperial).first().value)
        val summary = DiveSitePageTexts.conditionsSummary(conditions, imperial).toString()
        assertTrue("unit_temperature_f" in summary && "unit_elevation_ft" in summary, summary)
        assertEquals(2, DiveSitePageTexts.months(conditions, imperial).size)
        assertTrue(DiveSitePageTexts.months(conditions.copy(months = conditions.months.take(1)), imperial).isEmpty())
    }

    @Test
    fun yourDivesReadsTheCountAndPlaceOrNoneYet() {
        val viewer = fakeRegularEntry(rank = 4, visits = 6)
        assertEquals(DiveSiteRegularsTexts.visits(6), DiveSitePageTexts.yourDivesValue(viewer))
        assertEquals(AppText.named("dive_site_your_rank", AppText.whole(4)), DiveSitePageTexts.yourRank(viewer))
        assertNull(DiveSitePageTexts.yourDivesValue(null))
        assertNull(DiveSitePageTexts.yourRank(null))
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
        val sign = assertNotNull(DiveSiteSamples.loaded.sign(metric))
        assertEquals(PlaceSignLook.Dive, sign.look)
        assertEquals(AppText.named("dive_site_kind"), sign.kicker)
        assertEquals(StatusKind.Active, sign.status?.kind)
        assertEquals(StatusKind.Proposed, assertNotNull(DiveSiteSamples.proposed.sign(metric)).status?.kind)
    }

    @Test
    fun thePhotoStripShowsEightAndCountsTheRest() {
        // The samples' two dives carry eleven photos.
        assertEquals(MAX_PHOTOS, DiveSiteSamples.loaded.photos.size)
        assertEquals(AppText.named("dive_site_more_photos", AppText.whole(3)), DiveSiteSamples.loaded.morePhotos)
        assertTrue(DiveSiteSamples.noPhotos.photos.isEmpty())
        assertNull(DiveSiteSamples.noPhotos.morePhotos)
    }
}
