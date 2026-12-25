package io.github.solcott.activitytracker.app.profile

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * An organization account's page (clubs/organization-accounts): its kind, badge and grant, the club it posts through, its latest updates.
 */
@OptIn(ExperimentalTestApi::class)
class ProfileOrganizationUiTest {
    private val organization = ProfileSamples.variants.getValue("organization")

    @Test
    fun itLeadsWithItsBadgeAndGrantAndOpensItsClub() = runComposeUiTest {
        val events = mutableListOf<ProfileEvent>()
        setContent { AppPreview { ProfileUi(organization.copy(eventSink = { events += it })) } }
        onNodeWithText("Manages trails in Salt Lake County", substring = true).assertExists()
        onNodeWithText("slco.gov · Government", substring = true, useUnmergedTree = true).assertExists()
        onNodeWithText("Posts trail updates through SLCo Parks Trails").performClick()
        assertEquals(ProfileEvent.OpenClub("did:plc:slcoparks"), events.last())
    }

    /** An organization's page opens on Updates, its tabs Updates and Posts; its updates open their trails. */
    @Test
    fun itOpensOnUpdatesWhichOpenTheirTrails() = runComposeUiTest {
        val events = mutableListOf<ProfileEvent>()
        setContent { AppPreview { ProfileUi(organization.copy(eventSink = { events += it })) } }
        onNodeWithText("Activities").assertDoesNotExist()
        val first = organization.organizationUpdates.first()
        onAllNodes(hasScrollAction()).onFirst().performScrollToKey("updates")
        onNodeWithText(first.name, substring = true, useUnmergedTree = true).performClick()
        assertEquals(ProfileEvent.OpenTrail(first), events.last())
        onNodeWithText("Posts").performClick()
        assertEquals(ProfileEvent.SelectTab(ProfileTab.Posts), events.last())
    }

    @Test
    fun withNoUpdatesItSaysSo() = runComposeUiTest {
        setContent { AppPreview { ProfileUi(ProfileSamples.variants.getValue("organizationNoUpdates")) } }
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("No trail updates yet"))
        onNodeWithText("No trail updates yet").assertExists()
    }

    /** On its own page while its club doesn't list it back, a notice names the club and opens Settings → Organization. */
    @Test
    fun itsOwnPageSaysTheClubOwesItsSide() = runComposeUiTest {
        val events = mutableListOf<ProfileEvent>()
        val waiting = ProfileSamples.variants.getValue("organizationWaiting")
        setContent { AppPreview { ProfileUi(waiting.copy(eventSink = { events += it })) } }
        onNodeWithText("SLCo Parks Trails doesn't list this organization yet").assertExists()
        onNodeWithText("Open settings").performClick()
        assertEquals(ProfileEvent.OpenOrganizationSettings, events.last())
    }

    /**
     * A race organizer's page (clubs/organization-accounts): its kind, then Races and Posts, opening on Races, whose cards open the race.
     */
    @Test
    fun aRaceOrganizerOpensOnItsRaces() = runComposeUiTest {
        val events = mutableListOf<ProfileEvent>()
        val organizer = ProfileSamples.variants.getValue("raceOrganizer")
        setContent { AppPreview { ProfileUi(organizer.copy(eventSink = { events += it })) } }
        onNodeWithText("Race organizer", useUnmergedTree = true).assertExists()
        onNodeWithText("Updates").assertDoesNotExist()
        onNodeWithText("Races").assertExists()
        val race = organizer.races.items[1]
        onAllNodes(hasScrollAction()).onFirst().performScrollToKey("race:${race.uri.value}")
        onNodeWithText(race.name, useUnmergedTree = true).performClick()
        assertEquals(ProfileEvent.OpenRace(race.uri.value), events.last())
        onNodeWithText("Posts").performClick()
        assertEquals(ProfileEvent.SelectTab(ProfileTab.Posts), events.last())
    }

    @Test
    fun aRaceOrganizerWithNoRacesItsViewerMaySeeSaysSo() = runComposeUiTest {
        setContent { AppPreview { ProfileUi(ProfileSamples.variants.getValue("raceOrganizerEmpty")) } }
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("No races yet"))
        onNodeWithText("No races yet").assertExists()
    }

    @Test
    fun anAthleteKeepsActivities() = runComposeUiTest {
        setContent { AppPreview { ProfileUi(ProfileSamples.loaded) } }
        onNodeWithText("Updates").assertDoesNotExist()
        onAllNodesWithText("Activities").onFirst().assertExists()
    }

    /** A counted brand's page: the Brand chip and its plain domain badge, then its posts under the header with no tab row. */
    @Test
    fun aBrandListsItsPostsWithNoTabRow() = runComposeUiTest {
        val brand = ProfileSamples.variants.getValue("brand")
        setContent { AppPreview { ProfileUi(brand) } }
        onNodeWithText("Brand", useUnmergedTree = true).assertExists()
        onAllNodesWithText("trek.test", substring = true, useUnmergedTree = true).onFirst().assertExists()
        onNodeWithText("Posts").assertDoesNotExist()
        onNodeWithText("Activities").assertDoesNotExist()
        onNodeWithText("Updates").assertDoesNotExist()
    }

    /** feed/mentions: a bio's mentions are links to their pages. */
    @Test
    fun aMentionInABioOpensItsPage() = runComposeUiTest {
        val events = mutableListOf<ProfileEvent>()
        setContent { AppPreview { ProfileUi(ProfileSamples.variants.getValue("mentions").copy(eventSink = { events += it })) } }
        onNodeWithText("most weekends", substring = true).performFirstLinkClick()
        assertEquals("woods", (events.single() as ProfileEvent.OpenMention).target.substringAfterLast('/'))
    }
}
