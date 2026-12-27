package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityBestEfforts
import io.github.solcott.activitytracker.appview.db.AthleteFtp
import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.segments.plausibleEffort
import io.github.solcott.activitytracker.appview.segments.visibleEfforts
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.GoalMark
import io.github.solcott.activitytracker.lexicon.app.MarkAttempt
import io.github.solcott.activitytracker.lexicon.app.MarkSubject
import io.github.solcott.activitytracker.lexicon.app.SegmentChoice
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.goalDate
import io.github.solcott.activitytracker.lexicon.app.maxSpeedMmPerS
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.max
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

/**
 * [author]'s attempts at [mark] that [viewer] may see, from [since] (every one when null), each its day, value and the activity it came
 * from (goals/goal-marks): efforts on the mark's segment that [SegmentPlace.usesVisibleTo] admits; the best efforts at its distance of runs
 * that count for the viewer ([goalCounted]), each at a tier they're admitted to; or FTP entries at tiers they're admitted to, which name no
 * activity. Met marks (`index/GoalMarks.kt`) and the athlete's own preview read them with the athlete as the viewer; a met mark is served
 * to everyone who sees its activity, so it reads only attempts at their activity's own tier ([activityTier]), never one a narrower Map or
 * Pace/Speed tier holds. An effort faster than its segment's boards rank ([plausibleEffort]), or a best effort faster than a run's cap, is
 * a GPS glitch or a drive and never counts.
 */
internal fun JdbcTransaction.markAttempts(
    author: String,
    viewer: Did,
    mark: GoalMark,
    since: LocalDate?,
    activityTier: Boolean = false,
): List<MarkAttempt> = markAttempts(author, viewer, mark.subject, mark.segment?.uri?.value, mark.distance, since, activityTier)

/** [markAttempts] of a mark of [subject] on [segment] or over [distance]. */
@Suppress("LongParameterList") // The athlete, the viewer, and the mark's parts.
internal fun JdbcTransaction.markAttempts(
    author: String,
    viewer: Did,
    subject: String,
    segment: String?,
    distance: Int?,
    since: LocalDate?,
    activityTier: Boolean = false,
): List<MarkAttempt> =
    when (subject) {
        MarkSubject.SEGMENT_TIME -> segment?.let { segmentAttempts(author, viewer, it, since, activityTier) }.orEmpty()
        MarkSubject.DISTANCE_TIME -> distance?.let { distanceAttempts(author, viewer, it, since, activityTier) }.orEmpty()
        MarkSubject.FTP -> ftpAttempts(author, viewer, since)
        else -> emptyList()
    }

/** The segments [athlete] has efforts on that they may see, most recently ridden first, at most [MAX_SEGMENT_CHOICES]. */
internal fun JdbcTransaction.segmentsWithEfforts(athlete: Did): List<SegmentChoice> {
    val last = SegmentEfforts.startedOn.max()
    return visibleEfforts()
        .select(Segments.uri, Segments.cid, Segments.currentName, Segments.sport, last)
        .where { (SegmentEfforts.authorDid eq athlete.value) and SegmentPlace.usesVisibleTo(athlete) }
        .groupBy(Segments.uri, Segments.cid, Segments.currentName, Segments.sport)
        .orderBy(last to SortOrder.DESC, Segments.uri to SortOrder.ASC)
        .limit(MAX_SEGMENT_CHOICES)
        .map {
            SegmentChoice(
                AtUri(it[Segments.uri]),
                cid = Cid(it[Segments.cid]),
                name = it[Segments.currentName],
                sport = it[Segments.sport].take(SegmentChoice.MAX_SPORT_LENGTH),
            )
        }
}

/** The fewest whole seconds a run may cover [distance] meters in at the run boards' speed cap ([SegmentSportGroup.maxSpeedMmPerS]). */
internal fun fastestRunSeconds(distance: Int): Int {
    val cap = SegmentSportGroup.maxSpeedMmPerS(SegmentSportGroup.RUN).toLong()
    return ((distance.toLong() * MM_PER_M + cap - 1) / cap).toInt()
}

private const val MM_PER_M = 1_000L

// getMarkPreview#segments maxLength.
private const val MAX_SEGMENT_CHOICES = 50

@Suppress("LongParameterList") // The athlete, the viewer, the segment, and the attempts' first day and tier.
private fun JdbcTransaction.segmentAttempts(
    author: String,
    viewer: Did,
    segment: String,
    since: LocalDate?,
    activityTier: Boolean,
): List<MarkAttempt> =
    visibleEfforts()
        .select(SegmentEfforts.startedOn, SegmentEfforts.elapsedS, SegmentEfforts.activityUri)
        .where {
            (SegmentEfforts.authorDid eq author) and
                (SegmentEfforts.segmentUri eq segment) and
                SegmentPlace.usesVisibleTo(viewer) and
                plausibleEffort() and
                (if (activityTier) SegmentEfforts.visibility eq Activities.visibility else Op.TRUE) and
                (since?.let { SegmentEfforts.startedOn greaterEq it.toString() } ?: Op.TRUE)
        }
        .mapNotNull { row ->
            goalDate(row[SegmentEfforts.startedOn])?.let { MarkAttempt(it, row[SegmentEfforts.elapsedS], row[SegmentEfforts.activityUri]) }
        }

/** Each counted run's fastest time at [distance] among the tiers the viewer is admitted to, as it may be listed at several. */
@Suppress("LongParameterList") // The athlete, the viewer, the distance, and the attempts' first day and tier.
private fun JdbcTransaction.distanceAttempts(
    author: String,
    viewer: Did,
    distance: Int,
    since: LocalDate?,
    activityTier: Boolean,
): List<MarkAttempt> =
    ActivityBestEfforts.join(Activities, JoinType.INNER, ActivityBestEfforts.activityUri, Activities.uri)
        .select(ActivityBestEfforts.activityUri, ActivityBestEfforts.seconds, Activities.startedOn)
        .where {
            goalCounted(author, viewer) and
                (Activities.sport eq Sport.RUN) and
                (ActivityBestEfforts.distance eq distance) and
                (ActivityBestEfforts.seconds greaterEq fastestRunSeconds(distance)) and
                (if (activityTier) ActivityBestEfforts.visibility eq Activities.visibility else Op.TRUE) and
                ActivityBestEfforts.rowsVisibleTo(viewer) and
                (since?.let { Activities.startedOn greaterEq it.toEpochDays() } ?: Op.TRUE)
        }
        .mapNotNull { row ->
            row[Activities.startedOn]?.let {
                MarkAttempt(LocalDate.fromEpochDays(it), row[ActivityBestEfforts.seconds].toLong(), row[ActivityBestEfforts.activityUri])
            }
        }
        .groupBy { it.key }
        .map { (_, tries) -> tries.minBy { it.value } }

/** The FTP entries at tiers the viewer is admitted to, each once however many tiers hold it, on its UTC date. */
private fun JdbcTransaction.ftpAttempts(author: String, viewer: Did, since: LocalDate?): List<MarkAttempt> =
    AthleteFtp.select(AthleteFtp.watts, AthleteFtp.setAt)
        .where { (AthleteFtp.authorDid eq author) and visibleTo(viewer, AthleteFtp.visibility, AthleteFtp.authorDid, null, null) }
        .map { it[AthleteFtp.setAt] to it[AthleteFtp.watts] }
        .distinct()
        .sortedBy { it.first }
        .map { (at, watts) -> MarkAttempt(Instant.fromEpochMilliseconds(at).toLocalDateTime(TimeZone.UTC).date, watts.toLong()) }
        .filter { since == null || it.day >= since }
