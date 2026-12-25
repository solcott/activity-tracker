package io.github.solcott.activitytracker.app.site

import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.moderation.ModerationTexts
import io.github.solcott.activitytracker.app.segment.ConditionsCard
import io.github.solcott.activitytracker.app.segment.OfficialStatusBand
import io.github.solcott.activitytracker.app.segment.PhotoThumb
import io.github.solcott.activitytracker.app.segment.ReportNote
import io.github.solcott.activitytracker.app.segment.TrailReportTexts
import io.github.solcott.activitytracker.app.segment.morePhotos
import io.github.solcott.activitytracker.app.segment.seeAllPhotos
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.SiteConditionGroup
import io.github.solcott.activitytracker.lexicon.app.SiteReportView
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone

/**
 * What crag and spot reports say (sites/crags, sites/water-spots): the pieces their Conditions cards share (the newest note, a photo's
 * thumb, a tag's count and the last report), and a report's tags in their list.
 */
object SiteReportTexts {
    /** A crag's or spot's tag by name ("Seeping", "Waist–chest"). */
    fun tag(value: String): AppText =
        if (SiteConditionGroup.of(value) == SiteConditionGroup.ROCK) CragPageTexts.tag(value) else SpotPageTexts.tag(value)

    /** [report]'s tags by name, then a spot's water temperature in [units] ("Clean", "Water 16 °C"). */
    fun tags(report: SiteReportView, units: UnitSystem): List<AppText> =
        report.conditions.map(::tag) +
            listOfNotNull(report.waterTemp?.let { AppText.named("spot_report_water", StatText.wholeTemperature(it.toLong(), units)) })

    /** Why [report]'s photos are shown behind a cover, by its labels and its author's; null for none. */
    fun blurOf(report: SiteReportView): AppText? =
        ModerationDecision.mediaOf(report.labels, report.author.labels)?.let(ModerationTexts::blur)

    /**
     * The Conditions card of a crag or a spot, as far as the two are alike: the agency's band ([official]) first, the newest [note], the
     * [photos] of [total] on its strip, and [none] with the [last] report when nothing is [current]. [reported] says whether there's any
     * report to list, [mayReport] whether the viewer may add one.
     */
    @Suppress("LongParameterList") // What a crag's and a spot's conditions each keep their own way.
    internal fun card(
        official: OfficialStatusBand?,
        note: ReportNote?,
        photos: List<ActivityMediaView.Image>,
        total: Int,
        current: Boolean,
        none: AppText,
        last: AppText?,
        reported: Boolean,
        mayReport: Boolean,
    ): ConditionsCard {
        val strip = photos.take(TrailReportTexts.STRIP)
        return ConditionsCard(
            official = official,
            note = note,
            empty = none.takeUnless { current },
            emptyDetail = last.takeUnless { current },
            photos = strip.map(::thumb).toImmutableList(),
            morePhotos = morePhotos(total, strip.size, TrailReportTexts.STRIP),
            seeAll = seeAllPhotos(total, strip.size),
            offersReport = mayReport,
            // With no report there is nothing to list.
            opensReports = reported,
            bandLeads = true,
            offersAddPhotos = false,
        )
    }

    /** The newest report's note with its author and age; null when it has none. */
    internal fun note(report: SiteReportView, now: Instant, zone: TimeZone): ReportNote? =
        report.note?.let {
            ReportNote(report.author.shownName, TrailReportTexts.age(report.indexedAt, now, zone), MentionText.of(it, report.noteFacets))
        }

    internal fun thumb(image: ActivityMediaView.Image): PhotoThumb = PhotoThumb(image.fullsize, image.alt)

    /** Each of [items] as its tag's name with how many gave it ("Damp · 2"), as a trail's card does. */
    internal fun <T> tagCounts(items: List<T>?, name: (T) -> AppText, count: (T) -> Int): ImmutableList<AppText> =
        TrailReportTexts.tagCounts(items, name, count)

    /** "Last report: Wet, 3 weeks ago", for conditions no longer current; null when none was reported or tagged. */
    internal fun lastReport(at: Instant?, tags: List<String>?, tag: (String) -> AppText, now: Instant, zone: TimeZone): AppText? =
        TrailReportTexts.lastReport(at, tags, tag, now, zone)
}
