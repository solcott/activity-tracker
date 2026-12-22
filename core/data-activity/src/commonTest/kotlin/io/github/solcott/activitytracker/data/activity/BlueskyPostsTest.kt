package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.app.BskyExternalEmbed
import io.github.solcott.activitytracker.lexicon.app.BskyPostRecord
import io.github.solcott.activitytracker.lexicon.app.FacetFeature
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** feed/bluesky-cross-post: what the post holds. */
class BlueskyPostsTest {
    private val link = "https://appview.test/profile/did:plc:alice/activity/3kabc"
    private val card = LinkCard(uri = link, title = "Morning ride", description = "42.0 km", image = null)
    private val at = Instant.parse("2026-12-21T09:20:00Z")

    private fun slice(start: Int, end: Int) = RichTextFacet(RichTextFacet.ByteSlice(start, end), listOf(FacetFeature.Link(link)))

    @Test
    fun theLinkIsFacetedByUtf8Bytes() {
        // 🚴 is two UTF-16 units but four bytes, and é two bytes: the offsets count bytes, as Bluesky reads them.
        val text = "🚴 Café ride $link"
        val start = "🚴 Café ride ".encodeToByteArray().size

        assertEquals(listOf(slice(start, start + link.length)), BlueskyPosts.linkFacets(text, link))
        assertEquals(16, start)
    }

    @Test
    fun everyOccurrenceIsFaceted() {
        val text = "$link and again $link"
        val second = "$link and again ".length

        assertEquals(listOf(slice(0, link.length), slice(second, second + link.length)), BlueskyPosts.linkFacets(text, link))
    }

    @Test
    fun aRemovedLinkHasNoFacet() {
        val post = BlueskyPosts.post("Just a ride", card, thumb = null, createdAt = at, language = "en-US")

        assertNull(post.facets)
        assertEquals(link, (post.embed as BskyExternalEmbed).external.uri, "the card stays")
    }

    @Test
    fun thePostHoldsTheTextCardTimeAndLanguageAlone() {
        val post = BlueskyPosts.post("Morning ride $link", card, thumb = null, createdAt = at, language = "en-US")
        val json = AtJson.encodeToJsonElement(BskyPostRecord.serializer(), post).jsonObject

        assertEquals(setOf("\$type", "text", "createdAt", "facets", "embed", "langs"), json.keys)
        assertEquals("app.bsky.feed.post", json["\$type"]!!.jsonPrimitive.content)
        assertEquals("app.bsky.embed.external", json["embed"]!!.jsonObject["\$type"]!!.jsonPrimitive.content)
        assertEquals(listOf("en-US"), post.langs)
        assertNull(BlueskyPosts.post("x", card, thumb = null, createdAt = at, language = null).langs)
    }

    @Test
    fun theTextMustFitThreeHundredGraphemes() {
        assertTrue(BlueskyPosts.fits("🚴".repeat(300)), "600 UTF-16 units, but 300 graphemes")
        assertFalse(BlueskyPosts.fits("👨‍👩‍👧".repeat(200)), "200 graphemes, but 3,600 bytes")
        assertFalse(BlueskyPosts.fits("a".repeat(301)))
        assertFalse(BlueskyPosts.fits("   "))
    }
}
