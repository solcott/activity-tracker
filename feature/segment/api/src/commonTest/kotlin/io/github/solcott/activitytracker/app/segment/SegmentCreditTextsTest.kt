package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.text.AppText
import kotlin.test.Test
import kotlin.test.assertEquals

/** What a segment's data credit says (segments/segment-records, dev/shared-display-text). */
class SegmentCreditTextsTest {
    private fun license(id: String, deed: String? = null) = CreditLine(AppText.named("segment_credit_license", AppText.written(id)), deed)

    private fun line(name: String, vararg args: String) = CreditLine(AppText.named(name, *args.map { AppText.written(it) }.toTypedArray()))

    @Test
    fun openStreetMapLinksItsCreditThenTheLicence() {
        val credit = SegmentCredit.OpenStreetMap("ODbL-1.0")
        assertEquals(
            listOf(CreditLine(AppText.named("segment_credit_osm"), PlaceTexts.OSM_COPYRIGHT_URL), license("ODbL-1.0")),
            SegmentCreditTexts.lines(credit),
        )
    }

    @Test
    fun anAgencyIsNamedWhenTheRecordNamesIt() {
        val credit = SegmentCredit.Agency("PD", "USFS")
        assertEquals(listOf(line("segment_credit_agency_named", "USFS"), license("PD")), SegmentCreditTexts.lines(credit))
        assertEquals(listOf(line("segment_credit_agency")), SegmentCreditTexts.lines(SegmentCredit.Agency("")))
    }

    @Test
    fun aPublicDomainAgencyKeepsItsLicenceUnlinked() {
        val credit = SegmentCredit.Agency("CC0-1.0", "USDA Forest Service")
        assertEquals(
            listOf(line("segment_credit_agency_named", "USDA Forest Service"), license("CC0-1.0")),
            SegmentCreditTexts.lines(credit),
        )
    }

    @Test
    fun anAttributionLicenceIsNamedAndLinksToItsDeed() {
        val draper = SegmentCredit.Agency("CC-BY-4.0", "Draper City GIS Division")
        assertEquals(
            listOf(
                line("segment_credit_agency_named", "Draper City GIS Division"),
                license("CC BY 4.0", "https://creativecommons.org/licenses/by/4.0/"),
            ),
            SegmentCreditTexts.lines(draper),
        )
        val odc = SegmentCredit.Agency("ODC-By-1.0")
        assertEquals(
            listOf(line("segment_credit_agency"), license("ODC-By 1.0", "https://opendatacommons.org/licenses/by/1-0/")),
            SegmentCreditTexts.lines(odc),
        )
    }

    @Test
    fun anotherSourceShowsOnlyItsLicence() {
        assertEquals(listOf(license("CC0-1.0")), SegmentCreditTexts.lines(SegmentCredit.License("CC0-1.0")))
    }
}
