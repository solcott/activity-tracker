package io.github.solcott.activitytracker.data.activity

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.deviceLanguage
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update

/**
 * Posting a Public activity to Bluesky and deleting the post (feed/bluesky-cross-post), for the composer and the activity page: whether the
 * session may post, the activity's card, the queued writes, and what the page shows of an activity's post until the AppView catches up.
 */
@SingleIn(SessionScope::class)
@Inject
class BlueskyPosting(
    private val clients: SessionClients,
    private val cards: LinkCards,
    private val posts: BlueskyPostOperation,
    private val deletes: BlueskyPostDelete,
) {
    /**
     * Whether this session's grant lets it write a Bluesky post (design D6). One signed in before the app asked for it signs in again; the
     * composer says so in place of Post.
     */
    val canPost: Boolean
        get() = clients.canWriteToRepo(Nsid.BSKY_FEED_POST, "create")

    /** [canPost] now and after the athlete signs in again. */
    val canPostUpdates: Flow<Boolean>
        get() = clients.canWriteToRepoUpdates(Nsid.BSKY_FEED_POST, "create")

    /** Whether this session's grant lets it delete a Bluesky post; one signed in before the app asked for it signs in again first. */
    val canDelete: Boolean
        get() = clients.canWriteToRepo(Nsid.BSKY_FEED_POST, "delete")

    /** [canDelete] now and after the athlete signs in again. */
    val canDeleteUpdates: Flow<Boolean>
        get() = clients.canWriteToRepoUpdates(Nsid.BSKY_FEED_POST, "delete")

    /** The rkeys of activities whose post, or its delete, is still queued. */
    val pending: Flow<Set<String>> = combine(posts.pending, deletes.pending) { queued, deleting -> (queued + deleting).toSet() }

    /**
     * What this session knows of posts beyond the records it's served, by activity rkey: the post it queued, or null once it queued the
     * post's delete or found the post gone ([checkStillPosted]).
     */
    val changes: StateFlow<Map<String, AtUri?>>
        field = MutableStateFlow(emptyMap())

    /**
     * [changes] for a page to follow, once what an earlier run of the app left queued is in it. Without that an activity whose post still
     * waits looks never posted, and posting it again would write a second post.
     */
    val knownChanges: Flow<Map<String, AtUri?>> = flow {
        recallQueued()
        emitAll(changes)
    }

    /** Puts the queued posts and deletes this session hasn't changed since into [changes], where they stay once they're sent. */
    private suspend fun recallQueued() {
        val posted = posts.queued()
        val deleted = deletes.queued()
        // A delete clears its activity unless a newer post of it is queued.
        val cleared = deleted.filter { (post, rkey) -> posted[rkey].let { it == null || it == post } }.values.associateWith { null }
        if (posted.isNotEmpty() || cleared.isNotEmpty()) changes.update { posted + cleared + it }
    }

    /** The card a post of the activity at [link] shows: its link preview's, or null when the preview can't be read (design D3). */
    suspend fun card(link: String): LinkCard? = cards.read(link)

    /**
     * Queues a post of [text] with [card] for the athlete's own activity [activity] (design D4), and returns the post's URI. The outbox
     * writes it, then names it on the activity.
     */
    suspend fun post(activity: AtUri, text: String, card: LinkCard): AtUri {
        val rkey = requireNotNull(activity.rkey) { "Not an activity: $activity" }
        require(BlueskyPosts.fits(text)) { "Text doesn't fit a post" }
        val uri = posts.queue(rkey, text, card, deviceLanguage())
        changes.update { it + (rkey to uri) }
        return uri
    }

    /**
     * Looks for [view]'s post in the athlete's own repo, and forgets it in [changes] when it isn't there: deleted in Bluesky or another
     * app, so the activity can be posted again. A post still queued isn't there yet and is left alone. Throws when the PDS can't be read,
     * which says nothing about the post.
     */
    suspend fun checkStillPosted(view: ActivityView) {
        val post = postOf(view, changes.value)
        val rkey = view.uri.rkey
        val postKey = post?.rkey
        if (rkey == null || postKey == null || rkey in pending.first()) return
        if (clients.readOwnRepoRecord(Nsid.BSKY_FEED_POST, postKey) == null) {
            changes.update { if (postOf(view, it) == post) it + (rkey to null) else it }
        }
    }

    /** Queues deleting [post], the Bluesky post of the athlete's own activity [activity], and clearing it from the activity (design D7). */
    suspend fun delete(activity: AtUri, post: AtUri) {
        val rkey = requireNotNull(activity.rkey) { "Not an activity: $activity" }
        deletes.queue(rkey, post)
        changes.update { it + (rkey to null) }
    }

    /** [view]'s post as this session last saw it: its own change if it made one, else the post the record names, if it's the author's. */
    fun postOf(view: ActivityView, changes: Map<String, AtUri?>): AtUri? {
        val rkey = view.uri.rkey
        if (rkey != null && rkey in changes) return changes[rkey]
        return view.effectiveRecord().blueskyPost?.uri?.takeIf { it.authority == view.author.did.value }
    }
}
