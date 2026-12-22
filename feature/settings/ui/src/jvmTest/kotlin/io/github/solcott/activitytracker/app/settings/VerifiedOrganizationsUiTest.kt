package io.github.solcott.activitytracker.app.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Verified organizations (clubs/delegated-verification). */
@OptIn(ExperimentalTestApi::class)
class VerifiedOrganizationsUiTest {
    @Test
    fun saysTheScopeAndListsTheVouchesWithAStaleOneFlagged() = runComposeUiTest {
        val events = mutableListOf<VerifiedOrganizationsEvent>()
        val state = VerifiedOrganizationsSamples.all.getValue("end").copy(eventSink = { events += it })
        setContent { AppPreview { VerifiedOrganizationsUi(state) } }
        onNodeWithText("You verify leagues", substring = true).assertExists()
        onNodeWithText("in Utah", substring = true).assertExists()
        onNodeWithText("You verify").assertExists()
        onNodeWithText("Utah League").assertExists()
        onNodeWithText("Renamed from Park City MTB · Not shown").assertExists()
        // Verify again is a text button under the stale row's flag, on that row only; Revoke stays under More.
        onNodeWithText("Verify again").performClick()
        assertTrue(events.last() is VerifiedOrganizationsEvent.VerifyAgain)
        onNodeWithContentDescription("More for Lone Peak Composite").performClick()
        onNodeWithText("Revoke").performClick()
        assertTrue(events.last() is VerifiedOrganizationsEvent.AskRevoke)
    }

    @Test
    fun anOutOfScopeMatchSaysWhyAndCantBePicked() = runComposeUiTest {
        val events = mutableListOf<VerifiedOrganizationsEvent>()
        val state = VerifiedOrganizationsSamples.variants.getValue("searching").copy(eventSink = { events += it })
        setContent { AppPreview { VerifiedOrganizationsUi(state) } }
        onNodeWithText("Outside your region").assertExists()
        onNodeWithText("Boise Composite").performClick()
        assertTrue(events.none { it is VerifiedOrganizationsEvent.Pick })
        onNodeWithText("Draper Composite").performClick()
        assertEquals("did:plc:draper", (events.single() as VerifiedOrganizationsEvent.Pick).found.organization.did.value)
    }

    @Test
    fun aClubWhoseSessionCantVouchOffersTheSignInAndNoSearch() = runComposeUiTest {
        val events = mutableListOf<VerifiedOrganizationsEvent>()
        val state = VerifiedOrganizationsSamples.variants.getValue("clubSignIn").copy(eventSink = { events += it })
        setContent { AppPreview { VerifiedOrganizationsUi(state) } }
        onNodeWithText("Utah League").assertExists()
        onNodeWithText("Search organizations").assertDoesNotExist()
        onNodeWithText("Sign in as the club").performClick()
        assertEquals<List<VerifiedOrganizationsEvent>>(listOf(VerifiedOrganizationsEvent.SignInAsClub), events)
    }

    @Test
    fun aFailedSearchShowsItsFailureAndNoMatches() = runComposeUiTest {
        setContent { AppPreview { VerifiedOrganizationsUi(VerifiedOrganizationsSamples.variants.getValue("searchFailed")) } }
        onNodeWithText("Couldn't search organizations", substring = true).assertExists()
        onNodeWithText("Draper Composite").assertDoesNotExist()
    }

    @Test
    fun theConfirmSheetOffersTheRelationAndDelegation() = runComposeUiTest {
        val events = mutableListOf<VerifiedOrganizationsEvent>()
        val state = VerifiedOrganizationsSamples.variants.getValue("confirming").copy(eventSink = { events += it })
        setContent { AppPreview { VerifiedOrganizationsUi(state) } }
        onNodeWithText("Verify Draper Composite").assertExists()
        onNodeWithText("@drapermtb.org").assertExists()
        onNodeWithText("May verify its own teams").performClick()
        assertEquals(VerifiedOrganizationsEvent.SetMayVouch("team", on = true), events.last())
        onNodeWithText("District").performClick()
        assertEquals(VerifiedOrganizationsEvent.SetRelation("district"), events.last())
        onNodeWithText("Verify").performClick()
        assertEquals(VerifiedOrganizationsEvent.Confirm, events.last())
    }

    @Test
    fun revokingAsksFirst() = runComposeUiTest {
        val events = mutableListOf<VerifiedOrganizationsEvent>()
        val state = VerifiedOrganizationsSamples.variants.getValue("revoking").copy(eventSink = { events += it })
        setContent { AppPreview { VerifiedOrganizationsUi(state) } }
        onNodeWithText("Revoke your verification?").assertExists()
        onNodeWithText("Lone Peak Composite stops showing that you verify it.").assertExists()
    }
}
