package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.segments.SegmentJobs
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.GetTimeline
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.activities
import io.ktor.client.HttpClient
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals

/**
 * An activity rewritten only to add its picture's summaries (feed/effort-pictures) is no news: a new CID moves nothing in the feed, loses
 * no like or comment, tells nobody and matches no segment again.
 */
class QuietRewriteTest : TextMentionTestBase() {
    private val summaries = """"heartRateProfile":[90,120,0,150],"setCount":8,"""

    /** The activities on [viewer]'s timeline, in its order. */
    private suspend fun HttpClient.seen(viewer: String): List<ActivityView> =
        xrpcOk(GetTimeline.method, mapOf("limit" to "50"), viewer).activities

    private fun likes(by: String, subject: String) {
        val json = """{"subject":{"uri":"$subject","cid":"bafysubject"},"createdAt":"$START"}"""
        commit(by, Nsid.FEED_LIKE, "3kl", json)
    }

    @Test
    fun theFeedItsReactionsAndTheInboxStayAsTheyWere() = served {
        follow(bob, alice)
        follow(bob, carol)
        describes(alice, "3kold", "With @bob", mentionsIn("With @bob", bob), written = "$START")
        val ride = activityUri("3kold", alice)
        likes(bob, ride)
        says(carol, "3kc", on = ride, minute = 1)
        activity("3knew", did = alice, startedAt = "2026-10-14T20:00:00Z")
        val before = seen(bob)
        val inboxes = listOf(alice, bob).map { inbox(it).items.told() to unread(it) }

        at(60 * 24 * 3)
        describes(
            alice,
            "3kold",
            "With @bob",
            mentionsIn("With @bob", bob),
            minute = 60 * 24 * 3,
            written = "$START",
            extra = ""","heartRateProfile":[90,120,0,150],"setCount":8""",
        )

        val after = seen(bob)
        assertEquals(before.map { it.uri }, after.map { it.uri }, "nothing moves")
        val (old, new) = listOf(before, after).map { list -> list.single { it.uri == AtUri(ride) } }
        assertNotEquals(old.cid, new.cid, "it was rewritten")
        assertEquals(listOf(90, 120, 0, 150), new.record.heartRateProfile)
        assertEquals(old.record.createdAt, new.record.createdAt)
        assertEquals(1, new.likeCount)
        assertEquals(1, new.commentCount)
        assertEquals(old.viewer, new.viewer, "bob's like is still given")
        assertEquals(inboxes, listOf(alice, bob).map { inbox(it).items.told() to unread(it) }, "nothing is new in an Inbox")
    }

    @Test
    fun itsEffortsStayAndNoTrackIsMatchedAgain() {
        matching(true)
        segment("3ks")
        activity("3ka")
        track("3ka")
        match()
        val efforts = efforts()
        assertEquals(1, efforts.size)

        activity("3ka", extra = summaries)
        assertFalse(jobs().any { (kind) -> kind == SegmentJobs.TRACK }, "only its tiers are looked at again")
        match()
        assertEquals(efforts, efforts())
    }

    @Test
    fun aFollowersOnlyActivityIsAsQuiet() = served {
        follow(bob, alice)
        activity("3kfol", tier = Visibility.FOLLOWERS)
        val ride = activityUri("3kfol")
        spaceWrite(
            space(AthleteSpace.INTERACTIONS, bob),
            Nsid.FEED_LIKE,
            "3kl",
            """{"subject":{"uri":"$ride","cid":"bafysubject"},"createdAt":"$START"}""",
        )
        val before = seen(bob)
        at(60 * 24)
        activity("3kfol", tier = Visibility.FOLLOWERS, extra = summaries)
        val after = seen(bob)
        assertEquals(before.map { it.uri }, after.map { it.uri })
        assertEquals(before.map { it.likeCount }, after.map { it.likeCount })
        assertEquals(8, after.single { it.uri == AtUri(ride) }.record.setCount)
    }
}
