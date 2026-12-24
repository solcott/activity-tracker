package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.gear.GearListScreen
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Settings' grouped list (ui/settings-layout). */
@OptIn(ExperimentalTestApi::class)
class SettingsUiTest {
    @Test
    fun sectionsComeInOrderWithNoModerationForOthers() = runComposeUiTest {
        setContent { AppPreview(platform = UiPlatform.Desktop) { SettingsUi(SettingsSamples.default) } }
        // The column lays out every section, so each has a place even below the fold.
        val tops =
            listOf("Account", "General", "Privacy & sharing", "Training", "Safety").map { text ->
                onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y
            }
        assertEquals(tops.sorted(), tops)
        onNodeWithText("Moderation").assertDoesNotExist()
        onNodeWithText("Sign out").assertDoesNotExist()
    }

    @Test
    fun theAccountCardShowsTheNameAndHandleAndOpensTheAccountPage() = runComposeUiTest {
        val events = mutableListOf<SettingsEvent>()
        setContent { AppPreview { SettingsUi(SettingsSamples.default.copy(eventSink = { events += it })) } }
        onNodeWithText("Sign in again to use everything").assertDoesNotExist()
        onNodeWithText("@alice.test", substring = true).assertExists()
        onNodeWithText("Alice Rivera").performClick()
        assertEquals(SettingsEvent.Open(AccountScreen), events.last())
    }

    @Test
    fun theSignedOutSwitchFollowsPrivacyZonesAndSaysWhenBlueskyHidesToo() = runComposeUiTest {
        val events = mutableListOf<SettingsEvent>()
        var state by mutableStateOf(SettingsSamples.default.copy(eventSink = { events += it }))
        setContent { AppPreview(platform = UiPlatform.Desktop) { SettingsUi(state) } }
        val zones = onNodeWithText("Privacy zones").fetchSemanticsNode().positionInRoot.y
        val switch = onNodeWithText("Show to people who aren't signed in")
        assertTrue(switch.fetchSemanticsNode().positionInRoot.y > zones)
        onNodeWithText("Off asks them to sign in first", substring = true).assertExists()
        switch.performScrollTo().performClick()
        assertEquals(SettingsEvent.SignedOutShownChanged(false), events.last())
        state = state.copy(bskyHidesSignedOut = true)
        onNodeWithText("Your Bluesky settings also hide you", substring = true).assertExists()
        // Unread, no switch.
        state = state.copy(signedOutShown = null)
        onNodeWithText("Show to people who aren't signed in").assertDoesNotExist()
    }

    @Test
    fun whoCanMentionYouFollowsTheSignedOutSwitchAndOpensInPlace() = runComposeUiTest {
        val events = mutableListOf<SettingsEvent>()
        var state by mutableStateOf(SettingsSamples.default.copy(eventSink = { events += it }))
        setContent { AppPreview(platform = UiPlatform.Desktop) { SettingsUi(state) } }
        val row = onNodeWithText("Who can mention you", useUnmergedTree = true)
        val signedOut = onNodeWithText("Show to people who aren't signed in", useUnmergedTree = true)
        assertTrue(row.fetchSemanticsNode().positionInRoot.y > signedOut.fetchSemanticsNode().positionInRoot.y)
        onNodeWithText("Anyone on Activity Tracker").assertDoesNotExist()
        row.performScrollTo().performClick()
        val about = onNodeWithText("From anyone else, your name stays plain text.", substring = true)
        val firstChoice = onNodeWithText("Anyone on Activity Tracker", substring = true)
        assertTrue(about.fetchSemanticsNode().positionInRoot.y < firstChoice.fetchSemanticsNode().positionInRoot.y)
        onNodeWithText("which is anyone until you turn on Approve followers", substring = true).assertExists()
        onNodeWithText("Anyone on Activity Tracker", substring = true).performScrollTo().performClick()
        assertEquals(SettingsEvent.Choose(SettingsIndex.Keys.MENTIONS, "public"), events.last())
        // Unread, no row.
        state = state.copy(mentions = null)
        onNodeWithText("Who can mention you").assertDoesNotExist()
    }

    @Test
    fun withoutADisplayNameTheCardIsTitledByTheHandle() = runComposeUiTest {
        setContent { AppPreview { SettingsUi(SettingsSamples.all.getValue("noDisplayName")) } }
        onNodeWithText("alice.test").assertExists()
    }

    @Test
    fun theSearchFieldComesFirstAndSendsTheShownWords() = runComposeUiTest {
        val events = mutableListOf<SettingsEvent>()
        setContent { AppPreview { SettingsUi(SettingsSamples.default.copy(eventSink = { events += it })) } }
        onNodeWithText("Search settings").assertExists()
        val words = events.filterIsInstance<SettingsEvent.SearchWords>().last().words
        assertEquals(2 * SettingsIndex.entries.size, words.size)
        assertEquals("Heart rate", words[2 * SettingsIndex.entries.indexOfFirst { it.key == SettingsIndex.Keys.category("heartRate") }])
    }

    @Test
    fun matchesShowUnderTheirPagesAndChangeInPlace() = runComposeUiTest {
        val events = mutableListOf<SettingsEvent>()
        setContent { AppPreview { SettingsUi(SettingsSamples.searching.copy(eventSink = { events += it })) } }
        onNodeWithText("Privacy & sharing").assertDoesNotExist()
        onNodeWithText("Activity defaults").assertExists()
        onNodeWithText("Training zones").assertExists()
        onNodeWithText("Heart rate").performClick()
        onNodeWithText("People who follow you").performClick()
        assertEquals(SettingsEvent.Choose(SettingsIndex.Keys.category("heartRate"), "followers"), events.last())
        onNodeWithText("Heart rate zones").performClick()
        assertEquals(SettingsEvent.OpenMatch(SettingsIndex.Keys.HEART_RATE_ZONES), events.last())
    }

    @Test
    fun aSwitchInTheResultsSendsItsChange() = runComposeUiTest {
        val events = mutableListOf<SettingsEvent>()
        setContent { AppPreview { SettingsUi(SettingsSamples.searchingSwitches.copy(eventSink = { events += it })) } }
        onNodeWithText("Find segments on my activities").performClick()
        assertEquals(SettingsEvent.Toggle(SettingsIndex.Keys.MATCHING, false), events.last())
        onNodeWithText("More").performClick()
        onNodeWithText("Turning this off deletes those copies.", substring = true).assertExists()
    }

    @Test
    fun noMatchesOffersToClearTheSearch() = runComposeUiTest {
        val events = mutableListOf<SettingsEvent>()
        setContent { AppPreview { SettingsUi(SettingsSamples.all.getValue("noMatches").copy(eventSink = { events += it })) } }
        onNodeWithText("No setting matches “xyz”.").assertExists()
        onNodeWithText("Clear search").performClick()
        assertEquals(SettingsEvent.ClearSearch, events.last())
    }

    @Test
    fun theAccountRowSaysWhenTheSignInNeedsRenewing() = runComposeUiTest {
        setContent { AppPreview { SettingsUi(SettingsSamples.all.getValue("needsSignIn")) } }
        onNodeWithText("Sign in again to use everything").assertExists()
    }

    @Test
    fun rowsSummarizeAndOpenTheirPages() = runComposeUiTest {
        val events = mutableListOf<SettingsEvent>()
        setContent { AppPreview { SettingsUi(SettingsSamples.default.copy(eventSink = { events += it })) } }
        onNodeWithText("Followers").assertExists()
        onNodeWithText("1 zone, start and end hidden").assertExists()
        onNodeWithText("Matching on").assertExists()
        onNodeWithText("Gear").performScrollTo().performClick()
        assertEquals(SettingsEvent.Open(GearListScreen), events.last())
    }

    @Test
    fun unreadSummariesAreLeftOut() = runComposeUiTest {
        setContent { AppPreview { SettingsUi(SettingsSamples.all.getValue("loading")) } }
        onNodeWithText("Matching on").assertDoesNotExist()
        onNodeWithText("Matching off").assertDoesNotExist()
    }

    @Test
    fun moderatorsOnDesktopSeeModeration() = runComposeUiTest {
        setContent { AppPreview(platform = UiPlatform.Desktop) { SettingsUi(SettingsSamples.all.getValue("moderator")) } }
        onNodeWithText("Moderation").performScrollTo().assertExists()
    }

    @Test
    fun theShownPagesRowIsMarkedBesideIt() = runComposeUiTest {
        setContent {
            AppPreview {
                CompositionLocalProvider(LocalSettingsPane provides SettingsPane(twoPane = true, shownPage = SegmentsAndGroupsScreen)) {
                    SettingsUi(SettingsSamples.default)
                }
            }
        }
        onNodeWithText("Segments & groups").assertIsSelected()
        onNodeWithText("Activity defaults").assertIsNotSelected()
    }

    @Test
    fun theBlueskySearchSwitchFollowsTheSignedOutOneAndSaysWhatItSends() = runComposeUiTest {
        val events = mutableListOf<SettingsEvent>()
        var state by mutableStateOf(SettingsSamples.default.copy(eventSink = { events += it }))
        setContent { AppPreview(platform = UiPlatform.Desktop) { SettingsUi(state) } }
        val signedOut = onNodeWithText("Show to people who aren't signed in").fetchSemanticsNode().positionInRoot.y
        val switch = onNodeWithText("Search Bluesky when signing in")
        assertTrue(switch.fetchSemanticsNode().positionInRoot.y > signedOut)
        onNodeWithText("sent to Bluesky's public search", substring = true).assertExists()
        switch.performScrollTo().performClick()
        assertEquals(SettingsEvent.BlueskySearchChanged(true), events.last())
        // Unread, no switch.
        state = state.copy(blueskySearch = null)
        onNodeWithText("Search Bluesky when signing in").assertDoesNotExist()
    }
}
