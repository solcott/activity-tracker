package io.github.solcott.activitytracker.app

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import app.cash.turbine.ReceiveTurbine
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.comments.CommentsScreenState
import io.github.solcott.activitytracker.app.interactions.CommentEvent
import io.github.solcott.activitytracker.app.mentions.MentionEvent
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.segment.PathScreen
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.CommentRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest

/** Mentions in a comment (feed/comments, feed/mentions): offered, sent, put back, and opened. */
class CommentMentionsTest : CommentsTestBase() {
    private val trail = "at://did:plc:importer/${Nsid.FEED_PATH}/wiggly"

    private fun suggesting(vararg people: String) = """{"people":[${people.joinToString(",")}],"places":[]}"""

    private fun suggested(account: String, within: String) = """{"account":$account,"within":"$within"}"""

    /** Types [text] and picks [key] from the list it opens. */
    private suspend fun ReceiveTurbine<CommentsScreenState>.pick(text: String, key: String): LoadedComments {
        val loaded = awaitLoaded()
        loaded.draftComment.setTextAndPlaceCursorAtEnd(text)
        awaitUntil { it.page()?.mentions?.open == true }.page()!!.mentions.eventSink(MentionEvent.Pick(key))
        return awaitUntil { it.page()?.mentions?.let { m -> !m.open && m.draft.links.isNotEmpty() } == true }.page()!!
    }

    @Test
    fun aPickedMentionIsSentWithTheCommentForItsAudienceAndShowsAtOnce() = runTest {
        visibility = "followers"
        mentionsFromAppView = suggesting(suggested(carol, "followers"))
        val r = repos()
        commentsOf(r) {
            val picked = pick("  Été @car", "did:plc:carol")
            assertEquals(listOf<Pair<String?, String?>>(activityUri to "car"), mentionRequests)
            picked.eventSink(CommentEvent.Send)
            val sent = awaitUntil { it.page()?.sentComments?.isNotEmpty() == true }.page()!!.sentComments.single()
            assertEquals("Été @carol.test", sent.text)
            assertEquals(MentionText.of(sent.text, sent.facets).links.map { it.start to it.target }, listOf(4 to "did:plc:carol"))
            val (space, json) = r.awaitQueued(Nsid.FEED_COMMENT).single()
            assertEquals("interactions", space)
            val record = AtJson.decodeFromString(CommentRecord.serializer(), json)
            assertEquals(6 to 17, record.facets!!.single().index.let { it.byteStart to it.byteEnd }, "bytes of the trimmed text")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aCommentWithoutMentionsHasNoFacets() = runTest {
        val r = repos()
        commentsOf(r) {
            val loaded = awaitLoaded()
            loaded.draftComment.setTextAndPlaceCursorAtEnd("@carol.test ")
            loaded.eventSink(CommentEvent.Send)
            assertEquals(false, "facets" in r.awaitQueued(Nsid.FEED_COMMENT).single().second)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRefusedCommentComesBackWithItsMentions() = runTest {
        visibility = "followers"
        mentionsFromAppView = suggesting(suggested(carol, "followers"))
        val r = repos(scope = "${AppScopes.DEFAULT_SCOPE}&collection=${Nsid.FEED_ACTIVITY}&collection=${Nsid.FEED_LIKE}")
        commentsOf(r) {
            pick("Nice @car", "did:plc:carol").eventSink(CommentEvent.Send)
            val refused = awaitUntil { it.page()?.commentError != null && it.page()?.mentions?.draft?.links?.isNotEmpty() == true }.page()!!
            assertEquals("Nice @carol.test ", refused.draftComment.text.toString())
            assertEquals("did:plc:carol", refused.mentions.draft.links.single().target)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theLineAboveTheFieldFollowsTheCommentAnswered() = runTest {
        commentsFromAppView = listOf(comment(bob, "did:plc:bob", "3kc1", audience = "mutuals"))
        mentionsFromAppView = suggesting(suggested(carol, "followers"))
        val r = repos()
        commentsOf(r) {
            awaitUntil { it.page()?.comments?.items?.isNotEmpty() == true }.page()!!.draftComment.setTextAndPlaceCursorAtEnd("@car")
            awaitUntil { it.page()?.mentions?.open == true }.page()!!.mentions.eventSink(MentionEvent.Pick("did:plc:carol"))
            val picked = awaitUntil { it.page()?.mentions?.draft?.links?.isNotEmpty() == true }.page()!!
            assertNull(picked.mentions.unseen, "the ride is public")
            picked.eventSink(CommentEvent.ReplyTo(AtUri("at://did:plc:bob/${Nsid.FEED_COMMENT}/3kc1")))
            val answering = awaitUntil { it.page()?.mentions?.unseen != null }.page()!!
            assertEquals(
                AppText.sentences(
                    listOf(
                        AppText.named("mention_unseen_one", AppText.named("handle_format", AppText.written("carol.test"))),
                        AppText.named("mention_seen_mutuals", AppText.written("Bob")),
                    ),
                ),
                answering.mentions.unseen,
            )
            answering.eventSink(CommentEvent.CancelReply)
            awaitUntil { it.page()?.mentions?.unseen == null }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aListThatCannotBeLoadedSaysNothing() = runTest {
        mentionsFromAppView = null
        val r = repos()
        commentsOf(r) {
            val loaded = awaitLoaded()
            loaded.draftComment.setTextAndPlaceCursorAtEnd("@bo")
            testScheduler.advanceTimeBy(1_000)
            loaded.eventSink(CommentEvent.Send)
            val sent = awaitUntil { it.page()?.sentComments?.isNotEmpty() == true }.page()!!
            assertEquals("@bo", sent.sentComments.single().text)
            assertNull(sent.commentError)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aMentionOpensItsPage() = runTest {
        val navigator = FakeNavigator(screen)
        presenterTestOf(presenterOf(repos(), navigator = navigator)) {
            val loaded = awaitLoaded()
            loaded.eventSink(CommentEvent.OpenMention("did:plc:carol"))
            assertEquals(ProfileScreen("did:plc:carol"), navigator.awaitNextScreen())
            loaded.eventSink(CommentEvent.OpenMention(trail))
            assertEquals(PathScreen(trail), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
