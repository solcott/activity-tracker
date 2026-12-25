package io.github.solcott.activitytracker.app.post

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import dev.zacsweers.metro.AppScope
import io.github.solcott.activitytracker.app.interactions.CommentsPreview
import io.github.solcott.activitytracker.app.interactions.rememberSignedOutComments
import io.github.solcott.activitytracker.app.links.ShareLinks
import io.github.solcott.activitytracker.app.login.LoginScreen
import io.github.solcott.activitytracker.app.login.SignInAsks
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.app.login.rememberSignedOutLinks
import io.github.solcott.activitytracker.app.mapContent
import io.github.solcott.activitytracker.app.mentions.mentionScreen
import io.github.solcott.activitytracker.app.posts.PostEvent
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.data.feed.AnonymousAppView
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.uistate.circuit.produceRetainedContentState

/**
 * A post's page for someone who isn't signed in (feed/signed-out-pages): the same page the signed-in presenter builds, from the AppView's
 * answers without an account ([AnonymousAppView]): the post, its counts and the comments written for everyone, with no likers, reposters,
 * quotes or reporting. Every act asks the viewer to sign in ([SignInAsks]); a post not served signed out replaces the page with the front
 * page, which looks like any link waiting for sign-in.
 */
@CircuitInject(SharedPostScreen::class, AppScope::class)
@Composable
fun SharedPostPresenter(
    screen: SharedPostScreen,
    navigator: Navigator,
    appView: AnonymousAppView,
    asks: SignInAsks,
    shareLinks: ShareLinks,
): PostPageState {
    val uri = AtUri(screen.uri)
    val reload = rememberReload()
    val content = produceRetainedContentState<Answer?>(null, reload.key) { outcomeFlow { Answer(appView.post(uri)) } }
    val answer = content.data
    SideEffect(answer) {
        if (answer != null && answer.post == null) {
            asks.ask = null
            navigator.resetRoot(LoginScreen)
        }
    }
    val post = answer?.post
    val comments = rememberSignedOutComments(uri, reload.key, appView)
    val author = post?.author?.shownName.orEmpty()

    val links = rememberSignedOutLinks(navigator, asks)
    val ask: (SignInReason, Boolean) -> Unit = links::ask
    val sink: (PostPageEvent) -> Unit = { event ->
        when (event) {
            PostPageEvent.Back -> navigator.pop()
            PostPageEvent.Retry -> reload.retry()
            is PostPageEvent.AskSignIn -> ask(event.reason, event.createAccount)
            // Already here.
            is PostPageEvent.Post ->
                when (val tapped = event.event) {
                    is PostEvent.OpenPost -> Unit
                    // The author opens their signed-out profile (profile/signed-out-profile).
                    is PostEvent.OpenAuthor -> links.open(ProfileScreen(tapped.post.author.did.value), SignInReason.MoreFrom(author))
                    is PostEvent.OpenMention -> mentionScreen(tapped.target)?.let(links::open)
                    else -> ask(signedOutReason(tapped, author), false)
                }
            is PostPageEvent.OpenComments -> ask(SignInReason.Comment, false)
            PostPageEvent.ToggleLikesList,
            PostPageEvent.ToggleRepostsList,
            PostPageEvent.OpenQuotes -> ask(SignInReason.Open, false)
            is PostPageEvent.OpenProfile -> links.open(ProfileScreen(event.did.value))
        }
    }
    val page = post?.let {
        PostPage(
            post = it,
            shareLink = shareLinks.of(PostPageScreen(it.uri.value)),
            comments =
                CommentsPreview.of(it.commentCount, comments.threads, emptyList(), SignedOutViewer.NO_ONE, loading = comments.loading) {
                    ask(SignInReason.Comment, false)
                },
            viewerDid = SignedOutViewer.NO_ONE,
            signedOut = SignedOutViewer(author),
        )
    }
    return PostPageState(content = content.mapContent { page }, eventSink = sink)
}

/** The AppView's answer: the post, or null when it isn't served signed out. */
private class Answer(val post: PostView?)

/** What a tap on the post's card asks the viewer to sign in for: a like, a repost or quote, more from [author], else opening something. */
internal fun signedOutReason(event: PostEvent, author: String): SignInReason =
    when (event) {
        is PostEvent.Like -> SignInReason.Like
        is PostEvent.Repost,
        is PostEvent.Quote -> SignInReason.Repost
        is PostEvent.OpenComments -> SignInReason.Comment
        is PostEvent.OpenAuthor -> SignInReason.MoreFrom(author)
        else -> SignInReason.Open
    }
