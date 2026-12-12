package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ClubGoals
import io.github.solcott.activitytracker.appview.db.GoalMetMarks
import io.github.solcott.activitytracker.appview.db.GoalPauseNotes
import io.github.solcott.activitytracker.appview.db.Goals
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.viewerToday
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ClubGoalState
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.GetGoal
import io.github.solcott.activitytracker.lexicon.app.GetGoalHistoryPreview
import io.github.solcott.activitytracker.lexicon.app.GetGoals
import io.github.solcott.activitytracker.lexicon.app.GetMarkPreview
import io.github.solcott.activitytracker.lexicon.app.GoalDay
import io.github.solcott.activitytracker.lexicon.app.GoalEventTry
import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMeasure
import io.github.solcott.activitytracker.lexicon.app.GoalMet
import io.github.solcott.activitytracker.lexicon.app.GoalMetBy
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.app.GoalProgress
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.MarkSubject
import io.github.solcott.activitytracker.lexicon.app.clubGoal
import io.github.solcott.activitytracker.lexicon.app.goalDate
import io.github.solcott.activitytracker.lexicon.app.goalPeriodStart
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.lexicon.app.markBest
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.app.pauseOn
import io.ktor.http.HttpStatusCode
import kotlin.time.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toKotlinLocalDate
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.exposed.v1.core.Coalesce
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * Athletes' goals with their progress counted for the viewer (goals/goal-records, goals/goal-progress): `goal.getGoals`, `getGoal` and
 * `getGoalHistoryPreview`. A goal is served only where its tier admits the viewer ([rowsVisibleTo]: blocks and take-downs included), and
 * its progress counts only the activities that viewer may see ([visibleTo]), never taken-down ones, recordings or members of a combined
 * activity, totalled live from `activities` as gear usage is. The figures goals total (distance, moving time, elevation gain) are core
 * fields, at the activity's own tier, so an activity the viewer may see is one whose figures they may see. Which activities counted is
 * never served to anyone but the athlete (`countedDays`), nor a pause's note, nor which activity shows a met mark (`metBy`). What goals
 * store and serve to whom, met marks included: `privacy-model.md`'s Goals. A mark goal counts the viewer's view of segment efforts,
 * `activity_best_efforts` and `athlete_ftp` ([markAttempts], goals/goal-marks), served as dates and values alone.
 */
class GoalViews(
    private val db: Database,
    private val clock: Clock = Clock.System,
    /** Club goals, for a joined goal's club goal (goals/club-goals); none in tests that don't serve them. */
    private val clubGoals: ClubGoalViews? = null,
) {
    /** [GetGoals]: the athlete's goals the viewer may see, current ones first. */
    suspend fun goals(viewer: Did, params: GetGoals.Params): GetGoals.Output = db.tx {
        val did = requireShownActor(viewer, params.actor)
        val today = clock.viewerToday(params.today).toKotlinLocalDate()
        // Goals ended by the athlete are left out before the limit, so ended ones never push current ones off; the newest are kept.
        val rows =
            Goals.selectAll()
                .where {
                    val listed = (Goals.authorDid eq did) and Goals.rowsVisibleTo(viewer)
                    if (params.includeEnded == true) listed else listed and Goals.endedAt.isNull()
                }
                .orderBy(Goals.createdAt, SortOrder.DESC)
                .limit(MAX_GOALS)
                .toList()
        val views = viewsOf(rows, viewer, today)
        val shown = if (params.includeEnded == true) views else views.filter { it.state != GoalState.ENDED }
        GetGoals.Output(shown.sortedWith(servedOrder))
    }

    /** [GetGoal]: one goal with its history; `NotFound` for one the viewer may not see. */
    suspend fun goal(viewer: Did, params: GetGoal.Params): GetGoal.Output = db.tx {
        val row =
            Goals.selectAll().where { (Goals.uri eq params.uri.value) and Goals.rowsVisibleTo(viewer) }.singleOrNull()
                ?: throw XrpcError(HttpStatusCode.BadRequest.value, GetGoal.NOT_FOUND, "Unknown goal ${params.uri}")
        val today = clock.viewerToday(params.today).toKotlinLocalDate()
        val record = row.goalRecord()
        val progress = progressOf(listOf(row), viewer, today).getValue(row[Goals.uri])
        val owner = viewer.value == row[Goals.authorDid]
        val metBy = if (owner) metByOf(listOf(row[Goals.uri])) else emptyMap()
        GetGoal.Output(
            goal = goalView(row, record, progress, owner, metBy, viewer),
            periods =
                progress.past.take((params.limit ?: DEFAULT_PERIODS).coerceIn(1, GetGoal.MAX_LIMIT)).map {
                    it.withMetBy(row[Goals.uri], metBy).servedTo(owner)
                },
            summary = progress.summary,
            series = progress.series,
        )
    }

    /** [GetGoalHistoryPreview]: what a repeating goal of the viewer's own would have counted in each of their last periods. */
    suspend fun historyPreview(viewer: Did, params: GetGoalHistoryPreview.Params): GetGoalHistoryPreview.Output = db.tx {
        if (params.kind != GoalKind.VOLUME && params.kind != GoalKind.SESSIONS) invalidRequest("Unknown kind: ${params.kind}")
        if (params.every !in GoalEvery.all) invalidRequest("Unknown period: ${params.every}")
        if (params.kind == GoalKind.VOLUME && params.measure !in GoalMeasure.all) invalidRequest("Unknown measure: ${params.measure}")
        val count = (params.periods ?: DEFAULT_PREVIEW).coerceIn(1, GetGoalHistoryPreview.MAX_PERIODS)
        val today = clock.viewerToday(params.today).toKotlinLocalDate()
        var since = goalPeriodStart(params.every, today)
        repeat(count) { since = goalPeriodStart(params.every, since.minus(DatePeriod(days = 1))) }
        val sports = params.sports.orEmpty().toSet()
        val days = countedActivities(viewer.value, viewer, since, today).ofSports(sports).goalDays(goalAmount(params.kind, params.measure))
        GetGoalHistoryPreview.Output(GoalProgress.history(params.every, today, count, days))
    }

    /**
     * [GetMarkPreview]: for the viewer's own mark form alone (goals/goal-marks), their all-time best for the subject, the latest entry for
     * an FTP, and the segments they have efforts on. Every figure is the viewer's own, read as they see it.
     */
    suspend fun markPreview(viewer: Did, params: GetMarkPreview.Params): GetMarkPreview.Output = db.tx {
        if (params.subject !in MarkSubject.all) invalidRequest("Unknown subject: ${params.subject}")
        val tries = markAttempts(viewer.value, viewer, params.subject, params.segment?.value, params.distance, since = null)
        val best = markBest(params.subject, tries)
        GetMarkPreview.Output(segments = segmentsWithEfforts(viewer), best = best?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt())
    }

    private fun JdbcTransaction.viewsOf(rows: List<ResultRow>, viewer: Did, today: LocalDate): List<GoalView> {
        val progress = progressOf(rows, viewer, today)
        // A viewer reads one athlete's goals at a time, so they're the athlete's own for all of them or none.
        val owner = rows.firstOrNull()?.get(Goals.authorDid) == viewer.value
        val metBy = if (owner) metByOf(rows.map { it[Goals.uri] }) else emptyMap()
        return rows.map { row -> goalView(row, row.goalRecord(), progress.getValue(row[Goals.uri]), owner, metBy, viewer) }
    }

    /** Each goal's progress for [viewer]: one grouped read of its athlete's counted activities since the earliest goal's first day. */
    private fun JdbcTransaction.progressOf(rows: List<ResultRow>, viewer: Did, today: LocalDate): Map<String, GoalProgress> {
        val records = rows.associate { it[Goals.uri] to it.goalRecord() }
        val author = rows.firstOrNull()?.get(Goals.authorDid) ?: return emptyMap()
        val counting = records.values.filter { it.known && it.kind != GoalKind.EVENT && it.kind != GoalKind.MARK }
        val since = counting.minOfOrNull { firstCountedDay(it) }
        val counted = since?.let { countedActivities(author, viewer, it, today) }.orEmpty()
        return records.mapValues { (_, record) ->
            val sports = record.sports.orEmpty().toSet()
            val mark = record.mark
            if (record.kind == GoalKind.EVENT && record.known) {
                GoalProgress(record, today, emptyMap(), eventTriesOf(author, viewer, record, today))
            } else if (record.kind == GoalKind.MARK && record.known && mark != null) {
                // A mark's attempts carry no activity URI when served: only their dates and values (goals/goal-marks).
                GoalProgress(record, today, emptyMap(), attempts = markAttempts(author, viewer, mark, firstCountedDay(record)))
            } else {
                GoalProgress(record, today, counted.ofSports(sports).goalDays(goalAmount(record.kind, record.measure)))
            }
        }
    }

    /** The activities of an event goal's sport on its date that [viewer] may see, which may meet it. */
    private fun JdbcTransaction.eventTriesOf(author: String, viewer: Did, record: GoalRecord, today: LocalDate): List<GoalEventTry> {
        val date = goalDate(record.event?.date)?.takeIf { it <= today } ?: return emptyList()
        return countedActivities(author, viewer, date, date).eventTries(record)
    }

    @Suppress("LongParameterList") // The goal, its progress, and what its athlete alone is served.
    private fun JdbcTransaction.goalView(
        row: ResultRow,
        record: GoalRecord,
        progress: GoalProgress,
        owner: Boolean,
        metBy: Map<MarkKey, GoalMetBy>,
        viewer: Did,
    ): GoalView {
        val club = if (record.kind == GoalKind.CLUB) clubGoalOf(row, record, owner, viewer, progress.today) else null
        val pause = if (owner && progress.state == GoalState.PAUSED) record.pauseOn(progress.today) else null
        val note = pause?.let {
            GoalPauseNotes.select(GoalPauseNotes.note)
                .where { (GoalPauseNotes.goalUri eq row[Goals.uri]) and (GoalPauseNotes.fromDay eq it.from) }
                .firstOrNull()
                ?.get(GoalPauseNotes.note)
        }
        return GoalView(
            uri = AtUri(row[Goals.uri]),
            cid = Cid(row[Goals.cid]),
            record = record,
            state = progress.state,
            visibility = row[Goals.visibility].takeIf { owner },
            pausedUntil = progress.pausedUntil.takeIf { progress.state == GoalState.PAUSED },
            pauseNote = note,
            current = progress.current?.withMetBy(row[Goals.uri], metBy)?.servedTo(owner),
            run = progress.run,
            clubGoal = club?.first,
            clubGoalState = club?.second,
        )
    }

    /**
     * A joined goal's club goal and why it is or isn't shown (goals/club-goals): removed once deleted or its club is gone; notMember, to
     * the athlete alone, once they left the club; hidden from a viewer the club goal isn't served to, and from a member of the club once
     * the athlete left it; else shown, with the athlete's own share only to them. Whether the athlete is still a member is never told to a
     * viewer the club's members aren't shown to.
     */
    @Suppress("ReturnCount") // Each reason it isn't shown returns as soon as it shows.
    private fun JdbcTransaction.clubGoalOf(
        row: ResultRow,
        record: GoalRecord,
        owner: Boolean,
        viewer: Did,
        today: LocalDate,
    ): Pair<ClubGoalView?, String> {
        val uri = record.clubGoal?.value ?: return null to ClubGoalState.REMOVED
        val clubGoalRow = ClubGoals.select(ClubGoals.clubDid).where { ClubGoals.uri eq uri }.singleOrNull()
        val clubGoals = clubGoals
        if (clubGoalRow == null || clubGoals == null) return null to ClubGoalState.REMOVED
        val authorMember = isConfirmedMember(clubGoalRow[ClubGoals.clubDid], Did(row[Goals.authorDid]))
        // Only the athlete is told they left; anyone else learns no more of their membership than the club already shows them.
        if (owner && !authorMember) return null to ClubGoalState.NOT_MEMBER
        return when (val read = with(clubGoals) { clubGoalFor(uri, viewer, today.toString()) }) {
            // A viewer who reads the club as a member sees its members anyway, so to them a goal of someone who left is hidden.
            is ClubGoalRead.Shown ->
                if (!authorMember && read.asMember) null to ClubGoalState.HIDDEN
                else read.view.let { if (owner) it else it.copy(viewer = null) } to ClubGoalState.SHOWN
            ClubGoalRead.Removed -> null to ClubGoalState.REMOVED
            ClubGoalRead.NotMember -> null to ClubGoalState.HIDDEN
        }
    }

    /** For the athlete's own [goals]: the activity each met period's mark shows on (goals/goal-met-marks). */
    private fun JdbcTransaction.metByOf(goals: List<String>): Map<MarkKey, GoalMetBy> =
        GoalMetMarks.join(Activities, JoinType.INNER, GoalMetMarks.activityUri, Activities.uri)
            .select(
                GoalMetMarks.goalUri,
                GoalMetMarks.periodStart,
                Activities.uri,
                Activities.record,
                Activities.sport,
                Activities.subSport,
                Activities.startedOn,
            )
            .where { GoalMetMarks.goalUri inList goals }
            .associate { row ->
                val record = AtJson.decodeFromString(ActivityRecord.serializer(), row[Activities.record])
                MarkKey(row[GoalMetMarks.goalUri], row[GoalMetMarks.periodStart]) to
                    GoalMetBy(
                        uri = AtUri(row[Activities.uri]),
                        startedOn =
                            row[Activities.startedOn]?.let { LocalDate.fromEpochDays(it).toString() } ?: row[GoalMetMarks.periodStart],
                        title = record.title?.take(GoalMetBy.MAX_TITLE_LENGTH),
                        sport = ClubStatSport.of(row[Activities.sport], row[Activities.subSport]),
                    )
            }

    private companion object {
        const val DEFAULT_PERIODS = 12
        // getGoals#goals maxLength.
        const val MAX_GOALS = 200
        const val DEFAULT_PREVIEW = 8

        /** Active and upcoming goals first by first day, then paused ones, then ended ones, newest first. */
        val servedOrder: Comparator<GoalView> =
            compareBy<GoalView> {
                    when (it.state) {
                        GoalState.ENDED -> 2
                        GoalState.PAUSED -> 1
                        else -> 0
                    }
                }
                .thenBy { if (it.state == GoalState.ENDED) "" else goalDate(it.record.start)?.toString() ?: it.record.createdAt.toString() }
                .thenByDescending { it.record.endedAt ?: it.record.createdAt }

        fun ResultRow.goalRecord(): GoalRecord = AtJson.decodeFromString(GoalRecord.serializer(), this[Goals.record])

        /** The period as [owner]'s viewer may see it: which days counted, and which activity shows its mark, only for the athlete. */
        fun GoalPeriodView.servedTo(owner: Boolean): GoalPeriodView = if (owner) this else copy(countedDays = null, metBy = null)

        /** The period with the activity its met mark shows on, from [metBy] (the athlete's own goals only). */
        fun GoalPeriodView.withMetBy(goal: String, metBy: Map<MarkKey, GoalMetBy>): GoalPeriodView =
            metBy[MarkKey(goal, start)]?.let { copy(metBy = it) } ?: this

        fun invalidRequest(message: String): Nothing = throw XrpcError(HttpStatusCode.BadRequest.value, "InvalidRequest", message)
    }
}

/**
 * What counts toward [author]'s goals for [viewer] (goals/goal-progress): activities they may see, never taken down, recordings or valid
 * members of a combined activity. Met marks count with the athlete as the viewer (`index/GoalMarks.kt`).
 */
internal fun goalCounted(author: String, viewer: Did): Op<Boolean> =
    (Activities.authorDid eq author) and
        visibleTo(viewer) and
        not(labelled(Activities.uri, LabelValues.TAKEDOWN, Activities.cid)) and
        notRecording() and
        not(isMember())

/**
 * The goals each of [activities] met whose athletes chose to say so (goals/goal-met-marks), one per distinct kind, measure and period: the
 * caller serves them with activities the viewer may already see, and nothing else about the goals leaves.
 */
internal fun JdbcTransaction.goalMetMarksOf(activities: List<String>): Map<String, List<GoalMet>> =
    if (activities.isEmpty()) {
        emptyMap()
    } else {
        GoalMetMarks.select(GoalMetMarks.activityUri, GoalMetMarks.kind, GoalMetMarks.measure, GoalMetMarks.every, GoalMetMarks.subject)
            .where { GoalMetMarks.activityUri inList activities }
            .orderBy(GoalMetMarks.periodStart to SortOrder.ASC, GoalMetMarks.goalUri to SortOrder.ASC)
            .groupBy({ it[GoalMetMarks.activityUri] }) {
                GoalMet(
                    kind = it[GoalMetMarks.kind],
                    measure = it[GoalMetMarks.measure],
                    every = it[GoalMetMarks.every],
                    subject = it[GoalMetMarks.subject],
                )
            }
            .mapValues { (_, marks) -> marks.distinct().take(ActivityView.MAX_GOALS_MET) }
    }

/** The first day [record] counts from: its start, or the day it was made, at the start of its period. */
internal fun firstCountedDay(record: GoalRecord): LocalDate {
    val first = goalDate(record.start) ?: record.createdAt.toLocalDateTime(TimeZone.UTC).date
    return record.every?.let { goalPeriodStart(it, first) } ?: first
}

/**
 * An activity that counts toward its athlete's goals (goals/goal-progress, goals/goal-met-marks), with what each kind and measure adds
 * ([goalAmount]): its local start [day], club [sport], meters, moving seconds (elapsed when it has none), meters climbed and elapsed
 * seconds.
 */
@Suppress("LongParameterList") // One field per figure a goal can count, read from one activities row.
internal class CountedActivity(
    val uri: String,
    val day: LocalDate,
    val sport: String,
    val distance: Long,
    val movingTime: Long,
    val elevationGain: Long,
    val elapsed: Long?,
)

/** [author]'s activities from [since] to [until] that count for [viewer] ([goalCounted]), in start order. */
internal fun JdbcTransaction.countedActivities(author: String, viewer: Did, since: LocalDate, until: LocalDate): List<CountedActivity> {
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
            goalCounted(author, viewer) and
                (Activities.startedOn greaterEq since.toEpochDays()) and
                (Activities.startedOn lessEq until.toEpochDays())
        }
        .orderBy(Activities.startedAt to SortOrder.ASC, Activities.uri to SortOrder.ASC)
        .mapNotNull { row ->
            CountedActivity(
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

/** What one activity adds to a goal of [kind] and [measure]: 1 for sessions, else its meters, moving seconds or meters climbed. */
internal fun goalAmount(kind: String, measure: String?): (CountedActivity) -> Long =
    when {
        kind == GoalKind.SESSIONS -> { _ ->
            1L
        }
        measure == GoalMeasure.MOVING_TIME -> CountedActivity::movingTime
        measure == GoalMeasure.ELEVATION_GAIN -> CountedActivity::elevationGain
        else -> CountedActivity::distance
    }

/** These activities of [sports] (every sport when empty). */
internal fun List<CountedActivity>.ofSports(sports: Set<String>): List<CountedActivity> =
    if (sports.isEmpty()) this else filter { it.sport in sports }

/** These activities totalled by day as [amount] counts them, with how many activities each day had. */
internal fun List<CountedActivity>.goalDays(amount: (CountedActivity) -> Long): Map<LocalDate, GoalDay> = groupBy {
    it.day
}
    .mapValues { (_, its) -> GoalDay(its.sumOf(amount), its.size) }

/** These activities as tries at [record]'s event: those of its sport (its first; every sport with none) on its date. */
internal fun List<CountedActivity>.eventTries(record: GoalRecord): List<GoalEventTry> {
    val date = goalDate(record.event?.date) ?: return emptyList()
    val sport = record.sports?.firstOrNull()
    return filter { it.day == date && (sport == null || it.sport == sport) }.map { GoalEventTry(it.distance, it.elapsed, it.uri) }
}

/** A goal's met period: its URI and the period's first date. */
private data class MarkKey(val goal: String, val periodStart: String)
