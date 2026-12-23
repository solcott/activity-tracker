package io.github.solcott.activitytracker.data

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.ActivityEdit
import io.github.solcott.activitytracker.data.activity.BlueskyPosting
import io.github.solcott.activitytracker.data.activity.LinkCard
import io.github.solcott.activitytracker.data.activity.LinkCardImage
import io.github.solcott.activitytracker.data.activity.LinkCards
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.BskyExternalEmbed
import io.github.solcott.activitytracker.lexicon.app.BskyPostRecord
import io.github.solcott.activitytracker.lexicon.app.FacetFeature
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** Posting a Public activity to Bluesky through the outbox, and deleting the post (feed/bluesky-cross-post), against the fake PDS. */
class BlueskyPostTest {
    private val pds = FakeAthletePds()
    private val did = pds.did
    private val repo = pds.repo
    private val link = "https://activitytracker.test/profile/$did/activity/x"
    private val image = LinkCardImage(byteArrayOf(1, 2, 3), "image/png")
    private val card = LinkCard(link, "Lunch ride", "12.4 km · 41 min", image)

    private fun draft(choice: VisibilityChoice = VisibilityChoice.PUBLIC) =
        ActivityDraft(
                type = ActivityType(Sport.RIDE),
                title = "Lunch ride",
                description = null,
                startedAt = Instant.parse("2026-12-08T13:12:00Z"),
                elapsed = 30.minutes,
            )
            .withVisibility(choice)

    private fun activity(rkey: String, place: String = repo): ActivityRecord? =
        pds.stored[place]?.get("${Nsid.FEED_ACTIVITY}/$rkey")?.let { AtJson.decodeFromJsonElement(ActivityRecord.serializer(), it) }

    private fun post(uri: AtUri): BskyPostRecord? =
        pds.stored[repo]?.get("${Nsid.BSKY_FEED_POST}/${uri.rkey}")?.let { AtJson.decodeFromJsonElement(BskyPostRecord.serializer(), it) }

    /** The activity as the AppView would serve it, from [record] (the record before the post, by default: a stale view). */
    private fun view(uri: AtUri, record: ActivityRecord, visibility: String = Visibility.PUBLIC) =
        ActivityView(
            uri = uri,
            cid = Cid("bafyrecx"),
            author = ProfileViewBasic(did = did, handle = Handle("alice.test")),
            record = record,
            likeCount = 0,
            commentCount = 0,
            indexedAt = Clock.System.now(),
            visibility = visibility,
        )

    private fun postPuts() = pds.writes.count { it.startsWith("put $repo ${Nsid.BSKY_FEED_POST}/") }

    @Test
    fun aPublicActivityIsPostedWithItsCardAndTheActivityNamesThePost() = runTest {
        val s = pds.session()
        val rkey = s.activities.publish(draft()).rkey!!

        val uri = s.blueskyPosts.queue(rkey, "Lunch ride $link", card, language = "en-US")
        s.outbox.drain()

        val post = assertNotNull(post(uri))
        assertEquals("Lunch ride $link", post.text)
        assertEquals(listOf("en-US"), post.langs)
        val facet = post.facets.orEmpty().single()
        assertEquals(11, facet.index.byteStart)
        assertEquals(FacetFeature.Link(link), facet.features.single())
        val external = (post.embed as BskyExternalEmbed).external
        assertEquals(link, external.uri)
        assertEquals("Lunch ride", external.title)
        assertNotNull(external.thumb, "the card's image, uploaded")
        val ref = assertNotNull(activity(rkey)?.blueskyPost)
        assertEquals(uri, ref.uri)
        assertEquals(pds.cidOf(pds.stored[repo]?.get("${Nsid.BSKY_FEED_POST}/${uri.rkey}")), ref.cid.value)
        assertTrue(s.db.outbox().pending(did.value).isEmpty())
    }

    @Test
    fun aCardWithoutAnImageUploadsNothing() = runTest {
        val s = pds.session()
        val rkey = s.activities.publish(draft()).rkey!!
        val uploadsBefore = pds.uploads

        val uri = s.blueskyPosts.queue(rkey, "Out today", card.copy(image = null), language = null)
        s.outbox.drain()

        val post = assertNotNull(post(uri))
        assertNull((post.embed as BskyExternalEmbed).external.thumb)
        assertNull(post.facets, "the athlete removed the link")
        assertEquals(uploadsBefore, pds.uploads)
    }

    @Test
    fun aReplayAfterThePostWasWrittenFinishesWithoutPostingTwice() = runTest {
        val s = pds.session()
        val rkey = s.activities.publish(draft()).rkey!!
        val uri = s.blueskyPosts.queue(rkey, "Lunch ride $link", card, language = null)
        pds.failPutsOf = Nsid.FEED_ACTIVITY
        pds.failPutsStatus = HttpStatusCode.InternalServerError

        s.outbox.drain()
        assertNotNull(post(uri), "the post is written before the activity")
        assertNull(activity(rkey)?.blueskyPost)

        pds.failPutsOf = null
        s.outbox.drain()

        assertEquals(uri, activity(rkey)?.blueskyPost?.uri)
        assertEquals(1, postPuts(), "one post")
    }

    @Test
    fun aReplayAfterTheUploadPostsOnce() = runTest {
        val s = pds.session()
        val rkey = s.activities.publish(draft()).rkey!!
        val uri = s.blueskyPosts.queue(rkey, "Lunch ride $link", card, language = null)
        pds.failPutsOf = Nsid.BSKY_FEED_POST
        pds.failPutsStatus = HttpStatusCode.InternalServerError

        s.outbox.drain()
        assertNull(post(uri))

        pds.failPutsOf = null
        s.outbox.drain()

        assertNotNull(assertNotNull(post(uri)).let { (it.embed as BskyExternalEmbed).external.thumb })
        assertEquals(uri, activity(rkey)?.blueskyPost?.uri)
        assertEquals(1, postPuts())
    }

    @Test
    fun anActivityNoLongerPublicIsNeverPosted() = runTest {
        val s = pds.session()
        val rkey = s.activities.publish(draft(VisibilityChoice(Visibility.FOLLOWERS))).rkey!!

        val uri = s.blueskyPosts.queue(rkey, "Lunch ride $link", card, language = null)
        s.outbox.drain()

        assertNull(post(uri))
        assertEquals(0, postPuts())
        assertNull(activity(rkey, Visibility.FOLLOWERS)?.blueskyPost)
    }

    @Test
    fun deletingThePostClearsTheActivitysRefAndAReplayFinishes() = runTest {
        val s = pds.session()
        val rkey = s.activities.publish(draft()).rkey!!
        val uri = s.blueskyPosts.queue(rkey, "Lunch ride $link", card, language = null)
        s.outbox.drain()

        s.blueskyDeletes.queue(rkey, uri)
        pds.failPutsOf = Nsid.FEED_ACTIVITY
        pds.failPutsStatus = HttpStatusCode.InternalServerError
        s.outbox.drain()
        assertNull(post(uri), "the post goes first")
        assertNotNull(activity(rkey)?.blueskyPost)

        pds.failPutsOf = null
        s.outbox.drain()

        assertNull(activity(rkey)?.blueskyPost)
        assertEquals("Lunch ride", activity(rkey)?.title, "the rest of the record kept")
        assertTrue(s.db.outbox().pending(did.value).isEmpty())
    }

    @Test
    fun anEditAndANarrowingKeepThePost() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft())
        val rkey = uri.rkey!!
        val before = assertNotNull(activity(rkey))
        val post = s.blueskyPosts.queue(rkey, "Lunch ride $link", card, language = null)
        s.outbox.drain()

        s.manager.edit(view(uri, before), ActivityEdit(title = "Hill repeats", description = "", diveSite = null, media = emptyList()))
        s.outbox.drain()
        assertEquals("Hill repeats", activity(rkey)?.title)
        assertEquals(post, activity(rkey)?.blueskyPost?.uri, "kept through an edit")

        s.manager.setVisibility(view(uri, assertNotNull(activity(rkey))), VisibilityChoice(Visibility.FOLLOWERS))
        s.outbox.drain()

        assertNull(activity(rkey), "no longer in the repo")
        assertEquals(post, activity(rkey, Visibility.FOLLOWERS)?.blueskyPost?.uri, "kept through a narrowing")
        assertNotNull(post(post), "the post stays until the athlete deletes it")
    }

    @Test
    fun deletingThePostOfANarrowedActivityClearsItWhereItIsNow() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft())
        val rkey = uri.rkey!!
        val post = s.blueskyPosts.queue(rkey, "Lunch ride $link", card, language = null)
        s.outbox.drain()
        s.manager.setVisibility(view(uri, assertNotNull(activity(rkey))), VisibilityChoice(Visibility.FOLLOWERS))
        s.outbox.drain()

        s.blueskyDeletes.queue(rkey, post)
        s.outbox.drain()

        assertNull(post(post))
        val narrowed = assertNotNull(activity(rkey, Visibility.FOLLOWERS))
        assertNull(narrowed.blueskyPost)
    }

    @Test
    fun anEditQueuedBehindAWaitingPostKeepsIt() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft())
        val rkey = uri.rkey!!
        val before = assertNotNull(activity(rkey))
        pds.failPutsOf = Nsid.BSKY_FEED_POST
        pds.failPutsStatus = HttpStatusCode.InternalServerError
        val post = s.blueskyPosts.queue(rkey, "Lunch ride $link", card, language = null)
        s.outbox.drain()

        // Built from the record before the post, queued behind it.
        s.manager.edit(view(uri, before), ActivityEdit(title = "Hill repeats", description = "", diveSite = null, media = emptyList()))
        pds.failPutsOf = null
        s.outbox.drain()

        assertEquals("Hill repeats", activity(rkey)?.title)
        assertEquals(post, activity(rkey)?.blueskyPost?.uri)
        assertEquals(1, postPuts())
        assertTrue(s.db.outbox().pending(did.value).isEmpty())
    }

    @Test
    fun aRewriteAfterAQueuedDeleteDoesNotPostAgain() = runTest {
        val s = pds.session()
        val rkey = s.activities.publish(draft()).rkey!!
        pds.pdsUnreachable = true
        val post = s.blueskyPosts.queue(rkey, "Lunch ride $link", card, language = null)
        s.blueskyDeletes.queue(rkey, post)
        s.blueskyPosts.relinkAfterRewrite(rkey)
        pds.pdsUnreachable = false
        s.outbox.drain()

        assertNull(post(post), "the athlete deleted it")
        assertNull(activity(rkey)?.blueskyPost)
        assertTrue(s.db.outbox().pending(did.value).isEmpty())
    }

    private fun posting(s: FakeAthletePds.Session) =
        BlueskyPosting(
            s.clients,
            LinkCards(HttpClient(MockEngine { respondError(HttpStatusCode.NotFound) }), Logger),
            s.blueskyPosts,
            s.blueskyDeletes,
        )

    @Test
    fun aPostDeletedInBlueskyIsForgottenAndTheActivityCanBePostedAgain() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft())
        val rkey = uri.rkey!!
        val post = s.blueskyPosts.queue(rkey, "Lunch ride $link", card, language = null)
        s.outbox.drain()
        val posting = posting(s)
        val view = view(uri, assertNotNull(activity(rkey)))

        posting.checkStillPosted(view)
        assertEquals(post, posting.postOf(view, posting.changes.value), "still there")

        pds.stored.getValue(repo).remove("${Nsid.BSKY_FEED_POST}/${post.rkey}")
        posting.checkStillPosted(view)
        assertNull(posting.postOf(view, posting.changes.value))

        val again = posting.post(uri, "Again $link", card)
        s.outbox.drain()
        assertEquals(again, activity(rkey)?.blueskyPost?.uri, "the new post replaces the gone one's name")
    }

    @Test
    fun aPostStillQueuedIsNotTakenForDeleted() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft())
        pds.failPutsOf = Nsid.BSKY_FEED_POST
        pds.failPutsStatus = HttpStatusCode.InternalServerError
        val posting = posting(s)
        val post = posting.post(uri, "Lunch ride $link", card)
        val view = view(uri, assertNotNull(activity(uri.rkey!!)))

        posting.checkStillPosted(view)

        assertEquals(post, posting.postOf(view, posting.changes.value))
    }

    @Test
    fun aPostLeftQueuedByAnEarlierRunIsKnownAndStaysKnownOnceSent() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft())
        val served = view(uri, assertNotNull(activity(uri.rkey!!)))
        val post = posting(s).post(uri, "Lunch ride $link", card)

        // The app restarts: a new instance over the same outbox.
        val restarted = posting(s)
        assertEquals(post, restarted.postOf(served, restarted.knownChanges.first()))

        s.outbox.drain()
        assertEquals(post, restarted.postOf(served, restarted.changes.value), "the AppView's view is still from before the post")
        assertEquals(1, postPuts())
    }

    @Test
    fun aDeleteLeftQueuedByAnEarlierRunIsKnownUnlessPostedAgainSince() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft())
        val first = posting(s)
        val post = first.post(uri, "Lunch ride $link", card)
        s.outbox.drain()
        val served = view(uri, assertNotNull(activity(uri.rkey!!)))
        first.delete(uri, post)

        val restarted = posting(s)
        assertNull(restarted.postOf(served, restarted.knownChanges.first()))

        val again = restarted.post(uri, "Again $link", card)
        val restartedAgain = posting(s)
        assertEquals(again, restartedAgain.postOf(served, restartedAgain.knownChanges.first()))
    }

    @Test
    fun onlyASessionGrantedThePostScopeMayDelete() = runTest {
        assertTrue(posting(pds.session("atproto ${AppScopes.BSKY_POST_SCOPE}")).canDelete)
        assertFalse(posting(pds.session("atproto repo:${Nsid.FEED_ACTIVITY}")).canDelete)
    }
}
