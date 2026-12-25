package io.github.solcott.activitytracker.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withCompositionLocals
import app.cash.turbine.ReceiveTurbine
import com.slack.circuit.retained.LocalRetainedStateRegistry
import com.slack.circuit.retained.RetainedStateRegistry
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.club.ClubTab
import io.github.solcott.activitytracker.app.club.ClubThreadScreen
import io.github.solcott.activitytracker.app.comments.CommentsScreen
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.inbox.InboxEvent
import io.github.solcott.activitytracker.app.inbox.InboxPresenter
import io.github.solcott.activitytracker.app.inbox.InboxScreen
import io.github.solcott.activitytracker.app.inbox.InboxState
import io.github.solcott.activitytracker.app.post.PostPageScreen
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.segment.SiteReportsScreen
import io.github.solcott.activitytracker.app.segment.TrailReportsScreen
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.CommentView
import io.github.solcott.activitytracker.lexicon.app.MentioningText
import io.github.solcott.activitytracker.lexicon.app.NotificationItem
import io.github.solcott.activitytracker.lexicon.app.NotificationPeople
import io.github.solcott.activitytracker.lexicon.app.NotificationReason
import io.github.solcott.activitytracker.lexicon.app.NotificationSubject
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.hasAnswer
import io.github.solcott.uistate.hasLoaded
import io.github.solcott.uistate.isLoading
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonPrimitive

/** The Inbox's comments, replies and mentions (graph/inbox-updates): what is new, for how long, and where a row leads. */
class InboxCommentsTest {
    private val noon = Instant.parse("2026-12-23T12:00:00Z")
    private val carol = ProfileViewBasic(Did("did:plc:carol"), handle = Handle("carol.test"), displayName = "Carol")
    private val ride = AtUri("at://did:plc:dan/${Nsid.FEED_ACTIVITY}/3kride")
    private val onDans = NotificationSubject.Activity(ride, author = carol, sport = Sport.RIDE, title = "Ridge loop")

    /** Carol's [n]th comment, [n] minutes before noon, on [subject]. */
    private fun item(n: Int, subject: NotificationSubject = onDans): NotificationItem {
        val at = noon - n.minutes
        val uri = AtUri("at://did:plc:carol/${Nsid.FEED_COMMENT}/3k$n")
        return NotificationItem(
            NotificationReason.MENTION,
            comment = CommentView(uri, cid = Cid("bafy$n"), author = carol, text = "Comment $n", createdAt = at),
            subject = subject,
            at = at,
        )
    }

    private val navigator = FakeNavigator(InboxScreen)
    private val fixture = SessionTestFixture()
    private lateinit var repos: SessionTestFixture.Repos

    private suspend fun inbox(block: suspend ReceiveTurbine<InboxState>.() -> Unit) {
        if (!::repos.isInitialized) repos = fixture.repos()
        presenterTestOf({
            InboxPresenter(
                navigator,
                repos.followRequests,
                repos.invites,
                repos.profiles,
                repos.clubs,
                repos.inboxCount,
                repos.inbox,
                repos.auth,
            )
        }) {
            block()
        }
    }

    private suspend fun ReceiveTurbine<InboxState>.awaitListed(size: Int = fixture.inboxServed.size) = awaitUntil {
        it.comments.items.size == size && it.comments.refresh is LoadStatus.Idle && it.requests.hasLoaded && !it.requests.isLoading
    }

    private fun InboxState.newOnes() = comments.items.filter { it.isNew == true }.map { it.comment?.text }

    /** How far the record in Alice's `self` space says she has read, once what's queued is sent. */
    private suspend fun recorded(): List<String?> {
        repos.activities.sync()
        return fixture.spacePuts.filter { it.first == "self" }.map { it.second["seenAt"]?.jsonPrimitive?.content }
    }

    @Test
    fun openingItMakesWhatItListsSeenAndKeepsTheMarks() = runTest {
        fixture.inboxServed = List(4, ::item)
        fixture.inboxSeen = noon - 2.minutes
        inbox {
            val listed = awaitListed()
            assertEquals(listOf("Comment 0", "Comment 1"), listed.newOnes())
            assertEquals(2, listed.new)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf<String?>("2026-12-23T12:00:00Z"), recorded(), "the newest item's own time")
        inbox {
            assertEquals(emptyList(), awaitListed().newOnes(), "none the next time")
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, recorded().size, "nothing new, so nothing written")
    }

    @Test
    fun aLaterPageKeepsWhatWasNewAsThePageOpened() = runTest {
        fixture.inboxPageSize = 3
        fixture.inboxServed = List(8, ::item)
        fixture.inboxSeen = noon - 5.minutes
        repos = fixture.repos()
        repos.inbox.unread()
        inbox {
            val first = awaitListed(3)
            assertEquals(3, first.newOnes().size)
            repos.activities.sync()
            fixture.inboxSeen = noon
            first.eventSink(InboxEvent.LoadMoreComments)
            val second = awaitListed(6)
            assertEquals(List(5) { "Comment $it" }, second.newOnes(), "though the server now says all are seen")
            assertEquals(5, second.new)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun oneThatArrivesWhileItsOpenIsMarkedWithTheOthers() = runTest {
        fixture.inboxServed = listOf(item(1), item(2))
        fixture.inboxSeen = noon - 2.minutes
        inbox {
            val listed = awaitListed()
            assertEquals(listOf("Comment 1"), listed.newOnes())
            repos.activities.sync()
            fixture.inboxSeen = noon - 1.minutes
            fixture.inboxServed = List(3, ::item)
            listed.eventSink(InboxEvent.Retry)
            assertEquals(listOf("Comment 0", "Comment 1"), awaitListed().newOnes())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals("2026-12-23T12:00:00Z", recorded().last())
    }

    @Test
    fun morePagesOfNewOnesThanTheCountKnewOfSayThereAreMore() = runTest {
        fixture.inboxPageSize = 3
        fixture.inboxServed = listOf(item(8), item(9))
        fixture.inboxSeen = noon - 9.minutes
        repos = fixture.repos()
        repos.inbox.unread()
        inbox {
            val listed = awaitListed()
            assertEquals(1, listed.new)
            assertFalse(listed.moreNew)
            fixture.inboxServed = List(10, ::item)
            listed.eventSink(InboxEvent.Retry)
            val first = awaitListed(3)
            assertEquals(3, first.new)
            assertTrue(first.moreNew, "the next page may be new too")
            first.eventSink(InboxEvent.LoadMoreComments)
            awaitListed(6).eventSink(InboxEvent.LoadMoreComments)
            val third = awaitListed(9)
            third.eventSink(InboxEvent.LoadMoreComments)
            val all = awaitListed(10)
            assertEquals(9, all.new)
            assertFalse(all.moreNew)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aListThatFailsMakesNothingSeenAndLeavesTheRest() = runTest {
        fixture.inboxServed = listOf(item(0))
        fixture.failInbox = true
        fixture.followRequestsServed = listOf("""{"did":"did:plc:bob","handle":"bob.test"}""")
        inbox {
            val failed = awaitUntil { it.comments.refresh is LoadStatus.Failed && it.pendingRequests.isNotEmpty() }
            assertEquals(1, failed.waiting)
            assertEquals(0, failed.new, "the lead says only what waits")
            assertNull(failed.pageShown)
            assertNotNull(failed.commentsShown.below)
            assertEquals(emptyList(), recorded())
            fixture.failInbox = false
            failed.eventSink(InboxEvent.RetryComments)
            assertEquals(1, awaitListed().new)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun comingBackFromACommentKeepsTheMarksAndWhatArrivedSinceStaysNew() = runTest {
        fixture.inboxServed = listOf(item(1))
        repos = fixture.repos()
        val registry = RetainedStateRegistry()
        var shown by mutableStateOf(true)
        presenterTestOf({
            withCompositionLocals(LocalRetainedStateRegistry provides registry) {
                if (shown)
                    InboxPresenter(
                        navigator,
                        repos.followRequests,
                        repos.invites,
                        repos.profiles,
                        repos.clubs,
                        repos.inboxCount,
                        repos.inbox,
                        repos.auth,
                    )
                else InboxState()
            }
        }) {
            assertEquals(1, awaitListed().newOnes().size)
            registry.saveAll()
            shown = false
            awaitUntil { !it.comments.hasAnswer }
            shown = true
            assertEquals(listOf("Comment 1"), awaitUntil { it.comments.hasAnswer }.newOnes())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, recorded().size, "seen once, not again on the way back")
    }

    @Test
    fun aRowOpensWhereItsCommentWasWritten() = runTest {
        val thread = AtUri("at://did:plc:carol/${Nsid.CLUB_THREAD}/3kt")
        val discussion =
            NotificationSubject.Discussion(thread, club = Did("did:plc:club"), clubName = "Lone Peak Riders", title = "Saturday")
        fixture.inboxServed = listOf(item(0), item(1, discussion))
        inbox {
            val listed = awaitListed()
            listed.eventSink(InboxEvent.OpenComment(listed.comments.items[0]))
            assertEquals(CommentsScreen(ride.value, comment = item(0).comment?.uri?.value), navigator.awaitNextScreen())
            listed.eventSink(InboxEvent.OpenComment(listed.comments.items[1]))
            assertEquals(ClubThreadScreen("did:plc:club", thread.value, comment = item(1).comment?.uri?.value), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aTextOpensThePageItIsOn() = runTest {
        val post = AtUri("at://did:plc:carol/${Nsid.FEED_POST}/3kp")
        val report = AtUri("at://did:plc:carol/${Nsid.FEED_TRAIL_REPORT}/3kr")
        val thread = AtUri("at://did:plc:carol/${Nsid.CLUB_THREAD}/3kt")
        val woods = AtUri("at://did:plc:importer/${Nsid.FEED_SEGMENT}/woods")
        val crag = AtUri("at://did:plc:importer/${Nsid.FEED_SITE}/flank")
        val leads =
            listOf(
                NotificationSubject.Activity(ride, author = carol, sport = Sport.RIDE) to ActivityDetailScreen(ride.value),
                NotificationSubject.Post(post, author = carol) to PostPageScreen(post.value),
                NotificationSubject.Profile(carol) to ProfileScreen("did:plc:carol"),
                NotificationSubject.Discussion(thread, club = Did("did:plc:club"), clubName = "Lone Peak Riders", title = "Saturday") to
                    ClubThreadScreen("did:plc:club", thread.value),
                NotificationSubject.Club(Did("did:plc:club"), clubName = "Lone Peak Riders") to ClubScreen("did:plc:club", ClubTab.About),
                NotificationSubject.Report(report, place = woods, placeName = "Wiggly Woods") to
                    TrailReportsScreen(woods.value, "Wiggly Woods", report = report.value),
                NotificationSubject.Report(
                    AtUri("at://did:plc:carol/${Nsid.FEED_SITE_REPORT}/3ks"),
                    place = crag,
                    placeName = "Left Flank",
                ) to SiteReportsScreen(crag.value, "Left Flank", report = "at://did:plc:carol/${Nsid.FEED_SITE_REPORT}/3ks"),
            )
        fixture.inboxServed = leads.mapIndexed { n, (subject, _) ->
            NotificationItem(
                NotificationReason.MENTION,
                subject = subject,
                at = noon - n.minutes,
                text = MentioningText(carol, text = "Out with @alice.test"),
            )
        }
        inbox {
            val listed = awaitListed()
            leads.forEachIndexed { n, (_, page) ->
                listed.eventSink(InboxEvent.OpenComment(listed.comments.items[n]))
                assertEquals<Screen>(page, navigator.awaitNextScreen())
            }
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** [people] liked Carol's ride, or did what [reason] says to [on], [n] minutes before noon. */
    private fun done(n: Int, reason: String = NotificationReason.LIKE, on: NotificationSubject = onDans, people: Int = 1) =
        NotificationItem(
            reason,
            subject = on,
            at = noon - n.minutes,
            people = NotificationPeople(accounts = listOf(carol), count = people),
        )

    @Test
    fun aNewLikeIsMarkedAndSeenButNeverCounted() = runTest {
        fixture.inboxServed = listOf(done(0, people = 7))
        fixture.inboxSeen = noon - 2.minutes
        inbox {
            val listed = awaitListed()
            assertEquals(true, listed.comments.items.single().isNew)
            assertEquals(0, listed.new)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf<String?>("2026-12-23T12:00:00Z"), recorded())
    }

    @Test
    fun aPageOfNewLikesStillSaysHowManyOthersAreNew() = runTest {
        fixture.inboxPageSize = 2
        fixture.inboxServed = listOf(done(0), done(1, NotificationReason.REPOST), item(2), item(3), item(9))
        fixture.inboxSeen = noon - 5.minutes
        repos = fixture.repos()
        backgroundScope.launch { repos.inboxCount.run(MutableStateFlow(true)) }
        repos.inboxCount.counts.first { it.new == 2 }
        inbox {
            // Counted though none of the first page is one.
            val first = awaitUntil { it.comments.items.size == 2 && it.new == 2 }
            first.eventSink(InboxEvent.LoadMoreComments)
            assertEquals(2, awaitListed(4).new)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aGroupThatMovesBetweenPagesIsListedOnceAtItsFirstPlace() = runTest {
        fixture.inboxPageSize = 2
        fixture.inboxServed = listOf(done(0, people = 3), item(1), item(2), item(3))
        inbox {
            val first = awaitListed(2)
            // The latest like is taken back meanwhile, so the ride comes again further down.
            fixture.inboxServed = listOf(item(4), item(1), done(2, people = 2), item(3))
            first.eventSink(InboxEvent.LoadMoreComments)
            val all = awaitListed(3)
            assertEquals(listOf(3, null, null), all.comments.items.map { it.people?.count })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun whatOthersDidOpensWhatItIsAbout() = runTest {
        val post = AtUri("at://did:plc:carol/${Nsid.FEED_POST}/3kp")
        val thread = AtUri("at://did:plc:alice/${Nsid.CLUB_THREAD}/3kt")
        val leads =
            listOf(
                done(0) to ActivityDetailScreen(ride.value),
                done(1, NotificationReason.REPOST, NotificationSubject.Post(post, author = carol)) to PostPageScreen(post.value),
                item(2).copy(reason = NotificationReason.LIKE, people = done(2).people) to
                    CommentsScreen(ride.value, comment = item(2).comment?.uri?.value),
                done(3, on = NotificationSubject.Discussion(thread, club = Did("did:plc:club"), clubName = "Lone Peak")) to
                    ClubThreadScreen("did:plc:club", thread.value),
                done(4, NotificationReason.FOLLOW, NotificationSubject.Profile(carol)) to ProfileScreen("did:plc:carol"),
                done(5, NotificationReason.JOIN) to ActivityDetailScreen(ride.value),
            )
        fixture.inboxServed = leads.map { it.first }
        inbox {
            val listed = awaitListed()
            leads.forEachIndexed { n, (_, page) ->
                listed.eventSink(InboxEvent.OpenComment(listed.comments.items[n]))
                assertEquals<Screen>(page, navigator.awaitNextScreen())
            }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSessionThatMayNotListThemShowsNoSectionAndAsksToSignInAgain() = runTest {
        fixture.methodsNotGranted += Nsid.NOTIFICATION_LIST_NOTIFICATIONS
        fixture.inboxServed = listOf(item(0))
        inbox {
            val shown = awaitUntil { !it.listsComments && it.requests.hasLoaded }
            assertEquals(true, shown.notice?.offersSignInAgain)
            assertTrue(shown.offersDecline, "the decisions work as before")
            assertNull(shown.commentsRefreshError)
            assertFalse(shown.comments.refresh is LoadStatus.Failed)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
