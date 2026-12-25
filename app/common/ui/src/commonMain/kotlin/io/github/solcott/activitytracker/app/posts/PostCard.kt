package io.github.solcott.activitytracker.app.posts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.mentions.MentionedText
import io.github.solcott.activitytracker.app.mentions.mentionString
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.ActivityTypeIcon
import io.github.solcott.activitytracker.app.ui.AuthorHeader
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.CardAction
import io.github.solcott.activitytracker.app.ui.CardActionRow
import io.github.solcott.activitytracker.app.ui.CountTap
import io.github.solcott.activitytracker.app.ui.LikeAction
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.VisibilityBadge
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppCardColors
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppMoreMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.lexicon.app.PostEmbedView
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.ReasonRepost
import io.github.solcott.activitytracker.lexicon.app.visibilityOrPublic
import kotlinx.collections.immutable.persistentListOf

/**
 * One post (feed/posts, feed/feed-cards) in a timeline, on a profile or atop its own page, compact and with no picture: "Reposted by …" in
 * a muted line when it's in a timeline through a repost (feed/reposts), which opens the reposter; its author and audience, which open the
 * author; their text; what it carries in an inset tile: the proposal it shares as it stands now, led by its place's sport icon, with the
 * place (which opens it), the proposed name, its status and totals, and up and down votes when the viewer may vote, or for a quote
 * (feed/quote-posts) the quoted post one level deep in an outlined card that opens it; then one quiet action row: Like, the comment count
 * (which opens the Comments screen), Repost and Quote, each with its count, Like and Repost only on someone else's post, amber once given,
 * and a trailing ⋯ with Report on someone else's post ([canReport]) or Delete on the viewer's own quote. A tap anywhere else opens the post
 * page (feed/post-page). Without [showActions] (the post page, whose social card holds the row) the card ends with its text and tiles.
 */
@Composable
fun PostCard(
    post: PostView,
    viewerDid: String,
    canReport: Boolean,
    onEvent: (PostEvent) -> Unit,
    modifier: Modifier = Modifier,
    reason: ReasonRepost? = null,
    showActions: Boolean = true,
    /** It sits under a heading that names its day (the feed's), so it says only the time. */
    underItsDay: Boolean = false,
) {
    val content = remember(post, viewerDid, reason) { PostCardContent.of(post, viewerDid, reason) }
    val openLabel = PostCardContent.open().string()
    AppCard({ onEvent(PostEvent.OpenPost(post)) }, modifier, onClickLabel = openLabel) {
        Column {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                content.repostedBy()?.let { RepostedBy(content, it.string(), onEvent) }
                Header(content, underItsDay, onEvent)
                content.text?.let {
                    Text(
                        mentionString(it) { target -> onEvent(PostEvent.OpenMention(target)) },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                content.proposal?.let { Proposal(content, it, onEvent) }
                if (content.quoted != null || content.quotedUnavailable) QuotedPost(content, onEvent)
                if (content.embedUnknown) {
                    Text(
                        content.embedUnknownText().string(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (showActions) Actions(content, canReport, onEvent, Modifier.padding(top = 4.dp)) else Spacer(Modifier.height(12.dp))
        }
    }
}

/** "Reposted by …" above a post in the timeline through a repost (feed/reposts), opening the reposter's profile. */
@Composable
private fun RepostedBy(content: PostCardContent, text: String, onEvent: (PostEvent) -> Unit) {
    val reposter = content.reposter ?: return
    Row(
        Modifier.testTag(TestTags.POST_REPOSTED_BY)
            .highlight(placement = HighlightPlacement.Bleed)
            .clickable(role = Role.Button, onClickLabel = PostCardContent.openReposter().string()) {
                onEvent(PostEvent.OpenReposter(reposter))
            }
            .highlightInset(compact = true),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlatformIcon(AppIcon.Repost, contentDescription = null, size = 16.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * [post]'s action row (DESIGN.md "Action row"), where the post page's social card draws it: as on its card, with the like, repost, quote
 * and comment counts as targets of their own ([likes], [reposts], [quotes], [comments]) that open their lists.
 */
@Composable
@Suppress("LongParameterList") // The post, the viewer, and each count's own tap.
fun PostActionRow(
    post: PostView,
    viewerDid: String,
    canReport: Boolean,
    onEvent: (PostEvent) -> Unit,
    modifier: Modifier = Modifier,
    likes: CountTap? = null,
    comments: CountTap? = null,
    reposts: CountTap? = null,
    quotes: CountTap? = null,
) {
    val content = remember(post, viewerDid) { PostCardContent.of(post, viewerDid, null) }
    Actions(content, canReport, onEvent, modifier, PostCountTaps(likes, comments, reposts, quotes))
}

/** The counts that open their lists on the post page; none on a card. */
@Immutable private class PostCountTaps(val likes: CountTap?, val comments: CountTap?, val reposts: CountTap?, val quotes: CountTap?)

/**
 * The post's one quiet row (feed/feed-cards): Like, the comment count, Repost and Quote, each an icon with its count (none at zero); a
 * button only where it's offered (Like and Repost on someone else's post, Quote once the post is listed), its count alone otherwise; then ⋯
 * with Report or Delete when the card offers either. With [taps] (the post page) each count opens its list.
 */
@Composable
private fun Actions(
    content: PostCardContent,
    canReport: Boolean,
    onEvent: (PostEvent) -> Unit,
    modifier: Modifier = Modifier,
    taps: PostCountTaps? = null,
) {
    val post = content.post
    CardActionRow(
        like = {
            LikeAction(
                content.likes(),
                PostCardContent.like().string(),
                ({ onEvent(PostEvent.Like(post)) }).takeIf { content.offersLike },
                Modifier.testTag(TestTags.POST_LIKE),
                liked = content.liked,
                countTap = taps?.likes,
            )
        },
        comment = {
            CardAction(
                AppIcon.Comment,
                content.comments(),
                PostCardContent.openComments().string(),
                { onEvent(PostEvent.OpenComments(post)) },
                Modifier.testTag(TestTags.CARD_COMMENTS),
                countTap = taps?.comments,
            )
        },
        repost = {
            CardAction(
                AppIcon.Repost,
                content.reposts(),
                content.repostLabel().string(),
                ({ onEvent(PostEvent.Repost(post)) }).takeIf { content.offersRepost },
                Modifier.testTag(TestTags.POST_REPOST),
                given = content.reposted,
                countTap = taps?.reposts,
            )
        },
        quote = {
            CardAction(
                AppIcon.Quote,
                content.quotes(),
                PostCardContent.quote().string(),
                ({ onEvent(PostEvent.Quote(post)) }).takeIf { content.offersQuote },
                Modifier.testTag(TestTags.POST_QUOTE),
                countTap = taps?.quotes,
            )
        },
        // Delete only on the viewer's own quote (feed/quote-posts), Report only on someone else's post.
        menu = if (content.offersMenu(canReport)) ({ PostMenu(content, onEvent) }) else null,
        modifier = modifier,
    )
}

/** The post's ⋯: Report on someone else's post, Delete on the viewer's own quote. */
@Composable
private fun PostMenu(content: PostCardContent, onEvent: (PostEvent) -> Unit) {
    val label = content.menuItem().string()
    AppMoreMenu(PostCardContent.more().string(), persistentListOf(AppMenuItem(label) { onEvent(content.menuEvent()) }))
}

/**
 * The quoted post in a quote (feed/quote-posts), one level deep: its author, audience and text, with its proposal named, or a link when it
 * is itself a quote; a tap opens it. "Post unavailable" in its place opens nothing.
 */
@Composable
private fun QuotedPost(content: PostCardContent, onEvent: (PostEvent) -> Unit) {
    val shape = TILE_SHAPE
    val framed = Modifier.padding(top = 4.dp).fillMaxWidth().clip(shape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
    val quoted = content.quoted
    if (quoted == null) {
        Text(
            content.quotedUnavailableText().string(),
            framed.testTag(TestTags.QUOTED_POST_UNAVAILABLE).padding(12.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val openLabel = content.quotedOpen().string()
    Column(
        framed
            .testTag(TestTags.QUOTED_POST)
            .clickable(role = Role.Button, onClickLabel = openLabel) { onEvent(PostEvent.OpenQuoted(quoted.uri)) }
            .handCursor()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        content.quotedHeader()?.let {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val author = quoted.author
                Avatar(
                    author.avatar,
                    LabelText.name(author).string(),
                    QUOTED_AVATAR,
                    blur = ModerationDecision.mediaOf(null, author.labels),
                )
                Text(it.string(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        content.quotedText?.let { MentionedText(it, maxLines = QUOTED_TEXT_LINES, overflow = TextOverflow.Clip) }
        content.quotedProposes()?.let { Text(it.string(), style = MaterialTheme.typography.titleSmall) }
        content.quotedLink?.let { link ->
            Text(
                content.quotedLinkText().string(),
                Modifier.testTag(TestTags.QUOTED_POST_LINK)
                    .highlight(placement = HighlightPlacement.Bleed)
                    .clickable(role = Role.Button, onClickLabel = openLabel) { onEvent(PostEvent.OpenQuoted(link)) }
                    .highlightInset(compact = true),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private const val QUOTED_TEXT_LINES = 6
private val QUOTED_AVATAR = 24.dp

@Composable
private fun Header(content: PostCardContent, underItsDay: Boolean, onEvent: (PostEvent) -> Unit) {
    val post = content.post
    val detail =
        if (underItsDay) content.authorDetailUnderItsDay() else content.authorDetail(LocalClock.current.now(), LocalTimeZone.current)
    AuthorHeader(
        post.author,
        onClick = { onEvent(PostEvent.OpenAuthor(post)) },
        beside = { VisibilityBadge(post.visibilityOrPublic) },
        detail = detail.string(),
    )
}

/**
 * The proposal as an inset tonal tile (feed/feed-cards): led by its place's sport icon, "Name for segment Dog Hill" (which opens the
 * place), the proposed name at title size, and the status and totals; when the viewer may vote, Vote for as an outlined button beside
 * Against as a text one, each saying so once it's theirs, a second tap taking it back.
 */
@Composable
private fun Proposal(content: PostCardContent, embed: PostEmbedView.Proposal, onEvent: (PostEvent) -> Unit) {
    val post = content.post
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.padding(top = 4.dp).fillMaxWidth().clip(TILE_SHAPE).background(AppCardColors.tile).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            content.placeType?.let { type ->
                Box(
                    Modifier.size(PLACE_TILE).clip(PLACE_SHAPE).background(colors.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    ActivityTypeIcon(type, contentDescription = null, tint = colors.onSurfaceVariant)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    content.place()?.string().orEmpty(),
                    Modifier.highlight(placement = HighlightPlacement.Bleed)
                        .clickable(role = Role.Button, onClickLabel = PostCardContent.openPlace().string()) {
                            onEvent(PostEvent.Open(post))
                        }
                        .highlightInset(compact = true),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.primary,
                )
                Text(embed.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    content.proposalStatus()?.string().orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        if (embed.canVote) {
            val upLabel = content.voteUp().string()
            val downLabel = content.voteDown().string()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val up = Modifier.testTag(TestTags.POST_VOTE_UP).semantics { contentDescription = upLabel }
                // Outlined in every state: no action on a card is a filled button (feed/feed-cards).
                AppSecondaryButton(onClick = { onEvent(content.vote(up = true)) }, modifier = up) {
                    if (content.votedUp) {
                        PlatformIcon(AppIcon.Check, contentDescription = null, size = 18.dp)
                        Text(content.voteForLabel().string(), Modifier.padding(start = 6.dp))
                    } else {
                        Text(content.voteForLabel().string())
                    }
                }
                AppTextButton(
                    onClick = { onEvent(content.vote(up = false)) },
                    modifier = Modifier.testTag(TestTags.POST_VOTE_DOWN).semantics { contentDescription = downLabel },
                ) {
                    Text(content.voteAgainstLabel().string())
                }
            }
        }
    }
}

private val TILE_SHAPE = RoundedCornerShape(12.dp)
private val PLACE_SHAPE = RoundedCornerShape(8.dp)
private val PLACE_TILE = 40.dp
