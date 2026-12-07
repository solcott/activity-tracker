package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.GetTimeline
import io.github.solcott.activitytracker.lexicon.app.ImportCardView
import io.github.solcott.activitytracker.lexicon.app.PostEmbedView
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.QuotedPost
import io.github.solcott.activitytracker.lexicon.app.ReasonRepost
import io.github.solcott.activitytracker.lexicon.app.RepostedPostView
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SportCount
import io.github.solcott.activitytracker.lexicon.app.TimelineItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Instant
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Every kind a timeline carries, now that `feed.defs` is generated (dev/lexicon-mirror). */
class TimelineSerializationTest {
    private val author = ProfileViewBasic(did = Did("did:plc:alice"), handle = Handle("alice.test"))
    private val at = Instant.parse("2026-11-01T12:00:00Z")
    private val activity =
        ActivityView(
            uri = AtUri("at://did:plc:alice/${Nsid.FEED_ACTIVITY}/3kabc"),
            cid = Cid("bafyreib"),
            author = author,
            record = ActivityRecord(sport = Sport.RIDE, startedAt = at, elapsedTime = 3600, createdAt = at),
            likeCount = 1,
            commentCount = 0,
            indexedAt = at,
        )
    private val card =
        ImportCardView(
            author = author,
            batch = "3m5abcdefghij",
            count = 2,
            earliestStartedAt = at,
            latestStartedAt = at,
            sports = listOf(SportCount(Sport.RUN, count = 2)),
            postedAt = at,
        )
    private val post =
        PostView(
            uri = AtUri("at://did:plc:alice/${Nsid.FEED_POST}/3kpost"),
            cid = Cid("bafyreip"),
            author = author,
            embed = PostEmbedView.Quote(QuotedPost.Unavailable(AtUri("at://did:plc:bob/${Nsid.FEED_POST}/3kgone"))),
            createdAt = at,
            indexedAt = at,
            text = "Quoting",
        )
    private val repost = RepostedPostView(post = post, reason = ReasonRepost(author, createdAt = at, others = 1))

    @Test
    fun everyKindAndAnUnknownOneRoundTripUnchanged() {
        val known =
            listOf(TimelineItem.Activity(activity), TimelineItem.ImportCard(card), TimelineItem.Post(post), TimelineItem.Repost(repost))
        val unknown = AtJson.parseToJsonElement("""{"${'$'}type":"${Nsid.FEED_DEFS}#somethingNew","x":1}""")
        val body = JsonObject(mapOf("feed" to JsonArray(known.map { AtJson.encodeToJsonElement(TimelineItem.serializer(), it) } + unknown)))

        val decoded = AtJson.decodeFromJsonElement(GetTimeline.Output.serializer(), body)
        assertEquals(known, decoded.feed.take(known.size))
        assertIs<TimelineItem.Unknown>(decoded.feed.last())
        assertEquals(body, AtJson.encodeToJsonElement(GetTimeline.Output.serializer(), decoded))
    }

    @Test
    fun activityViewWritesItsTypeAndReadsWithOrWithoutIt() {
        val json = AtJson.encodeToJsonElement(ActivityView.serializer(), activity).jsonObject
        assertEquals(ActivityView.TYPE, json["\$type"]?.jsonPrimitive?.content)
        assertEquals(activity, AtJson.decodeFromJsonElement(ActivityView.serializer(), json))
        assertEquals(activity, AtJson.decodeFromJsonElement(ActivityView.serializer(), JsonObject(json - "\$type")))
    }
}
