package io.github.solcott.activitytracker.app.site

import io.github.solcott.activitytracker.app.segment.CreditLine
import io.github.solcott.activitytracker.app.segment.PlaceSignWarning
import io.github.solcott.activitytracker.app.segment.PlaceTexts
import io.github.solcott.activitytracker.app.segment.SegmentCreditTexts
import io.github.solcott.activitytracker.app.segment.SiteKindTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitFactors.CM_PER_M
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.DiveSiteConditions
import io.github.solcott.activitytracker.lexicon.app.DiveType
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRegularEntry
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.overheadType
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.e7ToDegrees

/**
 * What a dive site's page says (sites/site-records, sites/site-conditions, sites/site-regulars, dev/shared-display-text): the site's
 * radius, creator, credit and status, its Regulars card, its conditions in the viewer's units and its dives' heading. Both UIs ask it.
 */
@Suppress("TooManyFunctions") // One per thing the page says, so both UIs ask the same.
object SiteTexts {
    /** "Within 30 m of its centre", in the viewer's units. */
    fun radius(site: SiteView, units: UnitSystem): AppText =
        AppText.named("dive_site_radius", StatText.elevation(site.record.radius.toDouble(), units))

    /**
     * The sign's kicker and a place row's line naming the site's kind (sites/site-records): "Cave · Dive site" or "Cavern · Dive site" for
     * an overhead dive site, else its kind ("Dive site", "Summit").
     */
    fun kicker(site: SiteView): AppText =
        when (site.record.overheadType) {
            DiveType.CAVE -> AppText.named("dive_site_kind_cave")
            DiveType.CAVERN -> AppText.named("dive_site_kind_cavern")
            else -> SiteKindTexts.kind(site.kind)
        }

    /** Whether the site is a cave or cavern dive site, whose ring holds the line arrow. */
    fun isOverhead(site: SiteView): Boolean = site.record.overheadType != null

    /** Where a map draws a cave's or cavern's line arrow: the site's centre; null for any other site. */
    fun lineArrowAt(site: SiteView): GeoPoint? =
        site.takeIf(::isOverhead)?.record?.let { GeoPoint(it.lat.e7ToDegrees(), it.lng.e7ToDegrees()) }

    /** The overhead band of a cave or cavern dive site's sign: "Overhead environment" over the type's line; null for any other site. */
    fun warning(site: SiteView): PlaceSignWarning? =
        when (site.record.overheadType) {
            DiveType.CAVE -> PlaceSignWarning(overheadTitle, AppText.named("dive_site_overhead_cave"))
            DiveType.CAVERN -> PlaceSignWarning(overheadTitle, AppText.named("dive_site_overhead_cavern"))
            else -> null
        }

    private val overheadTitle: AppText = AppText.named("dive_site_overhead_title")

    /**
     * About's Access line for an imported site (source `osm` or `agency`): "Access: Entry fee · Permit required · Ginnie Springs Outdoors",
     * each piece only when present; null for an athlete's site, whose word on entry rules isn't shown, and for one with no access.
     */
    fun access(site: SiteView): AppText? {
        val access = site.record.access?.takeIf { site.record.source == SegmentSource.OSM || site.record.source == SegmentSource.AGENCY }
        val parts =
            listOfNotNull(
                AppText.named("dive_site_access_fee").takeIf { access?.fee == true },
                AppText.named("dive_site_access_permit").takeIf { access?.permit == true },
                access?.operator?.trim()?.takeIf { it.isNotEmpty() }?.let(AppText::written),
            )
        return AppText.dotted(parts)?.let { AppText.named("dive_site_access", it) }
    }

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
    fun visitsHeading(kind: String): AppText =
        when (kind) {
            SiteKind.DIVE -> dives
            SiteKind.CRAG -> AppText.named("crag_visits_heading")
            SiteKind.SURF -> AppText.named("spot_visits_surf")
            SiteKind.SWIM -> AppText.named("spot_visits_swim")
            SiteKind.VENUE -> AppText.named("venue_visits_heading")
            else -> AppText.named("summit_visits_heading")
        }

    /** No visits the viewer may see at a site of [kind]. */
    fun noVisits(kind: String): AppText =
        when (kind) {
            SiteKind.DIVE -> noDives
            SiteKind.CRAG -> AppText.named("crag_no_visits")
            SiteKind.SURF -> AppText.named("spot_no_visits_surf")
            SiteKind.SWIM -> AppText.named("spot_no_visits_swim")
            SiteKind.VENUE -> AppText.named("venue_no_visits")
            else -> AppText.named("summit_no_visits")
        }

    /** The Regulars card with no regulars yet at a site of [kind]. */
    fun regularsNone(kind: String): AppText =
        when (kind) {
            SiteKind.DIVE -> regularsNone
            SiteKind.VENUE -> AppText.named("venue_regulars_none")
            else -> AppText.named("summit_regulars_none")
        }
}
