package io.github.solcott.activitytracker.app.posts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.withLikeOverrides
import io.github.solcott.activitytracker.data.feedstate.withQuoteOverrides
import io.github.solcott.activitytracker.data.feedstate.withRepostOverrides
import io.github.solcott.activitytracker.data.segments.SegmentNames
import io.github.solcott.activitytracker.lexicon.app.PostView

/**
 * A loaded post as this session's changes leave it: its place names, likes, reposts and quotes, so a toggle shows at once on pages already
 * loaded (feed/posts, feed/reposts, feed/quote-posts). A new function after each change, so it keys a `remember` of what it makes.
 */
@Composable
fun rememberPostOverlay(feed: FeedRepository, names: SegmentNames): (PostView) -> PostView {
    val nameChanges by names.changes.collectAsState()
    val likeOverrides by feed.likeOverrides.collectAsState()
    val repostOverrides by feed.localReposts.overrides.collectAsState()
    val quoteOverrides by feed.localQuotes.overrides.collectAsState()
    return remember(nameChanges, likeOverrides, repostOverrides, quoteOverrides) {
        { post ->
            names.applyTo(post).withLikeOverrides(likeOverrides).withRepostOverrides(repostOverrides).withQuoteOverrides(quoteOverrides)
        }
    }
}
