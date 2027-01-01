package io.github.solcott.activitytracker.data.activity

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.auth.AccountCleanup
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.KeyValueEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feedstate.FeedState
import io.github.solcott.activitytracker.data.feedstate.InteractionSubject
import io.github.solcott.activitytracker.data.feedstate.LocalComments
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable

/**
 * The viewer's deletes of their own comments (feed/comments), each held for [UNDO_WINDOW] so it can be taken back. The comment leaves the
 * list and the count at once ([LocalComments]); nothing is queued until the hold ends, so [undo] leaves the record, its likes and its
 * replies as they were. [run] queues each delete as its hold ends, whatever screen is open, and all of them as the app leaves the
 * foreground, where it may be stopped. A held delete is kept on the device (a `key_value` row each), so one the app was closed on is queued
 * when the session next starts.
 */
@SingleIn(SessionScope::class)
@Inject
@Suppress("LongParameterList") // Where a delete is kept, queued and shown, and the clock its hold runs on.
class CommentDeletes(
    private val db: AppDatabase,
    private val clients: SessionClients,
    private val writer: OutboxWriter,
    private val outbox: OutboxProcessor,
    private val feed: FeedState,
    private val clock: Clock,
    logger: Logger,
) {
    private val log = logger.withTag("CommentDeletes")
    private val prefix = prefixOf(clients.did)

    /** Held while a delete is taken back or queued, so one is never both. */
    private val mutex = Mutex()

    /** The deletes made this session that [undo] can still take back, oldest first. */
    val undoable: StateFlow<List<HeldCommentDelete>>
        field = MutableStateFlow(emptyList())

    /**
     * Deletes the viewer's own comment [uri] on [subject], an activity's, a post's or a club thread's, listed as hidden ([hidden]) or not;
     * someone else's is left alone. It's put back if it can't be held, or if this session may not write to the club's discussions.
     */
    suspend fun delete(subject: InteractionSubject, uri: AtUri, hidden: Boolean = false) {
        if (uri.authority != clients.did.value) return
        requireNotNull(uri.rkey)
        if (subject.club != null) clients.requireClubDiscussionsFor(Nsid.FEED_COMMENT)
        val held = HeldCommentDelete(uri, subject.uri, subject.club, hidden, clock.now().toEpochMilliseconds())
        val previous = feed.localComments.change(subject.uri, uri, LocalComments.Want.Gone, listedHidden = hidden)
        undoingOnFailure({ feed.localComments.restore(uri, previous) }) {
            db.keyValue().put(KeyValueEntity(prefix + uri.value, AtJson.encodeToString(HeldCommentDelete.serializer(), held)))
        }
        undoable.update { it + held }
        // A hidden comment was never counted.
        if (!hidden) feed.updateCachedCounts(subject.uri, comments = -1)
    }

    /** Takes back the delete of [uri], if it's still held: the comment is listed and counted as it was. Returns whether it was. */
    suspend fun undo(uri: AtUri): Boolean {
        val held = mutex.withLock {
            val held = undoable.value.find { it.comment == uri } ?: return false
            db.keyValue().delete(prefix + uri.value)
            undoable.update { it - held }
            held
        }
        // What the AppView last said of it may have changed while it was held, so it's wanted again rather than put back.
        feed.localComments.change(held.subject, uri, LocalComments.Want.Present(held.hidden), listedHidden = held.hidden)
        if (!held.hidden) feed.updateCachedCounts(held.subject, comments = 1)
        return true
    }

    /** Queues each held delete as its hold ends, and all of them while the app isn't in the [foreground]. Runs until cancelled. */
    suspend fun run(foreground: Flow<Boolean>): Nothing {
        val state = combine(db.keyValue().observeAll(prefix), foreground, ::Pair)
        // Left by an earlier session: gone from the list here too until they're queued.
        runSuspendCatching { takeAwayHeldBefore() }.onFailure { log.w(it) { "Couldn't read the held comment deletes" } }
        while (true) {
            val seen = state.first()
            val (rows, shown) = seen
            val ends = rows.minOfOrNull { row -> heldOf(row)?.ends ?: Instant.DISTANT_PAST }
            val wait =
                when {
                    ends == null -> Duration.INFINITE
                    !shown -> Duration.ZERO
                    else -> ends - clock.now()
                }
            if (wait > Duration.ZERO) {
                withTimeoutOrNull(wait) { state.first { it != seen } }
            } else {
                runSuspendCatching { queueHeld(all = !shown) }
                    .onFailure {
                        log.w(it) { "Couldn't queue a comment's delete" }
                        delay(RETRY)
                    }
            }
        }
    }

    /** Queues the held deletes whose hold has ended, or [all] of them, and sends them. */
    suspend fun queueHeld(all: Boolean = false) {
        mutex.withLock {
            val now = clock.now()
            for (row in db.keyValue().observeAll(prefix).first()) {
                val held = heldOf(row)
                if (held != null) {
                    if (!all && held.ends > now) continue
                    undoable.update { deletes -> deletes.filter { it.comment != held.comment } }
                    queue(held)
                }
                db.keyValue().delete(row.key)
            }
        }
        outbox.drain()
    }

    /**
     * Queues [held]'s delete. Its URI is the same wherever it went and the activity may have changed visibility since, so it's deleted from
     * the repo and the interactions space, the space only when the session can write `feed.comment` there; a delete of what isn't there
     * counts as done. A comment on a thread is only ever in the athlete's copy of the club's discussion space.
     */
    private suspend fun queue(held: HeldCommentDelete) {
        val rkey = held.comment.rkey ?: return
        if (held.club != null) {
            writer.delete(Nsid.FEED_COMMENT, rkey, clubDiscussionSpace(held.club))
        } else {
            writer.delete(Nsid.FEED_COMMENT, rkey)
            if (clients.canWriteToSpaces(Nsid.FEED_COMMENT)) {
                writer.delete(Nsid.FEED_COMMENT, rkey, clients.tiers.uri(AthleteSpace.INTERACTIONS))
            }
        }
    }

    private suspend fun takeAwayHeldBefore() {
        val here = undoable.value.map { it.comment }
        db.keyValue()
            .observeAll(prefix)
            .first()
            .mapNotNull(::heldOf)
            .filter { it.comment !in here }
            .forEach { feed.localComments.change(it.subject, it.comment, LocalComments.Want.Gone, listedHidden = it.hidden) }
    }

    private fun heldOf(row: KeyValueEntity): HeldCommentDelete? = runCatching {
        AtJson.decodeFromString(HeldCommentDelete.serializer(), row.value)
    }
        .getOrNull()

    companion object {
        /** How long a delete can be taken back. */
        val UNDO_WINDOW: Duration = 10.seconds

        private val RETRY = 15.seconds

        internal fun prefixOf(did: Did) = "commentDelete.${did.value}."
    }
}

/** A delete of [comment] on [subject] made at [at] (epoch milliseconds), in [club]'s discussions or none, while it can be taken back. */
@Serializable
data class HeldCommentDelete(val comment: AtUri, val subject: AtUri, val club: Did?, val hidden: Boolean, val at: Long) {
    /** When it's queued. */
    val ends: Instant
        get() = Instant.fromEpochMilliseconds(at) + CommentDeletes.UNDO_WINDOW
}

/** The deletes an account still held go as it signs out or leaves, as its queued writes do. */
@ContributesIntoSet(AppScope::class)
@Inject
class CommentDeletesCleanup(private val db: AppDatabase) : AccountCleanup {
    override suspend fun signedOut(did: Did) = db.keyValue().deleteAll(CommentDeletes.prefixOf(did))
}
