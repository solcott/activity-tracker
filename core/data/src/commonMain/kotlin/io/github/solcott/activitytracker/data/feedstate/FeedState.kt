package io.github.solcott.activitytracker.data.feedstate

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.activity.HeldPhotos
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.ownBlobUrl
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.PostViewerState
import io.github.solcott.activitytracker.lexicon.app.RepostedPostView
import kotlinx.coroutines.flow.StateFlow

/**
 * The session's local changes, laid over every read of the feed until the AppView catches up: what the athlete liked, commented, posted,
 * blocked, rewrote or deleted this session, and the photos this device uploaded. Every domain that changes something the feed shows writes
 * here, so it sits below them all; `FeedRepository` lays it over what it reads.
 */
@SingleIn(SessionScope::class)
@Inject
class FeedState(
    private val db: AppDatabase,
    clients: SessionClients,
    /** The viewer's like toggles this session. */
    val localLikes: LocalLikes,
    /** Posts the athlete shared, changed or took back this session (feed/posts), laid over the timeline and their profile. */
    val localPosts: LocalPosts = LocalPosts(),
) {
    /** Photos this device uploaded this session, shown until the AppView serves them. */
    val heldPhotos = HeldPhotos()

    /** Records the athlete rewrote this session, shown over the AppView's until it catches up: write one with [updateCached] too. */
    val rewrites = LocalRewrites(heldPhotos) { cid -> ownBlobUrl(clients.pdsUrl, clients.did, cid) }

    /** Streams the athlete rebuilt this session, shown over the AppView's until it catches up. */
    val localStreams = LocalStreams()

    /** Activities the athlete deleted and recordings they split off this session, left out until the AppView catches up. */
    val deletes = LocalDeletes()

    /** Comments the viewer sent, deleted, hid or unhid this session, shown so until the AppView catches up. */
    val localComments = LocalComments()

    /** How far the viewer's comment actions have moved each subject's count this session, from any screen. */
    val commentMoves = CommentCountMoves()

    /** Accounts the viewer blocked, muted or let back this session, laid over every read until the AppView catches up. */
    val localBlocks = LocalBlocks()

    /** The viewer's reposts toggled this session (feed/reposts), laid over every read of a post until the AppView catches up. */
    val localReposts = LocalReposts()

    /**
     * The viewer's quotes posted or deleted this session (feed/quote-posts), laid over quoted posts' counts until the AppView catches up.
     */
    val localQuotes = LocalQuotes()

    /** The viewer's like toggles this session ([LocalLikes]), for a screen that lays them over posts it has already loaded. */
    val likeOverrides: StateFlow<Map<String, AtUri?>>
        get() = localLikes.overrides

    /**
     * Optimistically moves every cached copy of [subject]'s like count by [likes] and comment count by [comments], and sets the viewer's
     * [like] when given: an activity's ([updateCached]) or a post's ([updateCachedPost]), by [subject]'s collection. A comment's
     * (feed/comment-likes) is in no cached feed item: its screen lays [likeOverrides] over its comments instead.
     */
    suspend fun updateCachedCounts(subject: AtUri, likes: Long = 0, comments: Long = 0, like: CachedLike = CachedLike.Keep) {
        // A comment's or a club thread's is in no cached feed item: their screens lay the local changes over what they loaded.
        if (subject.collection == Nsid.FEED_COMMENT || subject.collection == Nsid.CLUB_THREAD) return
        if (subject.collection == Nsid.FEED_POST) {
            updateCachedPost(subject) {
                it.copy(
                    likeCount = (it.likeCount + likes).coerceAtLeast(0),
                    commentCount = (it.commentCount + comments).coerceAtLeast(0),
                    viewer = if (like is CachedLike.Set) (it.viewer ?: PostViewerState()).copy(like = like.uri) else it.viewer,
                )
            }
        } else {
            updateCached(subject) {
                it.copy(
                    likeCount = (it.likeCount + likes).coerceAtLeast(0),
                    commentCount = (it.commentCount + comments).coerceAtLeast(0),
                    viewer = if (like is CachedLike.Set) it.viewer?.copy(like = like.uri) else it.viewer,
                )
            }
        }
    }

    /**
     * Optimistically rewrites every cached copy of the post [uri] (feed/posts), in the timeline and wherever else it's cached, whether
     * cached as itself or through a repost (feed/reposts).
     */
    suspend fun updateCachedPost(uri: AtUri, transform: (PostView) -> PostView) {
        val posts =
            db.feed().byUri("$POST_KEY${uri.value}").map { item ->
                val view = transform(AtJson.decodeFromString(PostView.serializer(), item.json))
                item.copy(json = AtJson.encodeToString(PostView.serializer(), view))
            }
        val reposted =
            db.feed().byUri("$REPOST_KEY${uri.value}").map { item ->
                val held = AtJson.decodeFromString(RepostedPostView.serializer(), item.json)
                item.copy(json = AtJson.encodeToString(RepostedPostView.serializer(), held.copy(post = transform(held.post))))
            }
        if (posts.isNotEmpty() || reposted.isNotEmpty()) db.feed().upsert(posts + reposted)
    }

    /** Optimistically rewrites every cached copy of [uri]. */
    suspend fun updateCached(uri: AtUri, transform: (ActivityView) -> ActivityView) {
        val items = db.feed().byUri(uri.value)
        if (items.isEmpty()) return
        db.feed()
            .upsert(
                items.map { item ->
                    val view = transform(AtJson.decodeFromString(ActivityView.serializer(), item.json))
                    item.copy(json = AtJson.encodeToString(ActivityView.serializer(), view))
                },
            )
    }
}

/** Where a cached post is kept in its feed (feed/posts): its URI behind a prefix, so activity updates and deletes never touch it. */
internal const val POST_KEY = "post:"

/**
 * Where a post cached through a repost is kept in its feed (feed/reposts): the post's URI behind a prefix of its own, so a timeline holds
 * it once whichever way it came, and [FeedState.updateCachedPost] finds both.
 */
internal const val REPOST_KEY = "repost:"

/** What [FeedState.updateCachedCounts] does with the viewer's like on a cached copy: keep it, or [Set] it (null removes it). */
sealed interface CachedLike {
    data object Keep : CachedLike

    data class Set(val uri: AtUri?) : CachedLike
}
