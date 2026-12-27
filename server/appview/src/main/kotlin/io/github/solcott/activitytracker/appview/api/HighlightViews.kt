package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityBestEfforts
import io.github.solcott.activitytracker.appview.db.ActivityHighlights
import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.segments.MarkedPass
import io.github.solcott.activitytracker.appview.segments.RANK_MS_OF_EFFORT
import io.github.solcott.activitytracker.appview.segments.plausibleEffort
import io.github.solcott.activitytracker.appview.segments.visibleEfforts
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.Highlight
import io.github.solcott.activitytracker.lexicon.app.HighlightKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.isRanked
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

/**
 * An activity its athlete's records are judged over (feed/activity-highlights, segments/personal-marks), whatever its visibility: not taken
 * down, nor shown as part of another as a recording or a member of a combined activity, which would be compared with itself.
 */
internal fun countsForRecords(): Op<Boolean> =
    not(labelled(Activities.uri, LabelValues.TAKEDOWN, Activities.cid)) and notRecording() and not(isMember())

/**
 * [author]'s passes over [segments] (every one when null) as `PersonalMarks` compares them, all their own, Only me ones included: what both
 * the activity page's marks and the kept highlights are judged from, so the two agree.
 */
internal fun JdbcTransaction.markedPasses(author: String, segments: List<String>?): List<MarkedPass> {
    val plausible = plausibleEffort()
    return visibleEfforts()
        .select(
            SegmentEfforts.id,
            SegmentEfforts.segmentUri,
            SegmentEfforts.activityUri,
            Activities.startedAt,
            SegmentEfforts.startOffsetS,
            SegmentEfforts.eBike,
            RANK_MS_OF_EFFORT,
            plausible,
        )
        .where {
            (SegmentEfforts.authorDid eq author) and
                (segments?.let { SegmentEfforts.segmentUri inList it } ?: Op.TRUE) and
                countsForRecords()
        }
        .map {
            MarkedPass(
                it[SegmentEfforts.id],
                segment = it[SegmentEfforts.segmentUri],
                activity = it[SegmentEfforts.activityUri],
                startedAt = it[Activities.startedAt],
                offset = it[SegmentEfforts.startOffsetS],
                eBike = it[SegmentEfforts.eBike],
                timeMs = it[RANK_MS_OF_EFFORT].takeIf { _ -> it[plausible] },
            )
        }
}

/** A row of [ActivityHighlights]: what a highlight is on. */
internal data class HighlightRow(val activity: String, val kind: String, val subject: String, val seconds: Int?, val tick: Int?)

/**
 * The highlights of a page's activities, read once and served by kind (feed/activity-highlights). Each is given only where its viewer may
 * see the row it is on, under that row's own rule, so nothing tells anyone else that there was one.
 */
internal class PageHighlights(rows: List<HighlightRow>) {
    private val byKind = rows.groupBy { it.kind }
    private val firstVisits = of(HighlightKind.FIRST_VISIT).map { it.activity to it.subject }.toSet()

    fun of(kind: String): List<HighlightRow> = byKind[kind].orEmpty()

    /** [sites] with the first visits among those reached marked. */
    fun marked(activity: String, sites: VisitedSites): VisitedSites =
        sites.copy(
            reached =
                sites.reached.map { reach ->
                    if (activity to reach.site.uri.value in firstVisits) reach.copy(firstVisit = true) else reach
                },
        )
}

internal fun JdbcTransaction.pageHighlights(activities: List<String>): PageHighlights =
    PageHighlights(
        ActivityHighlights.select(
                ActivityHighlights.activityUri,
                ActivityHighlights.kind,
                ActivityHighlights.subject,
                ActivityHighlights.seconds,
                ActivityHighlights.tickIndex,
            )
            .where { ActivityHighlights.activityUri inList activities }
            .map {
                HighlightRow(
                    it[ActivityHighlights.activityUri],
                    it[ActivityHighlights.kind],
                    it[ActivityHighlights.subject],
                    it[ActivityHighlights.seconds],
                    it[ActivityHighlights.tickIndex],
                )
            },
    )

/**
 * `activityView.highlights` of each activity in [page], the leading one first: PRs over distances, longest first; new hardest sends, a
 * route before a boulder; the segment PRs as one; and first visits in the order reached. [sites] and [ticks] are what the viewer is served,
 * already marked, so a visit or send they may not see is named nowhere.
 */
internal fun JdbcTransaction.highlightsOf(
    page: PageHighlights,
    viewer: Did?,
    sites: Map<String, VisitedSites>,
    ticks: Map<String, ActivityTicks>,
): Map<String, List<Highlight>> {
    val distances = distancePrsOf(page.of(HighlightKind.DISTANCE_PR), viewer)
    val segments = segmentPrsOf(page.of(HighlightKind.SEGMENT_PR), viewer)
    val sends = ticks.mapValues { (_, its) ->
        its.hardest.sorted().map { Highlight(HighlightKind.HARDEST_SEND, boulder = it) }
    }
    val visits = sites.mapValues { (_, its) ->
        its.reached
            .filter { it.firstVisit == true }
            .map { Highlight(HighlightKind.FIRST_VISIT, name = it.site.name, siteKind = it.site.kind) }
    }
    val activities = distances.keys + segments.keys + sends.keys + visits.keys
    return activities
        .associateWith { activity ->
            listOf(distances, sends, segments, visits).flatMap { it[activity].orEmpty() }.take(ActivityView.MAX_HIGHLIGHTS)
        }
        .filterValues { it.isNotEmpty() }
}

/** The distance PRs of [rows] whose very time [viewer] may see among its activity's best efforts. */
private fun JdbcTransaction.distancePrsOf(rows: List<HighlightRow>, viewer: Did?): Map<String, List<Highlight>> {
    if (rows.isEmpty()) return emptyMap()
    val seen =
        ActivityBestEfforts.select(ActivityBestEfforts.activityUri, ActivityBestEfforts.distance, ActivityBestEfforts.seconds)
            .where {
                (ActivityBestEfforts.activityUri inList rows.map { it.activity }.distinct()) and ActivityBestEfforts.rowsVisibleTo(viewer)
            }
            .map { Triple(it[ActivityBestEfforts.activityUri], it[ActivityBestEfforts.distance], it[ActivityBestEfforts.seconds]) }
            .toSet()
    return rows
        .mapNotNull { row -> row.seconds?.let { Triple(row.activity, row.subject.toInt(), it) } }
        .filter { it in seen }
        .sortedByDescending { (_, distance) -> distance }
        .groupBy({ it.first }) { (_, distance, seconds) ->
            Highlight(HighlightKind.DISTANCE_PR, distance = distance, seconds = seconds)
        }
}

/** The segment PRs of [rows] whose efforts [viewer] may see, on segments that are ranked, as one highlight per activity. */
private fun JdbcTransaction.segmentPrsOf(rows: List<HighlightRow>, viewer: Did?): Map<String, List<Highlight>> {
    if (rows.isEmpty()) return emptyMap()
    val wanted = rows.map { it.activity to it.subject }.toSet()
    return visibleEfforts()
        .select(
            SegmentEfforts.activityUri,
            Segments.uri,
            Segments.currentName,
            Segments.sport,
            Segments.kind,
            Segments.trackType,
            Segments.distanceM,
        )
        .where { (SegmentEfforts.activityUri inList rows.map { it.activity }.distinct()) and SegmentPlace.usesVisibleTo(viewer) }
        .withDistinct()
        .filter { (it[SegmentEfforts.activityUri] to it[Segments.uri]) in wanted }
        .filter {
            val track = trackViewOf(it[Segments.kind], it[Segments.trackType], it[Segments.distanceM])
            SegmentSportGroup.isRanked(it[Segments.sport], it[Segments.kind], track)
        }
        .groupBy({ it[SegmentEfforts.activityUri] }) { it[Segments.currentName] }
        .mapValues { (_, names) -> listOf(Highlight(HighlightKind.SEGMENT_PR, count = names.size, name = names.singleOrNull())) }
}
