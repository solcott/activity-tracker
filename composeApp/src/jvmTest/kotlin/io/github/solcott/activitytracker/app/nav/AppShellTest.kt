package io.github.solcott.activitytracker.app.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.backstack.SaveableBackStack
import com.slack.circuit.foundation.rememberCircuitNavigator
import io.github.solcott.activitytracker.app.feed.FeedScreen
import io.github.solcott.activitytracker.app.ui.YOU_ICON_TAG
import io.github.solcott.activitytracker.app.ui.YOU_PHOTO_TAG
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.test.Test

/** You in the app shells' navigation (ui/app-shell): the athlete's photo, named "You", or the person icon with none. */
@OptIn(ExperimentalTestApi::class)
class AppShellTest {
    private fun shell(platform: UiPlatform, width: Dp, avatarUrl: String?) = runComposeUiTest {
        setContent {
            AppPreview(platform = platform, width = null) {
                Box(Modifier.requiredSize(width, 800.dp)) {
                    val backStack = SaveableBackStack(FeedScreen)
                    val navigator = rememberCircuitNavigator(backStack) {}
                    AppShell(backStack, navigator, viewerDid = "did:plc:alice", avatarUrl = avatarUrl) { Box(it) }
                }
            }
        }
        onNodeWithText("You").assertExists()
        if (avatarUrl == null) {
            onNodeWithTag(YOU_ICON_TAG, useUnmergedTree = true).assertExists()
            onNodeWithTag(YOU_PHOTO_TAG, useUnmergedTree = true).assertDoesNotExist()
        } else {
            // The preview's image handler answers at once with its placeholder, as a loaded photo; the icon goes once it has.
            waitUntil { onAllNodesWithTag(YOU_ICON_TAG, useUnmergedTree = true).fetchSemanticsNodes().isEmpty() }
            onNodeWithTag(YOU_PHOTO_TAG, useUnmergedTree = true).assertExists()
        }
    }

    @Test fun aPhonesBarShowsThePersonIconWithNoPhoto() = shell(UiPlatform.Android, 400.dp, avatarUrl = null)

    @Test fun aPhonesBarShowsTheAthletesPhoto() = shell(UiPlatform.Android, 400.dp, avatarUrl = "https://pds.test/avatar.jpg")

    @Test fun aTabletsRailShowsTheAthletesPhoto() = shell(UiPlatform.Android, 700.dp, avatarUrl = "https://pds.test/avatar.jpg")

    @Test fun desktopsSidebarShowsTheAthletesPhoto() = shell(UiPlatform.Desktop, 1200.dp, avatarUrl = "https://pds.test/avatar.jpg")
}
