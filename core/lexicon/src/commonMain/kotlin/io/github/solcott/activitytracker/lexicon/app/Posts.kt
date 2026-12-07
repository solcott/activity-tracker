package io.github.solcott.activitytracker.lexicon.app

// What the generated `app.activitytracker.feed.defs` post views can't state.

/** [PostView.visibility], or [Visibility.PUBLIC] when absent. */
val PostView.visibilityOrPublic: String
    get() = visibility ?: Visibility.PUBLIC

/** [QuotedPost.Post.visibility], or [Visibility.PUBLIC] when absent. */
val QuotedPost.Post.visibilityOrPublic: String
    get() = visibility ?: Visibility.PUBLIC

/** The post a timeline item shows, as itself or through a repost (feed/reposts); null for anything else. */
fun TimelineItem.postOrNull(): PostView? =
    when (this) {
        is PostView -> this
        is RepostedPostView -> post
        else -> null
    }

/** A timeline item with [transform] applied to the post it shows, as itself or through a repost; anything else as it is. */
inline fun TimelineItem.mapPost(transform: (PostView) -> PostView): TimelineItem =
    when (this) {
        is PostView -> transform(this)
        is RepostedPostView -> copy(post = transform(post))
        else -> this
    }

/** Whether the proposal is still open to votes. */
val PostEmbedView.Proposal.isOpen: Boolean
    get() = status == PostProposalStatus.OPEN
