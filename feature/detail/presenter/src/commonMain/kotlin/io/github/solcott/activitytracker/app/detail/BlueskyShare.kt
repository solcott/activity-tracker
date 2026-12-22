package io.github.solcott.activitytracker.app.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.data.activity.BlueskyPosting
import io.github.solcott.activitytracker.data.activity.BlueskyPosts
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.visibilityOrPublic

/**
 * The activity page's Bluesky row and composer (feed/bluesky-cross-post): [row] for the owner of a Public activity, and [composer] while
 * it's open over the page.
 */
@Stable internal class BlueskyShare(val row: BlueskyPostRow?, val composer: BlueskyComposeScreen?, val on: (ActivityDetailEvent) -> Unit)

/** [activity]'s Bluesky row, offered only when [owns] it and it's Public, with what this session queued laid over what it names. */
@Composable
internal fun rememberBlueskyShare(activity: ActivityView?, owns: Boolean, posting: BlueskyPosting): BlueskyShare {
    val changes by posting.changes.collectAsState()
    val pending by posting.pending.collectAsState(emptySet())
    var composer by rememberRetained { mutableStateOf<BlueskyComposeScreen?>(null) }
    val row =
        activity
            ?.takeIf { owns && it.visibilityOrPublic == Visibility.PUBLIC }
            ?.let { shown ->
                val post = posting.postOf(shown, changes)
                when {
                    post == null -> BlueskyPostRow.Offer
                    shown.uri.rkey in pending -> BlueskyPostRow.Pending
                    else -> BlueskyPostRow.Posted(BlueskyPosts.webUrl(post))
                }
            }
    return BlueskyShare(row, composer.takeIf { row != null }) { event ->
        when (event) {
            ActivityDetailEvent.PostToBluesky ->
                if (row == BlueskyPostRow.Offer) {
                    composer = BlueskyComposeScreen(activity.uri.value, activity.record.title.orEmpty())
                }
            is ActivityDetailEvent.Composer -> composer = null
            else -> Unit
        }
    }
}
