package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.TODAY_SPREAD_DAYS
import io.github.solcott.activitytracker.appview.api.CountedActivity
import io.github.solcott.activitytracker.appview.api.LabelValues
import io.github.solcott.activitytracker.appview.api.countedActivities
import io.github.solcott.activitytracker.appview.api.eventTries
import io.github.solcott.activitytracker.appview.api.firstCountedDay
import io.github.solcott.activitytracker.appview.api.goalAmount
import io.github.solcott.activitytracker.appview.api.goalDays
import io.github.solcott.activitytracker.appview.api.labelled
import io.github.solcott.activitytracker.appview.api.markAttempts
import io.github.solcott.activitytracker.appview.api.ofSports
import io.github.solcott.activitytracker.appview.db.GoalMetMarks
import io.github.solcott.activitytracker.appview.db.Goals
import io.github.solcott.activitytracker.appview.segments.lockBoardAuthors
import io.github.solcott.activitytracker.appview.todayUtc
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalProgress
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalStep
import io.github.solcott.activitytracker.lexicon.app.goalCrossing
import io.github.solcott.activitytracker.lexicon.app.goalDate
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.lexicon.app.markCanSayWhenMet
import io.github.solcott.activitytracker.lexicon.app.pausedOn
import kotlin.time.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.datetime.toKotlinLocalDate
import kotlinx.serialization.SerializationException
import org.jetbrains.exposed.v1.core.Key
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select

// Goal met marks (goals/goal-met-marks): which activity met each period of a goal whose athlete chose to say so. Derived here, whole per
// athlete, whenever what decides them changes, and served with the activity by `Views.hydrate` as kind, measure and period alone.

/** The kinds a met mark can name. `club` goals, from a later change, opt in by joining. */
private val MARKED_KINDS = setOf(GoalKind.VOLUME, GoalKind.SESSIONS, GoalKind.EVENT, GoalKind.MARK)

private val GoalRecord.marked: Boolean
    get() = sayWhenMet == true && kind in MARKED_KINDS && known && (kind != GoalKind.MARK || markCanSayWhenMet(mark?.subject))

/**
 * Replaces [author]'s met marks: for each of their goals with sayWhenMet, the activity that met each met period, counted as the athlete's
 * own progress counts (Only me included; recordings, members of a combined activity and taken-down activities never), a taken-down goal
 * marking none. Cheap for an athlete with no such goal: a lock of their `actors` row and one indexed read of their goals.
 */
internal fun JdbcTransaction.rederiveGoalMarks(author: String, clock: Clock = Clock.System) {
    val deferred = getUserData(DEFERRED_MARKS)
    if (deferred != null) deferred += author else rederiveNow(author, clock)
}

/**
 * Runs [block] with every [rederiveGoalMarks] in it held back, then rederives each athlete it named once: a space dropped record by record,
 * or an activity whose delete also drops its efforts, would otherwise read all of an athlete's counted activities again for every step.
 * Nested calls join the outermost.
 */
internal fun <T> JdbcTransaction.deferringGoalMarks(clock: Clock = Clock.System, block: () -> T): T {
    if (getUserData(DEFERRED_MARKS) != null) return block()
    val pending = linkedSetOf<String>()
    putUserData(DEFERRED_MARKS, pending)
    val result =
        try {
            block()
        } finally {
            removeUserData(DEFERRED_MARKS)
        }
    // Every athlete held at once, in DID order ([lockBoardAuthors]), so two transactions rederiving several never wait on each other.
    lockBoardAuthors(pending)
    pending.forEach { rederiveNow(it, clock) }
    return result
}

private val DEFERRED_MARKS = Key<MutableSet<String>>()

/**
 * Holds [author]'s `actors` row first ([lockBoardAuthors]), as board rows do: the matcher rederives inside its own transaction and the
 * indexer in another, so two rederives of one athlete run one after the other, the second deleting what the first committed, instead of
 * both inserting the same period's mark and the second failing on `goal_met_marks`' key.
 */
private fun JdbcTransaction.rederiveNow(author: String, clock: Clock) {
    lockBoardAuthors(listOf(author))
    GoalMetMarks.deleteWhere { authorDid eq author }
    val goals =
        Goals.select(Goals.uri, Goals.record)
            .where { (Goals.authorDid eq author) and not(labelled(Goals.uri, LabelValues.TAKEDOWN, Goals.cid)) }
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
    // The latest today of any time zone, so the athlete's today counts wherever they are; a period ahead of theirs is never met, so it
    // marks nothing.
    val today = clock.todayUtc().toKotlinLocalDate().plus(DatePeriod(days = TODAY_SPREAD_DAYS))
    val (marked, counted) = goals.partition { (_, record) -> record.kind == GoalKind.MARK }
    val since = counted.minOfOrNull { (_, record) -> record.firstMarkedDay() }
    val activities = since?.let { countedActivities(author, Did(author), it, today) }.orEmpty()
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

/**
 * Rederives the marks of the athletes whose activities or goals a label among [subjects] names, since a take-down moves an activity's mark
 * and removes a goal's.
 */
internal fun JdbcTransaction.rederiveGoalMarksLabelled(subjects: Collection<String>, clock: Clock = Clock.System) {
    val authors =
        subjects
            .mapNotNull { runCatching { AtUri(it) }.getOrNull()?.takeIf { uri -> uri.collection in LABELLED_MARK_INPUTS }?.authority }
            .distinct()
    // Held at once, in DID order, before any is rederived ([rederiveNow]).
    lockBoardAuthors(authors)
    authors.forEach { rederiveGoalMarks(it, clock) }
}

private val LABELLED_MARK_INPUTS = setOf(Nsid.FEED_ACTIVITY, Nsid.GOAL_GOAL)

private class Mark(val goalUri: String, val periodStart: String, val activityUri: String, val record: GoalRecord)

private fun GoalRecord.firstMarkedDay(): LocalDate =
    if (kind == GoalKind.EVENT) requireNotNull(goalDate(event?.date)) else firstCountedDay(this)

private fun marksOf(uri: String, record: GoalRecord, activities: List<CountedActivity>, today: LocalDate): List<Mark> =
    if (record.kind == GoalKind.EVENT) {
        listOfNotNull(eventMark(uri, record, activities, today))
    } else {
        periodMarks(uri, record, activities, today)
    }

/** Each met period's mark: the first activity whose running total of the period reached its target ([goalCrossing]). */
private fun periodMarks(uri: String, record: GoalRecord, activities: List<CountedActivity>, today: LocalDate): List<Mark> {
    val amount = goalAmount(record.kind, record.measure)
    val counting = activities.ofSports(record.sports.orEmpty().toSet()).filter { !record.pausedOn(it.day) }
    return GoalProgress(record, today, counting.goalDays(amount))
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
 * A met mark goal's mark (goals/goal-marks): the activity of the first attempt that reached its target, among the athlete's attempts at
 * their activity's own tier (the mark is served with the activity, so never from a narrower Map or Pace/Speed tier), the mark's span being
 * its one period.
 */
@Suppress("ReturnCount") // No mark, no period and not met each return as soon as they show.
private fun JdbcTransaction.markMark(author: String, uri: String, record: GoalRecord, today: LocalDate): Mark? {
    val mark = record.mark ?: return null
    val attempts = markAttempts(author, Did(author), mark, firstCountedDay(record), activityTier = true)
    val progress = GoalProgress(record, today, emptyMap(), attempts = attempts)
    val period = progress.current ?: return null
    val activity = progress.markMetBy?.key ?: return null
    return Mark(uri, period.start, activity, record)
}

/**
 * A met event's mark: the activity whose time its page shows ([GoalProgress.eventMetBy]), the fastest of its sport on its date that covered
 * its distance within its time.
 */
private fun eventMark(uri: String, record: GoalRecord, activities: List<CountedActivity>, today: LocalDate): Mark? {
    val progress = GoalProgress(record, today, emptyMap(), activities.eventTries(record))
    val period = progress.current?.takeIf { it.outcome == GoalOutcome.MET } ?: return null
    return progress.eventMetBy?.key?.let { Mark(uri, period.start, it, record) }
}
