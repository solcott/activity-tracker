package io.github.solcott.activitytracker.app.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onParent
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.slack.circuit.backstack.SaveableBackStack
import com.slack.circuit.foundation.Circuit
import com.slack.circuit.foundation.CircuitCompositionLocals
import com.slack.circuit.foundation.NavigableCircuitContent
import com.slack.circuit.foundation.rememberCircuitNavigator
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.club.ClubSamples
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.club.ClubUi
import io.github.solcott.activitytracker.app.club.ClubsHomeScreen
import io.github.solcott.activitytracker.app.detail.ActivityDetailSamples
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.detail.ActivityDetailUi
import io.github.solcott.activitytracker.app.feed.FeedScreen
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.record.ManualActivityScreen
import io.github.solcott.activitytracker.app.search.AthleteSearchScreen
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.LocalDesktopChrome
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
        assertNull(NavigationStyle.of(UiPlatform.Android, 1280.dp, showsNavigation = false))
        // The web's and desktop's pages choose their own frame, so a full-screen form can open over the page it came from.
        assertEquals(NavigationStyle.Website, NavigationStyle.of(UiPlatform.Web, 1280.dp, showsNavigation = false))
        assertEquals(NavigationStyle.Panel, NavigationStyle.of(UiPlatform.Desktop, 1280.dp, showsNavigation = false))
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
            page =
                framed { modifier ->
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
            page = framed { modifier -> ActivityDetailUi(checkNotNull(ActivityDetailSamples.variants["ownRide"]), modifier) },
        ) {
            // The page's "…" is drawn in the toolbar (ui/app-shell), and a click opens the owner's menu with Edit first.
            onNodeWithContentDescription("More").assertExists().performClick()
            waitForIdle()
            onNodeWithText("Edit").assertExists()
        }

    /** The toolbar takes the club's own colour over its header, with the Member menu in it (clubs/club-page). */
    @Test
    fun theToolbarOverAClubTakesItsColour() =
        shell(1280.dp, DesktopWindow(), page = framed { modifier -> ClubUi(ClubSamples.header.getValue("busy"), modifier) }) {
            val header = onNodeWithTag("clubHeader").getUnclippedBoundsInRoot()
            val menu = onNodeWithText("Member").getUnclippedBoundsInRoot()
            assertTrue(menu.bottom <= header.top, "the menu is in the toolbar: $menu over $header")
            val pixels = onRoot().captureToImage().toPixelMap()
            val x = with(density) { (header.left + 4.dp).roundToPx() }
            val inHeader = pixels[x, with(density) { (header.top + 4.dp).roundToPx() }]
            val inToolbar = pixels[x, with(density) { (header.top - 4.dp).roundToPx() }]
            assertEquals(inHeader, inToolbar, "one ground from the toolbar into the header")
        }

    /**
     * A club opened from the sidebar over another tab's page puts its Member menu in the toolbar whenever it loads (clubs/club-page), the
     * frame the toolbar first draws its page in included.
     */
    @Test
    fun aClubLoadingAsItOpensPutsItsMenuInTheToolbar() {
        val missing = (0..LOAD_FRAMES).filterNot(::menuShownWhenLoadedAt)
        assertEquals(emptyList(), missing, "frames after the click at which a load loses the menu")
    }

    /** Whether the Member menu shows in the end when the club loads [frame] frames after its row in the panel is clicked. */
    private fun menuShownWhenLoadedAt(frame: Int): Boolean {
        val backStack = SaveableBackStack(FeedScreen)
        var club by mutableStateOf(ClubSamples.all.getValue(SampleKind.LOADING))
        var shown = false
        val circuit =
            Circuit.Builder()
                .setOnUnavailableContent { screen, modifier ->
                    if (screen is ClubScreen) ClubUi(club, modifier)
                    else AppScaffold(topBar = { AppTopBar("Page") }, modifier = modifier) {}
                }
                .build()
        runComposeUiTest {
            setContent {
                AppPreview(platform = UiPlatform.Desktop, width = null) {
                    CircuitCompositionLocals(circuit) {
                        Box(Modifier.requiredSize(1280.dp, 800.dp)) {
                            val navigator = rememberCircuitNavigator(backStack) {}
                            AppShell(
                                backStack,
                                navigator,
                                viewerDid = "did:plc:alice",
                                clubs = persistentListOf(SidebarClub("did:plc:lonepeak", "Lone Peak", null, unread = 0)),
                            ) { modifier ->
                                NavigableCircuitContent(navigator, backStack, modifier, decoration = remember { appNavDecoration(circuit) })
                            }
                        }
                    }
                }
            }
            mainClock.autoAdvance = false
            onNodeWithContentDescription("Lone Peak").performClick()
            repeat(frame) { mainClock.advanceTimeByFrame() }
            club = ClubSamples.header.getValue("busy")
            repeat(FEW_FRAMES) { mainClock.advanceTimeByFrame() }
            mainClock.autoAdvance = true
            waitForIdle()
            shown = onAllNodesWithText("Member").fetchSemanticsNodes().isNotEmpty()
        }
        return shown
    }

    /** [page] in the shell's frame, as the app's navigation puts every page. */
    private fun framed(page: @Composable (Modifier) -> Unit): @Composable (Modifier) -> Unit = { modifier ->
        FramedPage(FeedScreen) { page(modifier) }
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

    @Test
    fun aFullScreenPageLeavesTheToolbarToThePageUnderIt() =
        shell(
            1280.dp,
            DesktopWindow(),
            page = {
                FramedPage(FeedScreen) { Text(if (LocalDesktopChrome.current == null) "feed bare" else "feed in the toolbar") }
                FramedPage(ManualActivityScreen) { Text(if (LocalDesktopChrome.current == null) "form bare" else "form in the toolbar") }
            },
        ) {
            onNodeWithText("feed in the toolbar").assertExists()
            onNodeWithText("form bare").assertExists()
        }

    /** Drawn over the page, the panel and toolbar still come before it: for Tab, and for what macOS reads and finds at a point. */
    @Test
    fun thePanelAndToolbarComeBeforeThePage() =
        shell(
            1280.dp,
            DesktopWindow(),
            page = framed { AppButton(onClick = {}, Modifier.testTag("page button")) { Text("In the page") } },
        ) {
            val page = onNodeWithTag("page button").getUnclippedBoundsInRoot()
            listOf(PANEL_TAG, TOOLBAR_TAG).forEach { tag ->
                val part = onNodeWithTag(tag).onParent()
                part.assert(SemanticsMatcher.expectValue(SemanticsProperties.TraversalIndex, -1f))
                // The index only orders the children of a group: Compose on macOS reads any other node's as they are drawn.
                part.onParent().assert(SemanticsMatcher.expectValue(SemanticsProperties.IsTraversalGroup, true))
                // Clear of the page, or macOS would find it in the page's place.
                val over = part.getUnclippedBoundsInRoot()
                assertTrue(over.right <= page.left || over.bottom <= page.top, "$tag covers the page: $over over $page")
            }
            onRoot().performKeyInput { pressKey(Key.Tab) }
            onNodeWithTag("page button").assertIsNotFocused()
            onNode(isFocused() and hasAnyAncestor(hasTestTag(PANEL_TAG))).assertExists()
        }

    /**
     * A page keeps its place, its frame and the panel and toolbar round it while a full-screen form opens over it and closes again
     * (ui/app-shell).
     */
    @Test
    fun aFormOpensOverThePageAsItWas() = runComposeUiTest {
        val backStack = SaveableBackStack(FeedScreen)
        lateinit var navigator: Navigator
        val circuit =
            Circuit.Builder()
                .setOnUnavailableContent { screen, modifier ->
                    val frame = if (LocalDesktopChrome.current != null) "framed" else "plain"
                    Box(modifier.fillMaxSize().testTag("${screen::class.simpleName} $frame"))
                }
                .build()
        // As on macOS, where a form leaves the title bar its row.
        val desktop = DesktopWindow(fullWindowContent = true)
        setContent {
            AppPreview(platform = UiPlatform.Desktop, width = null) {
                CompositionLocalProvider(LocalDesktopWindow provides desktop) {
                    CircuitCompositionLocals(circuit) {
                        Box(Modifier.requiredSize(1280.dp, 800.dp).testTag("window")) {
                            navigator = rememberCircuitNavigator(backStack) {}
                            AppShell(backStack, navigator, viewerDid = "did:plc:alice") { modifier ->
                                NavigableCircuitContent(navigator, backStack, modifier, decoration = remember { appNavDecoration(circuit) })
                            }
                        }
                    }
                }
            }
        }
        fun bounds(tag: String) = onNodeWithTag(tag).getUnclippedBoundsInRoot()
        val window = bounds("window")
        val page = bounds("FeedScreen framed")
        val panel = bounds(PANEL_TAG)
        assertTrue(page.left >= panel.right, "the page starts beside the panel")
        assertEquals(bounds(TOOLBAR_TAG).bottom.value, page.top.value, 0.5f, "and under the toolbar")
        assertTrue(desktop.toolbarShown)

        mainClock.autoAdvance = false
        runOnUiThread { navigator.goTo(ManualActivityScreen) }
        repeat(FEW_FRAMES) { mainClock.advanceTimeByFrame() }
        assertEquals(page.place(), bounds("FeedScreen framed").place(), "the page behind keeps its frame")
        val form = bounds("ManualActivityScreen plain")
        assertEquals(window.width, form.width, "the form takes the window")
        assertEquals((window.top + MAC_TITLE_BAR_HEIGHT).value, form.top.value, 0.5f, "under the title bar's row")
        assertEquals(panel, bounds(PANEL_TAG), "the panel leaves with its page, not before it")
        onNodeWithTag(TOOLBAR_TAG).assertExists()

        mainClock.autoAdvance = true
        waitForIdle()
        onNodeWithTag(PANEL_TAG).assertDoesNotExist()
        onNodeWithTag(TOOLBAR_TAG).assertDoesNotExist()
        onNodeWithTag("FeedScreen framed").assertDoesNotExist()
        assertFalse(desktop.toolbarShown)

        mainClock.autoAdvance = false
        runOnUiThread { navigator.pop() }
        repeat(FEW_FRAMES) { mainClock.advanceTimeByFrame() }
        assertEquals(form.place(), bounds("ManualActivityScreen plain").place(), "the form keeps the window")
        assertEquals(page.place(), bounds("FeedScreen framed").place(), "the page comes back in place")
        mainClock.autoAdvance = true
        waitForIdle()
        onNodeWithTag(PANEL_TAG).assertExists()
        assertTrue(desktop.toolbarShown)
    }

    /** Where a page is, but for how far a page change has slid it sideways. */
    private fun DpRect.place(): Triple<Dp, Dp, Dp> = Triple(top, width, height)

    private companion object {
        /** Into the page change, before either page has gone. */
        const val FEW_FRAMES = 3

        /** Past the frames in which the toolbar takes up a new page. */
        const val LOAD_FRAMES = 6
    }
}
