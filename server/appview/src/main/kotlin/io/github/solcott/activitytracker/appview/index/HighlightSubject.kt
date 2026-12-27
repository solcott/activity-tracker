package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.api.countsForRecords
import io.github.solcott.activitytracker.appview.api.fastestRunSeconds
import io.github.solcott.activitytracker.appview.api.gradedSends
import io.github.solcott.activitytracker.appview.api.markedPasses
import io.github.solcott.activitytracker.appview.api.visitsWithActivities
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityBestEfforts
import io.github.solcott.activitytracker.appview.db.ActivityHighlights
import io.github.solcott.activitytracker.appview.db.SiteVisits
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.segments.DatedVisit
import io.github.solcott.activitytracker.appview.segments.PersonalMarks
import io.github.solcott.activitytracker.appview.segments.TimedRun
import io.github.solcott.activitytracker.appview.segments.distanceRecords
import io.github.solcott.activitytracker.appview.segments.firstVisit
import io.github.solcott.activitytracker.appview.segments.hardestSends
import io.github.solcott.activitytracker.lexicon.app.HighlightKind
import io.github.solcott.activitytracker.lexicon.app.PersonalMark
import io.github.solcott.activitytracker.lexicon.app.Sport
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select

/** What one athlete's highlights are judged over: one distance, segment or site, all their sends, or ([kind] null) everything. */
internal data class HighlightSubject(val kind: String?, val key: String = "")

internal val ALL_SENDS = HighlightSubject(HighlightKind.HARDEST_SEND)
internal val ALL_HIGHLIGHTS = HighlightSubject(kind = null)

private class Row(val activity: String, val kind: String, val subject: String, val seconds: Int? = null, val tick: Int? = null)

/** Replaces [author]'s highlights on [subjects]. */
internal fun JdbcTransaction.rederiveHighlights(author: String, subjects: Set<HighlightSubject>) {
    val all = ALL_HIGHLIGHTS in subjects
    fun keys(kind: String) = if (all) null else subjects.filter { it.kind == kind }.map { it.key }
    val rows =
        replacing(author, HighlightKind.DISTANCE_PR, keys(HighlightKind.DISTANCE_PR)) { distancePrs(author, it) } +
            replacing(author, HighlightKind.SEGMENT_PR, keys(HighlightKind.SEGMENT_PR)) { segmentPrs(author, it) } +
            replacing(author, HighlightKind.FIRST_VISIT, keys(HighlightKind.FIRST_VISIT)) { firstVisits(author, it) } +
            // Sends are judged as a whole: a row's subject is the route it is on.
            if (all || ALL_SENDS in subjects) replacing(author, HighlightKind.HARDEST_SEND, keys = null) { newHardestSends(author) }
            else emptyList()
    ActivityHighlights.batchInsert(rows, shouldReturnGeneratedValues = false) { row ->
        this[ActivityHighlights.activityUri] = row.activity
        this[ActivityHighlights.kind] = row.kind
        this[ActivityHighlights.subject] = row.subject
        this[ActivityHighlights.authorDid] = author
        this[ActivityHighlights.seconds] = row.seconds
        this[ActivityHighlights.tickIndex] = row.tick
    }
}

/** Deletes [author]'s highlights of [kind] on [keys] (on everything when null) and gives those [derive] finds for the same keys. */
private fun JdbcTransaction.replacing(
    author: String,
    kind: String,
    keys: List<String>?,
    derive: (keys: List<String>?) -> List<Row>,
): List<Row> {
    val ofKind = (ActivityHighlights.authorDid eq author) and (ActivityHighlights.kind eq kind)
    if (keys == null) {
        ActivityHighlights.deleteWhere { ofKind }
        return derive(null)
    }
    return keys.inChunks { chunk ->
        ActivityHighlights.deleteWhere { ofKind and (subject inList chunk) }
        derive(chunk)
    }
}

private fun JdbcTransaction.distancePrs(author: String, distances: List<String>?): List<Row> =
    ActivityBestEfforts.join(Activities, JoinType.INNER, ActivityBestEfforts.activityUri, Activities.uri)
        .select(ActivityBestEfforts.activityUri, ActivityBestEfforts.distance, ActivityBestEfforts.seconds, Activities.startedAt)
        .where {
            (ActivityBestEfforts.authorDid eq author) and
                (Activities.sport eq Sport.RUN) and
                (distances?.let { keys -> ActivityBestEfforts.distance inList keys.map(String::toInt) } ?: Op.TRUE) and
                countsForRecords()
        }
        .filter { it[ActivityBestEfforts.seconds] >= fastestRunSeconds(it[ActivityBestEfforts.distance]) }
        .groupBy({ it[ActivityBestEfforts.distance] }) {
            TimedRun(it[ActivityBestEfforts.activityUri], it[Activities.startedAt], it[ActivityBestEfforts.seconds])
        }
        .flatMap { (distance, runs) ->
            distanceRecords(runs).map { Row(it.activity, HighlightKind.DISTANCE_PR, distance.toString(), seconds = it.seconds) }
        }

/** The same marks the activity page gives ([markedPasses]). */
private fun JdbcTransaction.segmentPrs(author: String, segments: List<String>?): List<Row> {
    val passes = markedPasses(author, segments)
    val marks = PersonalMarks.of(passes)
    return passes.filter { marks[it.id]?.mark == PersonalMark.PR }.map { Row(it.activity, HighlightKind.SEGMENT_PR, it.segment) }
}

private fun JdbcTransaction.firstVisits(author: String, sites: List<String>?): List<Row> =
    visitsWithActivities()
        .join(Sites, JoinType.INNER, SiteVisits.siteUri, Sites.uri)
        .select(SiteVisits.siteUri, SiteVisits.activityUri, Activities.startedAt)
        .where {
            (SiteVisits.authorDid eq author) and
                (Sites.kind inList REACHED_KINDS) and
                (sites?.let { SiteVisits.siteUri inList it } ?: Op.TRUE) and
                countsForRecords()
        }
        .groupBy({ it[SiteVisits.siteUri] }) { DatedVisit(it[SiteVisits.activityUri], it[Activities.startedAt]) }
        .mapNotNull { (site, visits) -> firstVisit(visits)?.let { Row(it.activity, HighlightKind.FIRST_VISIT, site) } }

private val REACHED_KINDS = SiteKinds.ruledBy(VisitRule.APPROACH)

private fun JdbcTransaction.newHardestSends(author: String): List<Row> =
    hardestSends(gradedSends(author)).map { Row(it.activity, HighlightKind.HARDEST_SEND, it.route, tick = it.index) }
