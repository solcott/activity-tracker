package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.activity.clubDiscussionSpace
import io.github.solcott.activitytracker.data.feedstate.InteractionSubject
import io.github.solcott.activitytracker.data.feedstate.asSubject
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.ClubThreadView
import io.github.solcott.activitytracker.lexicon.app.CommentView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Comments and likes on club discussion threads (clubs/club-discussions "Comments and likes on threads"): into the member's copy of the
 * club's discussion space, with no audience, never their repo or `interactions` space.
 */
class ClubThreadInteractionsTest {
    private val pds = FakeAthletePds()
    private val writes = pds.writes
    private val club = Did("did:plc:club")
    private val bob = Did("did:plc:bob")
    private val space = clubDiscussionSpace(club).value
    private val at = Instant.parse("2026-12-01T10:00:00Z")

    private val thread =
        ClubThreadView(
            uri = AtUri.of(bob, Nsid.CLUB_THREAD, "3kthread"),
            cid = Cid("bafythread"),
            club = club,
            author = ProfileViewBasic(did = bob, handle = Handle("bob.test")),
            title = "Saturday dawn patrol?",
            createdAt = at,
            indexedAt = at,
            lastActivity = at,
        )

    private val bobsComment =
        CommentView(
            AtUri.of(bob, Nsid.FEED_COMMENT, "3kbobc"),
            cid = Cid("bafybobc"),
            author = ProfileViewBasic(did = bob, handle = Handle("bob.test")),
            text = "I'm in",
            createdAt = at,
        )

    @Test
    fun aCommentOnAThreadGoesIntoTheDiscussionSpaceWithNoAudienceAndCountsAtOnce() = runTest {
        val s = pds.session()
        val uri = s.activities.comment(thread.asSubject(), " I'm in ")
        assertEquals(listOf("put $space ${Nsid.FEED_COMMENT}/${uri.rkey}"), writes)
        val record = pds.stored.getValue(space).getValue("${Nsid.FEED_COMMENT}/${uri.rkey}")
        assertNull(record["audience"], "the club's read rule decides who sees it")
        assertEquals(thread.uri.value, record.getValue("subject").jsonObject.getValue("uri").jsonPrimitive.content)
        assertEquals(1, s.feed.localComments.delta(thread.uri))
    }

    @Test
    fun aReplyUnderAThreadGoesThereToo() = runTest {
        val s = pds.session()
        val uri = s.activities.comment(thread.asSubject(), "Count me in", replyTo = bobsComment)
        val record = pds.stored.getValue(space).getValue("${Nsid.FEED_COMMENT}/${uri.rkey}")
        assertNull(record["audience"])
        assertEquals(
            bobsComment.uri.value,
            record.getValue("reply").jsonObject.getValue("parent").jsonObject["uri"]?.jsonPrimitive?.content,
        )
    }

    @Test
    fun deletingACommentOnAThreadDeletesItFromTheSpaceOnly() = runTest {
        val s = pds.session()
        val uri = s.activities.comment(thread.asSubject(), "Oops")
        writes.clear()
        s.activities.deleteComment(thread.asSubject(), uri)
        assertEquals(listOf("delete $space ${Nsid.FEED_COMMENT}/${uri.rkey}"), writes)
    }

    @Test
    fun likesOnAThreadAndOnItsCommentsGoIntoTheSpaceAndUnlikingDeletesThere() = runTest {
        val s = pds.session()
        s.activities.toggleLike(thread.asSubject())
        s.activities.toggleLike(bobsComment.asSubject(thread.asSubject()))
        assertEquals(2, writes.size)
        writes.forEach { assertTrue(it.startsWith("put $space ${Nsid.FEED_LIKE}/"), it) }
        val rkey = writes.first().substringAfterLast('/')

        writes.clear()
        s.activities.toggleLike(thread.asSubject())
        assertEquals(listOf("delete $space ${Nsid.FEED_LIKE}/$rkey"), writes, "neither the repo nor the interactions space")
    }

    @Test
    fun aSessionFromBeforeDiscussionsIsRefusedBeforeAnythingChanges() = runTest {
        val s = pds.session(scope = OAuthClientConfig.DEFAULT_SCOPE.replace("${OAuthClientConfig.CLUB_DISCUSSION_SCOPE} ", ""))
        val comment = assertFailsWith<XrpcException> { s.activities.comment(thread.asSubject(), "I'm in") }
        assertEquals(SpaceErrors.SCOPE_MISSING, comment.error)
        val like = assertFailsWith<XrpcException> { s.activities.toggleLike(thread.asSubject()) }
        assertEquals(SpaceErrors.SCOPE_MISSING, like.error)
        assertEquals(emptyList(), writes)
        assertEquals(0, s.feed.localComments.delta(thread.uri))
        assertFalse(thread.uri.value in s.feed.likeOverrides.value)
    }

    @Test
    fun theThreadsAuthorCantHideCommentsOnIt() = runTest {
        val s = pds.session()
        val own =
            thread.copy(
                uri = AtUri.of(pds.did, Nsid.CLUB_THREAD, "3kmine"),
                author = ProfileViewBasic(did = pds.did, handle = Handle("alice.test")),
            )
        assertFalse(s.activities.setCommentHidden(own.asSubject(), bobsComment, hidden = true))
        assertEquals(emptyList(), writes)
    }

    @Test
    fun activityAndPostCommentsStillGoToTheRepoOrTheInteractionsSpace() = runTest {
        val s = pds.session()
        val activity = InteractionSubject(AtUri.of(bob, Nsid.FEED_ACTIVITY, "3kact"), Cid("bafyact"), bob, Visibility.PUBLIC)
        val post = InteractionSubject(AtUri.of(bob, Nsid.FEED_POST, "3kpost"), Cid("bafypost"), bob, Visibility.FOLLOWERS)
        val onActivity = s.activities.comment(activity, "Nice")
        val onPost = s.activities.comment(post, "Agreed")
        s.activities.toggleLike(post)
        assertEquals(
            listOf(
                "put ${pds.repo} ${Nsid.FEED_COMMENT}/${onActivity.rkey}",
                "put ${AthleteSpace.INTERACTIONS} ${Nsid.FEED_COMMENT}/${onPost.rkey}",
            ),
            writes.take(2),
        )
        assertTrue(writes.last().startsWith("put ${AthleteSpace.INTERACTIONS} ${Nsid.FEED_LIKE}/"), writes.last())
        assertTrue(writes.none { space in it })
    }
}
