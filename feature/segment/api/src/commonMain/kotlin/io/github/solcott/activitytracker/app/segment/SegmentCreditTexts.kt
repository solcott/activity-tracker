package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.text.AppText

/**
 * What a segment's data credit says (segments/segment-records, dev/shared-display-text), for every page that draws its line: the segment
 * page, its enlarged map. Both UIs ask it.
 */
object SegmentCreditTexts {
    /**
     * [credit]'s lines in order: OpenStreetMap's credit, linking to [PlaceTexts.OSM_COPYRIGHT_URL], or the agency's line for those sources,
     * then the licence when the record names one ("Data licence: ODbL-1.0"), by its name for an agency's attribution licence ("Data
     * licence: CC BY 4.0"), which links to its deed.
     */
    fun lines(credit: SegmentCredit): List<CreditLine> {
        val source =
            when (credit) {
                is SegmentCredit.OpenStreetMap -> PlaceTexts.osmCreditLine
                is SegmentCredit.Agency ->
                    CreditLine(
                        credit.attribution?.let { AppText.named("segment_credit_agency_named", AppText.written(it)) }
                            ?: AppText.named("segment_credit_agency"),
                    )
                is SegmentCredit.License -> null
            }
        val license =
            when (credit) {
                is SegmentCredit.OpenStreetMap -> PlaceTexts.licenseLine(credit.license)
                is SegmentCredit.Agency -> PlaceTexts.licenseLine(nameOf(credit.license) ?: credit.license, deedOf(credit.license))
                is SegmentCredit.License -> PlaceTexts.licenseLine(credit.id)
            }
        return listOfNotNull(source, license)
    }

    /** An attribution licence's name, by its SPDX id; null for any other licence. */
    fun nameOf(license: String): String? =
        when (license.trim()) {
            CC_BY_4 -> "CC BY 4.0"
            ODC_BY_1 -> "ODC-By 1.0"
            else -> null
        }

    /** An attribution licence's deed, by its SPDX id; null for any other licence. */
    fun deedOf(license: String): String? =
        when (license.trim()) {
            CC_BY_4 -> "https://creativecommons.org/licenses/by/4.0/"
            ODC_BY_1 -> "https://opendatacommons.org/licenses/by/1-0/"
            else -> null
        }

    private const val CC_BY_4 = "CC-BY-4.0"
    private const val ODC_BY_1 = "ODC-By-1.0"
}
