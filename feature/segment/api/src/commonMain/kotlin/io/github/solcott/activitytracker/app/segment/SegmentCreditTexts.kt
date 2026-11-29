package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.text.AppText

/**
 * What a segment's data credit says (segments/segment-records, dev/shared-display-text), for every page that draws its line: the segment
 * page, its enlarged map. Both UIs ask it.
 */
object SegmentCreditTexts {
    /**
     * Where line [line] of [credit]'s [lines] links, if anywhere: OpenStreetMap's credit to `PlaceTexts.OSM_COPYRIGHT_URL`, and an agency's
     * attribution licence to its deed (segments/segment-records).
     */
    fun url(credit: SegmentCredit, line: Int): String? =
        when (credit) {
            is SegmentCredit.OpenStreetMap -> PlaceTexts.OSM_COPYRIGHT_URL.takeIf { line == 0 }
            is SegmentCredit.Agency -> deedOf(credit.license)?.takeIf { line == lines(credit).lastIndex }
            is SegmentCredit.License -> null
        }

    /**
     * [credit]'s lines in order: OpenStreetMap's credit or the agency's line for those sources, then the licence when the record names one
     * ("Data licence: ODbL-1.0"), by its name for an agency's attribution licence ("Data licence: CC BY 4.0").
     */
    fun lines(credit: SegmentCredit): List<AppText> {
        val source =
            when (credit) {
                is SegmentCredit.OpenStreetMap -> PlaceTexts.osmCredit
                is SegmentCredit.Agency ->
                    credit.attribution?.let { AppText.named("segment_credit_agency_named", AppText.written(it)) }
                        ?: AppText.named("segment_credit_agency")
                is SegmentCredit.License -> null
            }
        val license =
            when (credit) {
                is SegmentCredit.OpenStreetMap -> credit.license
                is SegmentCredit.Agency -> nameOf(credit.license) ?: credit.license
                is SegmentCredit.License -> credit.id
            }
        return listOfNotNull(source, PlaceTexts.license(license))
    }

    /** An attribution licence's name, by its SPDX id; null for any other licence. */
    private fun nameOf(license: String): String? =
        when (license.trim()) {
            CC_BY_4 -> "CC BY 4.0"
            ODC_BY_1 -> "ODC-By 1.0"
            else -> null
        }

    /** An attribution licence's deed, by its SPDX id; null for any other licence. */
    private fun deedOf(license: String): String? =
        when (license.trim()) {
            CC_BY_4 -> "https://creativecommons.org/licenses/by/4.0/"
            ODC_BY_1 -> "https://opendatacommons.org/licenses/by/1-0/"
            else -> null
        }

    private const val CC_BY_4 = "CC-BY-4.0"
    private const val ODC_BY_1 = "ODC-By-1.0"
}
