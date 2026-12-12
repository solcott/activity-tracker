package io.github.solcott.activitytracker.app.site

import io.github.solcott.activitytracker.app.fixtures.fakeCaveSite
import io.github.solcott.activitytracker.app.fixtures.fakeCavernSite
import io.github.solcott.activitytracker.app.fixtures.fakeDiveSite
import io.github.solcott.activitytracker.app.fixtures.fakeDiveSiteConditions
import io.github.solcott.activitytracker.app.fixtures.fakeDiveSiteRecord
import io.github.solcott.activitytracker.app.fixtures.fakeRegularEntry
import io.github.solcott.activitytracker.app.fixtures.fakeSummit
import io.github.solcott.activitytracker.app.fixtures.fakeSummitRecord
import io.github.solcott.activitytracker.app.names.PlaceNameTexts
import io.github.solcott.activitytracker.app.segment.PlaceSignLook
import io.github.solcott.activitytracker.app.segment.PlaceSignWarning
import io.github.solcott.activitytracker.app.segment.PlaceTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.app.ui.StatusKind
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.DiveType
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SiteAccess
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

    @Test
    fun aCaveOrCavernNamesItsTypeAndCarriesTheOverheadBand() {
        val cave = fakeCaveSite()
        val cavern = fakeCavernSite()
        assertEquals(AppText.named("dive_site_kind_cave"), SitePageTexts.eyebrow(cave))
        assertEquals(AppText.named("dive_site_kind_cavern"), SitePageTexts.eyebrow(cavern))
        val title = AppText.named("dive_site_overhead_title")
        assertEquals(PlaceSignWarning(title, AppText.named("dive_site_overhead_cave")), SiteTexts.warning(cave))
        assertEquals(PlaceSignWarning(title, AppText.named("dive_site_overhead_cavern")), SiteTexts.warning(cavern))
        assertEquals(
            AppText.named("place_sign_warning_spoken", title, AppText.named("dive_site_overhead_cave")),
            assertNotNull(SiteTexts.warning(cave)).spoken,
        )
        assertTrue(SiteTexts.isOverhead(cave))
        assertNotNull(SiteTexts.lineArrowAt(cave))
        val sign = assertNotNull(SiteSamples.variants.getValue("cave").sign(metric))
        assertEquals(AppText.named("dive_site_kind_cave"), sign.kicker)
        assertNotNull(sign.warning)
        assertNull(assertNotNull(SiteSamples.loaded.sign(metric)).warning)
    }

    @Test
    fun anUnknownTypeOrATypeOnASummitIsAnOrdinarySite() {
        val wreck = fakeDiveSite(record = fakeDiveSiteRecord(diveType = "wreck"))
        assertEquals(AppText.named("dive_site_kind"), SitePageTexts.eyebrow(wreck))
        assertNull(SiteTexts.warning(wreck))
        assertNull(SiteTexts.lineArrowAt(wreck))
        val summit = fakeSummit(record = fakeSummitRecord().copy(diveType = DiveType.CAVE))
        assertEquals(AppText.named("summit_site_kind"), SitePageTexts.eyebrow(summit))
        assertNull(SiteTexts.warning(summit))
        assertTrue(!SiteTexts.isOverhead(summit))
    }

    @Test
    fun anImportedSitesAccessReadsEachPiecePresent() {
        fun access(access: SiteAccess?, source: String = SegmentSource.OSM) =
            SiteTexts.access(fakeDiveSite(record = fakeDiveSiteRecord(source = source, access = access)))
        assertEquals(
            AppText.named(
                "dive_site_access",
                AppText.dotted(
                    AppText.named("dive_site_access_fee"),
                    AppText.named("dive_site_access_permit"),
                    AppText.written("Blue Grotto Dive Resort"),
                ),
            ),
            SiteTexts.access(fakeCavernSite()),
        )
        assertEquals(
            AppText.named("dive_site_access", AppText.written("Ginnie Springs Outdoors")),
            access(SiteAccess(operator = "Ginnie Springs Outdoors"), SegmentSource.AGENCY),
        )
        assertNull(access(null))
        assertNull(access(SiteAccess(operator = "  ")))
        // An athlete's own word on entry rules isn't shown.
        assertNull(access(SiteAccess(fee = true), SegmentSource.ATHLETE))
    }
}
