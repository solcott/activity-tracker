package io.github.solcott.activitytracker.app.interactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.mentions.MentionHighlight
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.mentions.mentionKeys
import io.github.solcott.activitytracker.app.mentions.mentionString
import io.github.solcott.activitytracker.app.mentions.rememberMentionColoring
import io.github.solcott.activitytracker.app.report.Reporting
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.CardAction
import io.github.solcott.activitytracker.app.ui.CardActionRow
import io.github.solcott.activitytracker.app.ui.ErrorRetryRow
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.LikeAction
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.ModerationNotice
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.PointerSelectable
import io.github.solcott.activitytracker.app.ui.handleLabel
import io.github.solcott.activitytracker.app.ui.shownNameLabel
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.comment_cancel_reply
import io.github.solcott.activitytracker.composeApp.resources.comment_replying_to
import io.github.solcott.activitytracker.composeApp.resources.detail_comment_placeholder
import io.github.solcott.activitytracker.composeApp.resources.detail_send_comment
import io.github.solcott.activitytracker.data.feed.SentComment
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.CommentView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.uistate.LoadStatus
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableSet
import org.jetbrains.compose.resources.stringResource

// A subject's comments, an activity's or a post's (feed/comments): lazy items, threads paged as the viewer scrolls.

/** Asks for the next page of threads when the rows shown call for it (`CommentsTexts.wantsMore`). */
@Composable
fun LoadMoreNearTheEnd(listState: LazyListState, state: CommentsState) {
    val wanted by
        remember(listState, state) {
            computedStateOf { CommentsTexts.wantsMore(listState.layoutInfo.visibleItemsInfo.mapNotNull { it.key as? String }, state) }
        }
    SideEffect(wanted, state.paging.items.size) { if (wanted) state.eventSink(CommentEvent.LoadMore) }
}

/**
 * The comment count (hidden ones left out), then the threads loaded so far, oldest first, each one card of rows 12dp apart (feed/comments,
 * DESIGN.md "Card rows"): its top-level comment, or a placeholder when it isn't listed, then its replies indented under it, the viewer's
 * just-sent replies and a row to view the rest or say why they couldn't load, split by hairlines. Each comment has its author's avatar,
 * Reply, its like and a menu to delete the viewer's own or hide others' on their own subject. Cards are padded [horizontal] from the list's
 * edges, none in a list that keeps its own margin. Then the viewer's just-sent comments, each a card of its own, and a row while more load
 * or when they couldn't. The field to add one is [CommentComposer], which the Comments screen keeps at its foot. A hidden comment, listed
 * only for the subject's author and its commenter, is dimmed and says so. Report on others' comments opens [reporting]'s sheet. [landing]
 * lights the one the page was opened at.
 */
fun LazyListScope.comments(
    state: CommentsState,
    reporting: Reporting,
    horizontal: Dp = 0.dp,
    heading: AppText? = null,
    landing: CommentLanding? = null,
) {
    // The count (or the page's own [heading]) lines up with the cards' text, inside their 16dp.
    item(key = "comments") {
        CommentsHeader(
            heading ?: CommentsTexts.count(state),
            Modifier.padding(start = horizontal + ROW_SIDE, end = horizontal).padding(bottom = 8.dp),
        )
    }
    val card = Modifier.padding(horizontal = horizontal).padding(bottom = THREAD_GAP)
    for (thread in state.paging.items) {
        // One item per thread, under its top-level comment's key, which asks for the next page as its rows did (CommentsTexts.wantsMore).
        item(key = "${CommentsTexts.threadKey(thread.uri)}|root") { ThreadCard(thread, state, reporting, landing, card) }
    }
    items(state.sent, key = { CommentsTexts.sentKey(it.uri) }) {
        AppCard(card) { SentCommentRow(it, state, Modifier.padding(ROW_PADDING)) }
    }
    item(key = CommentsTexts.LOADING_KEY) { CommentsLoading(state, Modifier.padding(horizontal = horizontal)) }
}

/**
 * One thread as a card of rows: its top-level comment filling the first row, then each reply, just-sent reply and the More replies row
 * indented under it, a hairline above each from where the replies start.
 */
@Composable
private fun ThreadCard(
    thread: CommentThread,
    state: CommentsState,
    reporting: Reporting,
    landing: CommentLanding?,
    modifier: Modifier = Modifier,
) {
    val reply = Modifier.padding(start = ROW_SIDE + REPLY_INDENT, end = ROW_SIDE, top = ROW_VERTICAL, bottom = ROW_VERTICAL)
    // The hairline between a thread's rows, from where its replies start to the card's edge.
    val hairline = MaterialTheme.colorScheme.outlineVariant
    val divider = Modifier.padding(start = ROW_SIDE + REPLY_INDENT)
    AppCard(modifier) {
        Column {
            val root = thread.root
            if (root == null) CommentUnavailable(Modifier.padding(ROW_PADDING))
            else {
                val row = Modifier.landing(root.uri, landing).padding(ROW_PADDING)
                CommentRow(root, CommentsTexts.actions(root, state, reporting.available), state, reporting, row, landing = landing)
            }
            thread.replies.forEach {
                HorizontalDivider(divider, color = hairline)
                CommentRow(
                    it,
                    CommentsTexts.actions(it, state, reporting.available),
                    state,
                    reporting,
                    Modifier.landing(it.uri, landing).then(reply),
                    avatarSize = REPLY_AVATAR,
                    landing = landing,
                )
            }
            thread.sentReplies.forEach {
                HorizontalDivider(divider, color = hairline)
                SentCommentRow(it, state, reply, avatarSize = REPLY_AVATAR)
            }
            if (thread.moreReplies > 0 || thread.repliesState is RepliesState.Failed) {
                HorizontalDivider(divider, color = hairline)
                // Pulled back by the text button's own inset, so its words start in line with the replies' text.
                MoreReplies(thread, state.eventSink, Modifier.padding(start = ROW_SIDE + REPLY_INDENT - TEXT_BUTTON_INSET, end = ROW_SIDE))
            }
        }
    }
}

/**
 * The heading over the threads, as a list section's heading reads (`AppListSection`): the count, since the screen's bar already says
 * they're comments, or a page's own ("Replies (3)" on a club thread).
 */
@Composable
private fun CommentsHeader(heading: AppText, modifier: Modifier = Modifier) {
    AppSectionHeader(heading.string(), modifier.padding(top = 4.dp), inset = 0.dp)
}

@Composable
private fun CommentRow(
    comment: CommentView,
    actions: ImmutableSet<CommentAction>,
    state: CommentsState,
    reporting: Reporting,
    modifier: Modifier = Modifier,
    avatarSize: Dp = ROOT_AVATAR,
    landing: CommentLanding? = null,
) {
    val name = shownNameLabel(comment.author)
    CommentRow(
        profile = comment.author,
        avatarSize = avatarSize,
        author = LabelText.name(comment.author).string(),
        text = remember(comment) { MentionText.of(comment.text, comment.facets) },
        createdAt = comment.createdAt,
        hidden = comment.hidden == true,
        actions = actions,
        uri = comment.uri,
        state = state,
        modifier = modifier,
        onReport = { reporting.eventSink(reporting.reportComment(comment, name)) },
        decision = ModerationDecision.of(comment.labels, comment.author.labels, isOwn = comment.author.did == state.viewerDid),
        likes = CommentLikes(comment.likeCount ?: 0, liked = comment.viewer?.like != null, CommentsTexts.offersLike(comment, state)),
        authorLineModifier = Modifier.landingFocus(comment.uri, landing),
    )
}

/** The viewer's comment or reply the AppView doesn't list yet: they can delete it, but not reply to it until it's listed. */
@Composable
private fun SentCommentRow(comment: SentComment, state: CommentsState, modifier: Modifier = Modifier, avatarSize: Dp = ROOT_AVATAR) =
    CommentRow(
        profile = comment.author,
        avatarSize = avatarSize,
        author = LabelText.name(comment.author).string(),
        text = remember(comment) { MentionText.of(comment.text, comment.facets) },
        createdAt = comment.createdAt,
        hidden = false,
        actions = persistentSetOf(CommentAction.Delete),
        uri = comment.uri,
        state = state,
        modifier = modifier,
    )

@Suppress("LongParameterList") // A listed comment or a just-sent one, which share no type.
@Composable
private fun CommentRow(
    /** Whose avatar leads the row. */
    profile: ProfileViewBasic,
    avatarSize: Dp,
    author: String,
    text: MentionText,
    createdAt: Instant,
    hidden: Boolean,
    actions: ImmutableSet<CommentAction>,
    uri: AtUri,
    state: CommentsState,
    modifier: Modifier = Modifier,
    authorLineModifier: Modifier = Modifier,
    /** Opens the report sheet, for [CommentAction.Report]. */
    onReport: () -> Unit = {},
    /** What its labels and its author's call for: a warning shows above the text. */
    decision: ModerationDecision = ModerationDecision.None,
    /** Its likes (feed/comment-likes); none for a just-sent one, which can't be liked until it's listed. */
    likes: CommentLikes = CommentLikes.None,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(AVATAR_GAP), verticalAlignment = Alignment.Top) {
        Avatar(
            profile.avatar,
            author,
            avatarSize,
            Modifier.alpha(if (hidden) HIDDEN_ALPHA else 1f),
            blur = ModerationDecision.mediaOf(null, profile.labels),
        )
        Column(Modifier.weight(1f).alpha(if (hidden) HIDDEN_ALPHA else 1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            CommentAuthorLine(author, createdAt, authorLineModifier)
            ModerationNotice(decision, isOwn = false)
            PointerSelectable {
                Text(
                    mentionString(text) { state.eventSink(CommentEvent.OpenMention(it)) },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (hidden) {
                Text(
                    CommentsTexts.hiddenNote(state).string(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val offersReply = CommentAction.Reply in actions
            val menu = actions.filterTo(mutableSetOf()) { it != CommentAction.Reply }.toImmutableSet()
            if (CommentsTexts.showsActions(offersReply, likes.shown, menu.isNotEmpty())) {
                // Flush, so the like icon starts in line with the comment's text.
                CardActionRow(
                    like =
                        if (likes.shown) {
                            {
                                LikeAction(
                                    CommentsTexts.likes(likes.count),
                                    CommentsTexts.like.string(),
                                    if (likes.offered) ({ state.eventSink(CommentEvent.Like(uri)) }) else null,
                                    liked = likes.liked,
                                )
                            }
                        } else null,
                    comment =
                        if (offersReply) {
                            {
                                val reply = CommentsTexts.reply.string()
                                CardAction(AppIcon.Reply, null, reply, { state.eventSink(CommentEvent.ReplyTo(uri)) }, text = reply)
                            }
                        } else null,
                    flush = true,
                    menu =
                        if (menu.isNotEmpty()) ({ key(uri) { CommentMenu(uri, author, menu, state.eventSink, onReport = onReport) } })
                        else null,
                )
            }
        }
    }
}

/**
 * A spinner while the first page, a reload or the next page of comments loads, or why one couldn't and a way to try again only it
 * (ui/content-loading); nothing otherwise. A failed reload keeps the threads listed above it.
 */
@Composable
private fun CommentsLoading(state: CommentsState, modifier: Modifier = Modifier) {
    val paging = state.paging
    val failed = (paging.refresh as? LoadStatus.Failed) ?: (paging.append as? LoadStatus.Failed)
    when {
        failed != null ->
            ErrorRetryRow(
                UiError(UiError.Kind.LoadComments, failed.error),
                onRetry = { state.eventSink(CommentEvent.Retry) },
                modifier,
            )
        paging.refresh is LoadStatus.Loading || paging.append is LoadStatus.Loading ->
            Box(modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) { AppProgressIndicator() }
        else -> Spacer(modifier)
    }
}

/**
 * The field to add a comment (feed/comments), at the Comments screen's foot: which comment it answers, with a way back to a top-level one,
 * who mentioned won't see it, the field and Send, and why the last send, delete, hide or block failed. [focusRequester] lets the screen put
 * the cursor in it, and [hint] replaces the field's "Add a comment" (a club thread's "Reply to Carol's thread"). [highlight] is the open
 * mention list's, which takes some keys from the field; [CommentComposerBar] draws the list itself.
 */
@Composable
internal fun CommentComposer(
    state: CommentsState,
    highlight: MentionHighlight,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() },
    hint: String? = null,
) {
    Column(modifier) {
        state.replyingTo?.let { parent ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.comment_replying_to, handleLabel(parent.author.handle.value)),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AppIconButton(
                    AppIcon.Close,
                    stringResource(Res.string.comment_cancel_reply),
                    { state.eventSink(CommentEvent.CancelReply) },
                )
            }
        }
        state.mentions?.unseen?.let { UnseenLine(it.string()) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            AppTextField(
                state = state.draft,
                placeholder = hint ?: stringResource(Res.string.detail_comment_placeholder),
                modifier = Modifier.weight(1f).focusRequester(focusRequester).mentionKeys(state.mentions, highlight),
                outputTransformation = state.mentions?.let { rememberMentionColoring(it.draft) },
            )
            AppIconButton(
                AppIcon.Send,
                stringResource(Res.string.detail_send_comment),
                { state.eventSink(CommentEvent.Send) },
            )
        }
        state.error?.let { ErrorText(it) }
    }
}

/** Who mentioned in the comment won't see it, in ink: it's worth knowing, and nothing is wrong (feed/mentions). */
@Composable
private fun UnseenLine(text: String) {
    Row(
        Modifier.padding(bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val style = MaterialTheme.typography.labelMedium
        // Beside the first line, however many there are.
        Box(Modifier.height(with(LocalDensity.current) { style.lineHeight.toDp() }), contentAlignment = Alignment.Center) {
            PlatformIcon(AppIcon.Hide, null, size = 16.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(text, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** How far replies are indented under their thread's top-level comment: past its avatar, so they start in line with its text. */
private val REPLY_INDENT = 40.dp

/** A top-level comment's avatar, and a reply's, a step smaller. */
private val ROOT_AVATAR = 32.dp
private val REPLY_AVATAR = 24.dp

/** Between an avatar and its comment. */
private val AVATAR_GAP = 8.dp

/** A row of a thread's card: the card's 16dp at the sides and 12dp above and below (DESIGN.md "Card rows"). */
private val ROW_SIDE = 16.dp
private val ROW_VERTICAL = 12.dp
private val ROW_PADDING = PaddingValues(horizontal = ROW_SIDE, vertical = ROW_VERTICAL)

/** Between two threads' cards (DESIGN.md "Card pages"). */
private val THREAD_GAP = 12.dp

/** How strongly a hidden comment shows, to the only two who see it. */
private const val HIDDEN_ALPHA = 0.55f

/**
 * A comment's author and, after them, when it was written ([CommentsTexts.posted]: "5 minutes ago" today, "Yesterday at 6:12 PM" before),
 * on [LocalClock] in [LocalTimeZone]. The name gives way first when the line is short.
 */
@Composable
internal fun CommentAuthorLine(author: String, createdAt: Instant, modifier: Modifier = Modifier) {
    val posted = CommentsTexts.posted(createdAt, LocalClock.current.now(), LocalTimeZone.current).string()
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            author,
            Modifier.weight(1f, fill = false).alignByBaseline(),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            posted,
            Modifier.alignByBaseline(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** A text button's own start padding (Material's 12dp), which a button lined up with text above it is pulled back by. */
private val TEXT_BUTTON_INSET = 12.dp

/** A comment's likes as the viewer left them: [count], whether they [liked] it, and whether they may ([offered]). */
@Immutable
internal data class CommentLikes(val count: Long, val liked: Boolean, val offered: Boolean) {
    /** Shown when it may be liked, or someone has ([CommentsTexts.showsLike]). */
    val shown: Boolean
        get() = CommentsTexts.showsLike(offered, count)

    companion object {
        val None = CommentLikes(0, liked = false, offered = false)
    }
}
