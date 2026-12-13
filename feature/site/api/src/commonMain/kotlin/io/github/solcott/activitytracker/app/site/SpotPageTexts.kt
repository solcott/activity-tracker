package io.github.solcott.activitytracker.app.site

import io.github.solcott.activitytracker.app.segment.ConditionCell
import io.github.solcott.activitytracker.app.segment.ConditionsCard
import io.github.solcott.activitytracker.app.segment.OfficialStatusTexts
import io.github.solcott.activitytracker.app.segment.PhotoThumb
import io.github.solcott.activitytracker.app.segment.ReportNote
import io.github.solcott.activitytracker.app.segment.SignFigure
import io.github.solcott.activitytracker.app.segment.SpotTexts
import io.github.solcott.activitytracker.app.segment.TagGroup
import io.github.solcott.activitytracker.app.segment.TagToggle
import io.github.solcott.activitytracker.app.segment.TrailReportTexts
import io.github.solcott.activitytracker.app.segment.morePhotos
import io.github.solcott.activitytracker.app.segment.seeAllPhotos
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.SiteConditionGroup
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteReportView
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteVisitCounts
import io.github.solcott.activitytracker.lexicon.app.SpotConditions
import io.github.solcott.activitytracker.lexicon.app.isAdvisory
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone

/**
 * What a surf or swim spot's page says (sites/water-spots), which both UIs resolve: its sign's figures and advisory, its Conditions card of
 * cells, one per group, from people's reports under an agency's advisory (DESIGN.md "The One Authority Rule"), the report sheet's groups,
 * and About's lines.
 */
@Suppress("TooManyFunctions") // One per line of the page, so both UIs ask the same.
object SpotPageTexts {
    /** A spot tag's name ("Waist–chest"). */
    fun tag(value: String): AppText = AppText.named("spot_condition_$value")

    /** A group's heading ("Size"). */
    fun groupTitle(group: SiteConditionGroup): AppText = AppText.named("spot_group_${group.token}")

    /** The report sheet's question. */
    val question: AppText = AppText.named("spot_report_question")

    /** The report sheet's public notice: anyone can see the report and that its author was here today. */
    val notice: AppText = AppText.named("spot_report_public")

    /** The report sheet's groups for a spot of [kind], each tag on when in [selected]. */
    fun groups(kind: String, selected: Set<String>): ImmutableList<TagGroup> =
        SiteConditionGroup.keptBy(kind)
            .map { group -> TagGroup(groupTitle(group), group.tags.map { TagToggle(it, tag(it), it in selected) }.toImmutableList()) }
            .toImmutableList()

    /**
     * [selected] with [value] toggled: a tag of a single-choice group (Size, Surface, Wind) replaces the group's other answer, and any
     * other tag (a hazard, a crag's rock) is toggled on its own.
     */
    fun toggled(selected: Set<String>, value: String): Set<String> {
        if (value in selected) return selected - value
        val group = SiteConditionGroup.of(value)
        val others = if (group?.singleChoice == true) group.tags.toSet() else emptySet()
        return selected - others + value
    }

    /** Where the water stepper starts: the spot's median reported temperature, else 16 °C. */
    fun waterStart(site: SiteView): Int = site.spotConditions?.waterTemp ?: DEFAULT_WATER

    /**
     * The spot sign's figures: Visits, This year and Surfers (Riders at a kite or windsurf spot, Swimmers at a swim spot), each left out
     * when zero or unknown.
     */
    fun figures(site: SiteView, counts: SiteVisitCounts?): List<SignFigure> =
        listOfNotNull(
            counts?.visits?.takeIf { it > 0 }?.let { SignFigure(AppText.whole(it), AppText.named("summit_figure_visits")) },
            counts?.thisYear?.takeIf { it > 0 }?.let { SignFigure(AppText.whole(it), AppText.named("summit_figure_this_year")) },
            counts?.athletes?.takeIf { it > 0 }?.let { SignFigure(AppText.whole(it), SpotTexts.peopleLabel(site.kind, site.record.water)) },
        )

    /** Whether an agency advisory applies now: the sign's status slot reads Advisory. */
    fun advisory(site: SiteView): Boolean = site.officialStatus?.isAdvisory == true

    /**
     * The spot's Conditions card at [now] in [zone]: the agency's band first, then a cell per group of the spot's kind (a surf spot's Size,
     * Surface, Wind and Water; a swim spot's Water, Surface and Hazards), the hazards named as chips, the newest note and photos, or "No
     * reports in the last few hours" with the last report; null when there's nothing and the viewer may not report.
     */
    fun card(site: SiteView, now: Instant, zone: TimeZone, canWrite: Boolean): ConditionsCard? {
        val conditions = site.spotConditions
        val mayReport = canWrite && site.viewer?.canReport == true
        val official = site.officialStatus?.let { OfficialStatusTexts.band(it, now, zone) }
        if (conditions == null && !mayReport && official == null) return null
        val current = conditions != null && conditions.reporters > 0
        val photos = conditions?.photos.orEmpty().take(STRIP)
        val total = conditions?.photoCount ?: 0
        return ConditionsCard(
            official = official,
            leadLine = conditions?.takeIf { current }?.let { leadLine(site.kind, it, now, zone) },
            tags = hazards(conditions),
            note = conditions?.latestNote?.let { note(it, now, zone) },
            empty = AppText.named("spot_conditions_none").takeUnless { current },
            emptyDetail = conditions?.takeUnless { current }?.let { lastReport(it, now, zone) },
            photos = photos.map(::thumb).toImmutableList(),
            morePhotos = morePhotos(total, photos.size, STRIP),
            seeAll = seeAllPhotos(total, photos.size),
            offersReport = mayReport,
            opensReports = false,
            bandLeads = true,
            offersAddPhotos = false,
            cells = if (current) cells(site.kind, conditions) else persistentListOf(),
        )
    }

    /** The cells of a spot of [kind], in its order, from [conditions]. */
    fun cells(kind: String, conditions: SpotConditions?): ImmutableList<ConditionCell> {
        val water =
            ConditionCell(AppText.named("spot_group_water"), null, conditions?.waterTemp, conditions?.waterTempCount?.takeIf { it > 0 })
        fun lead(group: SiteConditionGroup): ConditionCell {
            val lead = conditions?.groups?.firstOrNull { it.group == group.token }
            return ConditionCell(groupTitle(group), lead?.value?.let(::tag), count = lead?.reporters?.takeIf { it > 0 })
        }
        fun hazard(): ConditionCell {
            val top = conditions?.hazards.orEmpty().maxByOrNull { it.reporters }
            return ConditionCell(groupTitle(SiteConditionGroup.HAZARDS), top?.value?.let(::tag), count = top?.reporters)
        }
        return when (kind) {
            SiteKind.SWIM -> listOf(water, lead(SiteConditionGroup.SURFACE), hazard())
            else -> listOf(lead(SiteConditionGroup.SIZE), lead(SiteConditionGroup.SURFACE), lead(SiteConditionGroup.WIND), water)
        }.toImmutableList()
    }

    /** "From 3 surfers · latest 40 min ago", or swimmers at a swim spot. */
    fun leadLine(kind: String, conditions: SpotConditions, now: Instant, zone: TimeZone): AppText? {
        val latest = conditions.latestAt ?: return null
        return AppText.Plural(
            if (kind == SiteKind.SWIM) "spot_conditions_swimmers" else "spot_conditions_surfers",
            conditions.reporters,
            persistentListOf(AppText.whole(conditions.reporters), TrailReportTexts.age(latest, now, zone)),
        )
    }

    /** Each hazard anyone named, with how many ("Algae · 2"), so one swimmer's word is never hidden behind a majority. */
    private fun hazards(conditions: SpotConditions?): ImmutableList<AppText> =
        conditions
            ?.hazards
            .orEmpty()
            .map { AppText.named("trail_condition_count", tag(it.value), AppText.whole(it.reporters)) }
            .toImmutableList()

    /** "Last report: Clean, 2 days ago", for conditions no longer current; null when none was tagged. */
    private fun lastReport(conditions: SpotConditions, now: Instant, zone: TimeZone): AppText? {
        val at = conditions.lastReportAt ?: return null
        return AppText.joined(conditions.lastReportTags.orEmpty().map(::tag))?.let {
            AppText.named("trail_conditions_last", it, TrailReportTexts.age(at, now, zone))
        }
    }

    private fun note(report: SiteReportView, now: Instant, zone: TimeZone): ReportNote? =
        report.note?.let { ReportNote(report.author.shownName, TrailReportTexts.age(report.indexedAt, now, zone), it) }

    private fun thumb(image: ActivityMediaView.Image): PhotoThumb = PhotoThumb(image.fullsize, image.alt)

    private const val STRIP = TrailReportTexts.STRIP
    private const val DEFAULT_WATER = 160
}
