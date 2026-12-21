package io.github.solcott.activitytracker.app.post

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import dev.zacsweers.metro.AppScope
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.interactions.CommentsPreview
import io.github.solcott.activitytracker.app.interactions.LikesList
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.app.posts.PostEvent
import io.github.solcott.activitytracker.app.posts.QuoteFields
import io.github.solcott.activitytracker.app.report.Reporting
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.uistate.ContentState

/** A post's page (feed/post-page): its card, who liked and reposted it, and its comments block. [uri] is the `feed.post`'s AT-URI. */
@CircuitSerializable(SessionScope::class) data class PostPageScreen(val uri: String) : Screen

/**
 * A post's page shared with someone who isn't signed in (feed/signed-out-pages): the same [PostPageState] as [PostPageScreen], read without
 * an account, with [PostPage.signedOut] set. Only the web's signed-out shell opens it.
 */
@CircuitSerializable(AppScope::class) data class SharedPostScreen(val uri: String) : Screen

/**
 * The post page (ui/content-loading): [content]'s status and origin are the post's load, its data the page, null until the post first
 * loads. [notFound]: the AppView doesn't serve the post to the viewer (withdrawn, taken down, or outside its audience), which the page says
 * in place of an error.
 */
@Immutable
data class PostPageState(
    val content: ContentState<PostPage?> = ContentState(null),
    val notFound: Boolean = false,
    val eventSink: (PostPageEvent) -> Unit,
) : CircuitUiState {
    /** The loaded page, typed for Swift, which can't read the erased [content]'s value; null until the post first loads. */
    val page: PostPage?
        get() = content.data
}

/**
 * The loaded post page, as the viewer left it.
 *
 * @property post the post, its like, comment and repost counts already moved by the viewer's own changes the AppView hasn't caught up with.
 * @property likesList who liked it, once the viewer has shown the list; null while it's hidden.
 * @property repostsList who reposted it (feed/reposts), once the viewer has shown the list; null while it's hidden.
 * @property error why the viewer's last like, repost, vote or delete couldn't be done.
 */
@Immutable
data class PostPage(
    val post: PostView,
    /** The comments block under the card (feed/comments): the count and the first comments, which open the Comments screen. */
    val comments: CommentsPreview,
    val viewerDid: Did,
    val likesList: LikesList? = null,
    val repostsList: LikesList? = null,
    val error: UiError? = null,
    /** Report on someone else's post. */
    val reporting: Reporting = Reporting(),
    /** The quote sheet and the delete confirmation (feed/quote-posts). */
    val quote: QuoteFields = QuoteFields(),
    /** Set when no one is signed in (feed/signed-out-pages): every act asks them to sign in, and the page shows a card that does. */
    val signedOut: SignedOutViewer? = null,
    /**
     * The link Share hands on (ui/share-link): the post's canonical path on the AppView's public host, named by DID; null when the build
     * has no https link host, and then the page offers no Share.
     */
    val shareLink: String? = null,
) {
    /** Show likes is offered: someone liked it, or the list is shown. */
    val showsLikesToggle: Boolean
        get() = post.likeCount > 0 || likesList != null

    /** Show reposts is offered: someone reposted it, or the list is shown (feed/reposts). */
    val showsRepostsToggle: Boolean
        get() = post.repostCount > 0 || repostsList != null

    /** Show quotes is offered: the viewer is shown a quote of it (feed/quote-posts). */
    val showsQuotes: Boolean
        get() = post.quoteCount > 0
}

sealed interface PostPageEvent {
    data object Back : PostPageEvent

    /** Signed out (feed/signed-out-pages): the viewer chose an act, or the card's Sign in or Create an account ([createAccount]). */
    data class AskSignIn(val reason: SignInReason, val createAccount: Boolean = false) : PostPageEvent

    data object Retry : PostPageEvent

    /** A tap on the post's card: votes, likes, opening its segment or author, reporting. */
    data class Post(val event: PostEvent) : PostPageEvent

    /** Shows or hides who liked the post. */
    data object ToggleLikesList : PostPageEvent

    /** Shows or hides who reposted the post (feed/reposts). */
    data object ToggleRepostsList : PostPageEvent

    data class OpenProfile(val did: Did) : PostPageEvent

    /** Opens the list of the post's quotes (feed/quote-posts). */
    data object OpenQuotes : PostPageEvent

    /** Opens the post's Comments screen, its field focused when the viewer chose to add a comment ([focus]). */
    data class OpenComments(val focus: Boolean = false) : PostPageEvent
}
