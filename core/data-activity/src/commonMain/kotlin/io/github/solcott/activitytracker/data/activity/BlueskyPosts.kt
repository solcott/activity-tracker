package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.BskyExternalEmbed
import io.github.solcott.activitytracker.lexicon.app.BskyPostRecord
import io.github.solcott.activitytracker.lexicon.app.FacetFeature
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import io.github.solcott.activitytracker.lexicon.atproto.BlobRef
import io.github.solcott.activitytracker.lexicon.graphemeCount
import kotlin.time.Instant

/**
 * Builds the `app.bsky.feed.post` an athlete posts of their Public activity (feed/bluesky-cross-post, design D4): their text, a link facet
 * over each place the canonical link appears in it, the device's language, and the activity's link card. Nothing else of the activity goes
 * in it.
 */
object BlueskyPosts {
    /** [post] on Bluesky's web app, which opens the Bluesky app where it's installed. */
    fun webUrl(post: AtUri): String = "https://bsky.app/profile/${post.authority}/post/${post.rkey}"

    /** Whether [text] can be posted: not blank, and within the post's 300 graphemes and 3,000 bytes. */
    fun fits(text: String): Boolean =
        text.isNotBlank() &&
            graphemeCount(text) <= BskyPostRecord.MAX_TEXT_GRAPHEMES &&
            text.encodeToByteArray().size <= BskyPostRecord.MAX_TEXT_LENGTH

    /** The post of [text], linking [card]'s link wherever it appears, with [card] as its embed and [thumb] as the card's image. */
    fun post(text: String, card: LinkCard, thumb: BlobRef?, createdAt: Instant, language: String?): BskyPostRecord =
        BskyPostRecord(
            text = text,
            createdAt = createdAt,
            facets = linkFacets(text, card.uri).ifEmpty { null },
            embed =
                BskyExternalEmbed(
                    BskyExternalEmbed.External(uri = card.uri, title = card.title, description = card.description, thumb = thumb),
                ),
            langs = language?.let(::listOf),
        )

    /**
     * A link facet over every occurrence of [link] in [text], by UTF-8 byte offsets (start inclusive, end exclusive), in order; none when
     * the athlete removed the link.
     */
    fun linkFacets(text: String, link: String): List<RichTextFacet> {
        if (link.isEmpty()) return emptyList()
        val linkBytes = link.encodeToByteArray().size
        return generateSequence(text.indexOf(link).takeIf { it >= 0 }) { text.indexOf(link, it + link.length).takeIf { next -> next >= 0 } }
            .map { at ->
                val start = text.substring(0, at).encodeToByteArray().size
                RichTextFacet(RichTextFacet.ByteSlice(start, start + linkBytes), listOf(FacetFeature.Link(link)))
            }
            .toList()
    }
}
