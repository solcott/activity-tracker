package io.github.solcott.activitytracker.app.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** Settings → Clubs (clubs/club-feed): the default, then a switch per club. */
@OptIn(ExperimentalTestApi::class)
class ClubsSettingsUiTest {
    @Test
    fun eachClubHasItsOwnSwitch() = runComposeUiTest {
        val events = mutableListOf<ClubsSettingsEvent>()
        setContent {
            AppPreview { ClubsSettingsUi(ClubsSettingsSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })) }
        }
        onNodeWithText("Show my activities in club feeds").assertIsOn()
        onNodeWithText("Wasatch Gravel Collective").performScrollTo().assertIsOff()
        onNodeWithText("Lone Peak Runners").performScrollTo().performClick()
        assertEquals(ClubsSettingsEvent.ClubShownChanged("did:plc:lonepeak", false), events.last())
    }

    @Test
    fun theDefaultSendsItsChoice() = runComposeUiTest {
        val events = mutableListOf<ClubsSettingsEvent>()
        setContent {
            AppPreview { ClubsSettingsUi(ClubsSettingsSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })) }
        }
        onNodeWithText("Show my activities in club feeds").performClick()
        assertEquals(ClubsSettingsEvent.ShowByDefaultChanged(false), events.last())
    }

    @Test
    fun noClubsSaysSo() = runComposeUiTest {
        setContent { AppPreview { ClubsSettingsUi(ClubsSettingsSamples.variants.getValue("noClubs")) } }
        onNodeWithText("You're not in a club yet.").assertExists()
        onNodeWithText("Your clubs").assertDoesNotExist()
    }

    @Test
    fun anOldSignInIsToldToSignInAgain() = runComposeUiTest {
        setContent { AppPreview { ClubsSettingsUi(ClubsSettingsSamples.variants.getValue("signInAgain")) } }
        onNodeWithText("Sign in again to choose where your activities show.").assertExists()
        onNodeWithText("Lone Peak Runners").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun aFailedSaveSaysWhy() = runComposeUiTest {
        setContent { AppPreview { ClubsSettingsUi(ClubsSettingsSamples.variants.getValue("saveFailed")) } }
        onNodeWithText("Couldn't save where your activities show", substring = true).assertExists()
    }
}
