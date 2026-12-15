package io.github.solcott.activitytracker.app.site

import io.github.solcott.activitytracker.app.segment.PhotoThumb
import io.github.solcott.activitytracker.app.segment.ReportNote
import io.github.solcott.activitytracker.app.segment.TrailReportTexts
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.SiteReportView
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone

/** The pieces a crag's and a spot's Conditions cards share: the newest note, a photo's thumb, a tag's count and the last report. */
internal object SiteReportTexts {
    /** The newest report's note with its author and age; null when it has none. */
    fun note(report: SiteReportView, now: Instant, zone: TimeZone): ReportNote? =
        report.note?.let { ReportNote(report.author.shownName, TrailReportTexts.age(report.indexedAt, now, zone), it) }

    fun thumb(image: ActivityMediaView.Image): PhotoThumb = PhotoThumb(image.fullsize, image.alt)

    /** Each of [items] as its tag's name with how many gave it ("Damp · 2"). */
    fun <T> tagCounts(items: List<T>?, name: (T) -> AppText, count: (T) -> Int): ImmutableList<AppText> =
        items.orEmpty().map { AppText.named("trail_condition_count", name(it), AppText.whole(count(it))) }.toImmutableList()

    /** "Last report: Wet, 3 weeks ago", for conditions no longer current; null when none was reported or tagged. */
    fun lastReport(at: Instant?, tags: List<String>?, tag: (String) -> AppText, now: Instant, zone: TimeZone): AppText? {
        if (at == null) return null
        return AppText.joined(tags.orEmpty().map(tag))?.let {
            AppText.named("trail_conditions_last", it, TrailReportTexts.age(at, now, zone))
        }
    }
}
