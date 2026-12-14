package io.github.solcott.activitytracker.data.goals

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.requireSpacesFor
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import io.github.solcott.activitytracker.lexicon.app.GetGoal
import io.github.solcott.activitytracker.lexicon.app.GetGoalHistoryPreview
import io.github.solcott.activitytracker.lexicon.app.GetGoals
import io.github.solcott.activitytracker.lexicon.app.GetMarkPreview
import io.github.solcott.activitytracker.lexicon.app.GoalClub
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalProgress
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.clubGoal
import io.github.solcott.activitytracker.lexicon.app.goalPeriodStart
import io.github.solcott.activitytracker.lexicon.app.isNoWiderThan
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.lexicon.app.neverPauses
import io.github.solcott.activitytracker.lexicon.app.skipped
import io.github.solcott.activitytracker.lexicon.app.widestVisibility
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import io.github.solcott.activitytracker.lexicon.encodeToJsonObject
import io.github.solcott.dataresult.Outcome
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/** The athlete has no goal at the URI asked for, or the viewer may not see it. */
class GoalNotFoundException : NoSuchElementException("No such goal")

/** The athlete already follows that club goal with a goal of their own (goals/club-goals): one per club goal. */
class AlreadyJoinedException(val goal: AtUri) : IllegalStateException("Already joined")

/**
 * Goals (goals/goal-records, goals/goal-pauses): read from the AppView, which counts each one's progress per viewer, and written as
 * `goal.goal` records in the athlete's repo (Public) or the tier space of their visibility, through the outbox ([GoalSaves]), so a change
 * returns at once, also offline. Until the AppView catches up, the athlete's own reads show their queued changes laid over what it served.
 * A goal keeps its rkey wherever it moves; a pause's note lives in `self` under the same rkey.
 */
@SingleIn(SessionScope::class)
@Inject
@Suppress("TooManyFunctions") // One function per thing an athlete does to a goal.
class GoalRepository(private val clients: SessionClients, private val clock: Clock, private val saves: GoalSaves) {
    /** Counts this session's changes, so goal screens read again after each. */
    val changes: StateFlow<Int>
        field = MutableStateFlow(0)

    /** The athlete's DID, which their goals' URIs name. */
    val did: Did
        get() = clients.did

    /** Whether this session can save non-Public goals: not one signed in before the space declaration listed `goal.goal`. */
    val canSavePrivate: Boolean
        get() = clients.canWriteToSpaces(Nsid.GOAL_GOAL)

    /** Whether a change to the goal at [rkey] is queued and not sent yet (data/outbox). */
    fun saveWaiting(rkey: String): Flow<Boolean> = saves.waiting { it.rkey == rkey }

    /** The device's date, which periods are counted to (the AppView takes it when it's within a day of its own). */
    fun today(): LocalDate = clock.todayIn(TimeZone.currentSystemDefault())

    /** [actor]'s goals the viewer may see, ended ones only with [includeEnded]; the athlete's own with their queued changes laid over. */
    suspend fun goals(actor: String, includeEnded: Boolean = false): List<GoalView> {
        val today = today()
        val served =
            clients.appView.query(GetGoals.method, GetGoals.Params(actor, includeEnded = includeEnded, today = today.toString())).goals
        if (!isOwn(actor)) return served
        val laid = saves.overlay(served) { goals, payload -> goals.laidOver(payload, today) }
        return if (includeEnded) laid else laid.filter { it.state != GoalState.ENDED }
    }

    fun goalsOutcome(actor: String, includeEnded: Boolean = false): Flow<Outcome<List<GoalView>>> = outcomeFlow {
        goals(actor, includeEnded)
    }

    /** The goal at [uri] with its past periods, newest first, at most [limit]; throws [GoalNotFoundException] when it isn't served. */
    @Suppress("ThrowsCount") // Not found and every other failure are told apart for the page.
    suspend fun goal(uri: AtUri, limit: Int? = null): GetGoal.Output {
        val today = today()
        val own = uri.authority == clients.did.value
        val served =
            try {
                clients.appView.query(GetGoal.method, GetGoal.Params(uri, limit = limit, today = today.toString()))
            } catch (e: XrpcException) {
                if (e.error != GetGoal.NOT_FOUND || !own) throw if (e.error == GetGoal.NOT_FOUND) GoalNotFoundException() else e
                null
            }
        if (!own) return served ?: throw GoalNotFoundException()
        val listed = listOfNotNull(served?.goal)
        val goal = saves.overlay(listed) { goals, payload -> goals.laidOver(payload, today) }.firstOrNull { it.uri == uri }
        return when {
            goal == null -> throw GoalNotFoundException()
            served == null -> GetGoal.Output(goal = goal, periods = emptyList())
            else -> served.copy(goal = goal)
        }
    }

    fun goalOutcome(uri: AtUri, limit: Int? = null): Flow<Outcome<GetGoal.Output>> = outcomeFlow { goal(uri, limit) }

    /** The athlete's totals for the last [periods] periods of a goal of [kind] (oldest first), for the new goal form's preview. */
    suspend fun historyPreview(kind: String, measure: String?, every: String, sports: List<String>, periods: Int? = null): List<Int> =
        clients.appView
            .query(
                GetGoalHistoryPreview.method,
                GetGoalHistoryPreview.Params(
                    kind = kind,
                    every = every,
                    measure = measure,
                    sports = sports.ifEmpty { null },
                    periods = periods,
                    today = today().toString(),
                ),
            )
            .values

    fun historyPreviewOutcome(kind: String, measure: String?, every: String, sports: List<String>): Flow<Outcome<List<Int>>> = outcomeFlow {
        historyPreview(kind, measure, every, sports)
    }

    /**
     * The athlete's own all-time best for a mark of [subject] (on [segment], over [distance]; the latest entry for an FTP) and the segments
     * they have efforts on, for the new goal form (goals/goal-marks).
     */
    suspend fun markPreview(subject: String, segment: AtUri? = null, distance: Int? = null): GetMarkPreview.Output =
        clients.appView.query(GetMarkPreview.method, GetMarkPreview.Params(subject, segment = segment, distance = distance))

    fun markPreviewOutcome(subject: String, segment: AtUri? = null, distance: Int? = null): Flow<Outcome<GetMarkPreview.Output>> =
        outcomeFlow {
            markPreview(subject, segment, distance)
        }

    /**
     * Adds [record] at [visibility] (Only me by default) under a new rkey, and returns its URI. Throws for a non-Public goal this session
     * can't save, before queueing anything.
     */
    suspend fun add(record: GoalRecord, visibility: String = Visibility.SELF): AtUri {
        val to = allowedPlace(record, visibility)
        clients.requireSpacesFor(to, Nsid.GOAL_GOAL)
        val rkey = Tid.next(clock)
        queue(GoalSavePayload(rkey, to, GoalChange.Put(encode(record))), record)
        return uriOf(rkey)
    }

    /** Saves [record] as [goal], moving it to [visibility] (its own by default). */
    suspend fun edit(goal: GoalView, record: GoalRecord, visibility: String = placeOf(goal)) {
        val to = allowedPlace(record, visibility)
        clients.requireSpacesFor(to, Nsid.GOAL_GOAL)
        queue(GoalSavePayload(rkeyOf(goal), to, GoalChange.Put(encode(record)), from = listOf(placeOf(goal))), record)
    }

    /** Moves [goal] to [visibility], keeping its rkey. */
    suspend fun setVisibility(goal: GoalView, visibility: String) {
        val to = allowedPlace(goal.record, visibility)
        if (to == placeOf(goal)) return
        clients.requireSpacesFor(to, Nsid.GOAL_GOAL)
        change(goal, GoalChange.Move, to)
    }

    /** [visibility] as a place to store [record], refusing one wider than its kind allows ([widestVisibility]: a joined club goal's). */
    private fun allowedPlace(record: GoalRecord, visibility: String): String {
        val to = Visibility.known(visibility)
        record.widestVisibility?.let { widest ->
            require(Visibility.isNoWiderThan(to, widest)) { "A ${record.kind} goal is never stored wider than $widest" }
        }
        return to
    }

    /** Skips the period of [goal] starting on [period] (the current one by default), or undoes the skip. */
    suspend fun skip(goal: GoalView, period: LocalDate? = null, undo: Boolean = false) {
        val every = goal.record.every ?: return
        val start = period ?: goalPeriodStart(every, today())
        change(goal, GoalChange.Skip(start.toString(), undo))
    }

    /**
     * Pauses each of [goals] from [from] (today by default) until [until] (none: until resumed), with the athlete's private [note]. Events
     * and marks never pause ([neverPauses]), so they're skipped. A note needs the `self` space: a session that can't write it there is
     * refused before anything is queued.
     */
    suspend fun pause(goals: List<GoalView>, from: LocalDate = today(), until: LocalDate? = null, note: String? = null) {
        val text = note?.trim()?.ifEmpty { null }
        if (text != null) clients.requireSpacesFor(Visibility.SELF, Nsid.GOAL_PAUSE_NOTE)
        for (goal in goals.filterNot { it.record.neverPauses }) {
            change(goal, GoalChange.Pause(from.toString(), until?.toString(), text))
        }
    }

    /** Counts [goal] again from [on] (today by default). */
    /** Turns Say when it's met [on] or off for [goal] (goals/goal-met-marks); the AppView marks or unmarks its past periods too. */
    suspend fun setSayWhenMet(goal: GoalView, on: Boolean) = change(goal, GoalChange.SayWhenMet(on))

    suspend fun resume(goal: GoalView, on: LocalDate = today()) = change(goal, GoalChange.Resume(on.toString()))

    /** Ends [goal] now: it keeps its history and stops counting new periods. */
    suspend fun end(goal: GoalView) = change(goal, GoalChange.End(clock.now()))

    /** Deletes [goal] from wherever it's stored, with its pause note. */
    suspend fun delete(goal: GoalView) = change(goal, GoalChange.Delete)

    /**
     * Joins [clubGoal] (goals/club-goals): an Only me goal of kind `club` naming it, unless [visibility] says otherwise, queued like any
     * goal. A club goal the athlete already follows, saved or still queued, is refused ([AlreadyJoinedException]).
     */
    suspend fun join(clubGoal: ClubGoalView, visibility: String = Visibility.SELF): AtUri {
        clubGoal.viewer?.joinedGoal?.let { throw AlreadyJoinedException(it) }
        joinedGoalOf(clubGoal.uri, null)?.let { throw AlreadyJoinedException(it.uri) }
        val record =
            GoalRecord(
                kind = GoalKind.CLUB,
                createdAt = clock.now(),
                name = clubGoal.record.name,
                club = GoalClub(goal = StrongRef(clubGoal.uri, clubGoal.cid)),
            )
        return add(record, visibility)
    }

    /** Leaves [clubGoal]: the athlete's own goal following it is deleted, and the club's total is unchanged. Nothing to leave is done. */
    suspend fun leave(clubGoal: AtUri, joinedGoal: AtUri? = null) {
        joinedGoalOf(clubGoal, joinedGoal)?.let { delete(it) }
    }

    /**
     * The athlete's own goal following [clubGoal], queued changes laid over, ended ones included; [served] is the one the AppView named,
     * read on its own when the list doesn't hold it.
     */
    private suspend fun joinedGoalOf(clubGoal: AtUri, served: AtUri?): GoalView? =
        goals(clients.did.value, includeEnded = true).firstOrNull { it.uri == served || it.record.clubGoal == clubGoal }
            ?: served?.let { uri -> runSuspendCatching { goal(uri).goal }.getOrNull() }

    private suspend fun change(goal: GoalView, change: GoalChange, to: String = placeOf(goal)) =
        queue(GoalSavePayload(rkeyOf(goal), to, change, from = listOf(placeOf(goal))), goal.record)

    private suspend fun queue(payload: GoalSavePayload, record: GoalRecord) {
        saves.queue(payload, label = record.name)
        changes.update { it + 1 }
    }

    /** Whether [actor] (a DID or handle) is the signed-in athlete. */
    fun isOwn(actor: String): Boolean = actor == clients.did.value || actor == clients.handle.value

    /** Where [goal] is stored: its visibility, which only its athlete is served. */
    private fun placeOf(goal: GoalView): String = Visibility.known(goal.visibility ?: Visibility.SELF)

    private fun rkeyOf(goal: GoalView): String = requireNotNull(goal.uri.rkey) { "A goal's URI names its rkey" }

    private fun uriOf(rkey: String): AtUri = AtUri("at://${clients.did.value}/${Nsid.GOAL_GOAL}/$rkey")

    private fun encode(record: GoalRecord) = AtJson.encodeToJsonObject(GoalRecord.serializer(), record)

    /** These goals with [payload] laid over them: what the athlete sees until it's sent and the AppView has it. */
    @Suppress("ReturnCount") // Each kind of change returns its own list.
    private fun List<GoalView>.laidOver(payload: GoalSavePayload, today: LocalDate): List<GoalView> {
        val uri = uriOf(payload.rkey)
        val index = indexOfFirst { it.uri == uri }
        val existing = getOrNull(index)
        val change = payload.change
        val record =
            when {
                existing != null -> change.applyTo(existing.record)
                change is GoalChange.Put -> AtJson.decodeOrNull(GoalRecord.serializer(), change.record) ?: return this
                else -> return this
            }
        if (record == null) return filterNot { it.uri == uri }
        val view = (existing ?: GoalView(uri = uri, cid = PENDING_CID, record = record, state = GoalState.ACTIVE)).withRecord(record, today)
        val note = if (change is GoalChange.Pause) change.note else view.pauseNote
        val laid = view.copy(visibility = payload.to, pauseNote = note.takeIf { view.state == GoalState.PAUSED })
        return if (existing == null) listOf(laid) + this else toMutableList().also { it[index] = laid }
    }

    private companion object {
        /** The CID a goal not yet served carries; nothing reads it but equality. */
        val PENDING_CID = Cid("pending")
    }
}

/**
 * This view with [record] in place of its own, and what the record alone decides (its state, when a pause ends, whether the current period
 * is skipped) worked out again for [today]. Its progress stays as served, or none for a goal not served yet.
 */
fun GoalView.withRecord(record: GoalRecord, today: LocalDate): GoalView {
    val progress = GoalProgress(record, today, emptyMap())
    val current =
        current?.let { period ->
            val start = LocalDate.parse(period.start)
            when {
                record.skipped(start) -> period.copy(outcome = GoalOutcome.SKIPPED)
                period.outcome == GoalOutcome.SKIPPED -> period.copy(outcome = GoalOutcome.IN_PROGRESS)
                else -> period
            }
        } ?: progress.current.takeIf { record.known }
    return copy(
        record = record,
        state = progress.state,
        pausedUntil = progress.pausedUntil,
        pauseNote = pauseNote.takeIf { progress.state == GoalState.PAUSED },
        current = current,
    )
}
