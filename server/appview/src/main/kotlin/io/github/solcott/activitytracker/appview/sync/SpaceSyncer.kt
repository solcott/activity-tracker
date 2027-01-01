package io.github.solcott.activitytracker.appview.sync

import io.github.solcott.activitytracker.appview.db.SpaceSync
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.ClubSpaceTypes
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.ops.ErrorSummary
import io.github.solcott.activitytracker.appview.ops.WorkerHandle
import io.github.solcott.activitytracker.appview.ops.doublingPause
import io.github.solcott.activitytracker.appview.ops.everyRound
import io.github.solcott.activitytracker.atproto.space.SpaceMember
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.atproto.Space
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.notInList
import org.jetbrains.exposed.v1.core.plus
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.slf4j.LoggerFactory

/**
 * Keeps the activities in athletes' tier spaces, and the likes in their interactions spaces, indexed, as a member of each space (design
 * decision 4):
 * - an athlete's client announces a space ([announce]); the AppView joins it with its own credential (`authorizeSpaceSync`), whose request
 *   also registers for `notifySpaceUpdate` with the space's token ([SyncRegistrations]), and backfills it;
 * - each notification ([notified]) pulls the space's ops since the last indexed revision, and applies them only once the commit ending the
 *   pull has a verified MAC ([SpaceMember.listRepoOps]) and its `data` matches the stored set hash ([LtHash]) with the ops folded in; a
 *   mismatch, which is how a `clearRecords` shows, backfills the space instead;
 * - every space is also polled, since update notices are best effort: every [reconcileInterval] while it changes, easing to [quietInterval]
 *   as an athlete's space stays quiet ([pollInterval]). A registration lives only as long as its latest credential (10 minutes), so a sync
 *   within [renewalMargin] of its expiry reauthorizes first, which renews it. A quiet space's lapses between polls; its host then sends
 *   `registrationExpired` in place of the next update, which makes it due like any notice;
 * - a poll whose authorization answers the revision the last one did pulls nothing ([unchanged]), at most [pullAtLeast] long;
 * - spaces a notice made due go before those only due a poll, which keep a share of the syncs ([launchDue]);
 * - a space is dropped only when a sync's authorization is answered `SpaceDeleted`: a `spaceDeleted` notice only makes it due. A sync
 *   answered `SpaceNotFound`, which is also how the authority refuses an account, keeps the space and backs off, and drops it only once
 *   every sync for [notFoundGrace] has been answered so. For an athlete's space, `RepoTakendown` and `RepoDeactivated` (a suspended
 *   authority) and `UpstreamFailure` (it couldn't reach the managing app) are ordinary failures: the space is kept, backing off, until it
 *   resumes. A club's space ([ClubSpaceTypes]) is dropped after [notFoundGrace] of any failure, since a club refusing the AppView may
 *   answer otherwise (clubs/club-records).
 *
 * Only the authority writes to an athlete's space, so the authority's repo is the only one synced. Ops go through the [Indexer], which
 * keeps only what [Indexer.spaceCollections] allows for the space's key. A space whose sync fails is retried with backoff; it never holds
 * up other spaces or Jetstream. Syncs of one space never overlap. The PDS may compact the op log, so a space that hasn't synced for
 * [resyncAfter] is backfilled again.
 */
// Collaborators, then tunables with defaults; one space's lifecycle, from announcement to drop.
@Suppress("LongParameterList", "TooManyFunctions")
class SpaceSyncer(
    private val db: Database,
    indexer: Indexer,
    private val member: SpaceMember,
    private val clock: Clock = Clock.System,
    private val reconcileInterval: Duration = 5.minutes,
    private val quietInterval: Duration = 30.minutes,
    private val pullAtLeast: Duration = 1.hours,
    private val renewalMargin: Duration = 6.minutes,
    private val resyncAfter: Duration = 1.hours,
    private val notFoundGrace: Duration = 24.hours,
    parallelism: Int = DEFAULT_PARALLELISM,
    /** Told how each sync ends, for the metrics (dev/worker-telemetry). */
    private val outcomes: SyncOutcomes = SyncOutcomes.None,
    /** Clubs' spaces (clubs/club-records), or null when this AppView syncs none. */
    private val clubs: SpaceIndex? = null,
) {
    private val athletes = AthleteSpaces(indexer)

    /** What [space] is indexed with: a club's space by [clubs], an athlete's by the [Indexer]. */
    private fun indexOf(space: SpaceUri): SpaceIndex =
        if (ClubSpaceTypes.isClubSpace(space)) checkNotNull(clubs) { "Club spaces aren't synced here: $space" } else athletes

    private val log = LoggerFactory.getLogger(SpaceSyncer::class.java)
    private val wakeups = Channel<Unit>(Channel.CONFLATED)
    private val permits = Semaphore(parallelism)

    /** How many due spaces one round reads: a few per permit, so a backlog never loads every due row or launches a sync for each. */
    private val batch = parallelism * BATCH_PER_PERMIT

    /** The most of a [batch] that notices take while polls wait too, so one host's stream of notices never stops the polls. */
    private val urgentShare = batch - parallelism

    /**
     * One lock per space, so syncs and drops of a space never overlap. Never removed: a waiter could still hold an old one when a new one
     * is made, and two syncs of the same space would run at once. A Mutex per space ever synced is small.
     */
    private val locks = ConcurrentHashMap<String, Mutex>()

    /**
     * Spaces with a sync launched by [launchDue] and not yet finished, so a slow one is never launched twice, and whether it was urgent.
     */
    private val running = ConcurrentHashMap<String, Boolean>()

    /**
     * Spaces an operator forced a resync of ([resyncAccount]): their next sync backfills whatever its stored state, even if a sync running
     * when they were forced stores a set hash again.
     */
    private val forced = ConcurrentHashMap.newKeySet<String>()

    /**
     * An athlete says their tier or interactions [space] exists, or a club's space was found. Idempotent; the space is synced soon after.
     */
    suspend fun announce(space: SpaceUri) {
        require(isSyncable(space) || (clubs != null && ClubSpaceTypes.isClubSpace(space))) { "Not a syncable space: $space" }
        val now = clock.now().toEpochMilliseconds()
        db.tx {
            SpaceSync.insertIgnore {
                it[SpaceSync.space] = space.value
                it[authorityDid] = space.authority.value
                it[nextAttemptAt] = now
                it[createdAt] = now
            }
        }
        dueNow(space)
    }

    /**
     * A `notifySpaceUpdate` for [space] whose token checked out: pull it soon. Its next sync reauthorizes when [reauthorize] (a lapsed
     * registration, or a deletion notice, which only an answer of `SpaceDeleted` confirms). Returns false for a space this AppView doesn't
     * sync.
     */
    suspend fun notified(space: SpaceUri, reauthorize: Boolean = false): Boolean {
        val known = isSynced(db, space)
        if (known) {
            if (reauthorize) db.tx { SpaceSync.update({ SpaceSync.space eq space.value }) { it[registeredUntil] = null } }
            dueNow(space)
        }
        return known
    }

    /**
     * An operator's forced resync of [authority]'s spaces (spaces/appview-syncer, admin/repo-reindex): every space synced for it is made
     * due now and backfilled in full (its set hash is cleared, so the next sync lists everything and drops what's gone), and each standard
     * athlete space it has no row for is announced, so its PDS decides whether it exists. Returns how many spaces were queued; their
     * outcomes are their own sync state.
     */
    suspend fun resyncAccount(authority: Did): Int {
        val known = db.tx {
            SpaceSync.update({ SpaceSync.authorityDid eq authority.value }) {
                it[setHash] = null
                it[urgent] = true
                it[nextAttemptAt] = clock.now().toEpochMilliseconds()
            }
            SpaceSync.select(SpaceSync.space).where { SpaceSync.authorityDid eq authority.value }.map { it[SpaceSync.space] }.toSet()
        }
        val standard = (TIERS + AthleteSpace.INTERACTIONS).map { SpaceUri.of(authority, Nsid.SPACE_ATHLETE, it) }
        forced += known
        standard.filter { it.value !in known }.forEach { announce(it) }
        wakeups.trySend(Unit)
        return (known + standard.map { it.value }).size
    }

    /**
     * Runs until cancelled: starts a sync of each due space in [scope], then waits for the next one to come due or a wakeup, without
     * waiting for the syncs it started. A failure to read what's due is logged, reported to [worker] and retried on the next round; a
     * failing space is that space's own (`space_sync`), not the worker's.
     */
    suspend fun run(scope: CoroutineScope, worker: WorkerHandle = WorkerHandle.None): Nothing {
        worker.everyRound(log, "Reading the spaces due to sync", { withTimeoutOrNull(POLL_INTERVAL) { wakeups.receive() } }) {
            launchDue(scope)
        }
    }

    /**
     * Syncs every space that is due, a few at a time, and returns when they're done: batch after batch until none is left, each space at
     * most once per call, so a space due again at once (notified mid-sync, or a failure the next round retries) doesn't keep it going.
     * Exposed for tests.
     */
    suspend fun runDue(scope: CoroutineScope) {
        val seen = mutableSetOf<String>()
        while (true) {
            val launched = launchDue(scope, skip = seen)
            if (launched.isEmpty()) return
            seen += launched.keys
            launched.values.joinAll()
        }
    }

    /**
     * Starts syncs of due spaces that aren't syncing already (and aren't in [skip]), a few at a time, up to [batch] launched and unfinished
     * in all: those a notice made due first, then those due a poll, each longest due first. Notices take at most [urgentShare] while polls
     * wait, and either takes what the other leaves. Each sync wakes the loop when it ends, so a backlog drains without waiting for
     * [POLL_INTERVAL]. Internal for tests, which drive one round.
     */
    internal suspend fun launchDue(scope: CoroutineScope, skip: Set<String> = emptySet()): Map<String, Job> {
        val now = clock.now().toEpochMilliseconds()
        val busy = running.toMap()
        val free = batch - busy.size
        if (free <= 0) return emptyMap()
        val leaveOut = skip + busy.keys
        val (noticed, polls) = db.tx { dueSpaces(urgent = true, now, free, leaveOut) to dueSpaces(urgent = false, now, free, leaveOut) }
        val forNotices = if (polls.isEmpty()) free else (urgentShare - busy.count { it.value }).coerceIn(0, free)
        val first = noticed.take(forNotices)
        // Polls too few to fill what they were left give it back to the notices.
        val second = polls.take(free - first.size)
        val rest = noticed.drop(first.size).take(free - first.size - second.size)
        return ((first + rest).map { it to true } + second.map { it to false })
            .filter { (space, urgent) -> running.putIfAbsent(space.value, urgent) == null }
            .associate { (space, _) ->
                space.value to
                    scope.launch {
                        try {
                            permits.withPermit { sync(space) }
                        } finally {
                            running.remove(space.value)
                            wakeups.trySend(Unit)
                        }
                    }
            }
    }

    /** At most [limit] due spaces not in [leaveOut], longest due first: those a notice made due, or those due a poll or a retry. */
    private fun dueSpaces(urgent: Boolean, now: Long, limit: Int, leaveOut: Set<String>): List<SpaceUri> =
        SpaceSync.select(SpaceSync.space)
            .where {
                val due = (SpaceSync.urgent eq urgent) and (SpaceSync.nextAttemptAt lessEq now)
                if (leaveOut.isEmpty()) due else due and (SpaceSync.space notInList leaveOut)
            }
            .orderBy(SpaceSync.nextAttemptAt to SortOrder.ASC, SpaceSync.space to SortOrder.ASC)
            .limit(limit)
            .map { SpaceUri(it[SpaceSync.space]) }

    /** One sync of [space], isolated: a failure is logged and backed off, never thrown. */
    suspend fun sync(space: SpaceUri) {
        runSuspendCatching {
            locks
                .computeIfAbsent(space.value) { Mutex() }
                .withLock {
                    val state = db.tx { SpaceSync.selectAll().where { SpaceSync.space eq space.value }.singleOrNull() } ?: return
                    runSuspendCatching {
                        val now = clock.now()
                        val read = read(space, state, now)
                        val synced = read.synced
                        indexOf(space).synced(space)
                        db.tx {
                            // Read under the row's lock, so no notice commits between it and the update.
                            val noticed = noticesOf(space) != state[SpaceSync.notices]
                            SpaceSync.update({ SpaceSync.space eq space.value }) {
                                it[repoRev] = synced.rev
                                it[setHash] = synced.state
                                it[notFoundSince] = null
                                it[SpaceSync.registeredUntil] = read.registeredUntil.toEpochMilliseconds()
                                // As of the authorization, before the pull: a write since then reads as a change at the next poll.
                                it[SpaceSync.spaceRev] = read.spaceRev
                                if (read.pulled) it[pulledAt] = now.toEpochMilliseconds()
                                it[SpaceSync.changedAt] = read.changedAt ?: now.toEpochMilliseconds()
                                it[failures] = 0
                                it[SpaceSync.lastError] = null
                                it[SpaceSync.lastErrorAt] = null
                                it[SpaceSync.syncedAt] = clock.now().toEpochMilliseconds()
                                // A notice while this ran may have come after the log was read: pull again at once.
                                it[urgent] = noticed
                                val next = if (noticed) clock.now() else clock.now() + pollInterval(space, read.changedAt, now)
                                it[nextAttemptAt] = next.toEpochMilliseconds()
                            }
                        }
                        outcomes.outcome(SyncOutcome.OK)
                    }
                        .onFailure { e ->
                            when {
                                e is XrpcException && e.error == SpaceErrors.SPACE_DELETED -> dropped(space, "was deleted")
                                e is XrpcException && e.error == SpaceErrors.SPACE_NOT_FOUND -> unreadable(space, state, e)
                                // Network, identity resolution, a malformed response, or another XRPC error: this space's problem only.
                                ClubSpaceTypes.isClubSpace(space) -> unreadable(space, state, e)
                                else -> failed(space, state, e)
                            }
                        }
                }
        }
            .onFailure { e ->
                // The database, reading the state or recording a failure: the space stays due and the next round retries it.
                log.warn("Syncing {} failed: {}", space, e.message)
            }
    }

    /** Authorizes [space], again when its registration is near its end, and pulls or backfills it unless that shows nothing changed. */
    private suspend fun read(space: SpaceUri, state: ResultRow, now: Instant): Read {
        val renewFrom = state[SpaceSync.registeredUntil]?.minus(renewalMargin.inWholeMilliseconds)
        val renew = renewFrom == null || renewFrom <= now.toEpochMilliseconds()
        val credential = member.authorize(space, renew)
        // Only an authorization made by this sync says where the space is now; a cached one's revision is as old as it is.
        val spaceRev = if (renew) credential.spaceRev else state[SpaceSync.spaceRev]
        val same = renew && unchanged(space, state, spaceRev)
        val skipped = if (same && state.within(SpaceSync.pulledAt, pullAtLeast, now)) state.synced() else null
        val synced = skipped ?: pullOrBackfill(space, state, now, same)
        val changedAt = if (synced.rev == state[SpaceSync.repoRev]) state[SpaceSync.changedAt] else null
        return Read(synced, credential.expiresAt, spaceRev, pulled = skipped == null, changedAt)
    }

    /**
     * Whether [space], just authorized at [spaceRev], is where its last sync left it, so there is nothing to pull. Never for one a notice
     * made due or an operator forced, one without a set hash, or a club's, whose other writers [SpaceIndex.synced] reads. A host names no
     * revision before the space's first update, which counts only while nothing was ever read from it.
     */
    private fun unchanged(space: SpaceUri, state: ResultRow, spaceRev: String?): Boolean {
        val mustPull = state[SpaceSync.urgent] || space.value in forced || state[SpaceSync.setHash] == null
        val sameRev = spaceRev == state[SpaceSync.spaceRev] && (spaceRev != null || state[SpaceSync.repoRev] == null)
        return sameRev && !mustPull && !ClubSpaceTypes.isClubSpace(space)
    }

    /**
     * How long until [space] is polled again: a twelfth of how long it has been quiet ([changedAt], null for a change just read), within
     * [reconcileInterval] and [quietInterval]. Always [reconcileInterval] for a club's, whose registration must not lapse: several people
     * write there.
     */
    private fun pollInterval(space: SpaceUri, changedAt: Long?, now: Instant): Duration =
        if (changedAt == null || ClubSpaceTypes.isClubSpace(space)) reconcileInterval
        else ((now - Instant.fromEpochMilliseconds(changedAt)) / QUIET_SHARE).coerceIn(reconcileInterval, quietInterval)

    /**
     * A pull after the last indexed revision, or a backfill: ops after it may have been compacted away if the space hasn't synced for a
     * while (unless it is the [same] as then), a row with no set hash was synced before they were kept, and a pull that doesn't match its
     * commit falls back to one.
     */
    private suspend fun pullOrBackfill(space: SpaceUri, state: ResultRow, now: Instant, same: Boolean): Synced {
        val rev = state[SpaceSync.repoRev]
        // A forced space stays forced until a backfill of it succeeds, so a failed one is backfilled again rather than pulled.
        val force = space.value in forced
        val stored = state[SpaceSync.setHash].takeUnless { force }
        val logged = same || state.within(SpaceSync.syncedAt, resyncAfter, now)
        val pulled = if (rev != null && stored != null && logged) pull(space, rev, stored) else null
        return pulled ?: backfill(space).also { if (force) forced.remove(space.value) }
    }

    /**
     * First sync, one after a gap, or one after a set-hash mismatch: the verified head commit, then every record the authority's repo holds
     * as it stands, indexing those the space's key allows, folded into a fresh set hash. Only if that matches the head's `data` are indexed
     * records the listing lacks dropped and the head recorded. A write landing mid-listing moves the head, and the backfill starts over, up
     * to [BACKFILL_ATTEMPTS] times; a mismatch at an unmoved head throws, keeping everything indexed. The PDS may have compacted the op
     * log, so it can't stand in for the records.
     */
    private suspend fun backfill(space: SpaceUri): Synced {
        val index = indexOf(space)
        val indexed = index.collections(space)
        val listing =
            member.listVerified(space, space.authority, BACKFILL_ATTEMPTS, gather = { mutableMapOf<String, MutableSet<String>>() }) { record
                ->
                if (record.collection !in indexed) return@listVerified
                getOrPut(record.collection) { mutableSetOf() } += record.rkey
                record.value?.let { index.write(space, record.collection, record.rkey, record.cid.value, it) }
            }
        for (collection in indexed) {
            val kept = listing.gathered[collection].orEmpty()
            (db.tx { index.rkeys(this, space, collection) } - kept).forEach { index.delete(space, collection, it) }
        }
        log.info("Backfilled {} at rev {}", space, listing.head?.rev)
        return Synced(listing.head?.rev, listing.hash.state())
    }

    /**
     * Reads every page of ops after [since], folding each into the set hash [stored] (as of [since]), then, once the commit on the last
     * page (the first with no cursor) has a verified MAC and its `data` matches the folded hash, applies them in order and returns the
     * commit's revision and hash. A failed MAC throws before anything is applied. A `data` mismatch (a cleared repo, or anything else that
     * left the hash behind) applies nothing and returns null, so the caller backfills.
     */
    private suspend fun pull(space: SpaceUri, since: String, stored: ByteArray): Synced? {
        val ops = mutableListOf<Space.ListRepoOps.Op>()
        val hash = LtHash(stored)
        var cursor: String? = null
        var commit: Space.ListRepoOps.Commit
        do {
            val page = member.listRepoOps(space, space.authority, Space.ListRepoOps.Params(space, space.authority, since, PAGE, cursor))
            for (op in page.ops) {
                op.prev?.let { hash.remove(LtHash.element(op.collection, op.rkey, it.value)) }
                op.cid?.let { hash.add(LtHash.element(op.collection, op.rkey, it.value)) }
            }
            ops += page.ops
            commit = page.commit
            cursor = page.cursor
        } while (cursor != null)
        return when {
            !hash.digest().contentEquals(commit.data.decode()) -> {
                log.info("{} at {} doesn't match its set hash after {} ops since {}; backfilling", space, commit.rev, ops.size, since)
                null
            }
            else -> {
                apply(space, ops)
                Synced(commit.rev, hash.state())
            }
        }
    }

    /** Indexes pulled [ops] in order. */
    private suspend fun apply(space: SpaceUri, ops: List<Space.ListRepoOps.Op>) {
        for (op in ops) {
            val value = op.value
            val cid = op.cid
            when {
                cid == null -> indexOf(space).delete(space, op.collection, op.rkey)
                value != null -> indexOf(space).write(space, op.collection, op.rkey, cid.value, value)
                else -> log.warn("{} op {}/{} at {} has no value; skipped", space, op.collection, op.rkey, op.rev)
            }
        }
    }

    /**
     * A sync that couldn't read [space]: an athlete's answered `SpaceNotFound` (no such space, or the authority refusing the AppView, which
     * looks the same), or a club's failed in any way, since a club refusing the AppView answers with whatever its host chooses
     * (clubs/club-records). Keeps what was indexed and backs off, unless every sync since [notFoundGrace] ago failed so, which drops it.
     */
    private suspend fun unreadable(space: SpaceUri, state: ResultRow, e: Throwable) {
        val now = clock.now().toEpochMilliseconds()
        val since = state[SpaceSync.notFoundSince]
        if (since != null && now - since >= notFoundGrace.inWholeMilliseconds) {
            dropped(space, "has been unreadable since ${Instant.fromEpochMilliseconds(since)}")
        } else {
            failed(space, state, e, notFoundSince = since ?: now)
        }
    }

    /** The space is gone, as [reason] says: stop syncing it and drop what was indexed from it. */
    private suspend fun dropped(space: SpaceUri, reason: String) {
        log.info("{} {}; dropping it", space, reason)
        indexOf(space).drop(space)
        db.tx { SpaceSync.deleteWhere { SpaceSync.space eq space.value } }
        outcomes.outcome(SyncOutcome.DROPPED)
    }

    /**
     * A failed sync: back off. [notFoundSince] is the unreadable run this failure continues, or null for any other failure; a run's next
     * try is never later than when it would drop, so a drop lands at [notFoundGrace], not a backoff past it.
     */
    private suspend fun failed(space: SpaceUri, state: ResultRow, e: Throwable, notFoundSince: Long? = null) {
        val failures = state[SpaceSync.failures] + 1
        val delay = doublingPause(BACKOFF_BASE, failures - 1, BACKOFF_DOUBLINGS, BACKOFF_MAX)
        log.warn("Syncing {} failed ({} in a row), retrying in {}: {}", space, failures, delay, e.message)
        val now = clock.now()
        db.tx {
            SpaceSync.update({ SpaceSync.space eq space.value }) {
                it[SpaceSync.failures] = failures
                // Its retries wait with the polls, so a host that's down doesn't hold up others' notices, but the next one that works
                // pulls.
                it[urgent] = false
                it[pulledAt] = null
                it[SpaceSync.lastError] = ErrorSummary.of(e)
                it[SpaceSync.lastErrorAt] = now.toEpochMilliseconds()
                it[SpaceSync.notFoundSince] = notFoundSince
                val next = (now + delay).toEpochMilliseconds()
                val dropAt = notFoundSince?.plus(notFoundGrace.inWholeMilliseconds)
                it[nextAttemptAt] = if (dropAt != null && dropAt > now.toEpochMilliseconds()) minOf(next, dropAt) else next
            }
        }
        outcomes.outcome(SyncOutcome.FAILED)
    }

    /**
     * Makes [space] due now and counts the notice, so a sync running meanwhile, in this process or the worker's (dev/appview-roles), pulls
     * again when it ends. Only this process's loop is woken; the worker's finds it on its next poll.
     */
    private suspend fun dueNow(space: SpaceUri) {
        val now = clock.now().toEpochMilliseconds()
        db.tx {
            SpaceSync.update({ SpaceSync.space eq space.value }) {
                it[nextAttemptAt] = now
                it[urgent] = true
                it[notices] = notices + 1
            }
        }
        wakeups.trySend(Unit)
    }

    /** [space]'s notice count, holding its row until the transaction ends. */
    private fun noticesOf(space: SpaceUri): Int? =
        SpaceSync.select(SpaceSync.notices).where { SpaceSync.space eq space.value }.forUpdate().singleOrNull()?.get(SpaceSync.notices)

    companion object {
        /** The tiers that hold non-public activities. The public tier never does. */
        val TIERS = setOf(AthleteSpace.FOLLOWERS, AthleteSpace.MUTUALS, AthleteSpace.SELF)

        /** A tier holding non-public activities, or the interactions space holding likes on them. */
        fun isSyncable(space: SpaceUri): Boolean =
            space.type == Nsid.SPACE_ATHLETE && (space.skey in TIERS || space.skey == AthleteSpace.INTERACTIONS)

        /** Syncs at once: nearly all of one is waiting for the athlete's PDS. */
        const val DEFAULT_PARALLELISM = 16

        private const val PAGE = 100
        internal const val REPO_NOT_FOUND = "RepoNotFound"
        private val POLL_INTERVAL = 30.seconds
        private val BACKOFF_BASE = 1.minutes
        private val BACKOFF_MAX = 1.hours
        private const val BACKOFF_DOUBLINGS = 6
        private const val BACKFILL_ATTEMPTS = 3
        private const val BATCH_PER_PERMIT = 4
        private const val QUIET_SHARE = 12
    }
}

/** What a sync recorded: the authority repo's revision (null before its first write) and its LtHash state there. */
private class Synced(val rev: String?, val state: ByteArray)

/**
 * One read of a space: what it [synced], until when its registration lasts, the space's revision as of its latest authorization, whether
 * its ops were [pulled] rather than skipped, and when it last changed (null for now).
 */
private class Read(val synced: Synced, val registeredUntil: Instant, val spaceRev: String?, val pulled: Boolean, val changedAt: Long?)

/** A backfill's records never folded to its head commit's `data`. */
class SetHashMismatchException(message: String) : Exception(message)

/** Whether this AppView syncs [space]. */
private suspend fun isSynced(db: Database, space: SpaceUri): Boolean = db.tx {
    SpaceSync.select(SpaceSync.space).where { SpaceSync.space eq space.value }.any()
}

/** Whether this `space_sync` row's time [at] is within [window] of [now]. */
private fun ResultRow.within(at: Column<Long?>, window: Duration, now: Instant): Boolean =
    this[at]?.let { now.toEpochMilliseconds() - it <= window.inWholeMilliseconds } ?: false

/** What this `space_sync` row's last sync recorded; null without a set hash. */
private fun ResultRow.synced(): Synced? = this[SpaceSync.setHash]?.let { Synced(this[SpaceSync.repoRev], it) }

/** How a space sync ended: synced, failed and backing off, or the space dropped. */
enum class SyncOutcome(val tag: String) {
    OK("ok"),
    FAILED("failed"),
    DROPPED("dropped"),
}

/** Told how each space sync ends; the metrics count them (dev/worker-telemetry). */
fun interface SyncOutcomes {
    fun outcome(outcome: SyncOutcome)

    companion object {
        /** Counts nothing. */
        val None = SyncOutcomes {}
    }
}
