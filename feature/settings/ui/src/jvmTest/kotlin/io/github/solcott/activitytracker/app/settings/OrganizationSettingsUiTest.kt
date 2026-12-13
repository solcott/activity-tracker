package io.github.solcott.activitytracker.app.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class OrganizationSettingsUiTest {
    @Test
    fun notDeclaredOffersDeclaring() = runComposeUiTest {
        val events = mutableListOf<OrganizationSettingsEvent>()
        setContent {
            AppPreview {
                OrganizationSettingsUi(OrganizationSettingsSamples.variants.getValue("notDeclared").copy(eventSink = { events += it }))
            }
        }
        onNodeWithText("Make this account an organization").performClick()
        assertEquals(OrganizationSettingsEvent.Declare, events.last())
    }

    /** The save bar names what changed and saves; Stop being an organization is a row in its own card. */
    @Test
    fun theSaveBarNamesTheChanges() = runComposeUiTest {
        val events = mutableListOf<OrganizationSettingsEvent>()
        setContent {
            AppPreview {
                OrganizationSettingsUi(OrganizationSettingsSamples.variants.getValue("edited").copy(eventSink = { events += it }))
            }
        }
        onNodeWithText("Land manager").assertExists()
        onNodeWithText("2 changes").assertExists()
        onNodeWithText("Club, Contact").assertExists()
        onNodeWithText("Save").performClick()
        assertEquals(OrganizationSettingsEvent.Save, events.last())
        onNodeWithText("Stop being an organization").performScrollTo().performClick()
        assertEquals(OrganizationSettingsEvent.Undeclare, events.last())
    }

    /** With nothing changed, the bar says so and Save waits. */
    @Test
    fun nothingChangedHoldsSave() = runComposeUiTest {
        setContent { AppPreview { OrganizationSettingsUi(OrganizationSettingsSamples.all.getValue(SampleKind.LOADED)) } }
        onNodeWithText("No changes").assertExists()
        onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test
    fun choosingAClub() = runComposeUiTest {
        val events = mutableListOf<OrganizationSettingsEvent>()
        setContent {
            AppPreview {
                OrganizationSettingsUi(OrganizationSettingsSamples.variants.getValue("noClubChosen").copy(eventSink = { events += it }))
            }
        }
        onNodeWithText("Link a club to post trail updates", substring = true).assertDoesNotExist()
        onNodeWithText("Club").performClick()
        onNodeWithText("Link a club to post trail updates").assertExists()
        onNodeWithText("Lone Peak Runners").performClick()
        assertEquals(OrganizationSettingsEvent.ClubChanged("did:plc:lonepeak"), events.last())
    }

    @Test
    fun savingIsHeldWhileSaving() = runComposeUiTest {
        setContent { AppPreview { OrganizationSettingsUi(OrganizationSettingsSamples.variants.getValue("edited").copy(saving = true)) } }
        onNodeWithText("Saving…").assertIsNotEnabled()
    }

    /** Back with changes asks first; Discard answers through the state. */
    @Test
    fun discardingAsks() = runComposeUiTest {
        val events = mutableListOf<OrganizationSettingsEvent>()
        setContent {
            AppPreview {
                OrganizationSettingsUi(
                    OrganizationSettingsSamples.variants.getValue("confirmingDiscard").copy(eventSink = { events += it }),
                )
            }
        }
        onNodeWithText("Discard").performClick()
        assertEquals(OrganizationSettingsEvent.Discard, events.last())
    }

    /** A brand has no club strip, and its notice says where its review stands. */
    @Test
    fun aBrandShowsItsReviewAndNoClub() = runComposeUiTest {
        setContent { AppPreview { OrganizationSettingsUi(OrganizationSettingsSamples.variants.getValue("brandWaitingForReview")) } }
        onNodeWithText("Brand").assertExists()
        onNodeWithText("Waiting for review").assertExists()
        onNodeWithText("Club").assertDoesNotExist()
    }

    /** An approved brand shows no notice. */
    @Test
    fun anApprovedBrandShowsNoNotice() = runComposeUiTest {
        setContent { AppPreview { OrganizationSettingsUi(OrganizationSettingsSamples.variants.getValue("brandApproved")) } }
        onNodeWithText("Waiting for review").assertDoesNotExist()
        onNodeWithText("Not approved as a brand").assertDoesNotExist()
        onNodeWithText("Club").assertDoesNotExist()
    }
}
