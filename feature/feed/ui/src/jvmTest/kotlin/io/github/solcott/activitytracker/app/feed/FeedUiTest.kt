package io.github.solcott.activitytracker.app.feed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.SKY_WEEK_HEAD_TAG
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.YOUR_WEEK_TAG
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.ShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.math.abs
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
    fun androidsFeedTabHoldsTheWeekInItsSkyInPlaceOfTheCard() = runComposeUiTest {
        setContent { AppPreview(isNavRoot = true) { FeedUi(FeedSamples.days) } }
        onNodeWithTag(TestTags.TAB_SKY).assertExists()
        onNodeWithTag(SKY_WEEK_HEAD_TAG).assertExists()
        onNodeWithTag(YOUR_WEEK_TAG).assertDoesNotExist()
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

    @Test
    fun theWebsFeedFailingKeepsTheFooterAtTheWindowsFoot() = runComposeUiTest {
        setContent {
            AppPreview(platform = UiPlatform.Web) {
                CompositionLocalProvider(
                    LocalWebChrome provides WebChrome(footer = { Text("Site footer") }),
                    LocalShellAdd provides ShellAdd(),
                ) {
                    Box(Modifier.requiredSize(1000.dp, 700.dp).testTag("window")) { FeedUi(FeedSamples.failed) }
                }
            }
        }
        onNodeWithTag(TestTags.RETRY, useUnmergedTree = true).assertExists()
        // The footer's band reaches the window's bottom edge (ui/web-shell).
        val band = onNodeWithTag(TestTags.WEB_FOOTER).getUnclippedBoundsInRoot().bottom
        val foot = onNodeWithTag("window").getUnclippedBoundsInRoot().bottom
        assertTrue(abs((band - foot).value) < 1f, "footer at the window's foot ($foot), was $band")
    }
}
