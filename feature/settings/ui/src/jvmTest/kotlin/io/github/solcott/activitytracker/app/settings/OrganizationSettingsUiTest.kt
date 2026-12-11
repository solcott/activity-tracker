package io.github.solcott.activitytracker.app.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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

    @Test
    fun declaredShowsTheFormAndSaves() = runComposeUiTest {
        val events = mutableListOf<OrganizationSettingsEvent>()
        setContent {
            AppPreview {
                OrganizationSettingsUi(OrganizationSettingsSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it }))
            }
        }
        onNodeWithText("Land manager").assertExists()
        onNodeWithText("SLCo Parks Trails").assertExists()
        onNodeWithText("Save").performClick()
        assertEquals(OrganizationSettingsEvent.Save, events.last())
        onNodeWithText("Stop being an organization").performClick()
        assertEquals(OrganizationSettingsEvent.Undeclare, events.last())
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
        setContent {
            AppPreview { OrganizationSettingsUi(OrganizationSettingsSamples.all.getValue(SampleKind.LOADED).copy(saving = true)) }
        }
        onNodeWithText("Save").assertIsNotEnabled()
    }
}
