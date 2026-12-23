package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.BlueskyPosting
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityView

/**
 * The Bluesky post of an activity the athlete owns (feed/bluesky-cross-post): the [post], or null, and whether the session [canDelete] it.
 */
@Immutable
data class OwnBlueskyPost(val post: AtUri?, val canDelete: Boolean) {
    /** The post while the session may delete it, else null: a delete the PDS would refuse is never queued. */
    val deletable: AtUri?
        get() = post.takeIf { canDelete }
}

/**
 * [activity]'s Bluesky post as this session last saw it; null [activity] for one that isn't the athlete's. Each [loadKey] looks once
 * whether the post is still in their repo, so one deleted in Bluesky stops showing. A look that fails (offline) leaves it shown.
 */
@Composable
fun rememberOwnBlueskyPost(activity: ActivityView?, loadKey: Any?, posting: BlueskyPosting): OwnBlueskyPost {
    val changes by posting.knownChanges.collectAsState(posting.changes.value)
    val canDelete by remember(posting) { posting.canDeleteUpdates }.collectAsState(posting.canDelete)
    val post = activity?.let { posting.postOf(it, changes) }
    LaunchedEffect(post, loadKey) { if (activity != null && post != null) runSuspendCatching { posting.checkStillPosted(activity) } }
    return OwnBlueskyPost(post, canDelete)
}
