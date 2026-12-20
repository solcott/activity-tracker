package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.ActivityMedia
import io.github.solcott.activitytracker.lexicon.app.ClubPinKind
import io.github.solcott.activitytracker.lexicon.app.ClubPinRecord
import io.github.solcott.activitytracker.lexicon.app.ClubThreadEmbed
import io.github.solcott.activitytracker.lexicon.app.ClubThreadEmbedView
import io.github.solcott.activitytracker.lexicon.app.ClubThreadRecord
import io.github.solcott.activitytracker.lexicon.app.ClubThreadView
import io.github.solcott.activitytracker.lexicon.app.FacetFeature
import io.github.solcott.activitytracker.lexicon.app.GetThread
import io.github.solcott.activitytracker.lexicon.app.GetThreads
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.atproto.BlobRef
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * `club.thread`, `club.pin`, `club.defs#threadView` and the discussion queries as `AtJson` writes and reads them (clubs/club-discussions).
 */
class ClubDiscussionSerializationTest {
    private val at = Instant.parse("2026-12-04T07:00:00Z")
    private val activity = StrongRef(AtUri("at://did:plc:alice/${Nsid.FEED_ACTIVITY}/3kabc"), Cid("bafyactivity"))
    private val thread = StrongRef(AtUri("at://did:plc:alice/${Nsid.CLUB_THREAD}/3kthread"), Cid("bafythread"))

    @Test
    fun threadRoundTrips() {
        val record =
            ClubThreadRecord(
                title = "Saturday dawn patrol?",
                createdAt = at,
                text = "Meet at the trailhead, see #dawnpatrol",
                facets =
                    listOf(
                        RichTextFacet(RichTextFacet.ByteSlice(27, 38), listOf(FacetFeature.Tag("dawnpatrol"))),
                        RichTextFacet(RichTextFacet.ByteSlice(0, 4), listOf(FacetFeature.Link("https://example.com/route"))),
                    ),
                images =
                    listOf(
                        ActivityMedia.Image(
                            BlobRef(ref = BlobRef.Link("bafyphoto"), mimeType = "image/webp", size = 1000),
                            alt = "The trailhead at dawn",
                        ),
                    ),
                embed = ClubThreadEmbed.Activity(activity),
            )
        val json = AtJson.encodeToJsonElement(ClubThreadRecord.serializer(), record).jsonObject
        assertEquals(Nsid.CLUB_THREAD, json["\$type"]?.jsonPrimitive?.content)
        assertEquals(ClubThreadEmbed.Activity.TYPE, json["embed"]!!.jsonObject["\$type"]?.jsonPrimitive?.content)
        assertEquals(record, AtJson.decodeFromJsonElement(ClubThreadRecord.serializer(), json))
    }

    @Test
    fun threadOmitsWhatItLacksAndKeepsUnknownFields() {
        val bare = ClubThreadRecord(title = "Kit swap", createdAt = at)
        val json = AtJson.encodeToJsonElement(ClubThreadRecord.serializer(), bare).jsonObject
        for (key in listOf("text", "facets", "images", "embed")) assertFalse(key in json, key)
        val text = """{"${'$'}type":"${Nsid.CLUB_THREAD}","title":"Kit swap","createdAt":"2026-12-04T07:00:00Z","poll":{"options":[]}}"""
        val decoded = AtJson.decodeFromString(ClubThreadRecord.serializer(), text)
        // A field another version wrote is kept, so an edit writes it back (data/outbox).
        assertEquals(bare, decoded.copy(unknownFields = JsonObject(emptyMap())))
        assertEquals(JsonObject(mapOf("options" to JsonArray(emptyList()))), decoded.unknownFields["poll"])
    }

    @Test
    fun embedMembersAndUnknownOnesSurviveARewrite() {
        for (embed in listOf(ClubThreadEmbed.Segment(activity), ClubThreadEmbed.Site(activity), ClubThreadEmbed.DiveSite(activity))) {
            val record = ClubThreadRecord(title = "Shared", createdAt = at, embed = embed)
            assertEquals(
                record,
                AtJson.decodeFromString(ClubThreadRecord.serializer(), AtJson.encodeToString(ClubThreadRecord.serializer(), record)),
            )
        }
        val text =
            """{"${'$'}type":"${Nsid.CLUB_THREAD}","title":"Route","createdAt":"2026-12-04T07:00:00Z",""" +
                """"embed":{"${'$'}type":"${Nsid.CLUB_THREAD}#route","route":"r1"},""" +
                """"facets":[{"index":{"byteStart":0,"byteEnd":5},"features":[{"${'$'}type":"app.bsky.richtext.facet#future","x":1}]}]}"""
        val decoded = AtJson.decodeFromString(ClubThreadRecord.serializer(), text)
        assertIs<ClubThreadEmbed.Unknown>(decoded.embed)
        assertIs<FacetFeature.Unknown>(decoded.facets!!.single().features.single())
        val rewritten = AtJson.encodeToJsonElement(ClubThreadRecord.serializer(), decoded).jsonObject
        assertEquals("r1", rewritten["embed"]!!.jsonObject["route"]?.jsonPrimitive?.content)
        assertEquals(decoded, AtJson.decodeFromJsonElement(ClubThreadRecord.serializer(), rewritten))
    }

    @Test
    fun mentionFacetUsesBlueskysType() {
        val json = AtJson.encodeToJsonElement(FacetFeature.serializer(), FacetFeature.Mention(Did("did:plc:bob"))).jsonObject
        assertEquals("app.bsky.richtext.facet#mention", json["\$type"]?.jsonPrimitive?.content)
        assertEquals("did:plc:bob", json["did"]?.jsonPrimitive?.content)
    }

    @Test
    fun pinRoundTrips() {
        val pin = ClubPinRecord(subject = thread, kind = ClubPinKind.ANNOUNCEMENT, createdAt = at)
        val json = AtJson.encodeToJsonElement(ClubPinRecord.serializer(), pin).jsonObject
        assertEquals(Nsid.CLUB_PIN, json["\$type"]?.jsonPrimitive?.content)
        assertEquals("announcement", json["kind"]?.jsonPrimitive?.content)
        assertEquals(pin, AtJson.decodeFromJsonElement(ClubPinRecord.serializer(), json))
    }

    @Test
    fun unknownPinKindDecodesAndReadsAsPin() {
        val text =
            """{"${'$'}type":"${Nsid.CLUB_PIN}","subject":{"uri":"${thread.uri}","cid":"${thread.cid}"},"kind":"sticky",""" +
                """"createdAt":"2026-12-04T07:00:00Z","note":"later"}"""
        val pin = AtJson.decodeFromString(ClubPinRecord.serializer(), text)
        assertEquals("sticky", pin.kind)
        assertEquals(ClubPinKind.PIN, ClubPinKind.of(pin.kind))
        assertEquals(ClubPinKind.ANNOUNCEMENT, ClubPinKind.of(ClubPinKind.ANNOUNCEMENT))
    }

    @Test
    fun discussionRecordsStayOffTheFirehoseButInTheCollectionList() {
        for (nsid in listOf(Nsid.CLUB_THREAD, Nsid.CLUB_PIN, Nsid.SPACE_CLUB_DISCUSSION)) assertFalse(nsid in Nsid.indexedCollections, nsid)
        assertTrue(Nsid.CLUB_THREAD in AppCollections.records)
        assertTrue(Nsid.CLUB_PIN in AppCollections.records)
        assertEquals("app.activitytracker.space.clubDiscussion", Nsid.SPACE_CLUB_DISCUSSION)
    }

    @Test
    fun queryDescriptorsNameTheirMethods() {
        assertEquals("app.activitytracker.club.getThreads", GetThreads.method.nsid)
        assertEquals("app.activitytracker.club.getThread", GetThread.method.nsid)
        val params = AtJson.encodeToJsonElement(GetThreads.Params.serializer(), GetThreads.Params(Did("did:plc:lonepeak"))).jsonObject
        assertEquals(setOf("club"), params.keys)
        assertEquals(
            thread.uri,
            AtJson.decodeFromString(GetThread.Params.serializer(), """{"uri":"${thread.uri}"}""").uri,
        )
    }

    @Test
    fun threadsPageDecodesEveryEmbedKind() {
        val author = """{"did":"did:plc:alice","handle":"alice.test"}"""
        fun view(rkey: String, extra: String) =
            """{"uri":"at://did:plc:alice/${Nsid.CLUB_THREAD}/$rkey","cid":"bafy$rkey","club":"did:plc:lonepeak","author":$author,""" +
                """"title":"T $rkey","createdAt":"2026-12-04T07:00:00Z","indexedAt":"2026-12-04T07:00:01Z",""" +
                """"lastActivity":"2026-12-04T08:00:00Z"$extra}"""
        val text =
            """{"cursor":"c1","threads":[""" +
                view(
                    "a",
                    ""","pin":"announcement","replyCount":3,"likeCount":2,"viewer":{"like":"at://did:plc:me/${Nsid.FEED_LIKE}/l1"}""",
                ) +
                "," +
                view(
                    "b",
                    ""","embed":{"${'$'}type":"${Nsid.CLUB_DEFS}#threadSegmentEmbed","segment":""" +
                        """{"uri":"at://did:plc:seg/${Nsid.FEED_SEGMENT}/s1","name":"Ghost","sport":"ride","distanceMeters":1200}}""",
                ) +
                "," +
                view(
                    "c",
                    ""","embed":{"${'$'}type":"${Nsid.CLUB_DEFS}#threadDiveSiteEmbed","diveSite":""" +
                        """{"uri":"at://did:plc:site/${Nsid.FEED_DIVE_SITE}/d1","name":"Blue Hole"}}""",
                ) +
                "," +
                view("d", ""","embed":{"${'$'}type":"${Nsid.CLUB_DEFS}#threadEmbedUnavailable"}""") +
                "," +
                view("e", ""","embed":{"${'$'}type":"${Nsid.CLUB_DEFS}#threadPollEmbed"}""") +
                "]}"
        val page = AtJson.decodeFromString(GetThreads.Output.serializer(), text)
        assertEquals("c1", page.cursor)
        val (a, b, c, d, e) = page.threads
        assertEquals(ClubPinKind.ANNOUNCEMENT, a.pin)
        assertEquals(3, a.replyCount)
        assertEquals(2, a.likeCount)
        assertEquals("l1", a.viewer?.like?.rkey)
        assertNull(a.embed)
        assertEquals("Ghost", assertIs<ClubThreadEmbedView.Segment>(b.embed).segment.name)
        assertEquals("Blue Hole", assertIs<ClubThreadEmbedView.DiveSite>(c.embed).diveSite.name)
        assertIs<ClubThreadEmbedView.Unavailable>(d.embed)
        assertIs<ClubThreadEmbedView.Unknown>(e.embed)
        val site =
            AtJson.decodeFromString(
                ClubThreadView.serializer(),
                view(
                    "f",
                    ""","embed":{"${'$'}type":"${Nsid.CLUB_DEFS}#threadSiteEmbed","site":""" +
                        """{"uri":"at://did:plc:site/${Nsid.FEED_SITE}/d1","kind":"dive","name":"Blue Hole"}}""",
                ),
            )
        val shared = assertIs<ClubThreadEmbedView.Site>(site.embed).site
        assertEquals(SiteKind.DIVE, shared.kind)
        assertEquals("Blue Hole", shared.name)
        assertNull(b.pin)
        assertEquals(0, b.replyCount)
        val reencoded = AtJson.encodeToString(GetThreads.Output.serializer(), page)
        assertEquals(page, AtJson.decodeFromString(GetThreads.Output.serializer(), reencoded))
    }
}
