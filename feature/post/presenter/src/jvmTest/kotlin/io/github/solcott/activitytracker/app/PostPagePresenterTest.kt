package io.github.solcott.activitytracker.app

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.comments.CommentsScreen
import io.github.solcott.activitytracker.app.interactions.CommentsPreviewEvent
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.post.PostPage
import io.github.solcott.activitytracker.app.post.PostPageEvent
import io.github.solcott.activitytracker.app.post.PostPagePresenter
import io.github.solcott.activitytracker.app.post.PostPageScreen
import io.github.solcott.activitytracker.app.post.PostPageState
import io.github.solcott.activitytracker.app.post.PostQuotesScreen
import io.github.solcott.activitytracker.app.posts.PostCardContent
import io.github.solcott.activitytracker.app.posts.PostEvent
import io.github.solcott.activitytracker.app.posts.QuoteEvent
import io.github.solcott.activitytracker.app.posts.rememberPostEventSink
import io.github.solcott.activitytracker.app.posts.rememberQuoting
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.report.Reporting
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.moderation.ReportTarget
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.PostEmbedView
import io.github.solcott.activitytracker.lexicon.app.PostRecord
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.uistate.isLoading
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest

/** The post page's presenter (feed/post-page): loading the post, NotFound, retry, liking, reposting, its comments block, and quotes. */
class PostPagePresenterTest : ActivityTestBase() {
    private val postUri = "at://did:plc:bob/${Nsid.FEED_POST}/3kpost"
    private val screen = PostPageScreen(postUri)

    private fun post(visibility: String = "followers", liked: Boolean = false, author: String = bob) =
        """{"${'$'}type":"${Nsid.FEED_DEFS}#postView","uri":"$postUri","cid":"bafypost","author":$author,"text":"Why",""" +
            """"visibility":"$visibility","embed":{"${'$'}type":"${Nsid.FEED_DEFS}#postProposalEmbedView",""" +
            """"proposal":{"uri":"at://did:plc:bob/${Nsid.FEED_SEGMENT_NAME_PROPOSAL}/3kpost","cid":"bafyqxxx"},"name":"Wiggly Woods",""" +
            """"status":"open","openedAt":"2026-11-05T10:00:00Z","up":1,"down":0,""" +
            """"segment":{"uri":"at://did:plc:importer/${Nsid.FEED_SEGMENT}/osm-1","name":"Trail 214",""" +
            """"sport":"ride","distanceMeters":1200}},""" +
            """"createdAt":"2026-11-05T10:00:00Z","indexedAt":"2026-11-05T10:00:00Z",""" +
            """"likeCount":${if (liked) 1 else 0},"commentCount":${commentsFromAppView.size},""" +
            """"viewer":{${if (liked) """"like":"at://did:plc:alice/${Nsid.FEED_LIKE}/3klike"""" else ""}}}"""

    private fun presenterOf(r: Repos, navigator: FakeNavigator = FakeNavigator(screen)): @Composable () -> PostPageState = {
        PostPagePresenter(
            screen,
            navigator,
            r.feed,
            r.activities,
            r.profiles,
            r.names,
            r.blocks,
            r.reports,
            r.quotes,
            shareLinks = TEST_SHARE_LINKS,
            r.mentions,
        )
    }

    private suspend fun app.cash.turbine.ReceiveTurbine<PostPageState>.awaitPage(done: (PostPage) -> Boolean = { true }): PostPage =
        awaitUntil { state -> state.content.data?.let(done) == true }.content.data!!

    /**
     * The queued writes of [collection], once there are any: a post shows its repost or quote before the write is queued, so the test waits
     * for the outbox rather than reading it the moment the page changes.
     */
    private suspend fun Repos.queued(collection: String) =
        db.outbox()
            .count(alice.value)
            .map { _ ->
                db.outbox()
                    .pending(alice.value)
                    .filter { it.collection == collection }
                    .map { it.space?.substringAfterLast('/') to it.recordJson.orEmpty() }
            }
            .first { it.isNotEmpty() }

    @Test
    fun loadsThePostWithItsComments() = runTest {
        commentsFromAppView = listOf(comment(carol, "did:plc:carol", "3kc1"))
        postFromAppView = post()
        val r = repos()
        presenterTestOf(presenterOf(r)) {
            val page = awaitPage { it.comments.rows.isNotEmpty() }
            assertEquals("Why", page.post.text)
            assertEquals(1, page.post.commentCount)
            assertEquals(1, page.comments.count)
            assertEquals(commentUri("did:plc:carol", "3kc1"), page.comments.rows.single().key)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aPostThatIsntServedIsNotFoundAndARetryLoadsIt() = runTest {
        val r = repos()
        presenterTestOf(presenterOf(r)) {
            val missing = awaitUntil { it.notFound }
            postFromAppView = post()
            missing.eventSink(PostPageEvent.Retry)
            awaitPage()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun likingAFollowersPostQueuesItInTheInteractionsSpaceAndShowsAtOnce() = runTest {
        postFromAppView = post()
        val r = repos()
        presenterTestOf(presenterOf(r)) {
            val state = awaitUntil { it.content.data != null }
            state.eventSink(PostPageEvent.Post(PostEvent.Like(state.content.data!!.post)))
            val liked = awaitPage { it.post.viewer?.like != null }
            assertEquals(1, liked.post.likeCount)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun repostingAFollowersPostQueuesItInTheInteractionsSpaceAndShowsAtOnce() = runTest {
        postFromAppView = post()
        val r = repos()
        presenterTestOf(presenterOf(r)) {
            val state = awaitUntil { it.content.data != null }
            val post = state.content.data!!.post
            // A double tap reposts once (undoing is core-data's PostRepostsTest).
            state.eventSink(PostPageEvent.Post(PostEvent.Repost(post)))
            state.eventSink(PostPageEvent.Post(PostEvent.Repost(post)))
            val reposted = awaitPage { it.post.viewer?.repost != null }
            assertEquals(1, reposted.post.repostCount)
            val queued = r.queued(Nsid.FEED_REPOST).single()
            assertEquals("interactions", queued.first)
            assertTrue(postUri in queued.second)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theRepostersListShowsTheViewerAtOnceAfterTheyRepost() = runTest {
        postFromAppView = post()
        repostsFromAppView = listOf(carol)
        val r = repos()
        presenterTestOf(presenterOf(r)) {
            val state = awaitUntil { it.content.data != null }
            state.eventSink(PostPageEvent.Post(PostEvent.Repost(state.content.data!!.post)))
            awaitPage { it.post.viewer?.repost != null }
            state.eventSink(PostPageEvent.ToggleRepostsList)
            val listed = awaitPage { list -> list.repostsList?.let { !it.content.isLoading && it.athletes.size == 2 } == true }
            assertEquals(listOf(alice.value, "did:plc:carol"), listed.repostsList!!.athletes.map { it.did.value })
            state.eventSink(PostPageEvent.ToggleRepostsList)
            awaitPage { it.repostsList == null }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theRepostersHeaderOpensTheirProfile() = runTest {
        postFromAppView = post()
        val r = repos()
        val navigator = FakeNavigator(screen)
        presenterTestOf(presenterOf(r, navigator)) {
            val state = awaitUntil { it.content.data != null }
            val reposter = AtJson.decodeFromString(ProfileViewBasic.serializer(), carol)
            state.eventSink(PostPageEvent.Post(PostEvent.OpenReposter(reposter)))
            assertEquals(ProfileScreen("did:plc:carol"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theCommentsBlockOpensTheCommentsScreenFocusedToAddOne() = runTest {
        commentsFromAppView = listOf(comment(carol, "did:plc:carol", "3kc1"))
        postFromAppView = post()
        val r = repos()
        val navigator = FakeNavigator(screen)
        presenterTestOf(presenterOf(r, navigator)) {
            val page = awaitPage { it.comments.rows.isNotEmpty() }
            page.comments.eventSink(CommentsPreviewEvent.OpenAll)
            assertEquals(CommentsScreen(postUri), navigator.awaitNextScreen())
            page.comments.eventSink(CommentsPreviewEvent.Compose)
            assertEquals(CommentsScreen(postUri, focus = true), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aCommentSentOnTheCommentsScreenMovesThePagesCount() = runTest {
        postFromAppView = post()
        val r = repos()
        presenterTestOf(presenterOf(r)) {
            awaitPage { it.comments.count == 0L }
            // What the Comments screen's actions record as they're made.
            r.feed.commentMoves.move(AtUri(postUri), 1)
            assertEquals(1, awaitPage { it.comments.count == 1L }.post.commentCount)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theSegmentOnTheCardOpensItAndThePostItselfDoesNothing() = runTest {
        postFromAppView = post()
        val r = repos()
        val navigator = FakeNavigator(screen)
        presenterTestOf(presenterOf(r, navigator)) {
            val state = awaitUntil { it.content.data != null }
            val post = state.content.data!!.post
            state.eventSink(PostPageEvent.Post(PostEvent.OpenPost(post)))
            state.eventSink(PostPageEvent.Post(PostEvent.Open(post)))
            assertIs<SegmentScreen>(navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theCardsReportOpensTheSheetForThePost() = runTest {
        postFromAppView = post()
        val r = repos()
        presenterTestOf(presenterOf(r)) {
            val state = awaitUntil { it.content.data != null }
            val page = state.content.data!!
            assertTrue(page.reporting.available)
            // What the card's menu sends on someone else's post, in either UI.
            val card = PostCardContent.of(page.post, alice.value)
            assertTrue(card.offersMenu(page.reporting.available))
            assertEquals(AppText.named("action_report"), card.menuItem())
            state.eventSink(PostPageEvent.Post(card.menuEvent()))
            val sheet = awaitPage { it.reporting.sheet != null }.reporting.sheet!!
            // A Followers post: the sent sheet says moderators open it only under review.
            assertEquals(ReportTarget.Post(AtUri(postUri), Cid("bafypost"), Did("did:plc:bob"), isPublic = false), sheet.target)
            assertEquals("Bob", sheet.authorName)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun quoteOpensTheSheetCappedAtThePostsAudienceAndADoublePostWritesOnce() = runTest {
        postFromAppView = post(visibility = "followers")
        val r = repos()
        presenterTestOf(presenterOf(r)) {
            val state = awaitUntil { it.content.data != null }
            state.eventSink(PostPageEvent.Post(PostEvent.Quote(state.content.data!!.post)))
            val sheet = awaitPage { it.quote.quoting != null }.quote
            assertEquals(listOf(Visibility.FOLLOWERS, Visibility.MUTUALS), sheet.audiences)
            assertEquals(Visibility.FOLLOWERS, sheet.audience)
            assertEquals(false, sheet.canPost, "no Post for blank text")
            sheet.text.setTextAndPlaceCursorAtEnd("Yes, and the lower half")
            sheet.eventSink(QuoteEvent.Post)
            sheet.eventSink(QuoteEvent.Post)
            val closed = awaitPage { it.quote.quoting == null && it.post.quoteCount == 1L }
            assertEquals(Visibility.FOLLOWERS, r.queued(Nsid.FEED_POST).single().first, "one quote, in the followers space")
            assertEquals(1, closed.post.quoteCount)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** feed/mentions: a quote keeps whom it mentions, and says who its audience leaves out. */
    @Test
    fun aQuoteKeepsWhomItMentions() = runTest {
        val suggestions = FakeMentions().also { fakeMentions = it }
        postFromAppView = post(visibility = "followers")
        val r = repos()
        presenterTestOf(presenterOf(r)) {
            val state = awaitUntil { it.content.data != null }
            state.eventSink(PostPageEvent.Post(PostEvent.Quote(state.content.data!!.post)))
            val sheet = awaitPage { it.quote.quoting != null }.quote
            val written = typeMention(sheet.text, "Ask @dan", "did:plc:dana") { it.content.data?.quote?.mentions }.content.data!!.quote
            assertNull(written.mentions.unseen, "she follows Alice")
            written.eventSink(QuoteEvent.AudienceChanged(Visibility.MUTUALS))
            val narrowed = awaitPage { it.quote.mentions.unseen != null }.quote
            assertEquals(
                AppText.sentences(
                    listOf(
                        AppText.named("mention_unseen_one", AppText.named("handle_format", AppText.written("dana.test"))),
                        AppText.named("mention_seen_own_mutuals"),
                    ),
                ),
                narrowed.mentions.unseen,
            )
            narrowed.eventSink(QuoteEvent.Post)
            awaitPage { it.quote.quoting == null }
            val (space, json) = r.queued(Nsid.FEED_POST).single()
            assertEquals(Visibility.MUTUALS, space)
            val record = AtJson.decodeFromString(PostRecord.serializer(), json)
            assertEquals("did:plc:dana", MentionText.of(record.text.orEmpty(), record.facets).links.single().target)
            assertEquals(
                listOf(mapOf("q" to listOf("dan"))),
                suggestions.asked.map { asked -> asked.filterKeys { it != "mentioned" } }.take(1),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun deletingTheirOwnQuoteAsksThenRemovesItAndLeavesItsPage() = runTest {
        val quoteUri = "at://did:plc:alice/${Nsid.FEED_POST}/3kquote"
        postFromAppView =
            """{"${'$'}type":"${Nsid.FEED_DEFS}#postView","uri":"$quoteUri","cid":"bafyquote",""" +
                """"author":{"did":"did:plc:alice","handle":"alice.test"},"text":"Yes","visibility":"mutuals",""" +
                """"embed":{"${'$'}type":"${Nsid.FEED_DEFS}#postQuoteEmbedView","quoted":""" +
                """{"${'$'}type":"${Nsid.FEED_DEFS}#quotedPostUnavailable","uri":"$postUri"}},""" +
                """"createdAt":"2026-11-07T10:00:00Z","indexedAt":"2026-11-07T10:00:00Z"}"""
        val r = repos()
        val navigator = FakeNavigator(PostPageScreen(quoteUri))
        presenterTestOf({
            PostPagePresenter(
                PostPageScreen(quoteUri),
                navigator,
                r.feed,
                r.activities,
                r.profiles,
                r.names,
                r.blocks,
                r.reports,
                r.quotes,
                shareLinks = TEST_SHARE_LINKS,
                r.mentions,
            )
        }) {
            val state = awaitUntil { it.content.data != null }
            val quote = state.content.data!!.post
            assertIs<PostEmbedView.Quote>(quote.embed)
            state.eventSink(PostPageEvent.Post(PostEvent.Delete(quote)))
            val asking = awaitPage { it.quote.confirmDelete != null }
            assertTrue(r.db.outbox().pending(alice.value).isEmpty(), "nothing before confirming")
            asking.quote.eventSink(QuoteEvent.ConfirmDelete(true))
            navigator.awaitPop()
            val deletes = r.db.outbox().pending(alice.value).filter { it.collection == Nsid.FEED_POST }
            assertEquals(listOf("mutuals"), deletes.map { it.space?.substringAfterLast('/') })
            assertEquals(listOf("3kquote"), deletes.map { it.rkey })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theQuoteCountOpensTheQuotesList() = runTest {
        postFromAppView = post()
        val r = repos()
        val navigator = FakeNavigator(screen)
        presenterTestOf(presenterOf(r, navigator)) {
            awaitUntil { it.content.data != null }.eventSink(PostPageEvent.OpenQuotes)
            assertEquals(PostQuotesScreen(postUri), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theTimelinesPostSinkOpensThePostPage() = runTest {
        val r = repos()
        // The timeline, say: any screen but the post page itself.
        val navigator = FakeNavigator(PostPageScreen("at://did:plc:carol/${Nsid.FEED_POST}/3kother"))
        val view = AtJson.decodeFromString(PostView.serializer(), post())
        presenterTestOf({
            SinkState(rememberPostEventSink(navigator, r.names, r.activities, Reporting(), rememberQuoting(r.quotes, r.mentions) {}) {})
        }) {
            awaitItem().sink(PostEvent.OpenPost(view))
            assertEquals(PostPageScreen(postUri), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }
}

/** The timeline's post sink, as a presenter's state, to drive it as the feed does. */
private data class SinkState(val sink: (PostEvent) -> Unit) : CircuitUiState
