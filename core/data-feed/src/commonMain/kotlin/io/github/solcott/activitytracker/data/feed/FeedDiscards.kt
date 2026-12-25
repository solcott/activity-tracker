package io.github.solcott.activitytracker.data.feed

import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.activity.OutboxDiscards
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.CommentRecord
import io.github.solcott.activitytracker.lexicon.app.LikeRecord
import io.github.solcott.activitytracker.lexicon.app.PostEmbedView
import io.github.solcott.activitytracker.lexicon.app.RepostRecord
import io.github.solcott.activitytracker.lexicon.app.uriOrNull
import io.github.solcott.activitytracker.lexicon.decodeOrNull

/**
 * What the feed forgets when a refused write is discarded: the activity rewrites and deletes, likes, reposts, posts and comments it laid
 * over the AppView's reads ([FeedRepository]), so the screens show what the PDS holds again.
 */
@SingleIn(SessionScope::class)
@ContributesIntoSet(SessionScope::class)
@Inject
class FeedDiscards(private val feed: FeedRepository, private val localLikes: LocalLikes, private val db: AppDatabase) : OutboxDiscards {
    override suspend fun forget(row: OutboxEntity, uri: AtUri): List<AtUri> =
        when (row.collection) {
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
            Nsid.FEED_POST -> {
                // A quote still shown as sent was counted on the post it quotes; one deleted since was taken off again.
                (feed.localPosts.changes.value[uri.value]?.embed as? PostEmbedView.Quote)?.quoted?.uriOrNull()?.let {
                    feed.localQuotes.deleted(it.value)
                }
                feed.localPosts.forget(uri.value)
                emptyList()
            }
            else -> emptyList()
        }

    override suspend fun droppedNew(uri: AtUri) {
        feed.deletes.delete(uri)
        db.feed().deleteByUri(uri.value)
    }

    override suspend fun reload(activities: List<AtUri>) {
        activities.forEach { feed.reloadCached(it) }
    }
}
