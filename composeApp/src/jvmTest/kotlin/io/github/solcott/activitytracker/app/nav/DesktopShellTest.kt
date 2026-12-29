package io.github.solcott.activitytracker.app.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.backstack.SaveableBackStack
import com.slack.circuit.foundation.rememberCircuitNavigator
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.club.ClubsHomeScreen
import io.github.solcott.activitytracker.app.detail.ActivityDetailSamples
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.detail.ActivityDetailUi
import io.github.solcott.activitytracker.app.feed.FeedScreen
import io.github.solcott.activitytracker.app.search.AthleteSearchScreen
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShellAdd
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.data.clubs.SidebarClub
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** Desktop's shell (ui/app-shell, ui/window-layout, ui/desktop-window): the panel at every width, the toolbar, Forward and the commands. */
@OptIn(ExperimentalTestApi::class)
class DesktopShellTest {
    @Test
    fun desktopNavigatesFromThePanelAtEveryWidthAndNeverABarOrRail() {
        listOf(500.dp, 760.dp, 1280.dp).forEach { width ->
            assertEquals(NavigationStyle.Panel, NavigationStyle.of(UiPlatform.Desktop, width, showsNavigation = true), "$width")
        }
        assertEquals(NavigationStyle.Bar, NavigationStyle.of(UiPlatform.Android, 400.dp, showsNavigation = true))
        assertEquals(NavigationStyle.Rail, NavigationStyle.of(UiPlatform.Android, 1280.dp, showsNavigation = true))
        assertEquals(NavigationStyle.Website, NavigationStyle.of(UiPlatform.Web, 400.dp, showsNavigation = true))
        assertNull(NavigationStyle.of(UiPlatform.Desktop, 1280.dp, showsNavigation = false))
        // The web's pages choose their own frame, so a full-screen form can open over the page it came from.
        assertEquals(NavigationStyle.Website, NavigationStyle.of(UiPlatform.Web, 1280.dp, showsNavigation = false))
    }

    @Test
    fun thePanelIsNamedFrom840IconsUnderItAndHiddenOnRequest() {
        assertEquals(PanelForm.Expanded, PanelForm.of(1280.dp, hidden = false))
        assertEquals(PanelForm.Expanded, PanelForm.of(840.dp, hidden = false))
        assertEquals(PanelForm.Icons, PanelForm.of(760.dp, hidden = false))
        assertEquals(PanelForm.Icons, PanelForm.of(500.dp, hidden = false))
        assertEquals(PanelForm.Hidden, PanelForm.of(1280.dp, hidden = true))
        assertEquals(PanelForm.Hidden, PanelForm.of(500.dp, hidden = true))
    }

    private val activity: Screen = ActivityDetailScreen("at://did:plc:bob/app.activitytracker.activity/3k")
    private val other: Screen = ActivityDetailScreen("at://did:plc:carol/app.activitytracker.activity/3k")

    @Test
    fun backLeavesAPageToGoForwardToAndForwardTakesIt() {
        val history = ForwardHistory()
        history.observe(TopLevelDestination.Feed, listOf(FeedScreen, activity))
        history.observe(TopLevelDestination.Feed, listOf(FeedScreen))
        assertEquals(activity, history.next(TopLevelDestination.Feed))
        // Forward opens it, and it leaves the list.
        history.observe(TopLevelDestination.Feed, listOf(FeedScreen, activity))
        assertNull(history.next(TopLevelDestination.Feed))
    }

    @Test
    fun goingBackTwoPagesForwardsThemInOrder() {
        val history = ForwardHistory()
        history.observe(TopLevelDestination.Feed, listOf(FeedScreen, activity, other))
        history.observe(TopLevelDestination.Feed, listOf(FeedScreen))
        assertEquals(activity, history.next(TopLevelDestination.Feed))
        history.observe(TopLevelDestination.Feed, listOf(FeedScreen, activity))
        assertEquals(other, history.next(TopLevelDestination.Feed))
    }

    @Test
    fun openingAnotherPageClearsForward() {
        val history = ForwardHistory()
        history.observe(TopLevelDestination.Feed, listOf(FeedScreen, activity))
        history.observe(TopLevelDestination.Feed, listOf(FeedScreen))
        history.observe(TopLevelDestination.Feed, listOf(FeedScreen, other))
        assertNull(history.next(TopLevelDestination.Feed))
    }

    @Test
    fun eachTabKeepsItsOwnForward() {
        val history = ForwardHistory()
        history.observe(TopLevelDestination.Feed, listOf(FeedScreen, activity))
        history.observe(TopLevelDestination.Feed, listOf(FeedScreen))
        // On Clubs: its own stack, its own list.
        val club = ClubScreen("did:plc:club")
        history.observe(TopLevelDestination.Clubs, listOf(ClubsHomeScreen))
        history.observe(TopLevelDestination.Clubs, listOf(ClubsHomeScreen, club))
        assertNull(history.next(TopLevelDestination.Clubs))
        // Back on the feed, where it was.
        history.observe(TopLevelDestination.Feed, listOf(FeedScreen))
        assertEquals(activity, history.next(TopLevelDestination.Feed))
    }

    @Test
    fun eachCommandIsEnabledWhileTheShellCanRunIt() {
        val atRoot = DesktopCommands.of(showsNavigation = true, canGoBack = false, canGoForward = false) {}
        assertFalse(atRoot.isEnabled(DesktopCommand.Back), "Back at a tab's first page")
        assertFalse(atRoot.isEnabled(DesktopCommand.Forward))
        (DesktopCommand.entries - DesktopCommand.Back - DesktopCommand.Forward).forEach { assertTrue(atRoot.isEnabled(it), "$it") }

        val deeper = DesktopCommands.of(showsNavigation = true, canGoBack = true, canGoForward = true) {}
        DesktopCommand.entries.forEach { assertTrue(deeper.isEnabled(it), "$it") }

        // A full-screen flow: its own page has its way out.
        val flow = DesktopCommands.of(showsNavigation = false, canGoBack = true, canGoForward = true) {}
        DesktopCommand.entries.forEach { assertFalse(flow.isEnabled(it), "$it") }

        val ran = mutableListOf<DesktopCommand>()
        DesktopCommands.of(showsNavigation = true, canGoBack = false, canGoForward = false) { ran += it }
            .apply {
                run(DesktopCommand.Back)
                run(DesktopCommand.NewActivity)
            }
        assertEquals(listOf(DesktopCommand.NewActivity), ran, "a disabled command doesn't run")
    }

    @Suppress("LongParameterList") // What each test varies: the window, and the page and checks.
    private fun shell(
        width: Dp,
        window: DesktopWindow,
        onSearch: (String) -> Unit = {},
        onNavigator: (Navigator, SaveableBackStack) -> Unit = { _, _ -> },
        page: @Composable (Modifier) -> Unit = { Box(it) },
        checks: ComposeUiTest.() -> Unit = { panelAndToolbar(width, window) },
    ) = runComposeUiTest {
        setContent {
            AppPreview(platform = UiPlatform.Desktop, width = null) {
                CompositionLocalProvider(LocalDesktopWindow provides window) {
                    Box(Modifier.requiredSize(width, 800.dp)) {
                        val backStack = remember { SaveableBackStack(FeedScreen) }
                        val navigator = rememberCircuitNavigator(backStack) {}
                        onNavigator(navigator, backStack)
                        AppShell(
                            backStack,
                            navigator,
                            viewerDid = "did:plc:alice",
                            clubs =
                                persistentListOf(
                                    SidebarClub("did:plc:wtr", "Wasatch Trail Runners", null, unread = 3),
                                    SidebarClub("did:plc:bc", "Bonneville Cycling", null, unread = 0),
                                ),
                            onSearch = onSearch,
                        ) {
                            page(it)
                        }
                    }
                }
            }
        }
        checks()
    }

    @Test
    fun aWideWindowShowsTheNamedPanelAndTheToolbar() {
        val searched = mutableListOf<String>()
        var stack: SaveableBackStack? = null
        shell(1280.dp, DesktopWindow(), onSearch = { searched += it }, onNavigator = { _, s -> stack = s })
        assertEquals(listOf("wasatch"), searched)
        assertEquals(listOf(AthleteSearchScreen, FeedScreen), stack?.map { it.screen }, "Find athletes over the page shown")
    }

    @Test fun a760dpWindowShowsTheIconPanel() = shell(760.dp, DesktopWindow())

    @Test fun a500dpWindowKeepsTheIconPanelAndNoBar() = shell(500.dp, DesktopWindow())

    @Test
    fun aPagesActionsInTheToolbarSeeTheShellsAdd() =
        shell(
            1280.dp,
            DesktopWindow(),
            page = { modifier ->
                AppScaffold(
                    modifier = modifier,
                    topBar = {
                        AppTopBar("Page", actions = { if (LocalShellAdd.current == null) Text("Own add") else Text("Shell add") })
                    },
                ) {}
            },
        ) {
            // The page's actions are drawn in the toolbar, outside the page, and still leave Add to the shell (ui/app-shell).
            onNodeWithText("Shell add").assertExists()
            onNodeWithText("Own add").assertDoesNotExist()
        }

    @Test
    fun theOwnersMenuOnTheActivityPageOpensFromTheToolbar() =
        shell(
            1280.dp,
            DesktopWindow(),
            page = { modifier -> ActivityDetailUi(checkNotNull(ActivityDetailSamples.variants["ownRide"]), modifier) },
        ) {
            // The page's "…" is drawn in the toolbar (ui/app-shell), and a click opens the owner's menu with Edit first.
            onNodeWithContentDescription("More").assertExists().performClick()
            waitForIdle()
            onNodeWithText("Edit").assertExists()
        }

    private fun ComposeUiTest.panelAndToolbar(width: Dp, window: DesktopWindow) {
        // A wide window names the destinations and the clubs, the unread count beside its club.
        if (width >= PANEL_EXPANDED_MIN) {
            onNodeWithText("Your clubs").assertExists()
            onNodeWithText("Bonneville Cycling").assertExists()
            onNodeWithText("3").assertExists()
        } else {
            // Icons only: names are the tooltips' and screen readers'.
            onNodeWithText("Your clubs").assertDoesNotExist()
            onNodeWithContentDescription("Bonneville Cycling").assertExists()
            onNodeWithContentDescription("Wasatch Trail Runners, 3 threads moved").assertExists()
        }
        onNodeWithTag(PANEL_TAG).assertExists()
        onNodeWithTag(SHELL_BAR_TAG).assertDoesNotExist()
        onNodeWithTag(SHELL_RAIL_TAG).assertDoesNotExist()
        // Back is disabled at the feed's first page, and the menu bar's commands are kept.
        onNodeWithContentDescription("Back").assertIsNotEnabled()
        assertFalse(checkNotNull(window.commands).isEnabled(DesktopCommand.Back))

        // Return in the toolbar's field hands the query to Find athletes and opens it.
        onNodeWithTag(SEARCH_FIELD_TAG).performTextInput("wasatch")
        onNodeWithTag(SEARCH_FIELD_TAG).performImeAction()
        waitForIdle()

        // Hiding the sidebar takes the panel away.
        onNodeWithContentDescription("Hide sidebar").performClick()
        onNodeWithTag(PANEL_TAG).assertDoesNotExist()
        assertTrue(window.sidebarHidden)
    }
}
