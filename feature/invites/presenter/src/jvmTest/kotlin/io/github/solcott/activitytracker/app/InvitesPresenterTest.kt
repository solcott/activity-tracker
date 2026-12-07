package io.github.solcott.activitytracker.app

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.invites.AcceptInviteEvent
import io.github.solcott.activitytracker.app.invites.AcceptInvitePresenter
import io.github.solcott.activitytracker.app.invites.AcceptInviteScreen
import io.github.solcott.activitytracker.app.invites.AddPeopleEvent
import io.github.solcott.activitytracker.app.invites.AddPeoplePresenter
import io.github.solcott.activitytracker.app.invites.AddPeopleScreen
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityInviteRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.GetActivityInvite
import io.github.solcott.activitytracker.lexicon.app.InviteStatus
import io.github.solcott.activitytracker.lexicon.app.InviteView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.rkey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/** Accepting an invite, and adding people (feed/activity-invites); the invites list is the Inbox's (InboxPresenterTest). */
class InvitesPresenterTest {
    private val fixture = SessionTestFixture()
    private val bob = Did("did:plc:bob")
    private val start = Instant.parse("2026-10-14T07:00:00Z")
    private val bobsRide = AtUri.of(bob, Nsid.FEED_ACTIVITY, "3kbride000001")
    private val invite =
        InviteView(
            uri = AtUri.of(bob, Nsid.FEED_ACTIVITY_INVITE, ActivityInviteRecord.rkey("3kbride000001", fixture.did)),
            activity = bobsRide,
            inviter = ProfileViewBasic(did = bob, handle = Handle("bob.test"), displayName = "Bob"),
            record = ActivityRecord(sport = Sport.RIDE, startedAt = start, elapsedTime = 3600, createdAt = start, title = "Gravel loop"),
            createdAt = start,
        )
    private val ownRide = AtUri.of(fixture.did, Nsid.FEED_ACTIVITY, "3kaliceride01")

    @Test
    fun acceptingPrefillsTheTitlePublishesTheCopyAndGoesBack() = runTest {
        fixture.inviteServed[invite.uri.value] = GetActivityInvite.Output(invite)
        val repos = fixture.repos()
        val screen = AcceptInviteScreen(invite.uri.value)
        val navigator = FakeNavigator(screen)
        presenterTestOf({ AcceptInvitePresenter(screen, navigator, repos.invites, repos.defaults, repos.auth) }) {
            val loaded = awaitUntil { it.content.data != null && it.title.text.isNotEmpty() }
            assertEquals("Gravel loop", loaded.title.text.toString())
            loaded.eventSink(AcceptInviteEvent.Accept)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aGoneInviteFailsToLoad() = runTest {
        val repos = fixture.repos()
        val screen = AcceptInviteScreen(invite.uri.value)
        presenterTestOf({ AcceptInvitePresenter(screen, FakeNavigator(screen), repos.invites, repos.defaults, repos.auth) }) {
            assertNotNull(awaitUntil { it.content.status is io.github.solcott.uistate.LoadStatus.Failed })
        }
    }

    @Test
    fun addingAFollowerListsThemPendingAndAnOfflineAddIsListedAndSentLater() = runTest {
        fixture.followers = listOf("did:plc:carol", "did:plc:dave")
        val repos = fixture.repos()
        val screen = AddPeopleScreen(ownRide.value)
        presenterTestOf({ AddPeoplePresenter(screen, FakeNavigator(screen), repos.invites, repos.auth) }) {
            val loaded = awaitUntil { it.content.data.followers.size == 2 }
            loaded.eventSink(AddPeopleEvent.Add(Did("did:plc:carol")))
            val added = awaitUntil { it.content.data.invitees.isNotEmpty() }
            assertEquals(InviteStatus.PENDING, added.content.data.invitees.single().status)
            assertEquals(listOf(Did("did:plc:dave")), added.content.data.followers.map { it.did })

            fixture.offline = true
            added.eventSink(AddPeopleEvent.Add(Did("did:plc:dave")))
            val both = awaitUntil { it.content.data.invitees.size == 2 }
            assertNull(both.error, "queued, so nothing failed")
            assertTrue(both.content.data.followers.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(2, repos.activities.sync(), "both adds queued until the server answers")
        fixture.offline = false
        assertEquals(0, repos.activities.sync())
    }

    @Test
    fun removingAPendingInviteeOffersThemAgain() = runTest {
        fixture.followers = listOf("did:plc:carol")
        val repos = fixture.repos()
        val screen = AddPeopleScreen(ownRide.value)
        presenterTestOf({ AddPeoplePresenter(screen, FakeNavigator(screen), repos.invites, repos.auth) }) {
            awaitUntil { it.content.data.followers.size == 1 }.eventSink(AddPeopleEvent.Add(Did("did:plc:carol")))
            val added = awaitUntil { it.content.data.invitees.isNotEmpty() }
            added.eventSink(AddPeopleEvent.Remove(added.content.data.invitees.single()))
            val removed = awaitUntil { it.content.data.invitees.isEmpty() }
            assertEquals(listOf(Did("did:plc:carol")), removed.content.data.followers.map { it.did })
        }
    }

    @Test
    fun typingNarrowsTheFollowersByWordStarts() = runTest {
        fixture.followers = listOf("did:plc:carol", "did:plc:dave", "did:plc:caroline")
        val repos = fixture.repos()
        val screen = AddPeopleScreen(ownRide.value)
        presenterTestOf({ AddPeoplePresenter(screen, FakeNavigator(screen), repos.invites, repos.auth) }) {
            val loaded = awaitUntil { it.followers.size == 3 }
            assertEquals(3, loaded.shownFollowers.size, "a blank search shows everyone")
            loaded.query.setTextAndPlaceCursorAtEnd("CAR")
            val narrowed = awaitUntil { it.searched == "CAR" }
            assertEquals(listOf(Did("did:plc:carol"), Did("did:plc:caroline")), narrowed.shownFollowers.map { it.did })
            assertFalse(narrowed.noMatch)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSearchThatFindsNoOneSaysSo() = runTest {
        fixture.followers = listOf("did:plc:carol")
        val repos = fixture.repos()
        val screen = AddPeopleScreen(ownRide.value)
        presenterTestOf({ AddPeoplePresenter(screen, FakeNavigator(screen), repos.invites, repos.auth) }) {
            awaitUntil { it.followers.size == 1 }.query.setTextAndPlaceCursorAtEnd("zed")
            val none = awaitUntil { it.searched == "zed" }
            assertTrue(none.shownFollowers.isEmpty())
            assertTrue(none.noMatch)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun addingFromANarrowedListKeepsTheSearch() = runTest {
        fixture.followers = listOf("did:plc:carol", "did:plc:caroline", "did:plc:dave")
        val repos = fixture.repos()
        val screen = AddPeopleScreen(ownRide.value)
        presenterTestOf({ AddPeoplePresenter(screen, FakeNavigator(screen), repos.invites, repos.auth) }) {
            awaitUntil { it.followers.size == 3 }.query.setTextAndPlaceCursorAtEnd("car")
            awaitUntil { it.searched == "car" }.eventSink(AddPeopleEvent.Add(Did("did:plc:caroline")))
            val added = awaitUntil { it.invitees.isNotEmpty() }
            assertEquals(Did("did:plc:caroline"), added.invitees.single().invitee.did)
            assertEquals("car", added.searched)
            assertEquals(listOf(Did("did:plc:carol")), added.shownFollowers.map { it.did })
            cancelAndIgnoreRemainingEvents()
        }
    }
}
