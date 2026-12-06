package io.github.solcott.activitytracker.data.clubs

import androidx.compose.runtime.Immutable
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.SpaceScopes
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.atproto.space.SpaceRead
import io.github.solcott.activitytracker.atproto.xrpc.CursorPage
import io.github.solcott.activitytracker.atproto.xrpc.collectPages
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.ClubLabelReason
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.atgrp.ALL
import io.github.solcott.activitytracker.lexicon.atgrp.LabelerRecord
import io.github.solcott.activitytracker.lexicon.atgrp.MembershipRecord
import io.github.solcott.activitytracker.lexicon.atgrp.ModEvent
import io.github.solcott.activitytracker.lexicon.atgrp.ModEventView
import io.github.solcott.activitytracker.lexicon.atgrp.ModReasonType
import io.github.solcott.activitytracker.lexicon.atgrp.ModSort
import io.github.solcott.activitytracker.lexicon.atgrp.ModStatus
import io.github.solcott.activitytracker.lexicon.atgrp.ModSubjectView
import io.github.solcott.activitytracker.lexicon.atgrp.QuerySelfHistory
import io.github.solcott.activitytracker.lexicon.atgrp.QuerySubjectHistory
import io.github.solcott.activitytracker.lexicon.atgrp.QuerySubjects
import io.github.solcott.activitytracker.lexicon.atgrp.SubmitAppeal
import io.github.solcott.activitytracker.lexicon.atgrp.SubmitReport
import io.github.solcott.activitytracker.lexicon.atgrp.UpdateSubject
import io.github.solcott.activitytracker.lexicon.atproto.LabelRecord
import io.github.solcott.activitytracker.lexicon.atproto.LabelValue
import io.github.solcott.activitytracker.lexicon.atproto.SpaceRecordUri
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.dataresult.Outcome
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow

/** What a club's moderator answers a report with (clubs/club-moderation). */
enum class ReviewAnswer {
    /** Resolve with no label. */
    KEEP,

    /** `!hide`: collapsed behind a warning inside the club. */
    HIDE,

    /** `!takedown`: served to no one in the club but its author. */
    TAKE_DOWN,

    /** Delete the author's membership. */
    REMOVE,

    /** Keep the author's membership as `banned` alone, and label their account `banned` in the members space. */
    BAN,

    /** On a subject its author's appeal reopened: delete the club's `!takedown` and `!hide` labels on it. */
    REVERSE,
}

/** A club the athlete moderates with open reports, for the Inbox and Manage club's banner; [view] is the club's row, when it's known. */
@Immutable data class ClubReportsWaiting(val club: Did, val open: Int, val view: ClubViewBasic? = null)

/** A club session that predates club moderation: it can't write the club's labels, so its holder signs in as the club again. */
class ClubModerationScopeMissingException(val club: Did) : Exception("Sign in as $club again to moderate it")

/** A ban in a club that has no `banned` role its moderator may assign: an owner bans first, which writes the role. */
class ClubBanRoleMissingException(val club: Did, cause: Throwable) : Exception("$club has no banned role yet", cause)

/** Whether the host refused the request as made (a 4xx other than an expired session, a timeout or a rate limit). */
private val io.github.solcott.activitytracker.atproto.xrpc.XrpcException.refusesRequest: Boolean
    get() = status in 400..499 && status != 401 && status != 408 && status != 429

/**
 * A club's own moderation (clubs/club-moderation), never through the AppView:
 * - as the athlete, with their service auth at the club's host: reporting ([report]), appealing ([appeal]) and reading what happened to
 *   their own subjects ([selfHistory]);
 * - as the club, through the athlete's session as it ([GroupSessions]): the open reports ([openReports]), one subject's history
 *   ([history]), and answering a report ([answer]), which writes the club's label in the subject's own space and resolves it at the host.
 *
 * The host is the source of truth for report state: nothing here is stored.
 */
@SingleIn(SessionScope::class)
@Inject
@Suppress("TooManyFunctions") // One per call to the club's host, as the athlete or as the club.
class ClubModerationRepository(
    private val clients: SessionClients,
    private val sessions: GroupSessions,
    private val clubs: ClubRepository,
    private val clock: Clock,
) {
    /** Whether the athlete holds a session as [club], through which they review its reports. */
    suspend fun canReview(club: Did): Boolean = sessions.has(club)

    /**
     * The clubs the athlete holds a session as, each with its open reports and its row from the athlete's clubs; those with none are left
     * out. Fails only if every club fails.
     */
    fun waitingOutcome(): Flow<Outcome<List<ClubReportsWaiting>>> = outcomeFlow {
        val waiting = waiting()
        if (waiting.isEmpty()) return@outcomeFlow waiting
        val views = runSuspendCatching { clubs.myClubs() }.getOrDefault(emptyList()).associateBy { it.did }
        waiting.map { it.copy(view = views[it.club]) }
    }

    /** [waitingOutcome], once. */
    suspend fun waiting(): List<ClubReportsWaiting> {
        val held = sessions.clubs()
        val counts = held.map { club -> club to runSuspendCatching { openReports(club).size } }
        if (held.isNotEmpty() && counts.all { it.second.isFailure }) throw checkNotNull(counts.first().second.exceptionOrNull())
        return counts.mapNotNull { (club, count) -> count.getOrNull()?.takeIf { it > 0 }?.let { ClubReportsWaiting(club, it) } }
    }

    /** [club]'s open reports, oldest first, every page. */
    suspend fun openReports(club: Did): List<ModSubjectView> =
        sessions.call(club) { client ->
            collectPages { cursor ->
                val page =
                    client.query(
                        QuerySubjects.method,
                        QuerySubjects.Params(
                            status = ModStatus.OPEN,
                            sort = ModSort.OLDEST,
                            limit = QuerySubjects.MAX_LIMIT,
                            cursor = cursor,
                        ),
                    )
                CursorPage(page.subjects, page.cursor)
            }
        }

    /** [subject]'s events in [club], oldest first, and the record as the host holds it. */
    suspend fun history(club: Did, subject: String): QuerySubjectHistory.Output =
        sessions.call(club) {
            it.query(
                QuerySubjectHistory.method,
                QuerySubjectHistory.Params(subject, sort = ModSort.OLDEST, limit = QuerySubjectHistory.MAX_LIMIT),
            )
        }

    /**
     * Answers the report on [subject] in [club] with [answer], citing [rule] (a rule's title) for a takedown, and resolves it at the host.
     * Hide and Take down label the subject, with [reasonType] (the reason most reporters gave) and [rule] on the label for its author's
     * notice; Remove and Ban act on [author], the subject's author or the reported account.
     */
    @Suppress("LongParameterList") // The answer and what its label says.
    suspend fun answer(club: Did, subject: String, author: Did, answer: ReviewAnswer, rule: String? = null, reasonType: String? = null) {
        val reason =
            ClubLabelReason(reasonType?.ifEmpty { null }, rule?.take(ClubLabelReason.MAX_RULE)).takeIf {
                it.reasonType != null || it.rule != null
            }
        when (answer) {
            ReviewAnswer.KEEP -> Unit
            ReviewAnswer.HIDE -> label(club, subject, LabelValue.HIDE, reason)
            ReviewAnswer.TAKE_DOWN -> label(club, subject, LabelValue.TAKEDOWN, reason)
            ReviewAnswer.REMOVE -> clubs.removeMember(club, author)
            ReviewAnswer.BAN -> ban(club, author)
            ReviewAnswer.REVERSE -> reverse(club, subject)
        }
        val note = listOfNotNull(answer.name.lowercase(), rule?.let { "rule: $it" }).joinToString("; ")
        sessions.call(club) { it.procedure(UpdateSubject.method, UpdateSubject.Input(subject, status = ModStatus.RESOLVED, note = note)) }
    }

    /**
     * Bans [member] from [club]: their membership kept as `banned` alone, so the host returns it to their requests and invites, and an
     * account label `banned` in the members space, which outlives the membership. The `banned` role is written first where the session may
     * (an owner's), for clubs made before it existed.
     */
    suspend fun ban(club: Did, member: Did) {
        runSuspendCatching { clubs.setRole(club, ClubRole.BANNED, BANNED_ROLE) }
        val membership =
            AtJson.encodeToJsonElement(MembershipRecord.serializer(), MembershipRecord(listOf(ClubRole.BANNED), createdAt = clock.now()))
        try {
            sessions.asClub(club) { it.putRecord(membersOf(club), Nsid.ATGRP_MEMBERSHIP, member.value, membership) }
        } catch (e: io.github.solcott.activitytracker.atproto.xrpc.XrpcException) {
            // Only the host refusing the membership itself says the role is missing: an expired session, a rate limit or a server
            // failure is no such answer, and passes through as it came.
            if (e.refusesRequest) throw ClubBanRoleMissingException(club, e) else throw e
        }
        label(club, member.value, BANNED)
    }

    /**
     * Writes [club]'s label [value] on [subject] as the club, in the space the subject is held in (the members space for an account),
     * saying why when [reason] does.
     */
    private suspend fun label(club: Did, subject: String, value: String, reason: ClubLabelReason? = null) {
        val space = spaceOfSubject(club, subject)
        requireLabelScope(club, space)
        val record = AtJson.encodeToJsonElement(LabelRecord.serializer(), LabelRecord(subject, value, clock.now(), reason = reason))
        sessions.asClub(club) { it.putRecord(space, Nsid.LABEL_RECORD, Tid.next(clock), record) }
    }

    /**
     * Takes [club]'s action on [subject] back: deletes, as the club, every `!takedown` and `!hide` label record it wrote on it that its
     * history still holds live. With none live (deleted elsewhere already), nothing is deleted.
     */
    private suspend fun reverse(club: Did, subject: String) {
        val live = liveActionLabels(club, history(club, subject).events)
        if (live.isEmpty()) return
        requireLabelScope(club, spaceOfSubject(club, subject))
        for (label in live) {
            val uri = SpaceRecordUri(label.uri)
            sessions.asClub(club) { it.deleteRecord(uri.space, uri.collection, uri.rkey) }
        }
    }

    /** Fails with [ClubModerationScopeMissingException] when the session as [club] can't write labels in [space]. */
    private suspend fun requireLabelScope(club: Did, space: SpaceUri) {
        if (space.type == Nsid.ATGRP_MEMBERS) return
        val scope = sessions.scope(club)
        if (scope == null || !SpaceScopes.canWrite(scope, space.type, Nsid.LABEL_RECORD)) throw ClubModerationScopeMissingException(club)
    }

    /** The reasons [club] accepts reports for, from its labeler declaration: every known one when it declares none or can't be read. */
    suspend fun reasons(club: Did): List<String> {
        val declared = runSuspendCatching {
            (clients.spaces.getRecord(membersOf(club), club, Nsid.ATGRP_LABELER, SELF) as? SpaceRead.Found)?.value?.value?.let {
                AtJson.decodeFromJsonElement(LabelerRecord.serializer(), it).reasonTypes
            }
        }
            .getOrNull()
        return declared?.filter { it in ModReasonType.ALL }?.ifEmpty { null } ?: ModReasonType.ALL
    }

    /** Reports [subject] (a space record URI or an account's DID) to [club]'s moderators, with the athlete's service auth at its host. */
    @Suppress("LongParameterList") // The host's report, field for field.
    suspend fun report(club: Did, subject: String, reasonType: String, reason: String? = null, cid: String? = null, rule: String? = null) {
        val note = reason?.trim()?.ifEmpty { null }
        clubs.asMember(club) {
            it.procedure(
                SubmitReport.method,
                SubmitReport.Input(club, subject = subject, reasonType = reasonType, cid = cid, reason = note, rule = rule),
            )
        }
    }

    /** Appeals the club's action on the athlete's own [subject], with an optional [note]. */
    suspend fun appeal(club: Did, subject: String, note: String? = null) {
        clubs.asMember(club) {
            it.procedure(SubmitAppeal.method, SubmitAppeal.Input(club, subject = subject, note = note?.trim()?.ifEmpty { null }))
        }
    }

    /** What [club] did about the athlete's own [subject], oldest first: labels, statuses and their appeals. */
    suspend fun selfHistory(club: Did, subject: String): List<ModEventView> =
        clubs.asMember(club) {
            it.query(
                    QuerySelfHistory.method,
                    QuerySelfHistory.Params(club, subject = subject, sort = ModSort.OLDEST, limit = QuerySelfHistory.MAX_LIMIT),
                )
                .events
        }

    companion object {
        private const val SELF = "self"

        /** The account label a club writes on a banned member. */
        const val BANNED = "banned"

        private val BANNED_ROLE = io.github.solcott.activitytracker.lexicon.atgrp.RoleRecord(displayName = "Banned")

        private fun membersOf(club: Did) = SpaceUri.of(club, Nsid.ATGRP_MEMBERS, SELF)

        /** The space [subject] is held in: a space record's own, or [club]'s members space for an account. */
        fun spaceOfSubject(club: Did, subject: String): SpaceUri =
            if (subject.startsWith("did:")) membersOf(club) else SpaceRecordUri(subject).space

        /** A thread's or comment's (repo-style [uri], as the AppView serves it) subject in [club]: its URI in the discussion space. */
        fun discussionSubject(club: Did, uri: AtUri): String =
            SpaceUri.of(club, Nsid.SPACE_CLUB_DISCUSSION, SELF)
                .record(Did(uri.authority), checkNotNull(uri.collection), checkNotNull(uri.rkey))
                .value

        /** An event's (repo-style [uri]) subject: its URI in [club]'s events space. */
        fun eventSubject(club: Did, uri: AtUri): String =
            SpaceUri.of(club, Nsid.SPACE_CLUB_EVENTS, SELF)
                .record(Did(uri.authority), checkNotNull(uri.collection), checkNotNull(uri.rkey))
                .value

        /** The repo-style URI the AppView serves for the space record [subject], or null for an account. */
        fun appViewUri(subject: String): AtUri? =
            if (subject.startsWith("did:")) null else SpaceRecordUri(subject).let { AtUri.of(it.repo, it.collection, it.rkey) }

        /**
         * The `!takedown` and `!hide` labels [club] wrote (any writer's when null, as in an author's own history of one club) that a
         * subject's [events] (any order) still hold live: each label record's newest event, kept when it isn't a deletion; oldest first.
         */
        fun liveActionLabels(club: Did?, events: List<ModEventView>): List<ModEvent.Label> =
            events
                .sortedBy { it.createdAt }
                .mapNotNull { it.event as? ModEvent.Label }
                .filter { it.value == LabelValue.TAKEDOWN || it.value == LabelValue.HIDE }
                .filter { club == null || runCatching { SpaceRecordUri(it.uri).repo == club }.getOrDefault(false) }
                .associateBy { it.uri }
                .values
                .filter { it.deleted != true }

        /** Who a report on [subject] is about: the record's author, or the account itself. */
        fun authorOf(subject: String): Did = if (subject.startsWith("did:")) Did(subject) else SpaceRecordUri(subject).repo
    }
}
