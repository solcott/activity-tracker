package io.github.solcott.activitytracker.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withCompositionLocals
import app.cash.turbine.ReceiveTurbine
import com.slack.circuit.retained.LocalRetainedStateRegistry
import com.slack.circuit.retained.RetainedStateRegistry
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.club.ClubReviewScreen
import io.github.solcott.activitytracker.app.inbox.InboxEvent
import io.github.solcott.activitytracker.app.inbox.InboxPresenter
import io.github.solcott.activitytracker.app.inbox.InboxScreen
import io.github.solcott.activitytracker.app.inbox.InboxState
import io.github.solcott.activitytracker.app.invites.AcceptInviteScreen
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityInviteRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.InviteView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.rkey
import io.github.solcott.uistate.errorOrNull
import io.github.solcott.uistate.hasLoaded
import io.github.solcott.uistate.isLoading
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonPrimitive

/**
 * Alice's Inbox (graph/people-inbox): Bob and Carol ask to follow her and she declined Carol before; Dan added her to his ride. Moved from
 * the Follow requests and Activity invites pages' tests, which it replaced.
 */
class InboxPresenterTest {
    private val fixture =
        SessionTestFixture().apply {
            profileRecord = """{"${'$'}type":"app.activitytracker.actor.profile","displayName":"Alice","followPolicy":"approve"}"""
            followRequestsServed = listOf("""{"did":"$BOB","handle":"bob.test"}""", """{"did":"$CAROL","handle":"carol.test"}""")
            followDeclines += CAROL
        }
    private val bob = Did(BOB)
    private val carol = Did(CAROL)
    private val start = Instant.parse("2026-10-14T07:00:00Z")
    private val invite =
        InviteView(
            uri = AtUri.of(Did(DAN), Nsid.FEED_ACTIVITY_INVITE, ActivityInviteRecord.rkey("3kdride000001", fixture.did)),
            activity = AtUri.of(Did(DAN), Nsid.FEED_ACTIVITY, "3kdride000001"),
            inviter = ProfileViewBasic(did = Did(DAN), handle = Handle("dan.test"), displayName = "Dan"),
            record = ActivityRecord(sport = Sport.RIDE, startedAt = start, elapsedTime = 3600, createdAt = start, title = "Gravel loop"),
            createdAt = start,
        )
    private val navigator = FakeNavigator(InboxScreen)

    private lateinit var repos: SessionTestFixture.Repos

    /** The approvals the PDS holds once the queued answers are sent. */
    private suspend fun approvals(): Int {
        assertEquals(0, repos.activities.sync(), "the queued answers are sent")
        return fixture.putRecords.count { it["\$type"]?.jsonPrimitive?.content == Nsid.GRAPH_FOLLOW_APPROVAL }
    }

    private suspend fun inbox(asClub: Boolean = false, block: suspend ReceiveTurbine<InboxState>.() -> Unit) {
        repos = fixture.repos()
        if (asClub) fixture.actAsClub()
        presenterTestOf({
            InboxPresenter(navigator, repos.followRequests, repos.invites, repos.profiles, repos.clubs, repos.clubModeration, repos.auth)
        }) {
            block()
        }
    }

    private suspend fun ReceiveTurbine<InboxState>.awaitLoaded() = awaitUntil {
        it.requests.hasLoaded && !it.requests.isLoading && it.invites.hasLoaded && !it.invites.isLoading
    }

    @Test
    fun itLeadsWithWhatsWaitingAndListsBothKinds() = runTest {
        fixture.invitesServed = listOf(invite)
        inbox {
            val loaded = awaitUntil { it.approvesFollowers && it.requests.hasLoaded && it.pendingInvites.isNotEmpty() }
            assertEquals(2, loaded.waiting)
            assertEquals(listOf(bob), loaded.pendingRequests.map { it.did })
            assertEquals(listOf(carol), loaded.declinedRequests.map { it.did })
            assertEquals(1, loaded.declinedCount)
            assertTrue(loaded.showsRequests)
            assertTrue(loaded.showsInvites)

            loaded.eventSink(InboxEvent.OpenProfile(bob))
            assertEquals(ProfileScreen(bob.value), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anOpenPolicyWithNoRequestsShowsNoFollowRequests() = runTest {
        fixture.profileRecord = """{"${'$'}type":"app.activitytracker.actor.profile","displayName":"Alice"}"""
        fixture.followRequestsServed = emptyList()
        fixture.invitesServed = listOf(invite)
        inbox {
            val loaded = awaitUntil { it.requests.hasLoaded && it.pendingInvites.isNotEmpty() }
            assertFalse(loaded.showsRequests)
            assertTrue(loaded.showsInvites)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun approvingRemovesTheRequestAndWritesOnce() = runTest {
        inbox {
            val loaded = awaitLoaded()
            // The approval is only queued, so it lands at once: a second tap in the same frame is the one to ignore.
            loaded.eventSink(InboxEvent.Approve(bob))
            loaded.eventSink(InboxEvent.Approve(bob))
            val done = awaitUntil { it.pendingRequests.isEmpty() && bob !in it.answeringRequests }
            assertEquals(1, approvals())
            assertEquals(0, done.waiting)
            assertEquals(listOf(carol), done.declinedRequests.map { it.did })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun decliningMovesTheRequestToDeclined() = runTest {
        inbox {
            awaitLoaded().eventSink(InboxEvent.DeclineRequest(bob))
            val done = awaitUntil { it.pendingRequests.isEmpty() }
            assertEquals(listOf(bob, carol), done.declinedRequests.map { it.did })
            assertEquals(0, approvals())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun approvingFromDeclinedClearsIt() = runTest {
        inbox {
            awaitLoaded().eventSink(InboxEvent.Approve(carol))
            val done = awaitUntil { it.declinedRequests.isEmpty() }
            assertEquals(listOf(bob), done.pendingRequests.map { it.did })
            assertEquals(1, approvals())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSessionWithoutTheDeclineScopeAsksToSignInAgainOnce() = runTest {
        fixture.scopeMissing = true
        inbox {
            val loaded = awaitUntil { it.requests.hasLoaded && it.needsSignIn }
            assertFalse(loaded.offersDecline)
            assertEquals(listOf(bob, carol), loaded.pendingRequests.map { it.did }, "every request shows as pending")
            assertEquals(true, loaded.notice?.offersSignInAgain)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSectionThatFailsShowsItsOwnFailureAndRetries() = runTest {
        fixture.failFollowRequests = true
        fixture.invitesServed = listOf(invite)
        inbox {
            val failed = awaitUntil { it.requests.errorOrNull != null && it.pendingInvites.isNotEmpty() }
            assertFalse(failed.requests.hasLoaded)
            assertTrue(failed.showsRequests, "the failure shows in its section")
            assertNull(failed.error, "a load failure isn't an answer's")
            fixture.failFollowRequests = false
            failed.eventSink(InboxEvent.RetryRequests)
            val recovered = awaitUntil { !it.requests.isLoading && it.requests.errorOrNull == null && it.pendingRequests.isNotEmpty() }
            assertEquals(listOf(bob), recovered.pendingRequests.map { it.did })
            assertEquals(listOf(invite.uri), recovered.pendingInvites.map { it.uri }, "the invites stayed loaded")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anApprovedRequestStaysAnsweredWhenTheListReloads() = runTest {
        inbox {
            awaitLoaded().eventSink(InboxEvent.Approve(bob))
            val done = awaitUntil { it.pendingRequests.isEmpty() && bob !in it.answeringRequests }
            // The AppView still lists Bob as pending.
            val reload = CompletableDeferred<Unit>().also { fixture.gate = it }
            done.eventSink(InboxEvent.RetryRequests)
            awaitUntil { it.requests.isLoading }
            fixture.gate = null
            reload.complete(Unit)
            val reloaded = awaitLoaded()
            assertEquals(emptyList(), reloaded.pendingRequests.map { it.did })
            assertEquals(listOf(carol), reloaded.declinedRequests.map { it.did })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anAnswerTheServerCantTakeYetShowsAtOnceAndIsSentLater() = runTest {
        inbox {
            val loaded = awaitLoaded()
            fixture.failWrites = true
            loaded.eventSink(InboxEvent.Approve(bob))
            val done = awaitUntil { it.pendingRequests.isEmpty() && bob !in it.answeringRequests }
            assertNull(done.error, "queued, so nothing failed")
            assertEquals(1, repos.activities.sync(), "queued until the server takes it")
            fixture.failWrites = false
            assertEquals(1, approvals())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun viewingAnInviteOpensJoinActivityAndDecliningMovesIt() = runTest {
        fixture.invitesServed = listOf(invite)
        inbox {
            val loaded = awaitUntil { it.pendingInvites.isNotEmpty() }
            loaded.eventSink(InboxEvent.View(invite.uri))
            assertEquals(AcceptInviteScreen(invite.uri.value), navigator.awaitNextScreen())
            loaded.eventSink(InboxEvent.DeclineInvite(invite.uri))
            val declined = awaitUntil { it.declinedInvites.isNotEmpty() }
            assertEquals(emptyList(), declined.pendingInvites)
            assertEquals(listOf(invite.uri), declined.declinedInvites.map { it.uri })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun comingBackShowsTheInboxAtOnce() = runTest {
        val repos = fixture.repos()
        val registry = RetainedStateRegistry()
        var shown by mutableStateOf(true)
        presenterTestOf({
            withCompositionLocals(LocalRetainedStateRegistry provides registry) {
                // A stand-in for the profile it opened while it's on the back stack.
                if (shown)
                    InboxPresenter(
                        navigator,
                        repos.followRequests,
                        repos.invites,
                        repos.profiles,
                        repos.clubs,
                        repos.clubModeration,
                        repos.auth,
                    )
                else InboxState()
            }
        }) {
            awaitLoaded()
            registry.saveAll()
            shown = false
            awaitUntil { !it.requests.hasLoaded }
            fixture.failFollowRequests = true
            shown = true
            assertEquals(listOf(bob), awaitItem().pendingRequests.map { it.did }, "no loading state in between")
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun openReport(rkey: String) =
        """{"subject":"at:space/${SessionTestFixture.CLUB.value}/${Nsid.SPACE_CLUB_DISCUSSION}/self/$BOB/${Nsid.CLUB_THREAD}/$rkey",""" +
            """"status":"open","createdAt":"2026-12-01T10:00:00Z","updatedAt":"2026-12-01T10:00:00Z","reportCount":1}"""

    @Test
    fun clubReportsWaitInTheirOwnSectionAndCountTowardWhatsWaiting() = runTest {
        fixture.inAClub = true
        fixture.clubOpenReports = listOf(openReport("3ka"), openReport("3kb"))
        inbox(asClub = true) {
            val loaded = awaitUntil { it.waitingClubReports.isNotEmpty() && it.requests.hasLoaded && !it.requests.isLoading }
            val card = loaded.waitingClubReports.single()
            assertEquals(SessionTestFixture.CLUB, card.club)
            assertEquals(2, card.open)
            assertEquals("Lone Peak Runners", card.view?.displayName)
            assertTrue(loaded.showsClubReports)
            assertEquals(3, loaded.waiting, "Bob's request and two reports")

            loaded.eventSink(InboxEvent.ReviewClub(card.club))
            assertEquals(ClubReviewScreen(SessionTestFixture.CLUB.value), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun withNoClubToModerateThereIsNoClubReportsSection() = runTest {
        fixture.clubOpenReports = listOf(openReport("3ka"))
        inbox {
            val loaded = awaitUntil { it.clubReports.hasLoaded && it.requests.hasLoaded && !it.requests.isLoading }
            assertEquals(emptyList(), loaded.waitingClubReports)
            assertFalse(loaded.showsClubReports)
            assertEquals(1, loaded.waiting)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun clubReportsThatFailShowOnlyInTheirSectionAndRetry() = runTest {
        fixture.failClubReports = true
        fixture.clubOpenReports = listOf(openReport("3ka"))
        inbox(asClub = true) {
            val failed = awaitUntil { it.clubReports.errorOrNull != null && it.pendingRequests.isNotEmpty() }
            assertTrue(failed.showsClubReports, "the section shows to say it failed")
            assertNull(failed.requests.errorOrNull, "follow requests load on their own")
            assertEquals(1, failed.waiting)

            fixture.failClubReports = false
            failed.eventSink(InboxEvent.RetryClubReports)
            val recovered = awaitUntil { it.waitingClubReports.isNotEmpty() && it.clubReports.errorOrNull == null }
            assertEquals(1, recovered.waitingClubReports.single().open)
            assertEquals(2, recovered.waiting)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private companion object {
        const val BOB = "did:plc:bob"
        const val CAROL = "did:plc:carol"
        const val DAN = "did:plc:dan"
    }
}
