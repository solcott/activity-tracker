package io.github.solcott.activitytracker.app.site

import io.github.solcott.activitytracker.app.segment.ConditionsCard
import io.github.solcott.activitytracker.app.segment.CragTexts
import io.github.solcott.activitytracker.app.segment.OfficialStatusTexts
import io.github.solcott.activitytracker.app.segment.PhotoThumb
import io.github.solcott.activitytracker.app.segment.ReportNote
import io.github.solcott.activitytracker.app.segment.SignFigure
import io.github.solcott.activitytracker.app.segment.TagToggle
import io.github.solcott.activitytracker.app.segment.TrailReportTexts
import io.github.solcott.activitytracker.app.segment.TrailStewardTexts
import io.github.solcott.activitytracker.app.segment.morePhotos
import io.github.solcott.activitytracker.app.segment.seeAllPhotos
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.CragConditions
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.SiteConditionGroup
import io.github.solcott.activitytracker.lexicon.app.SiteReportView
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteVisitCounts
import io.github.solcott.activitytracker.lexicon.app.closed
import io.github.solcott.activitytracker.lexicon.app.currentName
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone

/**
 * What a crag's page says (sites/crags), which both UIs resolve: its sign's figures and closure, its Conditions card from climbers' reports
 * under the land manager's and the steward's word (DESIGN.md "The One Authority Rule"), the report sheet's tags, and About's lines.
 */
object CragPageTexts {
    /** A crag tag's name ("Seeping"). */
    fun tag(value: String): AppText = AppText.named("crag_condition_$value")

    /** The report sheet's tag toggles, with [selected] on. */
    fun toggles(selected: Set<String>): ImmutableList<TagToggle> =
        SiteConditionGroup.ROCK.tags.map { TagToggle(it, tag(it), it in selected) }.toImmutableList()

    /** The report sheet's question. */
    val question: AppText = AppText.named("crag_report_question")

    /** The report sheet's public notice: its photos stay on the crag. */
    val notice: AppText = AppText.named("crag_report_public")

    /** The photo limit under the report sheet's Photos: a crag's report takes new photos alone, so nothing carries over from a ride. */
    val photosLimit: AppText = AppText.named("crag_photos_limit")

    /**
     * The crag sign's figures (sites/crags): Routes (Problems at a boulder field), Visits and Climbers, each left out when zero or unknown.
     */
    fun figures(site: SiteView, counts: SiteVisitCounts?): List<SignFigure> {
        val climbing = site.record.climbing
        // Its active route records once it has any, else OSM's count (sites/crags).
        val routes = site.activeRoutes?.takeIf { it > 0 } ?: climbing?.routes
        return listOfNotNull(
            routes?.takeIf { it > 0 }?.let { SignFigure(AppText.whole(it), CragTexts.routesLabel(climbing)) },
            counts?.visits?.takeIf { it > 0 }?.let { SignFigure(AppText.whole(it), AppText.named("summit_figure_visits")) },
            counts?.athletes?.takeIf { it > 0 }?.let { SignFigure(AppText.whole(it), AppText.named("crag_figure_climbers")) },
        )
    }

    /** Whether a land manager's closure or a steward's Closed applies now: the sign's status slot reads Closed. */
    fun closed(site: SiteView, now: Instant): Boolean =
        site.officialStatus?.closed == true ||
            TrailStewardTexts.leading(site.landManager, site.stewardship, now)?.status?.state == OfficialTrailState.CLOSED

    /**
     * The crag's Conditions card at [now] in [zone]: the land manager's band and the steward's lines first, then the climbers' lead tag,
     * their other tags, the newest note and photos, or "No recent reports" with the last report; null when there's nothing and the viewer
     * may not report. [canWrite] says whether this session can post.
     */
    fun card(site: SiteView, now: Instant, zone: TimeZone, canWrite: Boolean, offersStatus: Boolean = false): ConditionsCard? {
        val conditions = site.cragConditions
        val mayReport = canWrite && site.viewer?.canReport == true
        val steward =
            TrailStewardTexts.card(site.officialStatus, TrailStewardTexts.leading(site.landManager, site.stewardship, now), null, now, zone)
                ?.takeUnless { it.isEmpty }
        val official =
            site.officialStatus?.takeUnless { steward?.replacesOfficialBand == true }?.let { OfficialStatusTexts.band(it, now, zone) }
        val shows = conditions != null || mayReport || offersStatus || official != null || steward != null
        if (!shows) return null
        val current = conditions != null && conditions.climbers > 0
        val photos = conditions?.photos.orEmpty().take(STRIP)
        val total = conditions?.photoCount ?: 0
        return ConditionsCard(
            official = official,
            steward = steward,
            lead = conditions?.lead?.let(::tag),
            leadLine = conditions?.takeIf { current }?.let { leadLine(it, now, zone) },
            tags = tagCounts(conditions),
            note = conditions?.latestNote?.let { note(it, now, zone) },
            empty = AppText.named("crag_conditions_none").takeUnless { current },
            emptyDetail = conditions?.takeUnless { current }?.let { lastReport(it, now, zone) },
            photos = photos.map(::thumb).toImmutableList(),
            morePhotos = morePhotos(total, photos.size, STRIP),
            seeAll = seeAllPhotos(total, photos.size),
            offersReport = mayReport,
            opensReports = false,
            bandLeads = true,
            offersAddPhotos = false,
            offersStatus = offersStatus,
        )
    }

    /** "3 climbers · latest 2 days ago". */
    fun leadLine(conditions: CragConditions, now: Instant, zone: TimeZone): AppText? {
        val latest = conditions.latestAt ?: return null
        val climbers = conditions.leadClimbers ?: conditions.climbers
        return AppText.Plural(
            "crag_conditions_climbers",
            climbers,
            persistentListOf(AppText.whole(climbers), TrailReportTexts.age(latest, now, zone)),
        )
    }

    /** Each of [conditions]' other tags with how many climbers gave it ("Damp · 2"). */
    private fun tagCounts(conditions: CragConditions?): ImmutableList<AppText> =
        conditions
            ?.tags
            .orEmpty()
            .map { AppText.named("trail_condition_count", tag(it.value), AppText.whole(it.climbers)) }
            .toImmutableList()

    /** "Last report: Wet, 3 weeks ago", for conditions no longer current; null when none was tagged. */
    private fun lastReport(conditions: CragConditions, now: Instant, zone: TimeZone): AppText? {
        val at = conditions.lastReportAt ?: return null
        return AppText.joined(conditions.lastReportTags.orEmpty().map(::tag))?.let {
            AppText.named("trail_conditions_last", it, TrailReportTexts.age(at, now, zone))
        }
    }

    private fun note(report: SiteReportView, now: Instant, zone: TimeZone): ReportNote? =
        report.note?.let { ReportNote(report.author.shownName, TrailReportTexts.age(report.indexedAt, now, zone), it) }

    private fun thumb(image: ActivityMediaView.Image): PhotoThumb = PhotoThumb(image.fullsize, image.alt)

    /** The report sheet's subtitle: the crag's name. */
    fun subtitle(site: SiteView): AppText = AppText.written(site.currentName)

    private const val STRIP = TrailReportTexts.STRIP
}
