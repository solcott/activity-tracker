package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.ops.WorkerHandle
import io.github.solcott.activitytracker.appview.ops.everyRound
import io.github.solcott.activitytracker.lexicon.Did
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.select
import org.slf4j.LoggerFactory

/**
 * Checks stored handles again once they're due (identity/handle-verification, identity/outbound-requests): actors and clubs whose
 * `handle_check_due_at` is null or past, oldest first, one at a time through [Indexer.recheckHandle] or [Indexer.recheckClubHandle], which
 * sets the next due time, [pace] apart so a burst of `#identity` events reaches the PLC directory and the handle lookups as a trickle. A
 * round works until nothing is due, then waits [POLL_INTERVAL] or until an `#identity` event, a new account or a sighted club wakes it.
 * Accounts an `#identity` event named, and accounts the indexer has just seen first and clubs just sighted (whose rows are written as
 * `handle.invalid`, due now, with no lookup), go ahead of the rest of what's due, so a changed or new handle shows within a batch however
 * long the backlog is. While [plcPausedUntil] says the directory asked to slow down (a 429), it waits that out before the next check.
 */
class HandleSweep(
    private val db: Database,
    private val indexer: Indexer,
    private val clock: Clock = Clock.System,
    private val pace: Duration = DEFAULT_PACE,
    private val plcPausedUntil: () -> Instant? = { null },
) {
    private val log = LoggerFactory.getLogger(HandleSweep::class.java)
    private val wakeups = Channel<Unit>(Channel.CONFLATED)

    /**
     * DIDs `#identity` events named, and new accounts, since they were last checked, bounded: past [MAX_CHANGED] they wait their turn among
     * the due.
     */
    private val changed = ConcurrentHashMap.newKeySet<String>()

    init {
        indexer.identityChanges.onChange(::checkNext)
        indexer.identityChanges.onHandleDue(::checkNext)
    }

    /** Puts [did] ahead of the rest of what's due (while [changed] has room) and wakes the sweep. */
    private fun checkNext(did: Did) {
        if (changed.size < MAX_CHANGED) changed += did.value
        wakeups.trySend(Unit)
    }

    /** Runs until cancelled, reporting each round to [worker]. */
    suspend fun run(worker: WorkerHandle = WorkerHandle.None): Nothing {
        worker.everyRound(log, "Checking due handles", { withTimeoutOrNull(POLL_INTERVAL) { wakeups.receive() } }) { runDue() }
    }

    /** Checks every actor and club that is due, [BATCH] of each at a time, until none is. Exposed for tests. */
    suspend fun runDue() {
        do {
            val named = takeChanged()
            for (did in named) check(did)
            val due = dueBatch()
            for (did in due) checkAccount(did)
            val dueClubs = dueClubBatch()
            for (did in dueClubs) checkClub(did)
        } while (due.size == BATCH || dueClubs.size == BATCH || named.isNotEmpty())
    }

    /**
     * Checks [did] as an athlete and as a club, as far as the AppView knows it as either. Jetstream sends `#identity` events for every
     * account on the network, so most DIDs [changed] holds have no `actors` or `clubs` row: those are passed over at once, without waiting
     * out a PLC pause or [pace].
     */
    private suspend fun check(did: String) {
        checkAccount(did)
        checkClub(did)
    }

    private suspend fun checkAccount(did: String) {
        if (indexer.knows(Did(did))) paced { indexer.recheckHandle(Did(did)) }
    }

    private suspend fun checkClub(did: String) {
        if (indexer.knowsClub(Did(did))) paced { indexer.recheckClubHandle(Did(did)) }
    }

    /** Runs [lookup] once any PLC pause is over, then waits [pace]. */
    private suspend fun paced(lookup: suspend () -> Unit) {
        plcPausedUntil()?.let { until -> delay(until - clock.now()) }
        lookup()
        delay(pace)
    }

    /** Up to [BATCH] of the DIDs `#identity` events named, taken out of [changed]. */
    private fun takeChanged(): List<String> = buildList {
        val each = changed.iterator()
        while (size < BATCH && each.hasNext()) {
            add(each.next())
            each.remove()
        }
    }

    private suspend fun dueBatch(): List<String> {
        val now = clock.now().toEpochMilliseconds()
        return db.tx {
            Actors.select(Actors.did)
                .where { Actors.handleCheckDueAt.isNull() or (Actors.handleCheckDueAt lessEq now) }
                .orderBy(Actors.handleCheckDueAt to SortOrder.ASC_NULLS_FIRST, Actors.did to SortOrder.ASC)
                .limit(BATCH)
                .map { it[Actors.did] }
        }
    }

    private suspend fun dueClubBatch(): List<String> {
        val now = clock.now().toEpochMilliseconds()
        return db.tx {
            Clubs.select(Clubs.did)
                .where { Clubs.handleCheckDueAt.isNull() or (Clubs.handleCheckDueAt lessEq now) }
                .orderBy(Clubs.handleCheckDueAt to SortOrder.ASC_NULLS_FIRST, Clubs.did to SortOrder.ASC)
                .limit(BATCH)
                .map { it[Clubs.did] }
        }
    }

    companion object {
        /** Between checks: at most about 5 a second, each a DID document fetch and up to three handle lookups. */
        val DEFAULT_PACE = 200.milliseconds
        private val POLL_INTERVAL = 10.minutes
        private const val BATCH = 200
        private const val MAX_CHANGED = 10_000
    }
}
