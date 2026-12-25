package io.github.solcott.activitytracker.app.posts

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.activitylist.CardCount
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.segment.SiteKindTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DayText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.data.feed.isPending
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.PostEmbedView
import io.github.solcott.activitytracker.lexicon.app.PostProposalStatus
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.QuotedPost
import io.github.solcott.activitytracker.lexicon.app.QuotedPostEmbed
import io.github.solcott.activitytracker.lexicon.app.ReasonRepost
import io.github.solcott.activitytracker.lexicon.app.RepostedPostView
import io.github.solcott.activitytracker.lexicon.app.SegmentNameVoteDirection
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.visibilityOrPublic
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.TimeZone

/**
 * What one post card (feed/posts) shows of [post] for a viewer who wrote it ([isOwn]) or not, in a timeline through [reason]'s repost
 * (feed/reposts) or on its own, chosen once for the shared and the native card (dev/shared-display-text): who reposted it, the author, when
 * and a non-public audience's badge, the embed (a proposal with its votes, or a quote's quoted post, feed/quote-posts), the buttons it
 * offers and the counts. Each UI only lays it out, and builds the [PostEvent]s its taps send.
 */
@Immutable
@Suppress("TooManyFunctions") // One per line of the card, so both UIs ask the same.
class PostCardContent(val post: PostView, val isOwn: Boolean, val viewerDid: String, val reason: ReasonRepost? = null) {
    /** The author, by the name the app shows them. */
    fun author(): AppText = LabelText.name(post.author)

    /** Its non-public audience's badge beside the author, as an activity card's (feed/feed-cards); null for a public post. */
    fun badge(): AppText? = VisibilityTexts.badge(post.visibilityOrPublic)

    /** What a screen reader says for [badge]. */
    fun badgeDescription(): AppText? = VisibilityTexts.badgeDescription(post.visibilityOrPublic)

    /**
     * What follows the author's name on the card's author line, muted (feed/feed-cards): a separator and when it was written, beside
     * [now]'s day in [zone] ("· Today at 7:12 AM").
     */
    fun authorDetail(now: Instant, zone: TimeZone): AppText =
        AppText.named("card_after_author", DayText.dayAndTime(post.createdAt, now, zone))

    /** [authorDetail] under a heading that names its day (the feed's, `FeedDays`), which it doesn't repeat: "· 7:12 AM". */
    fun authorDetailUnderItsDay(): AppText = AppText.named("card_after_author", AppText.Time(post.createdAt.epochSeconds))

    /** The author's own words with their mentions, if any. */
    val text: MentionText?
        get() = post.text?.let { MentionText.of(it, post.facets) }

    /** Who put it in the viewer's timeline, whose profile "Reposted by" opens; null off a timeline or for a post there on its own. */
    val reposter: ProfileViewBasic?
        get() = reason?.by

    /** "Reposted by you", "Reposted by Bob", or "Reposted by Bob and 2 others"; null without a repost. */
    fun repostedBy(): AppText? {
        val reason = reason ?: return null
        return when {
            reason.by.did.value == viewerDid -> AppText.named("post_reposted_by_you")
            reason.others > 0 ->
                AppText.Plural(
                    "post_reposted_by_others",
                    reason.others.toInt(),
                    persistentListOf(LabelText.name(reason.by), AppText.whole(reason.others)),
                )
            else -> AppText.named("post_reposted_by", LabelText.name(reason.by))
        }
    }

    // The embed. Typed getters, since Swift can't switch over a sealed embed whose Unknown member holds a JsonObject.

    /** The proposal it shares, as it stands now; null for a quote or an unknown embed. */
    val proposal: PostEmbedView.Proposal?
        get() = post.embed as? PostEmbedView.Proposal

    /**
     * "Name for segment Dog Hill" or "Name for dive site Blue Hole" (by its site's kind, [SiteKindTexts.proposalPlace]), which opens that
     * page; null without a proposal.
     */
    fun place(): AppText? {
        val proposal = proposal ?: return null
        return proposal.segment?.let { AppText.named("post_card_segment", AppText.written(it.name)) }
            ?: (proposal.site?.name ?: proposal.diveSite?.name)?.let { SiteKindTexts.proposalPlace(siteKindOf(proposal), it) }
            ?: AppText.written("")
    }

    /** "Proposes “Wiggly Woods”"; null without a proposal. */
    fun proposes(): AppText? = proposal?.let { proposesName(it.name) }

    /** "Open for votes · 4 up · 1 down"; null without a proposal. */
    fun proposalStatus(): AppText? = proposal?.let {
        AppText.dotted(
            status(it.status),
            AppText.named("segment_name_totals", AppText.whole(it.up), AppText.whole(it.down)),
        )
    }

    /** The up and down votes are offered: the proposal is open and the viewer has an effort on its segment or a visit to its site. */
    val canVote: Boolean
        get() = proposal?.canVote == true

    val votedUp: Boolean
        get() = proposal?.viewerVote?.direction == SegmentNameVoteDirection.UP

    val votedDown: Boolean
        get() = proposal?.viewerVote?.direction == SegmentNameVoteDirection.DOWN

    /** What a screen reader says for the up vote. */
    fun voteUp(): AppText = AppText.named("segment_name_vote_up", AppText.written(proposal?.name.orEmpty()))

    /** What a screen reader says for the down vote. */
    fun voteDown(): AppText = AppText.named("segment_name_vote_down", AppText.written(proposal?.name.orEmpty()))

    /**
     * The sport whose icon marks the proposal's place (feed/feed-cards): its segment's, or its site's kind's ([SiteKindTexts.icon]); null
     * without one, or for a site of a kind this app doesn't know.
     */
    val placeType: ActivityType?
        get() = proposal?.let { p ->
            p.segment?.let { ActivityType(it.sport) } ?: (p.site ?: p.diveSite)?.let { SiteKindTexts.icon(siteKindOf(p)) }
        }

    /** The up vote's button: "Vote for", or "Voted for" once it's the viewer's (a tap then takes it back). */
    fun voteForLabel(): AppText = AppText.named(if (votedUp) "post_voted_for" else "post_vote_for")

    /** The down vote's button: "Against", or "Voted against" once it's the viewer's. */
    fun voteAgainstLabel(): AppText = AppText.named(if (votedDown) "post_voted_against" else "post_vote_against")

    /** What a tap on the up vote ([up]) or the down vote sends: that vote, or none when it is already the viewer's. */
    fun vote(up: Boolean): PostEvent {
        val direction = if (up) SegmentNameVoteDirection.UP else SegmentNameVoteDirection.DOWN
        return PostEvent.Vote(post, direction.takeIf { it != proposal?.viewerVote?.direction })
    }

    /** The quoted post, one level deep, when the viewer may see it; null for a proposal, or when it's unavailable. */
    val quoted: QuotedPost.Post?
        get() = (post.embed as? PostEmbedView.Quote)?.quoted as? QuotedPost.Post

    /** [quoted]'s words with their mentions, which open nothing of their own: its tile opens the quoted post. */
    val quotedText: MentionText?
        get() = quoted?.let { q -> q.text?.let { MentionText.of(it, q.facets) } }

    /** A quote whose quoted post the viewer can't see, or of a kind this version doesn't know: "Post unavailable", which opens nothing. */
    val quotedUnavailable: Boolean
        get() = (post.embed as? PostEmbedView.Quote)?.quoted.let { it != null && it !is QuotedPost.Post }

    /** [quotedUnavailable]'s words. */
    fun quotedUnavailableText(): AppText = AppText.named("quoted_post_unavailable")

    /** "Bob · Followers" over the quoted post; null without one. */
    fun quotedHeader(): AppText? = quoted?.let {
        AppText.dotted(LabelText.name(it.author), LabelText.visibility(it.visibilityOrPublic))
    }

    /** "Proposes “Wiggly Woods”" for a quoted post sharing a proposal; null otherwise. */
    fun quotedProposes(): AppText? = (quoted?.embed as? PostEmbedView.Proposal)?.let { proposesName(it.name) }

    /** The post a quoted quote itself quotes, which "Quoting another post" opens; null otherwise. */
    val quotedLink: AtUri?
        get() = (quoted?.embed as? QuotedPostEmbed.Link)?.uri

    /** [quotedLink]'s words. */
    fun quotedLinkText(): AppText = AppText.named("quoted_post_link")

    /** What a screen reader says a tap on the quoted post or its link does. */
    fun quotedOpen(): AppText = AppText.named("quoted_post_open")

    /** An embed this version can't show, which says so in its place. */
    val embedUnknown: Boolean
        get() = post.embed is PostEmbedView.Unknown

    /** [embedUnknown]'s words. */
    fun embedUnknownText(): AppText = AppText.named("post_card_unavailable")

    // The buttons and counts.

    /** Like is offered on others' posts only. */
    val offersLike: Boolean
        get() = !isOwn

    val liked: Boolean
        get() = post.viewer?.like != null

    /** Repost is offered on others' posts only (feed/reposts). */
    val offersRepost: Boolean
        get() = !isOwn

    val reposted: Boolean
        get() = post.viewer?.repost != null

    /** Repost's label: Undo repost once the viewer has reposted it. */
    fun repostLabel(): AppText = AppText.named(if (reposted) "undo_repost_content_description" else "repost_content_description")

    /** Quote is offered on any post once it's listed: a quote names its post by CID, which a post sent this session doesn't have yet. */
    val offersQuote: Boolean
        get() = !post.isPending

    /** Its likes in the action row, beside Like: "2", read "2 likes". */
    fun likes(): CardCount? = CardCount.of(post.likeCount, "like_count")

    /** Its comments in the action row, which open its Comments screen: "3", read "3 comments". */
    fun comments(): CardCount? = CardCount.of(post.commentCount, "comments_count")

    /** Its reposts in the action row, beside Repost: "1", read "1 repost". */
    fun reposts(): CardCount? = CardCount.of(post.repostCount, "repost_count")

    /** Its quotes in the action row, beside Quote: "1", read "1 quote". */
    fun quotes(): CardCount? = CardCount.of(post.quoteCount, "quote_count")

    /** Delete is offered on the viewer's own quote, after a confirmation (feed/quote-posts). */
    val offersDelete: Boolean
        get() = isOwn && post.embed is PostEmbedView.Quote

    /** Report is offered on someone else's post, when a labeler is configured ([reportAvailable]). */
    fun offersReport(reportAvailable: Boolean): Boolean = !isOwn && reportAvailable

    /** The menu shows: Delete or Report is offered. */
    fun offersMenu(reportAvailable: Boolean): Boolean = offersDelete || offersReport(reportAvailable)

    /** The menu's one item: Delete quote on the viewer's own quote, Report otherwise. */
    fun menuItem(): AppText = AppText.named(if (offersDelete) "quote_delete" else "action_report")

    /** What the menu's item sends. */
    fun menuEvent(): PostEvent = if (offersDelete) PostEvent.Delete(post) else PostEvent.Report(post)

    override fun equals(other: Any?): Boolean =
        other is PostCardContent && other.post == post && other.viewerDid == viewerDid && other.reason == reason

    override fun hashCode(): Int = (post.hashCode() * 31 + viewerDid.hashCode()) * 31 + reason.hashCode()

    companion object {
        /** [post]'s card for the signed-in [viewerDid], in a timeline through [reason]'s repost when given. */
        fun of(post: PostView, viewerDid: String, reason: ReasonRepost? = null): PostCardContent =
            PostCardContent(post, isOwn = post.author.did.value == viewerDid, viewerDid = viewerDid, reason = reason)

        /** [reposted]'s card in a timeline, headed by who reposted it (feed/reposts). */
        fun ofRepost(reposted: RepostedPostView, viewerDid: String): PostCardContent = of(reposted.post, viewerDid, reposted.reason)

        /** The card's own words that aren't any one post's. */
        fun more(): AppText = AppText.named("post_card_more")

        fun open(): AppText = AppText.named("post_card_open")

        fun openPlace(): AppText = AppText.named("post_card_open_place")

        fun openReposter(): AppText = AppText.named("post_reposted_by_open")

        fun like(): AppText = AppText.named("like_content_description")

        fun quote(): AppText = AppText.named("quote_content_description")

        fun showQuotes(): AppText = AppText.named("post_show_quotes")

        /** What a screen reader says a tap on the comment count does: it opens the post's Comments screen. */
        fun openComments(): AppText = AppText.named("card_open_comments")

        private fun proposesName(name: String): AppText = AppText.named("post_card_proposes", AppText.written(name))

        private fun status(status: String): AppText =
            AppText.named(
                when (status) {
                    PostProposalStatus.OPEN -> "post_status_open"
                    PostProposalStatus.ADOPTED -> "post_status_adopted"
                    PostProposalStatus.REJECTED -> "post_status_rejected"
                    PostProposalStatus.EXPIRED -> "post_status_expired"
                    PostProposalStatus.SUPERSEDED -> "post_status_superseded"
                    else -> "post_status_closed"
                },
            )
    }
}

/** The kind of [proposal]'s site: its brief site view's, or dive for the dive-named view of an AppView from before sites had kinds. */
private fun siteKindOf(proposal: PostEmbedView.Proposal): String = proposal.site?.kind ?: SiteKind.DIVE
