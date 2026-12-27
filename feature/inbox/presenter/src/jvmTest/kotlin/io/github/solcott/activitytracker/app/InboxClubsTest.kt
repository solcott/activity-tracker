package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withCompositionLocals
import app.cash.turbine.ReceiveTurbine
import com.slack.circuit.retained.LocalRetainedStateRegistry
import com.slack.circuit.retained.RetainedStateRegistry
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.club.ClubEventScreen
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.inbox.InboxClubs
import io.github.solcott.activitytracker.app.inbox.InboxEvent
import io.github.solcott.activitytracker.app.inbox.InboxPresenter
import io.github.solcott.activitytracker.app.inbox.InboxScreen
import io.github.solcott.activitytracker.app.inbox.InboxState
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.inbox.InboxCount
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubEventChange
import io.github.solcott.activitytracker.lexicon.app.ClubEventUpdate
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.CommentView
import io.github.solcott.activitytracker.lexicon.app.NotificationClubs
import io.github.solcott.activitytracker.lexicon.app.NotificationItem
import io.github.solcott.activitytracker.lexicon.app.NotificationReason
import io.github.solcott.activitytracker.lexicon.app.NotificationSubject
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.hasAnswer
import io.github.solcott.uistate.hasLoaded
import io.github.solcott.uistate.isLoading
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonPrimitive

/** The Inbox's Your clubs (clubs/club-updates): it comes and is seen with Latest, and an approved club waits until it's opened. */
class InboxClubsTest {
    private val noon = Instant.parse("2026-12-23T12:00:00Z")
    private val carol = ProfileViewBasic(Did("did:plc:carol"), handle = Handle("carol.test"), displayName = "Carol")
    private val alta = club("alta")

    private fun club(id: String) =
        ClubViewBasic(
            did = Did("did:plc:$id"),
            handle = Handle("$id.test"),
            displayName = id,
            sports = emptyList(),
            kind = ClubKind.CLUB,
            joinPolicy = JoinPolicy.APPROVAL,
            visibility = ClubVisibility.PUBLIC,
            memberCount = 3,
            access = ClubAccess.FULL,
        )

    /** A cancelled ride of Lone Peak's, its [n]th, which the AppView learned of [n] minutes before noon. */
    private fun update(n: Int) =
        ClubEventUpdate(
            ClubEventChange.CANCELLED,
            uri = AtUri("at://did:plc:lonepeak/${Nsid.CALENDAR_EVENT}/3ke$n"),
            club = Did("did:plc:lonepeak"),
            clubName = "Lone Peak Riders",
            name = "Ride $n",
            startsAt = noon + 2.days,
            endsAt = noon + 2.days + 2.hours,
            timeZone = "America/Denver",
            at = noon - n.minutes,
        )

    /** Carol's [n]th comment, [n] minutes before noon. */
    private fun comment(n: Int): NotificationItem {
        val uri = AtUri("at://did:plc:carol/${Nsid.FEED_COMMENT}/3k$n")
        val ride = AtUri("at://did:plc:dan/${Nsid.FEED_ACTIVITY}/3kride")
        return NotificationItem(
            NotificationReason.MENTION,
            comment = CommentView(uri, cid = Cid("bafy$n"), author = carol, text = "Comment $n", createdAt = noon - n.minutes),
            subject = NotificationSubject.Activity(ride, author = carol, sport = Sport.RIDE, title = "Ridge loop"),
            at = noon - n.minutes,
        )
    }

    private val navigator = FakeNavigator(InboxScreen)
    private val fixture = SessionTestFixture()
    private lateinit var repos: SessionTestFixture.Repos

    private suspend fun inbox(block: suspend ReceiveTurbine<InboxState>.() -> Unit) {
        if (!::repos.isInitialized) repos = fixture.repos()
        presenterTestOf({ inboxPage() }) { block() }
    }

    @Composable
    private fun inboxPage() =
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

    private suspend fun ReceiveTurbine<InboxState>.awaitListed(comments: Int = fixture.inboxServed.size, clubs: Int = 1) = awaitUntil {
        it.comments.items.size == comments &&
            it.yourClubs.count == clubs &&
            it.comments.refresh is LoadStatus.Idle &&
            it.requests.hasLoaded &&
            !it.requests.isLoading
    }

    private suspend fun recorded(): List<String?> {
        repos.activities.sync()
        return fixture.spacePuts.filter { it.first == "self" }.map { it.second["seenAt"]?.jsonPrimitive?.content }
    }

    @Test
    fun theLeadCountsAnApprovedClubAsWaitingAndAnUpdateAsNew() = runTest {
        fixture.followRequestsServed = listOf("""{"did":"did:plc:bob","handle":"bob.test"}""")
        fixture.inboxServed = listOf(comment(1), comment(9))
        fixture.inboxClubs = NotificationClubs(updates = listOf(update(2), update(8)), approved = listOf(alta))
        fixture.inboxSeen = noon - 5.minutes
        inbox {
            val listed = awaitListed(clubs = 3)
            assertTrue(listed.showsYourClubs)
            assertEquals(2, listed.waiting, "the request and the club")
            assertEquals(2, listed.new, "the comment and the update")
            assertEquals(listOf(alta.did), listed.yourClubs.approved.map { it.did })
            assertEquals(listOf("Ride 2" to true, "Ride 8" to null), listed.yourClubs.updates.map { it.name to it.isNew })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aLaterUpdateThanLatestsNewestIsWhatWasSeen() = runTest {
        fixture.inboxServed = listOf(comment(5))
        fixture.inboxClubs = NotificationClubs(updates = listOf(update(1)), approved = emptyList())
        fixture.inboxSeen = noon - 3.minutes
        inbox {
            assertEquals(1, awaitListed().new)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf<String?>("2026-12-23T11:59:00Z"), recorded())
        inbox {
            val again = awaitListed()
            assertEquals(0, again.new)
            assertEquals(listOf(null), again.yourClubs.updates.map { it.isNew }, "still listed, no longer new")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aLaterPageKeepsYourClubsAndCountsItsUpdatesOnce() = runTest {
        fixture.inboxPageSize = 2
        fixture.inboxServed = List(5, ::comment)
        fixture.inboxClubs = NotificationClubs(updates = listOf(update(1), update(2)), approved = emptyList())
        fixture.inboxSeen = noon - 30.minutes
        repos = fixture.repos()
        backgroundScope.launch { repos.inboxCount.run(MutableStateFlow(true)) }
        repos.inboxCount.counts.first { it.new == 7 }
        inbox {
            // Five comments and two updates, though two comments have loaded.
            val first = awaitUntil { it.comments.items.size == 2 && it.yourClubs.count == 2 && it.new == 7 }
            first.eventSink(InboxEvent.LoadMoreComments)
            assertEquals(7, awaitListed(comments = 4, clubs = 2).new)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun onlyClubsIsShownWithNothingInLatest() = runTest {
        fixture.inboxClubs = NotificationClubs(updates = listOf(update(1)), approved = emptyList())
        repos = fixture.repos()
        backgroundScope.launch { repos.inboxCount.run(MutableStateFlow(true)) }
        inbox {
            assertEquals(1, awaitListed().new)
            cancelAndIgnoreRemainingEvents()
        }
        val counts = repos.inboxCount.counts.first { it.new == 0 && it.anyListed }
        assertEquals(0, counts.total, "seen, though still listed")
    }

    @Test
    fun openingAnApprovedClubTakesItsCardAndItsCountAtOnce() = runTest {
        fixture.inboxClubs = NotificationClubs(updates = emptyList(), approved = listOf(alta, club("bird")))
        repos = fixture.repos()
        countWaitingOnce(2)
        inbox {
            val listed = awaitListed(clubs = 2)
            listed.eventSink(InboxEvent.OpenApprovedClub(alta.did))
            assertEquals(ClubScreen(alta.did.value), navigator.awaitNextScreen())
            assertEquals(listOf("did:plc:bird"), awaitListed(clubs = 1).yourClubs.approved.map { it.did.value })
            repos.inboxCount.counts.first { it.waiting == 1 }
            // The AppView hasn't read yet that she joined.
            val reload = CompletableDeferred<Unit>().also { fixture.gate = it }
            listed.eventSink(InboxEvent.Retry)
            awaitUntil { it.comments.refresh is LoadStatus.Loading }
            fixture.gate = null
            reload.complete(Unit)
            val again = awaitListed(clubs = 1)
            assertEquals(1, again.waiting)
            assertEquals(1, repos.inboxCount.counts.value.waiting)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /**
     * Counts the Inbox until [waiting] things wait there, then as in the background, where it isn't read again every [InboxCount.EVERY]:
     * the test clock passes that while it waits for a load, and this fixture's AppView never learns that a club was opened.
     */
    private suspend fun TestScope.countWaitingOnce(waiting: Int) {
        val foreground = MutableStateFlow(true)
        backgroundScope.launch { repos.inboxCount.run(foreground) }
        repos.inboxCount.counts.first { it.waiting == waiting }
        foreground.value = false
    }

    /** Opens Alta's club from its card, then comes back to the Inbox once [meanwhile] is done. */
    private suspend fun TestScope.openAndComeBack(meanwhile: suspend () -> Unit, back: suspend ReceiveTurbine<InboxState>.() -> Unit) {
        fixture.inboxClubs = NotificationClubs(updates = emptyList(), approved = listOf(alta))
        repos = fixture.repos()
        countWaitingOnce(1)
        val registry = RetainedStateRegistry()
        var shown by mutableStateOf(true)
        presenterTestOf({
            withCompositionLocals(LocalRetainedStateRegistry provides registry) { if (shown) inboxPage() else InboxState() }
        }) {
            awaitListed().eventSink(InboxEvent.OpenApprovedClub(alta.did))
            awaitUntil { it.yourClubs.count == 0 }
            repos.inboxCount.counts.first { it.waiting == 0 }
            registry.saveAll()
            shown = false
            awaitUntil { !it.comments.hasAnswer }
            meanwhile()
            shown = true
            back()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anApprovedClubOpenedButNotJoinedWaitsAgain() = runTest {
        openAndComeBack(meanwhile = {}) {
            assertEquals(listOf(alta.did), awaitUntil { it.yourClubs.count == 1 }.yourClubs.approved.map { it.did })
            repos.inboxCount.counts.first { it.waiting == 1 }
        }
    }

    @Test
    fun anApprovedClubJoinedMeanwhileStaysAway() = runTest {
        // The confirmation is written; the notice to the AppView after it fails here, as this fixture serves none.
        openAndComeBack(meanwhile = { runSuspendCatching { repos.clubs.confirm(alta.did) } }) {
            testScheduler.runCurrent()
            assertEquals(0, awaitUntil { it.comments.hasAnswer && it.requests.hasLoaded }.yourClubs.count)
            assertEquals(0, repos.inboxCount.counts.value.waiting)
        }
    }

    @Test
    fun anUpdateOpensItsEvent() = runTest {
        fixture.inboxClubs = NotificationClubs(updates = listOf(update(1)), approved = emptyList())
        inbox {
            val listed = awaitListed()
            listed.eventSink(InboxEvent.OpenEvent(listed.yourClubs.updates.single()))
            assertEquals(ClubEventScreen("did:plc:lonepeak", "3ke1"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailureIsSaidOnceWhereLatestIs() = runTest {
        fixture.inboxClubs = NotificationClubs(updates = listOf(update(1)), approved = listOf(alta))
        fixture.failInbox = true
        fixture.followRequestsServed = listOf("""{"did":"did:plc:bob","handle":"bob.test"}""")
        inbox {
            val failed = awaitUntil { it.comments.refresh is LoadStatus.Failed && it.pendingRequests.isNotEmpty() }
            assertFalse(failed.showsYourClubs)
            assertEquals(InboxClubs(), failed.yourClubs)
            assertNotNull(failed.commentsShown.below)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
