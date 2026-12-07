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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.ui.ActivityTypeIcon
import io.github.solcott.activitytracker.app.ui.AuthorHeader
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.CardAction
import io.github.solcott.activitytracker.app.ui.CardActionRow
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.VisibilityBadge
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppCardColors
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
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
 * page (feed/post-page). Without [showCounts] (the post page, whose social card counts) the actions stand without their numbers.
 */
@Composable
fun PostCard(
    post: PostView,
    viewerDid: String,
    canReport: Boolean,
    onEvent: (PostEvent) -> Unit,
    modifier: Modifier = Modifier,
    reason: ReasonRepost? = null,
    showCounts: Boolean = true,
) {
    val content = remember(post, viewerDid, reason) { PostCardContent.of(post, viewerDid, reason) }
    val openLabel = PostCardContent.open().string()
    AppCard({ onEvent(PostEvent.OpenPost(post)) }, modifier, onClickLabel = openLabel) {
        Column {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                content.repostedBy()?.let { RepostedBy(content, it.string(), onEvent) }
                Header(content, onEvent)
                content.text?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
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
            Actions(content, canReport, onEvent, showCounts)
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
            .clickable(onClickLabel = PostCardContent.openReposter().string()) { onEvent(PostEvent.OpenReposter(reposter)) }
            .highlightInset(compact = true),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlatformIcon(AppIcon.Repost, contentDescription = null, size = 16.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * The card's one quiet row (feed/feed-cards): Like, the comment count, Repost and Quote, each an icon with its count unless not
 * [showCounts]; a button only where it's offered (Like and Repost on someone else's post, Quote once the post is listed), its count alone
 * otherwise; then ⋯ with Report or Delete when the card offers either.
 */
@Composable
private fun Actions(content: PostCardContent, canReport: Boolean, onEvent: (PostEvent) -> Unit, showCounts: Boolean) {
    val post = content.post
    CardActionRow(Modifier.padding(top = 4.dp)) {
        CardAction(
            AppIcon.Like,
            content.likes().takeIf { showCounts },
            PostCardContent.like().string(),
            ({ onEvent(PostEvent.Like(post)) }).takeIf { content.offersLike },
            Modifier.testTag(TestTags.POST_LIKE),
            given = content.liked,
        )
        CardAction(
            AppIcon.Comment,
            content.comments().takeIf { showCounts },
            PostCardContent.openComments().string(),
            { onEvent(PostEvent.OpenComments(post)) },
            Modifier.testTag(TestTags.CARD_COMMENTS),
        )
        CardAction(
            AppIcon.Repost,
            content.reposts().takeIf { showCounts },
            content.repostLabel().string(),
            ({ onEvent(PostEvent.Repost(post)) }).takeIf { content.offersRepost },
            Modifier.testTag(TestTags.POST_REPOST),
            given = content.reposted,
        )
        CardAction(
            AppIcon.Quote,
            content.quotes().takeIf { showCounts },
            PostCardContent.quote().string(),
            ({ onEvent(PostEvent.Quote(post)) }).takeIf { content.offersQuote },
            Modifier.testTag(TestTags.POST_QUOTE),
        )
        Spacer(Modifier.weight(1f))
        // Delete only on the viewer's own quote (feed/quote-posts), Report only on someone else's post.
        if (content.offersMenu(canReport)) {
            Box {
                var open by remember { mutableStateOf(false) }
                AppIconButton(AppIcon.More, PostCardContent.more().string(), onClick = { open = true })
                val label = content.menuItem().string()
                AppMenu(
                    expanded = open,
                    onDismiss = { open = false },
                    items =
                        persistentListOf(
                            AppMenuItem(label) {
                                open = false
                                onEvent(content.menuEvent())
                            },
                        ),
                )
            }
        }
    }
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
            .clickable(onClickLabel = openLabel) { onEvent(PostEvent.OpenQuoted(quoted.uri)) }
            .handCursor()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        content.quotedHeader()?.let {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val author = quoted.author
                Avatar(author.avatar, author.shownName, QUOTED_AVATAR, blur = ModerationDecision.mediaOf(null, author.labels))
                Text(it.string(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        quoted.text?.let { Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = QUOTED_TEXT_LINES) }
        content.quotedProposes()?.let { Text(it.string(), style = MaterialTheme.typography.titleSmall) }
        content.quotedLink?.let { link ->
            Text(
                content.quotedLinkText().string(),
                Modifier.testTag(TestTags.QUOTED_POST_LINK)
                    .highlight(placement = HighlightPlacement.Bleed)
                    .clickable(onClickLabel = openLabel) { onEvent(PostEvent.OpenQuoted(link)) }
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
private fun Header(content: PostCardContent, onEvent: (PostEvent) -> Unit) {
    val post = content.post
    AuthorHeader(
        post.author,
        onClick = { onEvent(PostEvent.OpenAuthor(post)) },
        beside = { VisibilityBadge(post.visibilityOrPublic) },
        detail = content.authorDetail(LocalClock.current.now(), LocalTimeZone.current).string(),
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
                        .clickable(onClickLabel = PostCardContent.openPlace().string()) { onEvent(PostEvent.Open(post)) }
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
