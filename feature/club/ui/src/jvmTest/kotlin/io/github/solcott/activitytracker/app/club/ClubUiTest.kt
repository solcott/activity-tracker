package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.filter
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.uistate.ContentState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** The Clubs tab and a club's page (clubs/club-page). */
@OptIn(ExperimentalTestApi::class)
class ClubUiTest {
    private fun show(content: @Composable () -> Unit, checks: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { AppPreview { content() } }
        checks()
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
            onNodeWithContentDescription("Create club").assertDoesNotExist()
            onNodeWithText("Sign in again").performClick()
        }
        assertEquals(ClubsHomeEvent.SignInAgain, tab.last())
    }

    @Test
    fun createSummarisesEachStripAndItsBarSaysWhatItNeeds() {
        show({ CreateClubUi(CreateClubSamples.filled) }) {
            onNodeWithText("Ride, Run").assertExists()
            onNodeWithText("Draper, Utah").assertExists()
            onNodeWithText("Creates the club").assertExists()
            onAllNodesWithText("Create club").filter(hasClickAction()).onFirst().assertIsEnabled()
        }
        show({ CreateClubUi(CreateClubSamples.all.getValue("blank")) }) {
            onNodeWithText("Name the club to go on").assertExists()
            onAllNodesWithText("Create club").filter(hasClickAction()).onFirst().assertIsNotEnabled()
        }
        show({ CreateClubUi(CreateClubSamples.all.getValue("editing")) }) {
            onNodeWithText("Show members to anyone").assertDoesNotExist()
            onNodeWithText("Saves the profile").assertExists()
        }
    }

    @Test
    fun aReservedNameWarnsUnderTheFieldAndCreateStaysEnabled() {
        show({ CreateClubUi(CreateClubSamples.all.getValue("reservedName")) }) {
            onNodeWithText("“Specialized” is a reserved name. Unless this club belongs to Specialized, it will show as its handle.")
                .performScrollTo()
                .assertExists()
            onAllNodesWithText("Create club").filter(hasClickAction()).onFirst().assertIsEnabled()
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
            // Under the save bar once scrolled to, so it's switched by its action rather than a tap at its centre.
            onNode(isToggleable() and hasText("Show members to anyone", substring = true))
                .performScrollTo()
                .assertIsOff()
                .performSemanticsAction(SemanticsActions.OnClick)
            assertEquals(CreateClubEvent.MembersShownChanged(true), events.last())
        }
    }

    @Test
    fun theKindStripOffersATrailOrganization() {
        val events = mutableListOf<CreateClubEvent>()
        show({ CreateClubUi(CreateClubSamples.filled.copy(eventSink = { events += it })) }) {
            onNodeWithText("Kind").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
            onNodeWithText("Trail organization").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
            assertEquals(CreateClubEvent.KindChanged(ClubKind.ORGANIZATION), events.last())
        }
        show({ CreateClubUi(CreateClubSamples.all.getValue("organization")) }) {
            onNodeWithText("Trail organization").assertExists()
        }
    }

    @Test
    fun aWrongHandleOpensItsStripAndSaysWhy() =
        show({ CreateClubUi(CreateClubSamples.all.getValue("badHandle")) }) {
            onNodeWithText("Use 3 to 30 lowercase letters", substring = true).assertExists()
        }

    @Test
    fun aClubPageShowsHowToJoinAboutAndRules() =
        show({ ClubUi(ClubSamples.all.getValue(SampleKind.LOADED)) }) {
            onNodeWithText("Dawn rides", substring = true).assertExists()
            onNodeWithText("1. No drop").assertExists()
        }

    @Test
    fun theHeaderCardNamesTheClubAndTheBarWaitsUntilItScrollsAway() =
        show({ ClubUi(ClubSamples.all.getValue(SampleKind.LOADED)) }) {
            // The bar's title stays empty while the header shows the name, so the name is said once; the line under it ends with the count.
            onAllNodesWithText("Lone Peak Riders").assertCountEquals(1)
            onNodeWithText("37 members", substring = true).assertExists()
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
            onNodeWithText("Members (37)").assertExists()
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
    fun manageClubShowsAModeratorPeopleAloneWithNoControl() =
        show({ ClubSettingsUi(ClubSettingsSamples.variants.getValue("moderator")) }) {
            onNodeWithText("Join requests (2)").assertExists()
            onNodeWithText("Club").assertDoesNotExist()
            onNodeWithText("Profile").assertDoesNotExist()
            onNodeWithText("Hand over the club").assertDoesNotExist()
        }

    @Test
    fun manageClubOpensOnPeopleWithRequestsInvitesAndMembers() {
        val events = mutableListOf<ClubSettingsEvent>()
        val owner = ClubSettingsSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })
        show({ ClubSettingsUi(owner) }) {
            onNodeWithContentDescription("2 waiting to join").assertExists()
            onNodeWithText("I ride Corner Canyon most mornings.").assertExists()
            onNodeWithText("Wants to join").assertExists()
            onAllNodesWithText("Approve").onFirst().performClick()
            assertEquals(ClubSettingsEvent.Approve("did:plc:dana"), events.last())
            val list = onNode(hasScrollToIndexAction())
            list.performScrollToNode(hasText("Invites waiting (2)"))
            onAllNodesWithText("Revoke").onFirst().performScrollTo().performClick()
            assertEquals(ClubSettingsEvent.Revoke("did:plc:frank"), events.last())
            onNodeWithText("Invite people").performScrollTo().performClick()
            assertEquals(ClubSettingsEvent.InvitePeople, events.last())
            list.performScrollToNode(hasText("Members (3)"))
            list.performScrollToNode(hasText("You · Owner"))
            onNodeWithText("Filter members").assertDoesNotExist()
            list.performScrollToNode(hasText("Club"))
            onNodeWithText("Club").performClick()
            assertEquals(ClubSettingsEvent.ViewChosen(ClubSettingsPart.Club), events.last())
        }
    }

    @Test
    fun manageClubsClubViewLeadsWithTheProfileAndEndsWithOwnership() =
        show({ ClubSettingsUi(ClubSettingsSamples.variants.getValue("club")) }) {
            onNodeWithText("You're the only owner").assertExists()
            onNodeWithText("Profile").assertExists()
            val list = onNode(hasScrollToIndexAction())
            list.performScrollToNode(hasText("Who can join"))
            onNodeWithText("Approve requests").assertExists()
            list.performScrollToNode(hasText("Discussions"))
            list.performScrollToNode(hasText("Hand over the club"))
            list.performScrollToNode(hasText("Delete club"))
        }

    @Test
    fun anAdminsClubViewHasNoAccessOrOwnership() =
        show({ ClubSettingsUi(ClubSettingsSamples.variants.getValue("adminClub")) }) {
            onNodeWithText("Access").assertDoesNotExist()
            onNodeWithText("Delete club").assertDoesNotExist()
        }

    @Test
    fun aLongMemberListOffersAFilter() =
        show({ ClubSettingsUi(ClubSettingsSamples.variants.getValue("manyMembers")) }) {
            onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Filter members"))
        }

    @Test
    fun invitePeopleSaysWhyARowCantBeInvited() {
        show({ ClubInvitePeopleUi(ClubInvitePeopleSamples.all.getValue("follows")) }) {
            onNodeWithText("Invite to Lone Peak Riders").assertExists()
            onNodeWithText("Member").assertExists()
            onNodeWithText("Invited").assertExists()
            onAllNodesWithText("Invite").filter(hasClickAction()).assertCountEquals(1)
        }
        show({ ClubInvitePeopleUi(ClubInvitePeopleSamples.all.getValue("noInbox")) }) {
            onNodeWithText("Needs to open Clubs first").assertExists()
        }
    }

    @Test
    fun statsShowTheWeeksTotalsAndTheBoardWithTheViewerPinnedUnderIt() =
        show({ ClubUi(ClubSamples.stats.getValue(SampleKind.LOADED)) }) {
            onNodeWithText("Stats").assertExists()
            onNodeWithText("48 activities · 17 members").assertExists()
            // The totals, and the header's figures (clubs/club-page).
            onAllNodesWithText("413 km", substring = true).assertCountEquals(2)
            // The header and the week sit over the view, so the board's rows start below the first screen.
            val list = onNode(hasScrollToIndexAction())
            list.performScrollToNode(hasText("Leaderboard"))
            list.performScrollToNode(hasText("Bob"))
            onNodeWithText("64.0 km", substring = true).assertExists()
            list.performScrollToNode(hasText("Alice"))
            list.performScrollToNode(hasText("Only me never does", substring = true))
        }

    @Test
    fun aMemberLeftOutOfThisClubsStatsIsOfferedListMe() {
        val events = mutableListOf<ClubEvent>()
        show({ ClubUi(ClubSamples.statsVariants.getValue("notListed").copy(eventSink = { events += it })) }) {
            onNode(hasScrollToIndexAction()).performScrollToNode(hasText("You're not listed in this club's stats"))
            onNodeWithText("List me").performClick()
        }
        assertEquals(listOf<ClubEvent>(ClubEvent.SetListedHere(true)), events)
    }

    @Test
    fun aMemberLeftOutOfEveryClubsStatsIsNotOfferedListMeHere() =
        show({ ClubUi(ClubSamples.statsVariants.getValue("hiddenEverywhere")) }) {
            onNode(hasScrollToIndexAction()).performScrollToNode(hasText("You're not listed in this club's stats"))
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

    @Test
    fun aMembersHeaderHasTheWeeksFiguresAndTheWeekFollowsIt() {
        val events = mutableListOf<ClubEvent>()
        val state = ClubSamples.feed.getValue(SampleKind.LOADED).copy(eventSink = { events += it })
        show({ ClubUi(state) }) {
            onNodeWithText("Lone Peak Riders").assertExists()
            onNodeWithText("Ride, Run · Draper, Utah · 37 members").assertExists()
            onNodeWithText("Member").assertExists()
            // The figures under "This week", then the week, whose heading is only read out.
            onNodeWithText("This week").assertExists()
            onNodeWithText("17").assertExists()
            onNodeWithText("48").assertExists()
            onNodeWithText("413 km").assertExists()
            onNodeWithContentDescription("This week").assertExists()
            onNodeWithText("Tuesday night ride", substring = true).assertExists()
            onNodeWithContentDescription("This week: events on Tuesday, Saturday, today is Monday").assertExists()
            onNodeWithContentDescription("Saturday: Saturday canyon ride").performScrollTo().performClick()
        }
        assertTrue(events.last() is ClubEvent.OpenEvent)
    }

    @Test
    fun withEventsOffTheHeaderAloneShowsTheWeek() =
        show({ ClubUi(ClubSamples.week.getValue("eventsOff")) }) {
            onNodeWithText("This week").assertExists()
            onNodeWithContentDescription("This week", substring = true).assertDoesNotExist()
            onNodeWithText("17").assertExists()
        }

    /** Every row of the club's week starts where the header's words do (DESIGN.md "Card rows"). */
    @Test
    fun theWeeksGoalRowsStandUnderTheHeadersWords() {
        show({ ClubUi(ClubSamples.week.getValue("clubGoal")) }) {
            val words = onNodeWithText("This week").getBoundsInRoot()
            assertEquals(words.left, onNodeWithText("10,000 km in December", useUnmergedTree = true).getBoundsInRoot().left)
        }
        show({ ClubUi(ClubSamples.week.getValue("setClubGoal")) }) {
            val words = onNodeWithText("This week").getBoundsInRoot()
            // The label follows the 24dp plus and the 12dp gap after it.
            assertEquals(words.left + 36.dp, onNodeWithText("Set a club goal", useUnmergedTree = true).getBoundsInRoot().left)
        }
    }

    @Test
    fun aWeekWithNothingHasNoCard() =
        show({ ClubUi(ClubSamples.week.getValue("nothingThisWeek")) }) { onNodeWithText("This week").assertDoesNotExist() }

    @Test
    fun aboutLeavesTheWeekOutAndOffersAllMembers() {
        val events = mutableListOf<ClubEvent>()
        val state = ClubSamples.week.getValue("memberOnAbout").copy(eventSink = { events += it })
        show({ ClubUi(state) }) {
            onNodeWithContentDescription("This week").assertDoesNotExist()
            onNode(hasScrollToIndexAction()).performScrollToNode(hasText("All 37"))
            onNodeWithText("All 37").performClick()
        }
        assertEquals(ClubEvent.ShowAllMembers, events.last())
    }

    @Test
    fun manageClubSaysWhyRequestsAndMembersCouldntBeReadAndClaimsNothingOfThem() {
        val events = mutableListOf<ClubSettingsEvent>()
        val state =
            ClubSettingsSamples.all
                .getValue(SampleKind.LOADED)
                .copy(
                    requests = persistentListOf(),
                    requestsRead = false,
                    requestsError = UiError(UiError.Kind.LoadJoinRequests),
                    members = persistentListOf(),
                    membersRead = false,
                    membersError = UiError(UiError.Kind.LoadClub),
                    eventSink = { events += it },
                )
        show({ ClubSettingsUi(state) }) {
            onNodeWithText("No one is waiting to join").assertDoesNotExist()
            onNodeWithText("You're the only owner").assertDoesNotExist()
            onAllNodesWithText("Retry")[0].performClick()
            onAllNodesWithText("Retry")[1].performClick()
        }
        assertEquals(listOf<ClubSettingsEvent>(ClubSettingsEvent.Retry, ClubSettingsEvent.Retry), events)
    }

    @Test
    fun editProfileShowsNoFormUntilTheProfileIsRead() {
        val events = mutableListOf<CreateClubEvent>()
        val state =
            CreateClubSamples.all
                .getValue("editing")
                .copy(
                    loaded = false,
                    loadError = UiError(UiError.Kind.LoadClub),
                    eventSink = { events += it },
                )
        show({ EditClubProfileUi(state) }) {
            onNodeWithText("Sports").assertDoesNotExist()
            onNodeWithText("Save").assertDoesNotExist()
            onNodeWithText("Retry").performClick()
        }
        assertEquals(listOf<CreateClubEvent>(CreateClubEvent.Retry), events)
    }

    @Test
    fun theReviewWithoutASessionAsTheClubOffersSigningInRatherThanAFailure() {
        val events = mutableListOf<ClubReviewEvent>()
        val state =
            ClubReviewSamples.all
                .getValue(SampleKind.LOADED)
                .copy(
                    queue = ContentState(persistentListOf()),
                    canReview = false,
                    eventSink = { events += it },
                )
        show({ ClubReviewUi(state) }) {
            onNodeWithText("Retry").assertDoesNotExist()
            onNode(hasText("Sign in as the club") and hasClickAction()).performClick()
        }
        assertEquals(listOf<ClubReviewEvent>(ClubReviewEvent.SignInAsClub), events)
    }

    @Test
    fun manageClubKeepsFeaturesWithRetryWhenDiscussionsCouldntBeRead() {
        val events = mutableListOf<ClubSettingsEvent>()
        val state =
            ClubSettingsSamples.variants
                .getValue("club")
                .copy(
                    discussionsOn = null,
                    discussionsError = UiError(UiError.Kind.LoadClubThreads),
                    eventSink = { events += it },
                )
        show({ ClubSettingsUi(state) }) {
            onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Features"))
            onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Retry"))
            onNodeWithText("Retry").performClick()
        }
        assertEquals(listOf<ClubSettingsEvent>(ClubSettingsEvent.Retry), events)
    }

    @Test
    fun aThreadWhoseClubCouldntBeReadOffersRetry() {
        val events = mutableListOf<ClubThreadEvent>()
        val state =
            ClubThreadSamples.all
                .getValue(SampleKind.LOADED)
                .copy(
                    clubError = UiError(UiError.Kind.LoadClub),
                    eventSink = { events += it },
                )
        show({ ClubThreadUi(state) }) { onAllNodesWithText("Retry").onFirst().performClick() }
        assertTrue(events.single() is ClubThreadEvent.Retry || events.single() is ClubThreadEvent.RetryThreads)
    }

    @Test
    fun goalsThatCouldntBeReadAreRetriedAndNoneIsOffered() {
        val events = mutableListOf<ClubEvent>()
        val loaded = ClubSamples.feed.getValue(SampleKind.LOADED)
        val week = checkNotNull(loaded.week).copy(goalsError = UiError(UiError.Kind.LoadGoals), offersSetGoal = false)
        show({ ClubUi(loaded.copy(week = week, eventSink = { events += it })) }) {
            onNodeWithText("Set a club goal").assertDoesNotExist()
            onNodeWithText("Retry").performClick()
        }
        assertTrue(ClubEvent.Retry in events)
    }
}
