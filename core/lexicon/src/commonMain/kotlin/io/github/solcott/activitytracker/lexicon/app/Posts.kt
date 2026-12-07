package io.github.solcott.activitytracker.lexicon.app

// What the generated `app.activitytracker.feed.defs` post views can't state.

/** [PostView.visibility], or [Visibility.PUBLIC] when absent. */
val PostView.visibilityOrPublic: String
    get() = visibility ?: Visibility.PUBLIC

/** [QuotedPost.Post.visibility], or [Visibility.PUBLIC] when absent. */
val QuotedPost.Post.visibilityOrPublic: String
    get() = visibility ?: Visibility.PUBLIC

/** Whether the proposal is still open to votes. */
val PostEmbedView.Proposal.isOpen: Boolean
    get() = status == PostProposalStatus.OPEN
