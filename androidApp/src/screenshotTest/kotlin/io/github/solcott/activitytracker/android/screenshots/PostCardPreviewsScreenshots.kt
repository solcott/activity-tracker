package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.posts.PostCard
import io.github.solcott.activitytracker.app.posts.PostCardSamples

/** The post card's previews (feed/feed-cards): a proposal, a quote and a repost, each on its own so none is cut off. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun PostCardProposal() {
    ComponentPreview { PostCard(PostCardSamples.proposal, PostCardSamples.viewer, canReport = true, onEvent = {}) }
}

@PreviewTest
@PreviewCardVariants
@Composable
private fun PostCardQuote() {
    ComponentPreview { PostCard(PostCardSamples.quote, PostCardSamples.viewer, canReport = true, onEvent = {}) }
}

@PreviewTest
@PreviewCardVariants
@Composable
private fun PostCardRepost() {
    val reposted = PostCardSamples.reposts.getValue("repostedByOne")
    ComponentPreview { PostCard(reposted.post, PostCardSamples.viewer, canReport = true, onEvent = {}, reason = reposted.reason) }
}
