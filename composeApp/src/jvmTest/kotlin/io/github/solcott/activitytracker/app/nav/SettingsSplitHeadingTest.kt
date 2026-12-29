package io.github.solcott.activitytracker.app.nav

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.foundation.Circuit
import com.slack.circuit.foundation.CircuitCompositionLocals
import com.slack.circuit.foundation.NavDecoration
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.navigation.NavArgument
import com.slack.circuit.runtime.navigation.NavStackList
import com.slack.circuit.runtime.navigation.navStackListOf
import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.feed.FeedScreen
import io.github.solcott.activitytracker.app.settings.PrivacyZonesScreen
import io.github.solcott.activitytracker.app.settings.SettingsScreen
import io.github.solcott.activitytracker.app.settings.SportZonesScreen
import io.github.solcott.activitytracker.app.settings.TrainingZonesScreen
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.DesktopChrome
import io.github.solcott.activitytracker.app.ui.adaptive.LocalDesktopChrome
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Settings' split under one heading (ui/web-shell, ui/settings-layout): the sky over both panes, its scrolling, the footer, the panes'
 * headers.
 */
@OptIn(ExperimentalTestApi::class)
class SettingsSplitHeadingTest {
    private data class Arg(override val screen: Screen) : NavArgument {
        override val key: String = screen.toString()
    }

    private object TopOnly : NavDecoration {
        @Composable
        override fun <T : NavArgument> DecoratedContent(
            args: NavStackList<T>,
            navigator: Navigator,
            modifier: Modifier,
            content: @Composable (T) -> Unit,
        ) {
            Box(modifier) { content(args.top) }
        }
    }

    private fun stack(vararg topFirst: Screen) = checkNotNull(navStackListOf(topFirst.map(::Arg)))

    private val titles =
        mapOf<Screen, String>(
            SettingsScreen to "Settings",
            PrivacyZonesScreen to "Privacy zones",
            TrainingZonesScreen to "Training zones",
            SportZonesScreen("run") to "Run zones",
        )

    /** A page as the settings pages are built: a bar, and a scrolling column of [rows] 60dp rows, the last focusable. */
    @Composable
    private fun Page(title: String, rows: Int) {
        val behavior = rememberAppTopBarScrollBehavior()
        AppScaffold(
            modifier = Modifier.nestedScroll(behavior.nestedScrollConnection),
            topBar = { AppTopBar(title = title, onBack = {}, scrollBehavior = behavior) { Text("$title action") } },
        ) { padding ->
            ReadableScrollColumn(padding) {
                repeat(rows) { Text("$title row $it", Modifier.fillMaxWidth().height(60.dp)) }
                Box(Modifier.fillMaxWidth().height(60.dp).testTag("$title field").focusable())
            }
        }
    }

    private val width = 1200.dp
    private val height = 800.dp

    /** The list pane's middle, and the page pane's: where a test scrolls each. */
    private val overList = 32f + 180f
    private val overPage = 900f

    private fun web(
        args: NavStackList<Arg>,
        listRows: Int = 30,
        pageRows: Int = 30,
        check: ComposeUiTest.(WebChrome) -> Unit,
    ) = runComposeUiTest {
        val chrome = WebChrome(footer = { Text("footer links") })
        setContent {
            AppTheme {
                CircuitCompositionLocals(Circuit.Builder().build()) {
                    CompositionLocalProvider(LocalWebChrome provides chrome, LocalUiPlatform provides UiPlatform.Web) {
                        Box(Modifier.requiredSize(width, height)) {
                            SettingsListDetailDecoration(TopOnly).DecoratedContent(args, Navigator.NoOp, Modifier) {
                                val title = titles.getValue(it.screen)
                                Page(title, if (it.screen == SettingsScreen) listRows else pageRows)
                            }
                        }
                    }
                }
            }
        }
        waitForIdle()
        check(chrome)
    }

    private fun ComposeUiTest.scrollAt(x: Float, by: Dp) {
        onRoot().performTouchInput { swipe(Offset(x, 700f), Offset(x, 700f - by.value), durationMillis = 400) }
        waitForIdle()
    }

    // ui/web-shell "Wide Settings"; ui/settings-layout "First page": one heading in the sky, the page's small header with no back.
    @Test
    fun oneHeadingInTheSkyAndThePageHeadsItsPane() =
        web(stack(PrivacyZonesScreen, SettingsScreen, FeedScreen)) { chrome ->
            onAllNodesWithText("Settings").assertCountEquals(1)
            assertEquals("Settings", chrome.page?.title, "the heading is the shell's page")
            onAllNodesWithText("Settings action").assertCountEquals(0)
            onAllNodesWithText("Privacy zones").assertCountEquals(1)
            onAllNodesWithText("Privacy zones action").assertCountEquals(1)
            onAllNodesWithTag(TestTags.PANE_HEADER).assertCountEquals(1)
            // Back is the browser's on the web.
            onAllNodesWithTag(TestTags.BACK, useUnmergedTree = true).assertCountEquals(0)
        }

    // ui/settings-layout "A sport's zones".
    @Test
    fun aDeeperPageHeadsItsPaneWithNoBackEither() =
        web(stack(SportZonesScreen("run"), TrainingZonesScreen, SettingsScreen, FeedScreen)) {
            onAllNodesWithText("Run zones").assertCountEquals(1)
            onAllNodesWithTag(TestTags.BACK, useUnmergedTree = true).assertCountEquals(0)
        }

    // ui/web-shell "Scrolling the page".
    @Test
    fun scrollingThePageLiftsTheSkyAndTheHeaderTakesSettings() =
        web(stack(PrivacyZonesScreen, SettingsScreen, FeedScreen)) { chrome ->
            assertEquals(false, chrome.page?.titleInBar)
            scrollAt(overPage, 400.dp)
            assertEquals(true, chrome.page?.titleInBar)
            onAllNodesWithText("Privacy zones row 0").assertCountEquals(1)
        }

    // ui/web-shell "Back up with the list scrolled".
    @Test
    fun theSkyStaysAwayWhileTheListIsScrolled() =
        web(stack(PrivacyZonesScreen, SettingsScreen, FeedScreen)) { chrome ->
            scrollAt(overList, 600.dp)
            scrollAt(overPage, 400.dp)
            scrollAt(overPage, (-2000).dp)
            assertEquals(true, chrome.page?.titleInBar, "the list isn't at its top")
            scrollAt(overList, (-3000).dp)
            assertEquals(false, chrome.page?.titleInBar)
        }

    // ui/web-shell "Short list, long page".
    @Test
    fun theFooterRisesOnceTheLongPageEndsBesideAShortList() =
        web(stack(TrainingZonesScreen, SettingsScreen, FeedScreen), listRows = 3, pageRows = 30) {
            onNodeWithTag(TestTags.WEB_FOOTER).assertIsNotDisplayed()
            repeat(6) { scrollAt(overPage, 600.dp) }
            onNodeWithTag(TestTags.WEB_FOOTER).assertIsDisplayed()
        }

    // ui/web-shell "Page not at its end".
    @Test
    fun theFooterStaysAwayWhileThePageHasMoreToGo() =
        web(stack(TrainingZonesScreen, SettingsScreen, FeedScreen), listRows = 3, pageRows = 30) {
            repeat(4) { scrollAt(overList, 600.dp) }
            onNodeWithTag(TestTags.WEB_FOOTER).assertIsNotDisplayed()
        }

    /** A mouse wheel over a pane, [by] notches toward the end (negative: toward the top). */
    private fun ComposeUiTest.wheelAt(x: Float, by: Float) {
        onRoot().performMouseInput {
            moveTo(Offset(x, 700f))
            scroll(by)
        }
        waitForIdle()
    }

    // ui/web-shell "Wheel back up when both panes fit": once the sky is gone and the footer up, neither pane can scroll, so the wheel
    // that no pane takes still moves the footer and the sky.
    @Test
    fun theWheelBringsTheSkyBackWhenBothPanesFit() =
        web(stack(TrainingZonesScreen, SettingsScreen, FeedScreen), listRows = 3, pageRows = 3) { chrome ->
            repeat(4) { wheelAt(overPage, 10f) }
            assertEquals(true, chrome.page?.titleInBar)
            onNodeWithTag(TestTags.WEB_FOOTER).assertIsDisplayed()
            repeat(4) { wheelAt(overPage, -10f) }
            onNodeWithTag(TestTags.WEB_FOOTER).assertIsNotDisplayed()
            assertEquals(false, chrome.page?.titleInBar)
            repeat(4) { wheelAt(overList, 10f) }
            repeat(4) { wheelAt(overList, -10f) }
            assertEquals(false, chrome.page?.titleInBar, "over the list too")
        }

    @Test
    fun aFocusedFieldScrollsOnlyItsPane() =
        web(stack(PrivacyZonesScreen, SettingsScreen, FeedScreen)) {
            onNodeWithTag("Privacy zones field").requestFocus()
            waitForIdle()
            onNodeWithTag("Privacy zones field").assertIsDisplayed()
            onNodeWithTag(TestTags.WEB_FOOTER).assertIsNotDisplayed()
            // The list hasn't moved. (The sky may lift, as a focused field's scroll is a scroll like any other.)
            onNodeWithText("Settings row 0").assertIsDisplayed()
        }

    // ui/settings-layout "Desktop": the toolbar reads Settings, and the panes have only the page's small header.
    @Test
    fun onDesktopTheToolbarReadsSettings() = runComposeUiTest {
        val chrome = DesktopChrome()
        setContent {
            AppTheme {
                CircuitCompositionLocals(Circuit.Builder().build()) {
                    CompositionLocalProvider(LocalDesktopChrome provides chrome) {
                        Column(Modifier.requiredSize(width, height)) {
                            SettingsListDetailDecoration(TopOnly).DecoratedContent(
                                stack(PrivacyZonesScreen, SettingsScreen, FeedScreen),
                                Navigator.NoOp,
                                Modifier,
                            ) {
                                Page(titles.getValue(it.screen), 10)
                            }
                        }
                    }
                }
            }
        }
        waitForIdle()
        val page = checkNotNull(chrome.page)
        assertEquals("Settings", page.title)
        assertEquals(true, page.titleInBar, "from the start")
        onAllNodesWithText("Settings").assertCountEquals(0)
        onAllNodesWithTag(TestTags.PANE_HEADER).assertCountEquals(1)
    }

    // ui/settings-layout "Android tablet": one bar over both panes.
    @Test
    fun onAndroidOneBarSpansBothPanes() = runComposeUiTest {
        setContent {
            AppTheme {
                CircuitCompositionLocals(Circuit.Builder().build()) {
                    Box(Modifier.requiredSize(width, height)) {
                        SettingsListDetailDecoration(TopOnly).DecoratedContent(
                            stack(PrivacyZonesScreen, SettingsScreen, FeedScreen),
                            Navigator.NoOp,
                            Modifier,
                        ) {
                            Page(titles.getValue(it.screen), 10)
                        }
                    }
                }
            }
        }
        waitForIdle()
        onAllNodesWithText("Settings").assertCountEquals(1)
        onAllNodesWithText("Privacy zones").assertCountEquals(1)
        onAllNodesWithTag(TestTags.PANE_HEADER).assertCountEquals(1)
    }
}
