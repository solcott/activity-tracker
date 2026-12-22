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
        get() = clients.canCreateInRepo(Nsid.BSKY_FEED_POST)

    /** [canPost] now and after the athlete signs in again. */
    val canPostUpdates: Flow<Boolean>
        get() = clients.canCreateInRepoUpdates(Nsid.BSKY_FEED_POST)

    /** The rkeys of activities whose post, or its delete, is still queued. */
    val pending: Flow<Set<String>> = combine(posts.pending, deletes.pending) { queued, deleting -> (queued + deleting).toSet() }

    /** What this session did to posts, by activity rkey: the post it queued, or null once it queued the post's delete. */
    val changes: StateFlow<Map<String, AtUri?>>
        field = MutableStateFlow(emptyMap())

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
