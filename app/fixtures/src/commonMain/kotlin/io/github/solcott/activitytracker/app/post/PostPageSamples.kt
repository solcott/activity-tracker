package io.github.solcott.activitytracker.app.post

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.contentSamples
import io.github.solcott.activitytracker.app.fixtures.fakeComment
import io.github.solcott.activitytracker.app.fixtures.fakePost
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.fixtures.fakeQuote
import io.github.solcott.activitytracker.app.fixtures.fakeRepostedPost
import io.github.solcott.activitytracker.app.interactions.CommentThread
import io.github.solcott.activitytracker.app.interactions.CommentsPreview
import io.github.solcott.activitytracker.app.interactions.LikesList
import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.app.posts.QuoteFields
import io.github.solcott.activitytracker.app.posts.QuoteSheetSamples
import io.github.solcott.activitytracker.app.report.Reporting
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.PostViewerState
import kotlinx.collections.immutable.persistentListOf

/** The post page (feed/post-page): Bob's Followers post as Alice sees it, liked by her, with Carol's comment and Bob's reply. */
object PostPageSamples {
    val post: PostView = fakePost().copy(likeCount = 3, commentCount = 2, repostCount = 1, quoteCount = 2, viewer = PostViewerState())

    /** The page with Carol's comment, which Bob answered. */
    val page: PostPage
        get() {
            val carols = fakeComment("3kc1", fakeProfileBasic(Fixed.CAROL), "The locals have called it that for years.")
            val bobs = fakeComment("3kc2", fakeProfileBasic(Fixed.BOB), "Exactly why I proposed it.")
            return PostPage(
                post = post,
                shareLink = Fixed.shareLink(post.uri.value),
                comments =
                    CommentsPreview.of(
                        post.commentCount,
                        listOf(CommentThread(carols.uri, carols, persistentListOf(bobs))),
                        sent = emptyList(),
                        viewer = Fixed.ALICE,
                    ),
                viewerDid = Fixed.ALICE,
            )
        }

    val all: Map<String, PostPageState>
        get() =
            contentSamples<PostPage?, PostPageState>(null, page) { PostPageState(it, eventSink = {}) } +
                ("notFound" to notFound) +
                ("reposters" to reposters) +
                ("ownQuote" to ownQuote) +
                ("signedOut" to signedOut)

    /** The post shared with someone who isn't signed in (feed/signed-out-pages): a Public one, the card asking them to sign in. */
    val signedOut: PostPageState
        get() {
            val public = post.copy(visibility = null)
            return PostPageState(
                ContentStates.loaded(
                    page.copy(post = public, viewerDid = SignedOutViewer.NO_ONE, signedOut = SignedOutViewer(public.author.shownName)),
                ),
                eventSink = {},
            )
        }

    /** The AppView doesn't serve the post to the viewer. */
    val notFound: PostPageState
        get() = PostPageState(notFound = true, eventSink = {})

    /** Who liked it, shown. */
    val likers: PostPageState
        get() =
            PostPageState(
                ContentStates.loaded(
                    page.copy(likesList = LikesList.of(persistentListOf(fakeProfileBasic(Fixed.CAROL)))),
                ),
                eventSink = {},
            )

    /** Who reposted it, shown, after Alice reposted it too (feed/reposts). */
    val reposters: PostPageState
        get() {
            val reposted =
                post.copy(repostCount = 2, viewer = PostViewerState(repost = fakeRepostedPost(reposted = true).post.viewer?.repost))
            val list =
                LikesList.of(persistentListOf(fakeProfileBasic(Fixed.ALICE), fakeProfileBasic(Fixed.CAROL)), UiError.Kind.LoadReposts)
            return PostPageState(ContentStates.loaded(page.copy(post = reposted, repostsList = list)), eventSink = {})
        }

    /** Alice's own quote of Bob's post, which offers Delete in its menu (feed/quote-posts). */
    val ownQuote: PostPageState
        get() =
            PostPageState(
                ContentStates.loaded(page.copy(post = fakeQuote(author = Fixed.ALICE, quoteCount = 1))),
                eventSink = {},
            )

    /**
     * What [all]'s content-loading states don't show (ios-native-post-card): who liked it, a failed vote, no comments yet, comments
     * loading, the quote sheet open, the delete confirmation, and a labeler configured, so Bob's post offers Report
     * (ios-native-post-report).
     */
    val variants: Map<String, PostPageState>
        get() {
            fun loaded(page: PostPage) = PostPageState(ContentStates.loaded(page), eventSink = {})
            val base = page
            return mapOf(
                "likers" to likers,
                "actionFailed" to loaded(base.copy(error = UiError(UiError.Kind.VoteSegmentName))),
                "noComments" to loaded(base.copy(post = post.copy(commentCount = 0), comments = CommentsPreview(count = 0))),
                "commentsLoading" to loaded(base.copy(comments = CommentsPreview(count = post.commentCount, loading = true))),
                "quoting" to loaded(base.copy(quote = QuoteSheetSamples.open)),
                "reportable" to loaded(base.copy(reporting = Reporting(available = true))),
                "confirmDelete" to
                    fakeQuote(author = Fixed.ALICE, quoteCount = 1).let { quote ->
                        loaded(base.copy(post = quote, quote = QuoteFields(confirmDelete = quote)))
                    },
            )
        }
}
