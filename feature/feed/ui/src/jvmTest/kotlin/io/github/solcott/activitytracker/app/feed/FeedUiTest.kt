package io.github.solcott.activitytracker.app.feed

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.YOUR_WEEK_TAG
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.ShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.test.Test
import kotlin.test.assertTrue

/** The feed's head (ui/app-shell, feed/feed-cards): the Your week card first, and Add the shell's once the shell offers it. */
@OptIn(ExperimentalTestApi::class)
class FeedUiTest {
    @Test
    fun theYourWeekCardComesBeforeTheFirstDayHeading() = runComposeUiTest {
        setContent { AppPreview { FeedUi(FeedSamples.days) } }
        val week = onNodeWithTag(YOUR_WEEK_TAG).getBoundsInRoot()
        val heading = onNodeWithText("Yesterday").getBoundsInRoot()
        assertTrue(week.bottom <= heading.top, "the card heads the feed")
    }

    @Test
    fun theWebsFeedHasNoCard() = runComposeUiTest {
        setContent {
            AppPreview(platform = UiPlatform.Web) {
                CompositionLocalProvider(LocalWebChrome provides WebChrome(), LocalShellAdd provides ShellAdd()) {
                    FeedUi(FeedSamples.days)
                }
            }
        }
        onNodeWithTag(YOUR_WEEK_TAG).assertDoesNotExist()
    }

    @Test
    fun withoutAShellAddTheFeedOffersItsOwnAndAndroidsRecord() = runComposeUiTest {
        setContent { AppPreview(platform = UiPlatform.Android) { FeedUi(FeedSamples.loaded) } }
        onNodeWithContentDescription("Add activity").assertExists()
        onNodeWithText("Record", useUnmergedTree = true).assertExists()
    }

    @Test
    fun underAShellsAddTheFeedDrawsNoAddOrRecordOfItsOwn() = runComposeUiTest {
        setContent {
            AppPreview(platform = UiPlatform.Android) {
                CompositionLocalProvider(LocalShellAdd provides ShellAdd()) { FeedUi(FeedSamples.loaded) }
            }
        }
        onNodeWithContentDescription("Add activity").assertDoesNotExist()
        onNodeWithText("Record").assertDoesNotExist()
        onNodeWithTag(YOUR_WEEK_TAG).assertExists()
    }
}
