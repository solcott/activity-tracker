package io.github.solcott.activitytracker.data.inbox

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubInvites
import io.github.solcott.activitytracker.data.clubs.ClubModerationRepository
import io.github.solcott.activitytracker.data.clubs.ClubReportsWaiting
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.invites.ActivityInvitesRepository
import io.github.solcott.activitytracker.data.invites.Incoming
import io.github.solcott.activitytracker.data.profile.FollowRequests
import io.github.solcott.activitytracker.data.profile.FollowRequestsRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubEventUpdate
import io.github.solcott.activitytracker.lexicon.app.NotificationItem
import io.github.solcott.dataresult.Outcome
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What waits in the athlete's Inbox and what's new there, for the session (graph/people-inbox, graph/inbox-updates). [run] reads all of it
 * at the start, each time the app comes back to the foreground and every [EVERY] while it stays there. Each of the five reads fails on its
 * own and leaves its part as last read.
 *
 * The Inbox reads its sections through [followRequests] and its siblings, so what it lists and what is counted are the same read. An answer
 * given on any screen leaves the count at once: the repositories say which they gave in this session.
 */
@Suppress("TooManyFunctions") // One read and one count per section of the Inbox.
@SingleIn(SessionScope::class)
@Inject
class InboxCount(
    private val requests: FollowRequestsRepository,
    private val invites: ActivityInvitesRepository,
    private val clubs: ClubRepository,
    private val moderation: ClubModerationRepository,
    private val inbox: InboxRepository,
    logger: Logger,
) {
    private val log = logger.withTag("InboxCount")

    /** What was read last, before this session's answers are taken out. */
    private data class Read(
        val requests: List<Did> = emptyList(),
        val moreRequests: Boolean = false,
        val activityInvites: List<AtUri> = emptyList(),
        val clubInvites: List<String> = emptyList(),
        val clubReports: Int = 0,
        val approvedClubs: Int = 0,
        val new: Int = 0,
        val moreNew: Boolean = false,
        val anyListed: Boolean = false,
    )

    private val read = MutableStateFlow(Read())

    /**
     * Raised each time the athlete has seen the list, or opened a club that approved them, so a count asked for before then isn't taken for
     * one after.
     */
    private var changesHere = 0

    val counts: StateFlow<InboxCounts>
        field = MutableStateFlow(InboxCounts())

    /** Keeps [counts] for as long as it runs, reading while the app is in the [foreground]. */
    suspend fun run(foreground: Flow<Boolean>): Unit = coroutineScope {
        launch {
            combine(read, requests.answered, invites.answeredHere, clubs.answeredInvites) { read, requests, invites, clubInvites ->
                    InboxCounts(
                        followRequests = read.requests.count { it !in requests },
                        moreFollowRequests = read.moreRequests,
                        activityInvites = read.activityInvites.count { it !in invites },
                        clubInvites = read.clubInvites.count { it !in clubInvites },
                        clubReports = read.clubReports,
                        approvedClubs = read.approvedClubs,
                        new = read.new,
                        moreNew = read.moreNew,
                        anyListed = read.anyListed,
                    )
                }
                .collect { counts.value = it }
        }
        // A session that may save what an older one couldn't.
        launch { attempt("what was seen") { inbox.catchUp() } }
        launch {
            foreground.distinctUntilChanged().collectLatest { shown ->
                while (shown) {
                    readAll()
                    delay(EVERY)
                }
            }
        }
        // Joining a club that approved them, from its own page too, leaves fewer that wait, and so does leaving one.
        launch { clubs.membershipsHere.drop(1).collectLatest { attempt("what's new") { readNew() } } }
        // Answering one report may settle others about the same subject, so the club is asked again.
        launch { moderation.answers.drop(1).collectLatest { attempt("club reports") { note(moderation.waiting()) } } }
    }

    /** The follow requests, counted as they load. */
    fun followRequests(): Flow<Outcome<FollowRequests>> = requests.followRequestsOutcome().noting { note(it) }

    /** The activity invites, counted as they load and as the athlete answers them. */
    fun activityInvites(): Flow<Outcome<Incoming>> = invites.incomingOutcome().noting { note(it) }

    /** The club invites, counted as they load. */
    fun clubInvites(): Flow<Outcome<ClubInvites>> = clubs.inboxOutcome().noting { note(it) }

    /** The clubs with open reports, counted as they load. */
    fun clubReports(): Flow<Outcome<List<ClubReportsWaiting>>> = moderation.waitingOutcome().noting { note(it) }

    /**
     * The athlete was shown [items], the list's newest, and their clubs' [updates]: nothing is new any more, here and on their other
     * devices. Nothing is written when none of them was new. Leaving the Inbox at once doesn't leave it half done.
     */
    suspend fun seen(items: List<NotificationItem>, updates: List<ClubEventUpdate> = emptyList()) {
        val newest = (items.map { it.at } + updates.map { it.at }).maxOrNull() ?: return
        read.update { it.copy(anyListed = true) }
        if (items.none { it.isNew == true } && updates.none { it.isNew == true }) return
        changesHere++
        read.update { it.copy(new = 0, moreNew = false) }
        withContext(NonCancellable) { inbox.seen(newest) }
    }

    /** The Inbox lists [clubs] clubs that approved the athlete's request. */
    fun approvedClubs(clubs: Int) = read.update { it.copy(approvedClubs = clubs) }

    /** The athlete opened one of the clubs that approved them, which finishes joining it: it waits no more. */
    fun openedApprovedClub() {
        changesHere++
        read.update { it.copy(approvedClubs = (it.approvedClubs - 1).coerceAtLeast(0)) }
    }

    /** They came back without joining one they opened, so at least the [clubs] the Inbox lists wait; more may have been counted since. */
    fun approvedClubsWaitAgain(clubs: Int) = read.update { it.copy(approvedClubs = maxOf(it.approvedClubs, clubs)) }

    private suspend fun readAll(): Unit = coroutineScope {
        launch { attempt("follow requests") { note(requests.followRequests()) } }
        launch { attempt("activity invites") { note(invites.incoming()) } }
        launch { attempt("club invites") { note(clubs.inbox()) } }
        launch { attempt("club reports") { note(moderation.waiting()) } }
        launch { attempt("what's new") { readNew() } }
    }

    private suspend fun readNew() {
        val before = changesHere
        val unread = inbox.unread()
        val approved = stillWaiting(unread?.waitingClubs ?: 0)
        // The list was seen while this was asked: what it counted is seen, and the next read says what isn't.
        if (changesHere != before) return
        read.update {
            it.copy(
                approvedClubs = approved,
                new = unread?.count ?: 0,
                moreNew = unread?.more == true,
                anyListed = unread?.any == true,
            )
        }
    }

    /**
     * How many of the [counted] clubs that approved the athlete still wait: the AppView counts one they joined, and may count one they
     * left, until it has read that they did, and only the list says which it counted.
     */
    private suspend fun stillWaiting(counted: Int): Int {
        val answered = clubs.membershipsHere.value
        if (counted == 0 || answered.isEmpty()) return counted
        return when (val page = inbox.page(null)) {
            is Outcome.Data -> page.data.meta.clubs?.approved.orEmpty().count { it.did !in answered }
            else -> read.value.approvedClubs
        }
    }

    private fun note(loaded: FollowRequests) = read.update {
        it.copy(requests = loaded.pending.map { account -> account.did }, moreRequests = loaded.truncated)
    }

    private fun note(loaded: Incoming) = read.update { it.copy(activityInvites = loaded.pending.map { invite -> invite.uri }) }

    private fun note(loaded: ClubInvites) = read.update { it.copy(clubInvites = loaded.pending.map { invite -> invite.uri }) }

    private fun note(loaded: List<ClubReportsWaiting>) = read.update { it.copy(clubReports = loaded.sumOf { club -> club.open }) }

    private fun <T> Flow<Outcome<T>>.noting(note: (T) -> Unit): Flow<Outcome<T>> = onEach { if (it is Outcome.Data) note(it.data) }

    private suspend fun attempt(what: String, block: suspend () -> Unit) {
        runSuspendCatching { block() }.onFailure { e -> log.d(e) { "Couldn't count $what" } }
    }

    companion object {
        /** How often it reads while the app stays in the foreground. */
        val EVERY = 5.minutes
    }
}
