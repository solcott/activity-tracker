package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.CommentHideRecord
import io.github.solcott.activitytracker.lexicon.app.CommentRecord
import io.github.solcott.activitytracker.lexicon.app.LikeRecord
import io.github.solcott.activitytracker.lexicon.app.ReplyRef
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The feed's like, comment and comment hide records (generated, feed/likes, feed/comments). */
class FeedSocialRecordsTest {
    @Test
    fun likeRecordCarriesItsTypeAndRoundTrips() {
        val subject = StrongRef(AtUri("at://did:plc:bob/${Nsid.FEED_ACTIVITY}/3kact"), Cid("bafy3kact"))
        val like = LikeRecord(subject, createdAt = Instant.parse("2026-10-14T09:00:00Z"))
        val json = AtJson.encodeToJsonElement(LikeRecord.serializer(), like).jsonObject
        assertEquals("app.activitytracker.feed.like", json["\$type"]?.jsonPrimitive?.content)
        assertEquals(like, AtJson.decodeFromJsonElement(LikeRecord.serializer(), json))
    }

    @Test
    fun commentRecordAudienceIsOptional() {
        val subject = StrongRef(AtUri("at://did:plc:bob/${Nsid.FEED_ACTIVITY}/3kact"), Cid("bafy3kact"))
        val public = CommentRecord(subject, text = "Nice!", createdAt = Instant.parse("2026-10-14T09:00:00Z"))
        val publicJson = AtJson.encodeToJsonElement(CommentRecord.serializer(), public).jsonObject
        assertEquals(Nsid.FEED_COMMENT, publicJson["\$type"]?.jsonPrimitive?.content)
        assertFalse("audience" in publicJson)
        assertEquals(public, AtJson.decodeFromJsonElement(CommentRecord.serializer(), publicJson))
        val followers = public.copy(audience = Visibility.FOLLOWERS)
        val followersJson = AtJson.encodeToJsonElement(CommentRecord.serializer(), followers).jsonObject
        assertEquals(Visibility.FOLLOWERS, followersJson["audience"]?.jsonPrimitive?.content)
        assertEquals(followers, AtJson.decodeFromJsonElement(CommentRecord.serializer(), followersJson))
    }

    @Test
    fun commentRecordReplyRoundTrips() {
        val subject = StrongRef(AtUri("at://did:plc:alice/${Nsid.FEED_ACTIVITY}/3kact"), Cid("bafy3kact"))
        val root = StrongRef(AtUri("at://did:plc:bob/${Nsid.FEED_COMMENT}/3kroot"), Cid("bafy3kroot"))
        val parent = StrongRef(AtUri("at://did:plc:carol/${Nsid.FEED_COMMENT}/3kparent"), Cid("bafy3kparent"))
        val reply =
            CommentRecord(
                subject,
                text = "Agreed",
                createdAt = Instant.parse("2026-10-14T09:00:00Z"),
                reply = ReplyRef(root, parent = parent),
            )
        val json = AtJson.encodeToJsonElement(CommentRecord.serializer(), reply).jsonObject
        val replyJson = json["reply"]?.jsonObject
        assertEquals(root.uri.value, replyJson?.get("root")?.jsonObject?.get("uri")?.jsonPrimitive?.content)
        assertEquals(parent.cid.value, replyJson?.get("parent")?.jsonObject?.get("cid")?.jsonPrimitive?.content)
        assertEquals(reply, AtJson.decodeFromJsonElement(CommentRecord.serializer(), json))
    }

    @Test
    fun commentRecordWithoutReplyIsTopLevel() {
        val json =
            """{"${'$'}type":"${Nsid.FEED_COMMENT}","subject":{"uri":"at://did:plc:alice/${Nsid.FEED_ACTIVITY}/3kact","cid":"bafy"},""" +
                """"text":"Hi","createdAt":"2026-10-14T09:00:00Z"}"""
        val record = AtJson.decodeFromString(CommentRecord.serializer(), json)
        assertNull(record.reply)
        assertFalse("reply" in AtJson.encodeToJsonElement(CommentRecord.serializer(), record).jsonObject)
    }

    @Test
    fun commentHideRecordCarriesItsTypeAndRoundTrips() {
        val hide =
            CommentHideRecord(AtUri("at://did:plc:bob/${Nsid.FEED_COMMENT}/3kcom"), createdAt = Instant.parse("2026-10-14T09:00:00Z"))
        val json = AtJson.encodeToJsonElement(CommentHideRecord.serializer(), hide).jsonObject
        assertEquals(Nsid.FEED_COMMENT_HIDE, json["\$type"]?.jsonPrimitive?.content)
        assertEquals("at://did:plc:bob/${Nsid.FEED_COMMENT}/3kcom", json["subject"]?.jsonPrimitive?.content)
        assertEquals(hide, AtJson.decodeFromJsonElement(CommentHideRecord.serializer(), json))
        assertTrue(Nsid.FEED_COMMENT_HIDE in Nsid.indexedCollections)
    }
}
