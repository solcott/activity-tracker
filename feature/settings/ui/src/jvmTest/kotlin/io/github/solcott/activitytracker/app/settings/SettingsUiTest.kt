package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.CompositionLocalProvider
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
}
