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

/**
 * [activity]'s Bluesky row, only when the athlete [owns] it and it's Public, with what's queued laid over what it names. Posting is offered
 * only once the queue has been read, so an activity whose post still waits is never offered again.
 */
@Composable
internal fun rememberBlueskyShare(activity: ActivityView?, owns: Boolean, posting: BlueskyPosting): BlueskyShare {
    val known by posting.knownChanges.collectAsState(null)
    val pending by posting.pending.collectAsState(emptySet())
    var composer by rememberRetained { mutableStateOf<BlueskyComposeScreen?>(null) }
    val shareable = activity?.takeIf { owns && it.visibilityOrPublic == Visibility.PUBLIC }
    val row = shareable?.let { shown ->
        val post = posting.postOf(shown, known ?: posting.changes.value)
        when {
            post != null && shown.uri.rkey in pending -> BlueskyPostRow.Pending
            post != null -> BlueskyPostRow.Posted(BlueskyPosts.webUrl(post))
            known == null -> null
            else -> BlueskyPostRow.Offer
        }
    }
    return BlueskyShare(row, composer.takeIf { shareable != null }) { event ->
        when (event) {
            ActivityDetailEvent.PostToBluesky ->
                if (shareable != null && row == BlueskyPostRow.Offer) {
                    composer = BlueskyComposeScreen(shareable.uri.value, shareable.record.title.orEmpty())
                }
            is ActivityDetailEvent.Composer -> composer = null
            else -> Unit
        }
    }
}
