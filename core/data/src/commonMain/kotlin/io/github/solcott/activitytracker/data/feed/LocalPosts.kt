package io.github.solcott.activitytracker.data.feed

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.PENDING_CID
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.isPendingCid
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.TimelineItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * Posts the athlete shared, changed or took back this session (feed/posts), by post URI: the post as they left it, or null once removed.
 * Laid over the AppView's reads until it catches up, so a refresh can't undo them: a new post shows first on the unfiltered timeline and on
 * their profile until listed, a changed one keeps the AppView's live proposal but the athlete's text and audience, and a removed one is
 * left out.
 */
@SingleIn(SessionScope::class)
@Inject
class LocalPosts {
    val changes: StateFlow<Map<String, PostView?>>
        field = MutableStateFlow(emptyMap())

    fun put(view: PostView) = changes.update { it + (view.uri.value to view) }

    fun remove(uri: String) = changes.update { it + (uri to null) }

    /** Puts the changes back as they were before a write that failed to queue. */
    fun restore(previous: Map<String, PostView?>) {
        changes.value = previous
    }

    /** [posts] (newest first) with [changes] laid over them; with [includeNew], the athlete's unlisted new posts go first. */
    fun applyTo(posts: List<PostView>, includeNew: Boolean = true, at: Map<String, PostView?> = changes.value): List<PostView> {
        val listed = posts.map { it.uri.value }.toSet()
        val shown = posts.mapNotNull { post ->
            if (post.uri.value !in at) return@mapNotNull post
            at[post.uri.value]?.let { local -> post.copy(text = local.text, visibility = local.visibility) }
        }
        val sent =
            if (includeNew) at.values.filterNotNull().filter { it.uri.value !in listed }.sortedByDescending { it.createdAt }
            else emptyList()
        return sent + shown
    }

    /** A timeline's [items] with [changes] laid over its posts, as [applyTo]. */
    fun applyToTimeline(items: List<TimelineItem>, includeNew: Boolean, at: Map<String, PostView?> = changes.value): List<TimelineItem> {
        val listed = items.mapNotNull { it.postOrNull()?.uri?.value }.toSet()
        val shown = items.mapNotNull { item ->
            val post = item.postOrNull()
            if (post == null || post.uri.value !in at) return@mapNotNull item
            at[post.uri.value]?.let { local ->
                val changed = post.copy(text = local.text, visibility = local.visibility)
                if (item is TimelineItem.Repost) TimelineItem.Repost(item.reposted.copy(post = changed)) else TimelineItem.Post(changed)
            }
        }
        if (!includeNew) return shown
        val sent = at.values.filterNotNull().filter { it.uri.value !in listed }.sortedByDescending { it.createdAt }
        return sent.map(TimelineItem::Post) + shown
    }
}

/** The post a timeline item shows, as itself or through a repost (feed/reposts); null for anything else. */
private fun TimelineItem.postOrNull(): PostView? =
    when (this) {
        is TimelineItem.Post -> post
        is TimelineItem.Repost -> reposted.post
        else -> null
    }

/** The CID a post sent this session carries until the AppView lists it with its real one (feed/posts, feed/quote-posts). */
const val PENDING_POST_CID = PENDING_CID

/** Whether this is the athlete's post as sent this session, not yet listed: it has no real CID, so nothing may reference it yet. */
val PostView.isPending: Boolean
    get() = isPendingCid(cid.value)
