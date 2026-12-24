package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.CommentRecord
import io.github.solcott.activitytracker.lexicon.app.FacetFeature
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.github.solcott.activitytracker.lexicon.app.ProfileRecord
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import io.github.solcott.activitytracker.lexicon.app.placeMention
import io.github.solcott.activitytracker.lexicon.app.placeOrNull
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/** Mentions in a comment (feed/mentions) and the policy that admits them (graph/mention-policy), as they're written and read. */
class MentionSerializationTest {
    private val bob = Did("did:plc:bob")
    private val trail = AtUri("at://did:plc:importer/${Nsid.FEED_PATH}/wiggly")

    private fun comment(facets: List<RichTextFacet>?) =
        CommentRecord(
            subject = StrongRef(AtUri("at://did:plc:carol/${Nsid.FEED_ACTIVITY}/3kabc"), Cid("bafyreiaaa")),
            text = "@bob.test try Wiggly Woods",
            createdAt = Instant.parse("2026-12-23T12:00:00Z"),
            facets = facets,
        )

    @Test
    fun `a comment names a person as Bluesky does and a place as ours`() {
        val record =
            comment(
                listOf(
                    RichTextFacet(RichTextFacet.ByteSlice(0, 9), listOf(FacetFeature.Mention(bob))),
                    RichTextFacet(RichTextFacet.ByteSlice(14, 26), listOf(placeMention(trail))),
                ),
            )

        val json = AtJson.encodeToJsonElement(CommentRecord.serializer(), record).jsonObject

        val features = json.getValue("facets").jsonArray.map { it.jsonObject.getValue("features").jsonArray.single().jsonObject }
        assertEquals(
            listOf(
                JsonObject(
                        mapOf($$"$type" to JsonPrimitive("app.bsky.richtext.facet#mention"), "did" to JsonPrimitive(bob.value)),
                    )
                    .toMap(),
                mapOf(
                    $$"$type" to JsonPrimitive("app.activitytracker.richtext.facet#place"),
                    "uri" to JsonPrimitive(trail.value),
                ),
            ),
            features.map { it.toMap() },
        )
        val read = AtJson.decodeFromJsonElement(CommentRecord.serializer(), json)
        assertEquals(record, read)
        assertEquals(trail, read.facets?.last()?.features?.single()?.placeOrNull())
    }

    @Test
    fun `a comment that mentions nothing has no facets`() {
        assertFalse("facets" in AtJson.encodeToJsonElement(CommentRecord.serializer(), comment(null)).jsonObject)
    }

    @Test
    fun `only a trail a segment or a site is a place`() {
        assertNull(placeMention(AtUri("at://did:plc:carol/${Nsid.FEED_ACTIVITY}/3kabc")).placeOrNull())
        assertNull(FacetFeature.Mention(bob).placeOrNull())
        assertNull(FacetFeature.Unknown(JsonObject(mapOf($$"$type" to JsonPrimitive("com.example#place")))).placeOrNull())
        val broken = mapOf($$"$type" to JsonPrimitive("${Nsid.RICHTEXT_FACET}#place"), "uri" to JsonPrimitive(3))
        assertNull(FacetFeature.Unknown(JsonObject(broken)).placeOrNull())
    }

    @Test
    fun `a mention policy is written as chosen and left out when never chosen`() {
        val chosen = AtJson.encodeToJsonElement(ProfileRecord.serializer(), ProfileRecord(mentionPolicy = MentionPolicy.MUTUALS))
        assertEquals(JsonPrimitive("mutuals"), chosen.jsonObject["mentionPolicy"])
        assertFalse("mentionPolicy" in AtJson.encodeToJsonElement(ProfileRecord.serializer(), ProfileRecord()).jsonObject)
    }
}
