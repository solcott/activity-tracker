package io.github.solcott.activitytracker.app.site

import io.github.solcott.activitytracker.app.segment.CreditLine
import io.github.solcott.activitytracker.app.segment.PlaceTexts
import io.github.solcott.activitytracker.app.segment.SegmentCreditTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitFactors.CM_PER_M
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.DiveSiteConditions
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRegularEntry
import io.github.solcott.activitytracker.lexicon.app.SiteView

/**
 * What a dive site's page says (sites/site-records, sites/site-conditions, sites/site-regulars, dev/shared-display-text): the site's
 * radius, creator, credit and status, its Regulars card, its conditions in the viewer's units and its dives' heading. Both UIs ask it.
 */
@Suppress("TooManyFunctions") // One per thing the page says, so both UIs ask the same.
object SiteTexts {
    /** "Within 30 m of its centre", in the viewer's units. */
    fun radius(site: SiteView, units: UnitSystem): AppText =
        AppText.named("dive_site_radius", StatText.elevation(site.record.radius.toDouble(), units))

    /** "By @handle". */
    fun createdBy(site: SiteView): AppText = PlaceTexts.createdBy(site.creator.handle.value)

    /**
     * The site's data credit as lines: OpenStreetMap's for an imported site, linking to its copyright page, then the licence, which links
     * to its deed when it's an attribution licence (segments/segment-records).
     */
    fun credit(site: SiteView): List<CreditLine> =
        listOfNotNull(
            PlaceTexts.osmCreditLine.takeIf { site.record.source == SegmentSource.OSM },
            PlaceTexts.licenseLine(
                SegmentCreditTexts.nameOf(site.record.license) ?: site.record.license,
                SegmentCreditTexts.deedOf(site.record.license),
            ),
        )

    /** The status of a site that isn't active ("Proposed"); null for an active one. */
    fun status(site: SiteView): AppText? = PlaceTexts.status(site.status)

    /** What the status means for a dive site; null for an active one. */
    fun statusHelp(site: SiteView): AppText? =
        PlaceTexts.statusHelp(
            site.status,
            proposedHelp = "dive_site_status_proposed_help",
            duplicateHelp = "dive_site_duplicate_help",
            archivedHelp = "dive_site_status_archived_help",
        )

    /** Open the original is offered: a duplicate whose original is named. */
    fun offersOriginal(site: SiteView): Boolean = PlaceTexts.offersOriginal(site.status, site.duplicateOf != null)

    /** The Regulars card's title. */
    val regularsTitle: AppText = AppText.named("dive_site_regulars_card")

    /** The Regulars card with no leader yet. */
    val regularsNone: AppText = AppText.named("dive_site_regulars_none")

    /** The viewer's own count on the card ("You: 6 dives here"). */
    fun yourVisits(entry: SiteRegularEntry): AppText = AppText.count("dive_site_regulars_yours", entry.visits)

    /** The conditions' heading. */
    val conditionsTitle: AppText = AppText.named("dive_site_conditions")

    /**
     * How many dives the conditions come from, and the newest one's date when the AppView gives it: "From 14 dives · Latest Oct 3, 2026".
     */
    fun conditionsFrom(conditions: DiveSiteConditions): AppText {
        val from = AppText.count("dive_site_conditions_from", conditions.dives)
        val latest = conditions.latestOn ?: return from
        return AppText.dotted(from, AppText.named("dive_site_conditions_latest", DateText.isoDate(latest)))
    }

    /** The water temperature, visibility and depth lines in [units], each only when some dive recorded it. */
    fun conditionLines(conditions: DiveSiteConditions, units: UnitSystem): List<AppText> =
        listOfNotNull(
            conditions.medianTemperature?.let { median ->
                AppText.named(
                    "dive_site_conditions_temperature",
                    StatText.temperature(median, units),
                    StatText.temperature(conditions.minTemperature, units),
                    StatText.temperature(conditions.maxTemperature, units),
                )
            },
            conditions.medianVisibility?.let {
                AppText.named("dive_site_conditions_visibility", StatText.depth(it.toDouble() / CM_PER_M, units))
            },
            conditions.medianMaxDepth?.let { median ->
                AppText.named(
                    "dive_site_conditions_depth",
                    StatText.depth(median.toDouble() / CM_PER_M, units),
                    StatText.depth(conditions.maxDepth?.let { it.toDouble() / CM_PER_M }, units),
                )
            },
        )

    /** Each month's median temperature and visibility in [units] ("Jun · 27.0 °C · 18.0 m"), only when more than one month has dives. */
    fun monthLines(conditions: DiveSiteConditions, units: UnitSystem): List<AppText> =
        if (conditions.months.size <= 1) {
            emptyList()
        } else {
            conditions.months.map { month ->
                AppText.named(
                    "dive_site_conditions_month",
                    DateText.monthShort(month.month),
                    StatText.temperature(month.medianTemperature, units),
                    StatText.depth(month.medianVisibility?.let { it.toDouble() / CM_PER_M }, units),
                )
            }
        }

    /** The dives' heading. */
    val dives: AppText = AppText.named("dive_site_dives")

    /** No dives the viewer may see. */
    val noDives: AppText = AppText.named("dive_site_no_dives")

    /** The visits' heading at a site of [kind]: Dives here at a dive site, Visits here at a summit or pass. */
    fun visitsHeading(kind: String): AppText = if (kind == SiteKind.DIVE) dives else AppText.named("summit_visits_heading")

    /** No visits the viewer may see at a site of [kind]. */
    fun noVisits(kind: String): AppText = if (kind == SiteKind.DIVE) noDives else AppText.named("summit_no_visits")

    /** The Regulars card with no regulars yet at a site of [kind]. */
    fun regularsNone(kind: String): AppText = if (kind == SiteKind.DIVE) regularsNone else AppText.named("summit_regulars_none")
}
