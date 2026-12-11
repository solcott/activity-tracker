package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.api.firstCountedDay
import io.github.solcott.activitytracker.appview.api.goalCounted
import io.github.solcott.activitytracker.appview.api.markAttempts
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.GoalMetMarks
import io.github.solcott.activitytracker.appview.db.Goals
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.GoalDay
import io.github.solcott.activitytracker.lexicon.app.GoalEventTry
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMeasure
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalProgress
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalStep
import io.github.solcott.activitytracker.lexicon.app.MarkSubject
import io.github.solcott.activitytracker.lexicon.app.goalCrossing
import io.github.solcott.activitytracker.lexicon.app.goalDate
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.app.pausedOn
import kotlin.time.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.SerializationException
import org.jetbrains.exposed.v1.core.Coalesce
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select

// Goal met marks (goals/goal-met-marks): which activity met each period of a goal whose athlete chose to say so. Derived here, whole per
// athlete, whenever what decides them changes, and served with the activity by `Views.hydrate` as kind, measure and period alone.

/** The kinds a met mark can name. `club` goals, from a later change, opt in by joining. */
private val MARKED_KINDS = setOf(GoalKind.VOLUME, GoalKind.SESSIONS, GoalKind.EVENT, GoalKind.MARK)

/** The mark subjects a met mark can name: an FTP entry names no activity reliably, so it marks none (goals/goal-marks). */
private val MARKED_SUBJECTS = setOf(MarkSubject.SEGMENT_TIME, MarkSubject.DISTANCE_TIME)

private val GoalRecord.marked: Boolean
    get() = sayWhenMet == true && kind in MARKED_KINDS && known && (kind != GoalKind.MARK || mark?.subject in MARKED_SUBJECTS)

/**
 * Replaces [author]'s met marks: for each of their goals with sayWhenMet, the activity that met each met period, counted as the athlete's
 * own progress counts (Only me included; recordings, members of a combined activity and taken-down activities never). Cheap for an athlete
 * with no such goal: one indexed read of their goals.
 */
internal fun JdbcTransaction.rederiveGoalMarks(author: String, clock: Clock = Clock.System) {
    GoalMetMarks.deleteWhere { authorDid eq author }
    val goals =
        Goals.select(Goals.uri, Goals.record)
            .where { Goals.authorDid eq author }
            .mapNotNull { row ->
                val record =
                    try {
                        AtJson.decodeFromString(GoalRecord.serializer(), row[Goals.record])
                    } catch (_: SerializationException) {
                        return@mapNotNull null
                    } catch (_: IllegalArgumentException) {
                        return@mapNotNull null
                    }
                (row[Goals.uri] to record).takeIf { record.marked }
            }
    if (goals.isEmpty()) return
    // A day past UTC's, so the athlete's today counts in every time zone; a period ahead of theirs is never met, so it marks nothing.
    val today = clock.now().toLocalDateTime(TimeZone.UTC).date.plus(DatePeriod(days = 1))
    val (marked, counted) = goals.partition { (_, record) -> record.kind == GoalKind.MARK }
    val since = counted.minOfOrNull { (_, record) -> record.firstMarkedDay() }
    val activities = since?.let { markableActivities(author, it, today) }.orEmpty()
    val marks =
        counted.flatMap { (uri, record) -> marksOf(uri, record, activities, today) } +
            marked.mapNotNull { (uri, record) -> markMark(author, uri, record, today) }
    GoalMetMarks.batchInsert(marks, shouldReturnGeneratedValues = false) { mark ->
        this[GoalMetMarks.goalUri] = mark.goalUri
        this[GoalMetMarks.periodStart] = mark.periodStart
        this[GoalMetMarks.authorDid] = author
        this[GoalMetMarks.activityUri] = mark.activityUri
        this[GoalMetMarks.kind] = mark.record.kind
        this[GoalMetMarks.measure] = mark.record.measure.takeIf { mark.record.kind == GoalKind.VOLUME }
        this[GoalMetMarks.every] = mark.record.every.takeIf { mark.record.kind != GoalKind.EVENT && mark.record.kind != GoalKind.MARK }
        this[GoalMetMarks.subject] = mark.record.mark?.subject.takeIf { mark.record.kind == GoalKind.MARK }
    }
}

/** Rederives the marks of the athletes whose activities a label among [subjects] names, since a take-down moves a mark. */
internal fun JdbcTransaction.rederiveGoalMarksLabelled(subjects: Collection<String>, clock: Clock = Clock.System) {
    subjects
        .mapNotNull { subject -> runCatching { AtUri(subject) }.getOrNull()?.takeIf { it.collection == Nsid.FEED_ACTIVITY }?.authority }
        .distinct()
        .forEach { rederiveGoalMarks(it, clock) }
}

/** An activity that may count toward the athlete's goals, with what each kind and measure adds. */
@Suppress("LongParameterList") // One field per measure a goal can count, read from one activities row.
private class Markable(
    val uri: String,
    val day: LocalDate,
    val sport: String,
    val distance: Long,
    val movingTime: Long,
    val elevationGain: Long,
    val elapsed: Long?,
)

private class Mark(val goalUri: String, val periodStart: String, val activityUri: String, val record: GoalRecord)

private fun GoalRecord.firstMarkedDay(): LocalDate =
    if (kind == GoalKind.EVENT) requireNotNull(goalDate(event?.date)) else firstCountedDay(this)

/** [author]'s activities from [since] to [until] that count with them as the viewer, in start order. */
private fun JdbcTransaction.markableActivities(author: String, since: LocalDate, until: LocalDate): List<Markable> {
    val moving = Coalesce(Activities.movingTime, Activities.elapsedTime)
    return Activities.select(
            Activities.uri,
            Activities.startedOn,
            Activities.sport,
            Activities.subSport,
            Activities.distance,
            moving,
            Activities.elevationGain,
            Activities.elapsedTime,
        )
        .where {
            goalCounted(author, Did(author)) and
                (Activities.startedOn greaterEq since.toEpochDays()) and
                (Activities.startedOn lessEq until.toEpochDays())
        }
        .orderBy(Activities.startedAt to SortOrder.ASC, Activities.uri to SortOrder.ASC)
        .mapNotNull { row ->
            Markable(
                uri = row[Activities.uri],
                day = LocalDate.fromEpochDays(row[Activities.startedOn] ?: return@mapNotNull null),
                sport = ClubStatSport.of(row[Activities.sport], row[Activities.subSport]),
                distance = row[Activities.distance] ?: 0,
                movingTime = row[moving] ?: 0,
                elevationGain = row[Activities.elevationGain] ?: 0,
                elapsed = row[Activities.elapsedTime],
            )
        }
}

private fun marksOf(uri: String, record: GoalRecord, activities: List<Markable>, today: LocalDate): List<Mark> =
    if (record.kind == GoalKind.EVENT) {
        listOfNotNull(eventMark(uri, record, activities, today))
    } else {
        periodMarks(uri, record, activities, today)
    }

/** Each met period's mark: the first activity whose running total of the period reached its target ([goalCrossing]). */
private fun periodMarks(uri: String, record: GoalRecord, activities: List<Markable>, today: LocalDate): List<Mark> {
    val sports = record.sports.orEmpty().toSet()
    val amount: (Markable) -> Long =
        when {
            record.kind == GoalKind.SESSIONS -> { _ ->
                1
            }
            record.measure == GoalMeasure.MOVING_TIME -> Markable::movingTime
            record.measure == GoalMeasure.ELEVATION_GAIN -> Markable::elevationGain
            else -> Markable::distance
        }
    val counting = activities.filter { (sports.isEmpty() || it.sport in sports) && !record.pausedOn(it.day) }
    val days = counting.groupBy { it.day }.mapValues { (_, its) -> GoalDay(its.sumOf(amount), its.size) }
    return GoalProgress(record, today, days)
        .periods
        .filter { it.outcome == GoalOutcome.MET }
        .mapNotNull { period ->
            val start = LocalDate.parse(period.start)
            val end = LocalDate.parse(period.end)
            val steps = counting.filter { it.day in start..end }.map { GoalStep(it.uri, amount(it)) }
            goalCrossing(steps, period.target)?.let { Mark(uri, period.start, it, record) }
        }
}

/**
 * A met mark goal's mark (goals/goal-marks): the activity of the first attempt that reached its target, among the athlete's own attempts as
 * they see them, the mark's span being its one period.
 */
@Suppress("ReturnCount") // No mark, no period and not met each return as soon as they show.
private fun JdbcTransaction.markMark(author: String, uri: String, record: GoalRecord, today: LocalDate): Mark? {
    val mark = record.mark ?: return null
    val progress = GoalProgress(record, today, emptyMap(), attempts = markAttempts(author, Did(author), mark, firstCountedDay(record)))
    val period = progress.current ?: return null
    val activity = progress.markMetBy?.key ?: return null
    return Mark(uri, period.start, activity, record)
}

/** A met event's mark: the first activity of its sport on its date that covered its distance within its time. */
@Suppress("ReturnCount") // No event, no date and not met each return as soon as they show.
private fun eventMark(uri: String, record: GoalRecord, activities: List<Markable>, today: LocalDate): Mark? {
    val event = record.event ?: return null
    val date = goalDate(event.date) ?: return null
    val sport = record.sports?.firstOrNull()
    val tries = activities.filter { it.day == date && (sport == null || it.sport == sport) }
    val period = GoalProgress(record, today, emptyMap(), tries.map { GoalEventTry(it.distance, it.elapsed) }).current
    if (period?.outcome != GoalOutcome.MET) return null
    val distance = event.distance ?: 0
    val time = event.time
    val met = tries.firstOrNull { it.distance >= distance && (time == null || (it.elapsed != null && it.elapsed <= time)) }
    return met?.let { Mark(uri, period.start, it.uri, record) }
}
