package io.github.solcott.activitytracker.data.activity

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.db.OutboxHold
import io.github.solcott.activitytracker.data.db.RejectedOutboxWrite
import io.github.solcott.activitytracker.data.db.UploadItemEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feed.LocalLikes
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.CommentRecord
import io.github.solcott.activitytracker.lexicon.app.LikeRecord
import io.github.solcott.activitytracker.lexicon.app.RepostRecord
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.withLock

/**
 * The athlete's changes their PDS refused, one per rejected write ([OutboxProcessor] keeps them), and the two ways out: [retry] sends them
 * again, [discard] drops them and shows what the PDS holds instead. The upload queue lists them ([UploadQueue]) and cancels through
 * [discard].
 */
@SingleIn(SessionScope::class)
@Inject
class RejectedChanges(
    private val db: AppDatabase,
    private val clients: SessionClients,
    private val outbox: OutboxProcessor,
    private val feed: FeedRepository,
    private val localLikes: LocalLikes,
    private val operations: OutboxOperations = OutboxOperations.None,
) {
    private val did: String
        get() = clients.did.value

    val changes: Flow<List<RejectedChange>> =
        db.outbox().rejected(did, Nsid.FEED_ACTIVITY).map { rows -> rows.distinctBy { it.holdKey }.map { it.toChange() } }

    /**
     * Sends [change]'s writes again, in their place in the outbox, and returns how many writes are left unsent. A write the PDS refuses
     * again is rejected again.
     */
    suspend fun retry(change: RejectedChange): Int = retry(change.holdKey)

    /**
     * [retry] for the change held by [holdKey] (an activity's rkey). A queued operation is applied again from what the PDS holds now
     * ([OutboxOperation]), so it finishes what's left.
     */
    suspend fun retry(holdKey: String): Int {
        db.outbox().clearRejected(did, holdKey)
        return outbox.drain()
    }

    /** Drops [change]'s writes from the device, and the athlete's own changes laid over what the AppView serves for its record. */
    suspend fun discard(change: RejectedChange) {
        discard(change.holdKey)
    }

    /**
     * Drops the writes held by [holdKey] (an activity's rkey) and its live upload item from the device (data/upload-queue), and the
     * athlete's own changes laid over what the AppView serves for its record, unless one of its writes is being sent or [refuse] says no:
     * both are asked under the claim ([AccountPacing.claim]), so no write of it can start meanwhile. A new activity leaves the athlete's
     * lists, since none of it is published; an edit shows what the PDS holds again. A partly applied operation leaves what it wrote: a
     * visibility change writes a narrower copy before anything leaves a wider place, so what's left is never wider than before. Returns
     * whether it dropped them.
     */
    internal suspend fun discard(holdKey: String, refuse: suspend () -> Boolean = { false }): Boolean {
        val pacing = clients.pacing
        val (rows, item) =
            pacing.claim.withLock {
                if (pacing.sending.value == holdKey || refuse()) return false
                val rows = db.outbox().pendingHeld(did, holdKey)
                val item = db.uploads().live(did, holdKey)
                db.uploads().cancel(did, holdKey)
                rows to item
            }
        val changed = rows.flatMap { forget(it) }.distinct()
        if (item?.kind == UploadItemEntity.KIND_NEW) {
            val uri = AtUri.of(clients.did, Nsid.FEED_ACTIVITY, holdKey)
            feed.deletes.delete(uri)
            db.feed().deleteByUri(uri.value)
        }
        changed.forEach { feed.reloadCached(it) }
        return true
    }

    /** Forgets what [row] laid over the AppView's reads, and returns the activities whose cached views it changed. */
    private suspend fun forget(row: OutboxEntity): List<AtUri> {
        operations.of(row.operation)?.let {
            return it.discarded(row)
        }
        val uri = AtUri.of(clients.did, row.collection, row.rkey)
        return when (row.collection) {
            Nsid.FEED_ACTIVITY -> {
                feed.rewrites.forget(uri)
                feed.deletes.forget(uri)
                listOf(uri)
            }
            Nsid.FEED_LIKE -> {
                localLikes.forget(uri)
                listOfNotNull(row.recordJson?.let { AtJson.decodeOrNull(LikeRecord.serializer(), it) }?.subject?.uri)
            }
            Nsid.FEED_REPOST -> {
                feed.localReposts.forget(uri)
                listOfNotNull(row.recordJson?.let { AtJson.decodeOrNull(RepostRecord.serializer(), it) }?.subject?.uri)
            }
            Nsid.FEED_COMMENT -> {
                feed.localComments.restore(uri, null)
                listOfNotNull(row.recordJson?.let { AtJson.decodeOrNull(CommentRecord.serializer(), it) }?.subject?.uri)
            }
            else -> emptyList()
        }
    }

    private fun RejectedOutboxWrite.toChange(): RejectedChange {
        val activity = activityJson?.let { AtJson.decodeOrNull(ActivityRecord.serializer(), it) }
        return RejectedChange(
            rkey = rkey,
            holdKey = holdKey,
            label = label,
            kind = operations.of(operation)?.changeKind ?: kindOf(collection),
            rejectedAt = Instant.fromEpochMilliseconds(rejectedAt),
            title = activity?.title,
            sport = activity?.sport,
            startedAt = activity?.startedAt,
        )
    }

    private companion object {
        fun kindOf(collection: String): RejectedChange.Kind =
            when (collection) {
                in OutboxHold.ACTIVITY_RECORDS -> RejectedChange.Kind.Activity
                Nsid.FEED_LIKE -> RejectedChange.Kind.Like
                Nsid.FEED_REPOST -> RejectedChange.Kind.Repost
                Nsid.FEED_COMMENT -> RejectedChange.Kind.Comment
                Nsid.FEED_COMMENT_HIDE -> RejectedChange.Kind.CommentHide
                Nsid.GRAPH_BLOCK -> RejectedChange.Kind.Block
                Nsid.GRAPH_MUTE -> RejectedChange.Kind.Mute
                Nsid.FEED_SEGMENT,
                Nsid.FEED_SEGMENT_NAME_PROPOSAL,
                Nsid.FEED_SEGMENT_NAME_VOTE,
                Nsid.FEED_TRAIL_DETAIL_SUGGESTION,
                Nsid.FEED_TRAIL_DETAIL_VOTE -> RejectedChange.Kind.Segment
                Nsid.FEED_SEGMENT_STAR -> RejectedChange.Kind.SegmentStar
                Nsid.GRAPH_FOLLOW -> RejectedChange.Kind.Follow
                Nsid.GRAPH_FOLLOW_APPROVAL,
                Nsid.GRAPH_FOLLOW_DECLINE -> RejectedChange.Kind.FollowRequest
                Nsid.GEAR_ITEM,
                Nsid.GEAR_COLLECTION,
                Nsid.GEAR_AUTO_ASSIGN -> RejectedChange.Kind.Gear
                Nsid.FEED_ACTIVITY_INVITE,
                Nsid.FEED_ACTIVITY_INVITE_DECLINE -> RejectedChange.Kind.Invite
                Nsid.ACTOR_PROFILE,
                Nsid.ACTOR_PRIVATE_DETAILS -> RejectedChange.Kind.Profile
                else -> RejectedChange.Kind.Other
            }
    }
}
