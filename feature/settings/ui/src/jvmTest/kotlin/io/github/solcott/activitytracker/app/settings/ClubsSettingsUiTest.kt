package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** Settings → Clubs (clubs/club-feed, clubs/club-stats): the two defaults, then a strip per club with its Feed and Stats switches. */
@OptIn(ExperimentalTestApi::class)
class ClubsSettingsUiTest {
    @Test
    fun eachClubSummarisesBothChoicesAndOpensToItsSwitches() = runComposeUiTest {
        val events = mutableListOf<ClubsSettingsEvent>()
        setContent {
            AppPreview { ClubsSettingsUi(ClubsSettingsSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })) }
        }
        onNodeWithText("Show my activities in club feeds").assertIsOn()
        onNodeWithText("List me in club stats").assertIsOn()
        onNodeWithText("Not in feed · In stats").performScrollTo()
        onNodeWithText("In feed · Not in stats").performScrollTo()
        onNodeWithText("Lone Peak Runners").performScrollTo().performClick()
        onNodeWithText("Feed").performScrollTo().assertIsOn().performClick()
        assertEquals(ClubsSettingsEvent.ClubShownChanged("did:plc:lonepeak", false), events.last())
        onNodeWithText("Stats").performScrollTo().assertIsOn().performClick()
        assertEquals(ClubsSettingsEvent.ClubListedChanged("did:plc:lonepeak", false), events.last())
    }

    @Test
    fun onlyAClubThatShowsItsMembersOffersShowMeToNonMembers() = runComposeUiTest {
        val events = mutableListOf<ClubsSettingsEvent>()
        setContent {
            AppPreview { ClubsSettingsUi(ClubsSettingsSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })) }
        }
        onNodeWithText("Wasatch Gravel Collective").performScrollTo().performClick()
        onNodeWithText("Show me to non-members").assertDoesNotExist()
        onNodeWithText("Lone Peak Runners").performScrollTo().performClick()
        onNodeWithText("Show me to non-members").performScrollTo().assertIsOn().performClick()
        assertEquals(ClubsSettingsEvent.ClubNonMembersChanged("did:plc:lonepeak", false), events.last())
    }

    @Test
    fun theStatsDefaultSendsItsChoice() = runComposeUiTest {
        val events = mutableListOf<ClubsSettingsEvent>()
        setContent {
            AppPreview { ClubsSettingsUi(ClubsSettingsSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })) }
        }
        onNodeWithText("List me in club stats").performScrollTo().performClick()
        assertEquals(ClubsSettingsEvent.ListedInStatsChanged(false), events.last())
    }

    @Test
    fun withStatsOffEverywhereEachClubsStatsSwitchIsDimmedAndSaysWhy() = runComposeUiTest {
        setContent { AppPreview { ClubsSettingsUi(ClubsSettingsSamples.variants.getValue("statsOffEverywhere")) } }
        // Two clubs shown in feeds, both out of stats now, whatever their own switches say.
        onAllNodesWithText("In feed · Not in stats").assertCountEquals(2)
        onNodeWithText("Lone Peak Runners").performScrollTo().performClick()
        onNodeWithText("Off for every club", substring = true).performScrollTo()
        onNodeWithText("Stats").assertIsOff().assertIsNotEnabled()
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
        onNodeWithText("Lone Peak Runners").performScrollTo().performClick()
        onNodeWithText("Feed").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun aFailedSaveSaysWhy() = runComposeUiTest {
        setContent { AppPreview { ClubsSettingsUi(ClubsSettingsSamples.variants.getValue("saveFailed")) } }
        onNodeWithText("Couldn't save where your activities show", substring = true).assertExists()
    }

    /** data/outbox: a change still waiting to upload says so above the choices. */
    @Test
    fun aChangeWaitingToUploadSaysSo() = runComposeUiTest {
        setContent { AppPreview { ClubsSettingsUi(ClubsSettingsSamples.variants.getValue("saveWaiting")) } }
        onNodeWithText("Your last change here is waiting to upload", substring = true).performScrollTo().assertExists()
    }

    @Test
    fun aClubsCalendarFeedOpensToItsUrlAndAsksBeforeResetting() = runComposeUiTest {
        val feedEvents = mutableListOf<CalendarFeedEvent>()
        var feeds by mutableStateOf(CalendarFeedFields(eventSink = { feedEvents += it }))
        setContent { AppPreview { ClubsSettingsUi(ClubsSettingsSamples.all.getValue(SampleKind.LOADED).copy(calendarFeeds = feeds)) } }
        onNodeWithText("Lone Peak Runners").performScrollTo().performClick()
        onNodeWithText("Calendar feed").performScrollTo().performClick()
        assertEquals(CalendarFeedEvent.Toggle("did:plc:lonepeak"), feedEvents.last())
        feeds = feeds.copy(open = "did:plc:lonepeak", url = "https://appview.test/calendar/feed1.ics")
        onNodeWithText("https://appview.test/calendar/feed1.ics").performScrollTo().assertExists()
        onNodeWithText("Copy").performScrollTo().performClick()
        onNodeWithText("Link copied").assertExists()
        onNodeWithText("Reset").performScrollTo().performClick()
        assertEquals(CalendarFeedEvent.AskReset, feedEvents.last())
        feeds = feeds.copy(confirmingReset = true)
        onNodeWithText("Reset the calendar feed?").assertExists()
    }
}
