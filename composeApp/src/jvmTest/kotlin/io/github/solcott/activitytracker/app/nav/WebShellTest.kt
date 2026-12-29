package io.github.solcott.activitytracker.app.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.backstack.SaveableBackStack
import com.slack.circuit.foundation.Circuit
import com.slack.circuit.foundation.CircuitCompositionLocals
import com.slack.circuit.foundation.NavigableCircuitContent
import com.slack.circuit.foundation.rememberCircuitNavigator
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.feed.FeedScreen
import io.github.solcott.activitytracker.app.record.ManualActivityScreen
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.test.Test
import kotlin.test.assertEquals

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
                            Box(modifier) {
                                FramedPage(FeedScreen) {
                                    Text(if (LocalWebChrome.current != null) "framed page" else "plain page")
                                }
                            }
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

    /** A page keeps its place, its frame and the header over it while a full-screen form opens over it and closes again (ui/web-shell). */
    @Test
    fun aFormOpensOverThePageAsItWas() = runComposeUiTest {
        val backStack = SaveableBackStack(FeedScreen)
        lateinit var navigator: Navigator
        val circuit =
            Circuit.Builder()
                .setOnUnavailableContent { screen, modifier ->
                    val frame = if (LocalWebChrome.current != null) "framed" else "plain"
                    Box(modifier.fillMaxSize().testTag("${screen::class.simpleName} $frame"))
                }
                .build()
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalUiPlatform provides UiPlatform.Web) {
                    CircuitCompositionLocals(circuit) {
                        Box(Modifier.requiredSize(1440.dp, 800.dp).testTag("window")) {
                            navigator = rememberCircuitNavigator(backStack) {}
                            AppShell(backStack, navigator, viewerDid = "did:plc:alice") { modifier ->
                                NavigableCircuitContent(navigator, backStack, modifier, decoration = remember { appNavDecoration(circuit) })
                            }
                        }
                    }
                }
            }
        }
        val window = onNodeWithTag("window").getUnclippedBoundsInRoot().top
        val page = onNodeWithTag("FeedScreen framed").getUnclippedBoundsInRoot()
        assertEquals(60f, (page.top - window).value, 0.5f, "the page starts under the header")

        mainClock.autoAdvance = false
        runOnUiThread { navigator.goTo(ManualActivityScreen) }
        repeat(FEW_FRAMES) { mainClock.advanceTimeByFrame() }
        assertEquals(page.top, onNodeWithTag("FeedScreen framed").getUnclippedBoundsInRoot().top, "the page behind stays put")
        assertEquals(window, onNodeWithTag("ManualActivityScreen plain").getUnclippedBoundsInRoot().top, "the form takes the window")
        onNodeWithTag(WebHeaderTags.BAR).assertExists("the header leaves with its page, not before it")

        mainClock.autoAdvance = true
        waitForIdle()
        onNodeWithTag(WebHeaderTags.BAR).assertDoesNotExist()
        onNodeWithTag("FeedScreen framed").assertDoesNotExist()

        mainClock.autoAdvance = false
        runOnUiThread { navigator.pop() }
        repeat(FEW_FRAMES) { mainClock.advanceTimeByFrame() }
        assertEquals(window, onNodeWithTag("ManualActivityScreen plain").getUnclippedBoundsInRoot().top, "the form keeps the window")
        assertEquals(page.top, onNodeWithTag("FeedScreen framed").getUnclippedBoundsInRoot().top, "the page comes back in place")
        mainClock.autoAdvance = true
        waitForIdle()
        onNodeWithTag(WebHeaderTags.BAR).assertExists()
    }

    private companion object {
        /** Into the page change, before either page has gone. */
        const val FEW_FRAMES = 3
    }
}
