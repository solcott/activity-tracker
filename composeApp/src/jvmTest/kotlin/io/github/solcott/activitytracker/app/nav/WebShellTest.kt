package io.github.solcott.activitytracker.app.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.backstack.SaveableBackStack
import com.slack.circuit.foundation.rememberCircuitNavigator
import io.github.solcott.activitytracker.app.feed.FeedScreen
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.test.Test

/** The web frames signed-in pages as a website, at every width, and desktop keeps its sidebar (ui/web-shell). */
@OptIn(ExperimentalTestApi::class)
class WebShellTest {
    private fun shell(platform: UiPlatform, width: Dp) = runComposeUiTest {
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalUiPlatform provides platform) {
                    Box(Modifier.requiredSize(width, 800.dp)) {
                        val backStack = SaveableBackStack(FeedScreen)
                        val navigator = rememberCircuitNavigator(backStack) {}
                        AppShell(backStack, navigator, viewerDid = "did:plc:alice") { modifier ->
                            Box(modifier) { Text(if (LocalWebChrome.current != null) "framed page" else "plain page") }
                        }
                    }
                }
            }
        }
        when {
            platform != UiPlatform.Web -> {
                onNodeWithContentDescription("Add activity").assertDoesNotExist()
                onNodeWithText("plain page").assertExists()
            }
            width < 600.dp -> {
                onNodeWithContentDescription("Add activity").assertExists()
                onNodeWithContentDescription("Menu").assertExists()
                onNodeWithText("Explore").assertDoesNotExist()
                onNodeWithText("framed page").assertExists()
            }
            else -> {
                // The wide pill is named by its label alone, not a description repeating it.
                onNodeWithText("Add activity").assertExists()
                onNodeWithText("Explore").assertExists()
                onNodeWithText("Clubs").assertExists()
                onNodeWithContentDescription("You").assertExists()
                onNodeWithContentDescription("Menu").assertDoesNotExist()
                onNodeWithText("framed page").assertExists()
            }
        }
    }

    @Test fun aWideWebWindowHasTheHeaderWithItsLinks() = shell(UiPlatform.Web, 1440.dp)

    @Test fun aNarrowWebWindowHasTheCompactHeader() = shell(UiPlatform.Web, 390.dp)

    @Test fun desktopKeepsItsSidebar() = shell(UiPlatform.Desktop, 1440.dp)
}
