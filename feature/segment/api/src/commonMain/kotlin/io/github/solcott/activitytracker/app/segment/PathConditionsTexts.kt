package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.GetPathConditions
import io.github.solcott.activitytracker.lexicon.app.OfficialStatus
import io.github.solcott.activitytracker.lexicon.app.TrailCondition
import io.github.solcott.activitytracker.lexicon.app.TrailStewardship
import io.github.solcott.activitytracker.lexicon.app.TrailWorkdayView
import io.github.solcott.activitytracker.lexicon.app.closed
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone

/** The words the Trail page's Conditions card shows (segments/trail-reports), which both UIs resolve; its lines are [TrailReportTexts]'. */
object PathConditionsTexts {
    /** How many photos the Trail card's strip shows: one more than a segment's. */
    const val STRIP = TrailReportTexts.STRIP + 1

    /** "Reports on 3 of 8 segments, last 14 days". */
    fun summary(withReports: Int, segments: Int): AppText =
        AppText.Plural("path_conditions_summary", segments, persistentListOf(AppText.whole(withReports), AppText.whole(segments)))

    /**
     * The Trail page's Conditions card from [rollUp] at [now], with the trail's own [official] status (segments/official-trail-status), or
     * null when no segment has reports, an official closure or photos and the trail has no official status: never for its official photo
     * alone.
     */
    @Suppress("LongParameterList") // The roll-up, the clock, and the trail's own status, steward and work day.
    fun card(
        rollUp: GetPathConditions.Output,
        now: Instant,
        zone: TimeZone,
        official: OfficialStatus? = null,
        stewardship: TrailStewardship? = null,
        workday: TrailWorkdayView? = null,
    ): PathConditionsCard? {
        val steward = TrailStewardTexts.card(official, stewardship, workday, now, zone)
        // By its photos, not their count: the trail's official photo is counted too, which the page shows with its description.
        val unreported = rollUp.segments.isEmpty() && rollUp.photos.isEmpty()
        if (unreported && official == null && steward == null) return null
        val photos = rollUp.photos.take(STRIP)
        val reported = rollUp.segments.count { it.conditions.riders > 0 }
        return PathConditionsCard(
            summary = summary(reported, rollUp.segmentCount).takeIf { reported > 0 },
            official = official?.takeUnless { steward?.replacesOfficialBand == true }?.let { OfficialStatusTexts.band(it, now, zone) },
            steward = steward,
            segments = rollUp.segments.map { row(it, now, zone) }.toImmutableList(),
            photos = photos.map(TrailReportTexts::thumb).toImmutableList(),
            morePhotos = morePhotos(rollUp.photoCount, photos.size, STRIP),
            seeAll = seeAllPhotos(rollUp.photoCount, photos.size),
        )
    }

    /**
     * One segment's row: its two leading conditions ("Closed · Downed tree"), riders, when its riders closed it, and its official closure.
     */
    private fun row(segment: GetPathConditions.SegmentConditions, now: Instant, zone: TimeZone): PathConditionRow {
        val c = segment.conditions
        val closed = c.lead == TrailCondition.CLOSED
        val official = segment.officialStatus?.takeIf { it.closed }?.let(OfficialStatusTexts::title)
        val steward =
            (TrailStewardTexts.segmentRow(segment.landManager, now) ?: TrailStewardTexts.segmentRow(segment.stewardship, now)).takeIf {
                official == null
            }
        val shown = listOfNotNull(c.lead) + c.tags.map { it.value }.filter { it != TrailCondition.CLOSED || !closed }
        return PathConditionRow(
            uri = segment.segment.value,
            name = segment.name,
            lead =
                shown.take(2).map(TrailReportTexts::tag).reduceOrNull { first, next ->
                    AppText.dotted(first, next)
                },
            riders = TrailReportTexts.leadLine(c, now, zone),
            closed = closed || official != null || steward != null,
            closedLine =
                c.latestAt
                    ?.takeIf { closed }
                    ?.let {
                        AppText.dotted(
                            TrailReportTexts.tag(TrailCondition.CLOSED),
                            TrailReportTexts.age(it, now, zone),
                        )
                    },
            officialClosed = official,
            stewardClosed = steward,
        )
    }
}
