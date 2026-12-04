package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.filter
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.collections.immutable.toImmutableList

/** The Clubs tab and a club's page (clubs/club-page). */
@OptIn(ExperimentalTestApi::class)
class ClubUiTest {
    private fun show(content: @Composable () -> Unit, checks: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { AppPreview { content() } }
        checks()
    }

    @Test
    fun theTabListsClubsWithTheirRoleAndOpensOne() {
        val events = mutableListOf<ClubsHomeEvent>()
        val state = ClubsHomeSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })
        show({ ClubsHomeUi(state) }) {
            onNodeWithText("Your clubs").assertExists()
            onNodeWithText("Owner").assertExists()
            onNodeWithText("37 members").assertExists()
            onNodeWithText("Ride, Run · Draper, Utah").assertExists()
            onNodeWithText("Lone Peak Riders").performClick()
        }
        assertEquals(ClubsHomeEvent.Open("did:plc:lonepeak"), events.last())
    }

    @Test
    fun theTabLeadsWithInvitesAndOffersSearchNearbyAndCreate() {
        val events = mutableListOf<ClubsHomeEvent>()
        val state = ClubsHomeSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })
        show({ ClubsHomeUi(state) }) {
            onNodeWithText("1 invite").performClick()
            onNodeWithText("Search clubs by name").performClick()
            onNodeWithText("Near you").performScrollTo().assertExists()
            onNodeWithText("Create club").performScrollTo().performClick()
        }
        assertEquals(listOf(ClubsHomeEvent.OpenInvites, ClubsHomeEvent.Search, ClubsHomeEvent.Create), events)
    }

    @Test
    fun aSessionFromBeforeClubsIsOfferedSignInAgainInsteadOfJoinCreateOrAccept() {
        val page = mutableListOf<ClubEvent>()
        show({ ClubUi(ClubSamples.variants.getValue("signInAgain").copy(eventSink = { page += it })) }) {
            onNodeWithText("Join").assertDoesNotExist()
            onNodeWithText("Sign in again").performClick()
        }
        assertEquals(ClubEvent.SignInAgain, page.last())

        val tab = mutableListOf<ClubsHomeEvent>()
        val home = ClubsHomeSamples.all.getValue(SampleKind.LOADED).copy(needsSignIn = true, eventSink = { tab += it })
        show({ ClubsHomeUi(home) }) {
            onNodeWithText("Create club").assertDoesNotExist()
            onNodeWithText("Sign in again").performClick()
        }
        assertEquals(ClubsHomeEvent.SignInAgain, tab.last())
    }

    @Test
    fun searchOffersSportsAndNearMeAndSaysHowFar() {
        val events = mutableListOf<ClubSearchEvent>()
        val state = ClubSearchSamples.variants.getValue("nearMe").copy(eventSink = { events += it })
        show({ ClubSearchUi(state) }) {
            onNodeWithText("Near me").assertExists()
            onNodeWithText("3.20 km").assertExists()
            onNodeWithText("Ride").performClick()
        }
        assertEquals(ClubSearchEvent.SportChosen("ride"), events.last())
    }

    @Test
    fun createSummarisesEachStripAndWaitsForWhatItNeeds() {
        show({ CreateClubUi(CreateClubSamples.filled) }) {
            onNodeWithText("Ride, Run").assertExists()
            onNodeWithText("Draper, Utah").assertExists()
            onNodeWithText("Public · Approve requests").assertExists()
            onAllNodesWithText("Create club").filter(hasClickAction()).onFirst().assertIsEnabled()
        }
        show({ CreateClubUi(CreateClubSamples.all.getValue("blank")) }) {
            onNodeWithText("Pick at least one").assertExists()
            onAllNodesWithText("Create club").filter(hasClickAction()).onFirst().assertIsNotEnabled()
        }
    }

    @Test
    fun aMemberIsAskedOnceWhetherNonMembersMaySeeThem() {
        val events = mutableListOf<ClubEvent>()
        show({ ClubUi(ClubSamples.variants.getValue("askListing").copy(eventSink = { events += it })) }) {
            onNodeWithText("Show you to non-members?").assertExists()
            onNodeWithText("Not now").performClick()
            assertEquals(ClubEvent.AnswerListing(show = false), events.last())
            onNodeWithText("Show me").performClick()
            assertEquals(ClubEvent.AnswerListing(show = true), events.last())
        }
    }

    @Test
    fun aNonMemberOfAClubThatShowsMembersGetsFeedAndAboutButNoStats() =
        show({ ClubUi(ClubSamples.variants.getValue("outsiderOpenFeed")) }) {
            onNodeWithText("Feed").assertExists()
            onNodeWithText("Stats").assertDoesNotExist()
        }

    @Test
    fun createOffersShowMembersToAnyoneInItsAccessStrip() {
        val events = mutableListOf<CreateClubEvent>()
        show({ CreateClubUi(CreateClubSamples.filled.copy(eventSink = { events += it })) }) {
            onNodeWithText("Public · Approve requests").performScrollTo().performClick()
            onNodeWithText("Show members to anyone").performScrollTo().assertIsOff().performClick()
            assertEquals(CreateClubEvent.MembersShownChanged(true), events.last())
        }
    }

    @Test
    fun aWrongHandleOpensItsStripAndSaysWhy() =
        show({ CreateClubUi(CreateClubSamples.all.getValue("badHandle")) }) {
            onNodeWithText("Use 3 to 30 lowercase letters", substring = true).assertExists()
        }

    @Test
    fun withNoClubsTheTabSaysWhatTheyAre() =
        show({ ClubsHomeUi(ClubsHomeSamples.all.getValue(SampleKind.EMPTY)) }) {
            onNodeWithText("You aren't in one yet", substring = true).assertExists()
        }

    @Test
    fun aClubPageShowsHowToJoinAboutAndRules() =
        show({ ClubUi(ClubSamples.all.getValue(SampleKind.LOADED)) }) {
            onNodeWithText("Approve requests").assertExists()
            onNodeWithText("Dawn rides", substring = true).assertExists()
            onNodeWithText("1. No drop").assertExists()
        }

    @Test
    fun theHeaderCardNamesTheClubAndTheBarWaitsUntilItScrollsAway() =
        show({ ClubUi(ClubSamples.all.getValue(SampleKind.LOADED)) }) {
            // The bar's title stays empty while the card shows the name, so the name is said once.
            onAllNodesWithText("Lone Peak Riders").assertCountEquals(1)
            onNodeWithText("37 members").assertExists()
        }

    @Test
    fun aLimitedClubSaysItsMembersArentShared() =
        show({ ClubUi(ClubSamples.variants.getValue("limited")) }) {
            onNodeWithText("doesn't share its members", substring = true).assertExists()
        }

    @Test
    fun theMainActionFollowsMembership() {
        show({ ClubUi(ClubSamples.variants.getValue("request")) }) { onNodeWithText("Request to join").assertExists() }
        show({ ClubUi(ClubSamples.variants.getValue("requested")) }) { onNodeWithText("Cancel request").assertExists() }
        show({ ClubUi(ClubSamples.variants.getValue("inviteOnly")) }) { onNodeWithText("This club joins by invite only.").assertExists() }
        show({ ClubUi(ClubSamples.variants.getValue("invited")) }) { onNodeWithText("Accept invite").assertExists() }
        show({ ClubUi(ClubSamples.variants.getValue("member")) }) { onNodeWithText("Member").assertExists() }
    }

    @Test
    fun aClubPageListsItsFirstMembersWithTheirRoles() =
        show({ ClubUi(ClubSamples.all.getValue(SampleKind.LOADED)) }) {
            onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Moderator"))
            onNodeWithText("Members").assertExists()
            onNodeWithText("Moderator").assertExists()
        }

    @Test
    fun aMemberLandsOnTheFeedWithTheFeedAndAboutControl() =
        show({ ClubUi(ClubSamples.feed.getValue(SampleKind.LOADED)) }) {
            onNodeWithText("Feed").assertExists()
            onNodeWithText("About").assertExists()
            onNodeWithText("Dawn loop on Ghost Falls").assertExists()
            // The folded header: no rules or members on Feed.
            onNodeWithText("No drop", substring = true).assertDoesNotExist()
        }

    @Test
    fun anEmptyFeedSaysSo() =
        show({ ClubUi(ClubSamples.feed.getValue(SampleKind.EMPTY)) }) { onNodeWithText("No activities you can see yet").assertExists() }

    @Test
    fun aMembersOnlyClubOffersNoFeedToAnOutsider() =
        show({ ClubUi(ClubSamples.variants.getValue("request")) }) { onNodeWithText("Feed").assertDoesNotExist() }

    @Test
    fun anOutsiderOfAnOpenClubLandsOnAboutWithFeedOffered() =
        show({ ClubUi(ClubSamples.variants.getValue("outsiderOpenFeed")) }) {
            onNodeWithText("Feed").assertExists()
            onNodeWithText("Join").assertExists()
        }

    @Test
    fun theMemberMenuOffersShowMyActivitiesHere() =
        show({ ClubUi(ClubSamples.feed.getValue(SampleKind.LOADED)) }) {
            onNodeWithText("Member").performClick()
            onNodeWithText("Show my activities here").assertExists()
        }

    @Test
    fun theInvitesRowIsAPlainRowNotASelectedOne() =
        show({ ClubsHomeUi(ClubsHomeSamples.all.getValue(SampleKind.LOADED)) }) {
            onNodeWithText("1 invite").assertExists()
            onAllNodes(isSelected()).assertCountEquals(0)
        }

    @Test
    fun aRequestedClubIsPendingOnTheTab() =
        show({ ClubsHomeUi(ClubsHomeSamples.all.getValue(SampleKind.LOADED)) }) { onNodeWithText("Pending").assertExists() }

    @Test
    fun manageClubGatesEachSectionByRole() {
        val owner = ClubSettingsSamples.all.getValue(SampleKind.LOADED)
        assertTrue(owner.isOwner && owner.canEditClub && owner.canEditAccess)
        val bob = owner.members.single { it.actor.displayName == "Bob" }
        assertEquals(
            listOf(ClubRoleChange.MakeOwner, ClubRoleChange.MakeAdmin, ClubRoleChange.MakeMember, ClubRoleChange.Remove),
            owner.roleChanges(bob),
        )
        assertTrue(owner.roleChanges(owner.members.first()).isEmpty(), "no menu on your own row")
        assertTrue(owner.onlyOwner, "the only owner hands over before leaving")

        val admin = ClubSettingsSamples.variants.getValue("admin")
        assertFalse(admin.isOwner)
        assertTrue(admin.canEditClub)
        assertFalse(admin.canEditAccess, "the join policy, member list and app access are an owner's")
        assertEquals(listOf(ClubRoleChange.MakeMember, ClubRoleChange.Remove), admin.roleChanges(bob), "no Make admin or owner")
        assertTrue(admin.roleChanges(admin.members.first()).isEmpty(), "an owner is out of an admin's reach")

        val moderator = ClubSettingsSamples.variants.getValue("moderator")
        assertFalse(moderator.canEditClub, "no profile, access or rules")
        assertTrue(moderator.roleChanges(bob).isEmpty(), "a moderator can't change another moderator")
        val carol = moderator.members.single { it.actor.displayName == "Carol" }
        assertEquals(listOf(ClubRoleChange.Remove), moderator.roleChanges(carol))
    }

    @Test
    fun aFourthOwnerIsntOffered() {
        val owner = ClubSettingsSamples.all.getValue(SampleKind.LOADED)
        val owners = owner.members.map { it.copy(roles = listOf("owner", "member")) }
        val full = owner.copy(members = (owners + owner.members.last().copy(roles = listOf("member"))).toImmutableList())
        assertFalse(ClubRoleChange.MakeOwner in full.roleChanges(full.members.last()))
    }

    @Test
    fun manageClubShowsAModeratorOnlyRequestsAndMembers() =
        show({ ClubSettingsUi(ClubSettingsSamples.variants.getValue("moderator")) }) {
            onNodeWithText("Join requests").assertExists()
            onNodeWithText("Profile").assertDoesNotExist()
            onNodeWithText("Hand over the club").assertDoesNotExist()
        }

    @Test
    fun manageClubSummarisesItsStripsAndOpensTheirChoices() =
        show({ ClubSettingsUi(ClubSettingsSamples.all.getValue(SampleKind.LOADED)) }) {
            onNodeWithText("You're the only owner").assertExists()
            onNodeWithText("Name and description").assertExists()
            val list = onNode(hasScrollToIndexAction())
            list.performScrollToNode(hasText("Who can join"))
            onNodeWithText("Approve requests").assertExists()
            onNodeWithText("People ask to join", substring = true).assertDoesNotExist()
            onNodeWithText("Who can join").performClick()
            list.performScrollToNode(hasText("People ask to join", substring = true))
            list.performScrollToNode(hasText("I ride Corner Canyon most mornings."))
            list.performScrollToNode(hasText("Wants to join"))
            list.performScrollToNode(hasText("Delete club"))
        }

    @Test
    fun invitePeopleListsWhoMatchesAndWhatWasSent() =
        show({ ClubInvitePeopleUi(ClubInvitePeopleSamples.all.getValue(SampleKind.LOADED)) }) {
            onNodeWithText("Invite").assertExists()
            onNodeWithText("2 invites sent").assertExists()
        }

    @Test
    fun statsShowTheWeeksTotalsAndTheBoardWithTheViewerPinnedUnderIt() =
        show({ ClubUi(ClubSamples.stats.getValue(SampleKind.LOADED)) }) {
            onNodeWithText("Stats").assertExists()
            onNodeWithText("48 activities · 17 members").assertExists()
            onNodeWithText("413 km", substring = true).assertExists()
            onNodeWithText("Leaderboard").performScrollTo()
            onNodeWithText("Bob").assertExists()
            onNodeWithText("64.0 km", substring = true).assertExists()
            onAllNodesWithText("Alice").onFirst().performScrollTo()
            onNodeWithText("Only me never does", substring = true).performScrollTo()
        }

    @Test
    fun aMemberLeftOutOfThisClubsStatsIsOfferedListMe() {
        val events = mutableListOf<ClubEvent>()
        show({ ClubUi(ClubSamples.statsVariants.getValue("notListed").copy(eventSink = { events += it })) }) {
            onNodeWithText("You're not listed in this club's stats").performScrollTo()
            onNodeWithText("List me").performClick()
        }
        assertEquals(listOf<ClubEvent>(ClubEvent.SetListedHere(true)), events)
    }

    @Test
    fun aMemberLeftOutOfEveryClubsStatsIsNotOfferedListMeHere() =
        show({ ClubUi(ClubSamples.statsVariants.getValue("hiddenEverywhere")) }) {
            onNodeWithText("You're not listed in this club's stats").performScrollTo()
            onNodeWithText("List me").assertDoesNotExist()
        }

    @Test
    fun aClubThatNeverCountedAnActivitySaysSoInsteadOfABoard() =
        show({ ClubUi(ClubSamples.statsVariants.getValue("never")) }) {
            onNodeWithText("Stats appear once members record activities").assertExists()
            onNodeWithText("Leaderboard").assertDoesNotExist()
        }

    @Test
    fun theMemberMenuOffersListMeInThisClubsStats() =
        show({ ClubUi(ClubSamples.stats.getValue(SampleKind.LOADED)) }) {
            onNodeWithText("Member").performClick()
            onNodeWithText("List me in this club's stats").assertExists()
        }
}
