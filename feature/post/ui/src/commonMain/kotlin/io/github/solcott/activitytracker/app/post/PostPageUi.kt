package io.github.solcott.activitytracker.app.post

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.interactions.CommentsPreviewBlock
import io.github.solcott.activitytracker.app.interactions.CommentsPreviewEvent
import io.github.solcott.activitytracker.app.interactions.LikersList
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.login.SignedOutTexts
import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.app.posts.PostActionRow
import io.github.solcott.activitytracker.app.posts.PostCard
import io.github.solcott.activitytracker.app.posts.QuoteSheetHost
import io.github.solcott.activitytracker.app.report.ReportingHost
import io.github.solcott.activitytracker.app.ui.CountTap
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.ShareLinkAction
import io.github.solcott.activitytracker.app.ui.SignInCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.post_page_title
import io.github.solcott.activitytracker.composeApp.resources.post_unavailable
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.uistate.hasLoaded
import org.jetbrains.compose.resources.stringResource

/**
 * The post page (feed/post-page): the post's card, then one card of what people did with it: its action row and its comments in brief,
 * which open the Comments screen. A post the AppView doesn't serve the viewer says it isn't available.
 */
@CircuitInject(PostPageScreen::class, SessionScope::class)
@Composable
fun PostPageUi(state: PostPageState, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    // The page once it has loaded and while it's there: the placeholder before the first load is null.
    val page = state.content.data.takeIf { state.content.hasLoaded && !state.notFound }
    val retry = { state.eventSink(PostPageEvent.Retry) }
    // Signed out, the page is titled by whose post it is (feed/signed-out-pages).
    val signedOut = state.content.data?.signedOut
    ListScreen(
        title = signedOut?.authorName ?: stringResource(Res.string.post_page_title),
        onBack = { state.eventSink(PostPageEvent.Back) },
        content = state.content,
        errorKind = UiError.Kind.LoadPost,
        onRetry = retry,
        modifier = modifier,
        listState = listState,
        verticalPadding = 12.dp,
        notFound = if (state.notFound) stringResource(Res.string.post_unavailable) else null,
        actions = { ShareLinkAction(page?.shareLink) },
    ) { loaded ->
        pageItems(state, loaded, retry)
    }
    page?.let {
        ReportingHost(it.reporting)
        QuoteSheetHost(it.quote)
    }
}

private fun LazyListScope.pageItems(state: PostPageState, page: PostPage, onRetry: () -> Unit) {
    item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadPost, onRetry) }
    item(key = "post") {
        PostCard(
            page.post,
            viewerDid = page.viewerDid.value,
            canReport = page.reporting.available,
            onEvent = { state.eventSink(PostPageEvent.Post(it)) },
            showActions = false,
        )
    }
    errorItem(page.error)
    item(key = "social") { Social(state, page, Modifier.padding(top = 12.dp)) }
    page.signedOut?.let { viewer -> item(key = "signIn") { SignedOutCard(state, viewer, Modifier.padding(top = 12.dp)) } }
}

/** The sign-in card on a post shared with someone who isn't signed in: its Sign in asks for more from the author. */
@Composable
private fun SignedOutCard(state: PostPageState, viewer: SignedOutViewer, modifier: Modifier = Modifier) {
    WithWindowWidth { width ->
        SignInCard(
            title = SignedOutTexts.title(viewer).string(),
            line = SignedOutTexts.line.string(),
            signIn = SignedOutTexts.signIn.string(),
            createAccount = SignedOutTexts.createAccount.string(),
            onSignIn = { state.eventSink(PostPageEvent.AskSignIn(SignInReason.MoreFrom(viewer.authorName))) },
            onCreateAccount = { state.eventSink(PostPageEvent.AskSignIn(SignInReason.MoreFrom(viewer.authorName), createAccount = true)) },
            compact = width == WindowWidth.Compact,
            modifier = modifier,
        )
    }
}

/**
 * Everything social about the post in one card under it: its action row (DESIGN.md "Action row"), where Like, Repost and Quote act and
 * their counts show who liked and reposted it and its quotes, and the comment count opens the Comments screen, with the lists once shown,
 * then, over a hairline, its comments in brief (feed/comments).
 */
@Composable
private fun Social(state: PostPageState, page: PostPage, modifier: Modifier = Modifier) {
    val inset = Modifier.padding(horizontal = 12.dp)
    val openComments = page.comments.openText.string()
    AppCard(modifier) {
        Column(Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
            PostActionRow(
                page.post,
                viewerDid = page.viewerDid.value,
                canReport = page.reporting.available,
                onEvent = { state.eventSink(PostPageEvent.Post(it)) },
                likes =
                    CountTap(PostPageTexts.likesToggle(shown = page.likesList != null).string()) {
                            state.eventSink(PostPageEvent.ToggleLikesList)
                        }
                        .takeIf { page.showsLikesToggle },
                comments = CountTap(openComments) { page.comments.eventSink(CommentsPreviewEvent.OpenAll) },
                reposts =
                    CountTap(PostPageTexts.repostsToggle(shown = page.repostsList != null).string()) {
                            state.eventSink(PostPageEvent.ToggleRepostsList)
                        }
                        .takeIf { page.showsRepostsToggle },
                quotes =
                    CountTap(PostPageTexts.showQuotes.string()) { state.eventSink(PostPageEvent.OpenQuotes) }.takeIf { page.showsQuotes },
            )
            page.likesList?.let { list -> LikersList(list, { state.eventSink(PostPageEvent.OpenProfile(it)) }, inset) }
            page.repostsList?.let { list -> LikersList(list, { state.eventSink(PostPageEvent.OpenProfile(it)) }, inset) }
            HorizontalDivider(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
            CommentsPreviewBlock(page.comments, Modifier.padding(bottom = 8.dp))
        }
    }
}
