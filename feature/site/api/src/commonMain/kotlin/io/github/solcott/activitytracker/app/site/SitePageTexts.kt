package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.segment.PlaceTexts
import io.github.solcott.activitytracker.app.segment.SegmentCreditTexts
import io.github.solcott.activitytracker.app.segment.SignFigure
import io.github.solcott.activitytracker.app.segment.SiteKindTexts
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
import io.github.solcott.activitytracker.lexicon.app.SiteViewerVisits
import io.github.solcott.activitytracker.lexicon.app.SiteVisitCounts
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

/**
 * What a dive site's page says in the trail page's anatomy (sites/site-records, sites/site-conditions, dev/shared-display-text): the status
 * line over the name, the figures card, the Your dives card and each strip's title and summary. Both UIs ask it.
 */
@Suppress("TooManyFunctions") // One per thing the page says, so both UIs ask the same.
object SitePageTexts {
    /** The line over the name: its kind ("Dive site"), with the status of a site that isn't active ("Dive site · Proposed"). */
    fun eyebrow(site: SiteView): AppText = PlaceTexts.withStatus(SiteKindTexts.kind(site.kind), site.status)

    /**
     * The dive sign's figures in [units] (sites/site-records): Deepest (the [conditions]' greatest depth), Dives (their count) and Water
     * (their median temperature), each left out when unknown.
     */
    fun signFigures(conditions: DiveSiteConditions?, units: UnitSystem): List<SignFigure> =
        listOfNotNull(
            conditions?.maxDepth?.let { SignFigure(meters(it, units), AppText.named("dive_site_figure_deepest")) },
            conditions?.let { SignFigure(AppText.whole(it.dives), AppText.named("dive_site_figure_dives")) },
            conditions?.medianTemperature?.let { SignFigure(StatText.temperature(it, units), AppText.named("dive_site_figure_water")) },
        )

    /**
     * The Conditions card's figures in [units] (sites/site-conditions): the median water temperature, visibility and typical depth, each
     * left out when no dive recorded it; empty without [conditions].
     */
    fun conditionFigures(conditions: DiveSiteConditions?, units: UnitSystem): List<SignFigure> =
        conditions
            ?.let { c ->
                listOfNotNull(
                    c.medianTemperature?.let { SignFigure(StatText.temperature(it, units), AppText.named("dive_site_figure_water")) },
                    c.medianVisibility?.let { SignFigure(meters(it, units), AppText.named("dive_site_figure_visibility")) },
                    c.medianMaxDepth?.let { SignFigure(meters(it, units), AppText.named("dive_site_figure_typical")) },
                )
            }
            .orEmpty()

    /** The photo strip's heading. */
    val photosTitle: AppText = AppText.named("dive_site_photos")

    /** The photo strip's count of photos beyond those shown: "+9"; null when it shows them all. */
    fun morePhotos(more: Int): AppText? = more.takeIf { it > 0 }?.let { AppText.named("dive_site_more_photos", AppText.whole(it)) }

    /** The Conditions strip's title. */
    val conditionsTitle: AppText = AppText.named("dive_site_conditions")

    /**
     * The Conditions strip's summary in [units]: "26.5 °C water · 25 m visibility · 18 m typical depth", each part only when some dive
     * recorded it; "No conditions yet" without [conditions] or with nothing recorded.
     */
    fun conditionsSummary(conditions: DiveSiteConditions?, units: UnitSystem): AppText =
        conditions?.let { c ->
            AppText.dotted(
                listOfNotNull(
                    c.medianTemperature?.let { AppText.named("dive_site_summary_water", StatText.temperature(it, units)) },
                    c.medianVisibility?.let { AppText.named("dive_site_summary_visibility", meters(it, units)) },
                    c.medianMaxDepth?.let { AppText.named("dive_site_summary_depth", meters(it, units)) },
                ),
            )
        } ?: conditionsNone

    /** The Conditions strip with nothing to open. */
    val conditionsNone: AppText = AppText.named("dive_site_conditions_none")

    /**
     * Opened, a row per month (month, water, visibility, dives) when more than one month has dives; else none, and the range lines show.
     */
    fun months(conditions: DiveSiteConditions, units: UnitSystem): List<DiveSiteMonthRow> =
        if (conditions.months.size <= 1) {
            emptyList()
        } else {
            conditions.months.map { month ->
                DiveSiteMonthRow(
                    month = DateText.monthShort(month.month),
                    water = StatText.temperature(month.medianTemperature, units),
                    visibility = StatText.elevation(month.medianVisibility?.let { it.toDouble() / CM_PER_M }, units),
                    dives = SiteRegularsTexts.visits(month.dives),
                )
            }
        }

    /** The months' column labels, over their rows: Month, Water, Visibility, Dives. */
    val monthColumns: DiveSiteMonthRow =
        DiveSiteMonthRow(
            month = AppText.named("dive_site_month_label"),
            water = AppText.named("dive_site_water_label"),
            visibility = AppText.named("dive_site_visibility_label"),
            dives = AppText.named("dive_site_figure_dives"),
        )

    /** The Names strip's title. */
    val namesTitle: AppText = AppText.named("dive_site_names")

    /** The About strip's title. */
    val aboutTitle: AppText = AppText.named("dive_site_about")

    /**
     * The About strip's summary: who made the site and its data licence ("By @alice.test · Data licence: CC0-1.0"), or OpenStreetMap's
     * credit in place of the creator for an imported site.
     */
    fun aboutSummary(site: SiteView): AppText {
        val source = if (site.record.source == SegmentSource.OSM) PlaceTexts.osmCredit else SiteTexts.createdBy(site)
        val license = PlaceTexts.license(SegmentCreditTexts.nameOf(site.record.license) ?: site.record.license)
        return AppText.dotted(listOfNotNull(source, license)) ?: source
    }

    /** The Top regular card's title. */
    val topRegular: AppText = SiteTexts.regularsTitle

    /** The Your dives card's title. */
    val yourDives: AppText = AppText.named("dive_site_your_dives")

    /** The board card beside the top Regular for a site of [kind]: Your dives at a dive site, Your place at a summit or pass. */
    fun yourBoardTitle(kind: String): AppText = if (kind == SiteKind.DIVE) yourDives else AppText.named("summit_your_place")

    /**
     * A summit's or pass's sign figures (sites/summits): its Visits, This year and Athletes, each left out when zero, and none without
     * [counts] (a site that isn't active, whose counts follow Regulars).
     */
    fun summitFigures(counts: SiteVisitCounts?): List<SignFigure> =
        counts
            ?.let { c ->
                listOfNotNull(
                    c.visits.takeIf { it > 0 }?.let { SignFigure(AppText.whole(it), AppText.named("summit_figure_visits")) },
                    c.thisYear.takeIf { it > 0 }?.let { SignFigure(AppText.whole(it), AppText.named("summit_figure_this_year")) },
                    c.athletes.takeIf { it > 0 }?.let { SignFigure(AppText.whole(it), AppText.named("summit_figure_athletes")) },
                )
            }
            .orEmpty()

    /** The viewer's own log card's title at a site of [kind]: Your summits, or Your crossings at a pass. */
    fun yourVisitsTitle(kind: String): AppText = AppText.named(if (kind == SiteKind.PASS) "summit_your_passes" else "summit_your_summits")

    /**
     * The viewer's own log as Stat Blocks: how many times, the month and year of the first, and the latest's date, its year left out when
     * it is this year's (the viewer has a first this year).
     */
    fun yourVisitFigures(visits: SiteViewerVisits): List<SignFigure> =
        listOf(
            SignFigure(AppText.whole(visits.count), AppText.named("summit_your_times")),
            SignFigure(monthYear(visits.firstOn), AppText.named("summit_your_first")),
            SignFigure(
                if (visits.firstThisYearOn != null) monthDay(visits.latestOn) else DateText.isoDate(visits.latestOn),
                AppText.named("summit_your_latest"),
            ),
        )

    /** "Your first this year: Jun 22" under the log; null when the viewer hasn't been this year. */
    fun firstThisYear(visits: SiteViewerVisits): AppText? =
        visits.firstThisYearOn?.let { AppText.named("summit_first_this_year", monthDay(it)) }

    private fun monthDay(text: String): AppText =
        LocalDate.Formats.ISO.parseOrNull(text)?.let { DateText.monthDay(it.month.number, it.day) } ?: AppText.written(text)

    private fun monthYear(text: String): AppText =
        LocalDate.Formats.ISO.parseOrNull(text)?.let { DateText.monthYear(it.year, it.month.number) } ?: AppText.written(text)

    /** The Your dives card's count ("6 dives"); null when the viewer isn't on the board. */
    fun yourDivesValue(viewer: SiteRegularEntry?): AppText? = viewer?.let(SiteRegularsTexts::visits)

    /** The Your dives card's place on the board ("#4 on the board"); null when the viewer isn't on it. */
    fun yourRank(viewer: SiteRegularEntry?): AppText? = viewer?.let { AppText.named("dive_site_your_rank", AppText.whole(it.rank)) }

    /** The Your dives card when the viewer has none. */
    val yourDivesNone: AppText = AppText.named("dive_site_your_dives_none")

    private fun meters(cm: Long, units: UnitSystem): AppText = StatText.elevation(cm.toDouble() / CM_PER_M, units)
}

/**
 * One month of a site's conditions, opened under its Conditions strip: the [month], its median [water] and [visibility], and its [dives].
 */
@Immutable data class DiveSiteMonthRow(val month: AppText, val water: AppText, val visibility: AppText, val dives: AppText)

/** The strips of a dive site's page, which open one at a time. */
enum class SiteStrip {
    Names,
    About,
}
