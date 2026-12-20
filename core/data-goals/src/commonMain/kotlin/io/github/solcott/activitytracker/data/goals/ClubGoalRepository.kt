package io.github.solcott.activitytracker.data.goals

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.PENDING_CID
import io.github.solcott.activitytracker.data.clubs.ClubGoalWrites
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.KeyValueEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.ClubGoalRecord
import io.github.solcott.activitytracker.lexicon.app.ClubGoalStatus
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import io.github.solcott.activitytracker.lexicon.app.ClubGoalViewerState
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.GetClubGoal
import io.github.solcott.activitytracker.lexicon.app.GetClubGoals
import io.github.solcott.activitytracker.lexicon.app.GetClubSpanTotals
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.app.isWithinLimits
import io.github.solcott.activitytracker.lexicon.app.ofClubGoal
import io.github.solcott.activitytracker.lexicon.keepingUnknown
import io.github.solcott.dataresult.Outcome
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlinx.serialization.Serializable

/** A club goal as the owner or admin setting it fills it in (goals/club-goals). [sport] null counts every club sport. */
data class ClubGoalDraft(
    val name: String,
    val measure: String,
    val target: Int,
    val start: LocalDate,
    val end: LocalDate,
    val sport: String? = null,
) {
    /** Whether the draft is within the rules the AppView holds a club goal to: what the form's Save asks. */
    val isValid: Boolean
        get() = recordAt(Instant.fromEpochMilliseconds(0)).isWithinLimits

    /** The record the draft writes, its name trimmed. */
    fun recordAt(createdAt: Instant): ClubGoalRecord =
        ClubGoalRecord(
            name = name.trim(),
            measure = measure,
            target = target,
            start = start.toString(),
            end = end.toString(),
            createdAt = createdAt,
            sport = sport,
        )
}

/**
 * A club's goals (goals/club-goals): read from the AppView, which totals their progress for the athlete, and set, changed, ended and
 * deleted as the club through [ClubGoalWrites], which only owners' and admins' group sessions can do. Joining one is a goal of the
 * athlete's own ([GoalRepository.join]).
 */
@Suppress("TooManyFunctions") // One per read and per write as the club.
@SingleIn(SessionScope::class)
@Inject
class ClubGoalRepository(
    private val clients: SessionClients,
    private val db: AppDatabase,
    private val writes: ClubGoalWrites,
    private val clubs: ClubRepository,
    private val clock: Clock,
) {
    /** Bumped on each write, so a club page or goal reloads once the AppView may have caught up. */
    val changes: StateFlow<Int>
        field = MutableStateFlow(0)

    fun today(): LocalDate = clock.todayIn(TimeZone.currentSystemDefault())

    /**
     * This session's writes the AppView hasn't served yet, by goal URI, laid over its reads so a goal set, changed, ended or deleted shows
     * so at once. Each goes once the AppView serves the same record (or no longer serves a deleted goal), or after [PENDING_FOR].
     */
    private val pending = MutableStateFlow<Map<AtUri, PendingClubGoal>>(emptyMap())

    /**
     * [club]'s current goals and those ended in the last 30 days, in progress first, with this session's writes the AppView hasn't served
     * yet laid over them.
     */
    suspend fun goals(club: Did): List<ClubGoalView> {
        val served = clients.appView.query(GetClubGoals.method, GetClubGoals.Params(club, today = today().toString())).goals
        settle(club, served)
        val ours = pending.value.filterValues { it.club == club }
        if (ours.isEmpty()) return served
        val shown = served.mapNotNull { goal ->
            when (val change = ours[goal.uri]) {
                null -> goal
                is PendingClubGoal.Deleted -> null
                is PendingClubGoal.Put -> goal.withRecord(change.view.record)
            }
        }
        val added = ours.values.filterIsInstance<PendingClubGoal.Put>().map { it.view }.filter { put -> served.none { it.uri == put.uri } }
        return (added + shown).sortedBy { if (it.status == ClubGoalStatus.IN_PROGRESS) 0 else 1 }
    }

    /** Drops [club]'s pending writes that [served] now shows, and any older than [PENDING_FOR]. */
    private fun settle(club: Did, served: List<ClubGoalView>) {
        val now = clock.now()
        pending.update { all ->
            all.filterNot { (uri, change) ->
                val goal = served.firstOrNull { it.uri == uri }
                change.club == club &&
                    (now - change.at > PENDING_FOR ||
                        when (change) {
                            is PendingClubGoal.Deleted -> goal == null
                            is PendingClubGoal.Put -> goal != null && sameGoal(goal.record, change.view.record)
                        })
            }
        }
    }

    /** [record] in place of this view's, its status and target following it, its progress as served. */
    private fun ClubGoalView.withRecord(record: ClubGoalRecord): ClubGoalView =
        copy(
            record = record,
            status = if (record.endedAt != null) ClubGoalStatus.ENDED else status,
            period = period.copy(start = record.start, end = record.end, target = record.target),
        )

    fun goalsOutcome(club: Did): Flow<Outcome<List<ClubGoalView>>> = outcomeFlow { goals(club) }

    /**
     * The goals in progress in the athlete's clubs that they haven't joined, which the empty Goals page offers (goals/goals-page). A club
     * whose goals fail to load is left out rather than failing the rest.
     */
    suspend fun toJoin(): List<ClubGoalView> = coroutineScope {
        clubs
            .myClubs()
            .map { club -> async { runSuspendCatching { goals(club.did) }.getOrDefault(emptyList()) } }
            .awaitAll()
            .flatten()
            .filter { it.status == ClubGoalStatus.IN_PROGRESS && it.viewer?.joinedGoal == null }
    }

    /**
     * The club goal [uri] with, for a member, a page of its riders after [cursor] and their own place; one set this session that the
     * AppView hasn't served yet is shown as set, with no riders, and one changed or ended as changed.
     */
    suspend fun goal(uri: AtUri, cursor: String? = null): GetClubGoal.Output {
        val change = pending.value[uri] as? PendingClubGoal.Put
        val served =
            try {
                clients.appView.query(GetClubGoal.method, GetClubGoal.Params(uri, today = today().toString(), cursor = cursor))
            } catch (e: XrpcException) {
                if (e.error != GetClubGoal.GOAL_NOT_FOUND || change == null || cursor != null) throw e
                return GetClubGoal.Output(goal = change.view, riders = emptyList())
            }
        return if (change == null || sameGoal(served.goal.record, change.view.record)) served
        else served.copy(goal = served.goal.withRecord(change.view.record))
    }

    fun goalOutcome(uri: AtUri): Flow<Outcome<GetClubGoal.Output>> = outcomeFlow { goal(uri) }

    /**
     * [club]'s totals over the two most recent spans as long as [start] to [end], both past (they end the day before the earlier of [start]
     * and today), in [sport] or, null, every club sport: what the new club goal form says the club did. Served to members only.
     */
    suspend fun recentSpans(club: Did, sport: String?, start: LocalDate, end: LocalDate): GetClubSpanTotals.Output =
        clients.appView.query(
            GetClubSpanTotals.method,
            GetClubSpanTotals.Params(club, start = start.toString(), end = end.toString(), sport = sport, today = today().toString()),
        )

    /**
     * Keeps [form] while the browser signs the athlete in as its club, so the form opens as it was when the app comes back, which on the
     * web is a new page (goals/club-goals). One per account; [takeHeldForm] hands it back once.
     */
    suspend fun holdForm(form: HeldClubGoalForm) {
        db.keyValue()
            .put(KeyValueEntity(heldFormKey(), AtJson.encodeToString(HeldClubGoalForm.serializer(), form.copy(heldAt = clock.now()))))
    }

    /** The form held for [club]'s goal [uri] (null for a new one), once, unless it was held over [HELD_FORM_FOR] ago. */
    suspend fun takeHeldForm(club: Did, uri: AtUri?): HeldClubGoalForm? {
        val form =
            db.keyValue().get(heldFormKey())?.let { stored ->
                runCatching { AtJson.decodeFromString(HeldClubGoalForm.serializer(), stored) }.getOrNull()
            }
        if (form == null || form.club != club || form.uri != uri) return null
        db.keyValue().delete(heldFormKey())
        return form.takeIf { held -> held.heldAt?.let { clock.now() - it <= HELD_FORM_FOR } == true }
    }

    /** Forgets a held form: its goal was saved, or the form was left. */
    suspend fun dropHeldForm() = db.keyValue().delete(heldFormKey())

    private fun heldFormKey() = "club_goal_form.${clients.did.value}"

    /** Whether the athlete may set [club]'s goals: they hold a session as the club whose grant covers them. */
    suspend fun canManage(club: Did): Boolean = writes.canWrite(club)

    /**
     * Sets a new goal for [club] under a fresh key, returning its URI. Given the club as [shownAs], the goal shows on its pages at once,
     * before the AppView has indexed it.
     */
    suspend fun create(club: Did, draft: ClubGoalDraft, shownAs: ClubViewBasic? = null): AtUri {
        require(draft.isValid) { "The club goal is outside the limits" }
        val rkey = Tid.next(clock)
        val uri = AtUri.of(club, Nsid.CLUB_GOAL, rkey)
        val record = recordOf(draft)
        writes.put(club, rkey, record)
        if (shownAs != null) remember(PendingClubGoal.Put(club, clock.now(), newView(uri, shownAs, record)))
        changes.update { it + 1 }
        return uri
    }

    /** How a goal set this session shows until the AppView serves it: no progress yet, managed by the athlete who set it. */
    private fun newView(uri: AtUri, club: ClubViewBasic, record: ClubGoalRecord): ClubGoalView {
        val status = if (today() < LocalDate.parse(record.start)) ClubGoalStatus.UPCOMING else ClubGoalStatus.IN_PROGRESS
        return ClubGoalView(
            uri = uri,
            cid = Cid(PENDING_CID),
            club = club,
            record = record,
            status = status,
            period =
                GoalPeriodView(
                    start = record.start,
                    end = record.end,
                    target = record.target,
                    value = 0,
                    outcome = GoalOutcome.ofClubGoal(status),
                ),
            joined = 0,
            viewer = ClubGoalViewerState(listed = false, canManage = true),
        )
    }

    private fun remember(change: PendingClubGoal) = pending.update { it + (change.uri to change) }

    /**
     * Changes [goal] to [draft], keeping when it was made, whether it was ended, and the fields another version or app wrote, which the
     * AppView serves as stored (data/outbox).
     */
    suspend fun edit(goal: ClubGoalView, draft: ClubGoalDraft) {
        require(draft.isValid) { "The club goal is outside the limits" }
        val built = recordOf(draft).copy(createdAt = goal.record.createdAt, endedAt = goal.record.endedAt)
        put(goal, AtJson.keepingUnknown(ClubGoalRecord.serializer(), built, goal.record))
    }

    /** Ends [goal] early: counting stops today, and it stays listed as ended. */
    suspend fun end(goal: ClubGoalView) = put(goal, goal.record.copy(endedAt = clock.now()))

    /** Deletes [goal]: every member's joined goal then reads as removed. */
    suspend fun delete(goal: ClubGoalView) {
        writes.delete(goal.club.did, rkeyOf(goal))
        remember(PendingClubGoal.Deleted(goal.uri, goal.club.did, clock.now()))
        changes.update { it + 1 }
    }

    private suspend fun put(goal: ClubGoalView, record: ClubGoalRecord) {
        writes.put(goal.club.did, rkeyOf(goal), record)
        remember(PendingClubGoal.Put(goal.club.did, clock.now(), goal.withRecord(record)))
        changes.update { it + 1 }
    }

    private fun recordOf(draft: ClubGoalDraft) = draft.recordAt(clock.now())

    private fun rkeyOf(goal: ClubGoalView): String = requireNotNull(goal.uri.rkey) { "A club goal's URI names its rkey" }

    private companion object {
        /** How long a write the AppView hasn't served is laid over its reads: long past Jetstream's usual lag, short of a stale screen. */
        val PENDING_FOR = 10.minutes

        /** How long a held form waits for the sign-in to come back. */
        val HELD_FORM_FOR = 1.hours
    }
}

/** The new or changed club goal form as typed, held across a sign-in as the club ([ClubGoalRepository.holdForm]). */
@Serializable
data class HeldClubGoalForm(
    val club: Did,
    val uri: AtUri?,
    val name: String,
    val sport: String?,
    val measure: String,
    val target: String,
    val start: LocalDate?,
    val end: LocalDate?,
    val heldAt: Instant? = null,
)

/** A write of this session the AppView hasn't served yet. */
private sealed interface PendingClubGoal {
    val uri: AtUri
    val club: Did
    val at: Instant

    /** A goal set, changed or ended, shown as [view]. */
    data class Put(override val club: Did, override val at: Instant, val view: ClubGoalView) : PendingClubGoal {
        override val uri: AtUri
            get() = view.uri
    }

    /** A goal deleted. */
    data class Deleted(override val uri: AtUri, override val club: Did, override val at: Instant) : PendingClubGoal
}

/**
 * Whether two versions of a goal say the same, the times they were made and ended aside (which a round trip may round), and the fields this
 * version doesn't know aside.
 */
private fun sameGoal(a: ClubGoalRecord, b: ClubGoalRecord): Boolean =
    a.copy(createdAt = b.createdAt, endedAt = b.endedAt, unknownFields = b.unknownFields) == b && (a.endedAt == null) == (b.endedAt == null)
