package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.text.AppText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What a segment's data credit says (segments/segment-records, dev/shared-display-text). */
class SegmentCreditTextsTest {
    private fun license(id: String) = AppText.named("segment_credit_license", AppText.written(id))

    @Test
    fun openStreetMapLinksItsCreditThenTheLicence() {
        val credit = SegmentCredit.OpenStreetMap("ODbL-1.0")
        assertEquals(PlaceTexts.OSM_COPYRIGHT_URL, SegmentCreditTexts.url(credit, 0))
        assertNull(SegmentCreditTexts.url(credit, 1))
        assertEquals(listOf(AppText.named("segment_credit_osm"), license("ODbL-1.0")), SegmentCreditTexts.lines(credit))
    }

    @Test
    fun anAgencyIsNamedWhenTheRecordNamesIt() {
        val credit = SegmentCredit.Agency("PD", "USFS")
        assertNull(SegmentCreditTexts.url(credit, 0))
        assertNull(SegmentCreditTexts.url(credit, 1))
        assertEquals(
            listOf(AppText.named("segment_credit_agency_named", AppText.written("USFS")), license("PD")),
            SegmentCreditTexts.lines(credit),
        )
        assertEquals(listOf(AppText.named("segment_credit_agency")), SegmentCreditTexts.lines(SegmentCredit.Agency("")))
    }

    @Test
    fun aPublicDomainAgencyKeepsItsLicenceUnlinked() {
        val credit = SegmentCredit.Agency("CC0-1.0", "USDA Forest Service")
        assertEquals(
            listOf(AppText.named("segment_credit_agency_named", AppText.written("USDA Forest Service")), license("CC0-1.0")),
            SegmentCreditTexts.lines(credit),
        )
        assertNull(SegmentCreditTexts.url(credit, 1))
    }

    @Test
    fun anAttributionLicenceIsNamedAndLinksToItsDeed() {
        val draper = SegmentCredit.Agency("CC-BY-4.0", "Draper City GIS Division")
        assertEquals(
            listOf(AppText.named("segment_credit_agency_named", AppText.written("Draper City GIS Division")), license("CC BY 4.0")),
            SegmentCreditTexts.lines(draper),
        )
        assertNull(SegmentCreditTexts.url(draper, 0))
        assertEquals("https://creativecommons.org/licenses/by/4.0/", SegmentCreditTexts.url(draper, 1))
        val odc = SegmentCredit.Agency("ODC-By-1.0")
        assertEquals(listOf(AppText.named("segment_credit_agency"), license("ODC-By 1.0")), SegmentCreditTexts.lines(odc))
        assertEquals("https://opendatacommons.org/licenses/by/1-0/", SegmentCreditTexts.url(odc, 1))
    }

    @Test
    fun anotherSourceShowsOnlyItsLicence() {
        assertEquals(listOf(license("CC0-1.0")), SegmentCreditTexts.lines(SegmentCredit.License("CC0-1.0")))
    }
}
