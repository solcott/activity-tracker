package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.adaptive.ContentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.LocalContentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.dataresult.DataError
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.LoadStatus
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/**
 * The web's site footer ends every framed page (ui/web-shell): at the window's foot under a short page, a loading or failed one, after the
 * last row of a long one, and nowhere under a full-window map.
 */
@OptIn(ExperimentalTestApi::class)
class WebFooterPlacementUiTest {
    /** The page's window: a test window may be shorter, so it is measured, never assumed. */
    private val window = 700.dp

    private fun ComposeUiTest.framed(content: @Composable () -> Unit) {
        setContent {
            AppPreview(platform = UiPlatform.Web) {
                CompositionLocalProvider(LocalWebChrome provides WebChrome(footer = { Text(FOOTER) })) {
                    Box(Modifier.requiredSize(1000.dp, window).testTag(WINDOW)) { content() }
                }
            }
        }
    }

    /** The footer's band reaches the window's bottom edge. */
    private fun ComposeUiTest.assertFooterAtFoot() {
        val band = onNodeWithTag(TestTags.WEB_FOOTER).getUnclippedBoundsInRoot().bottom
        val foot = onNodeWithTag(WINDOW).getUnclippedBoundsInRoot().bottom
        assertTrue(abs((band - foot).value) < 1f, "footer at the window's foot ($foot), was $band")
    }

    /** Under the heading the list's sides are unequal (ui/web-shell), and the footer still spans the window from edge to edge. */
    @Test
    fun underTheHeadingTheFooterStillSpansTheWindow() = runComposeUiTest {
        setContent {
            AppPreview(platform = UiPlatform.Web, width = null) {
                CompositionLocalProvider(
                    LocalWebChrome provides WebChrome(footer = { Text(FOOTER) }),
                    LocalContentAlignment provides ContentAlignment.Start(32.dp),
                ) {
                    Box(Modifier.requiredSize(1280.dp, window).testTag(WINDOW)) {
                        ListScreen(title = "Blocked accounts", onBack = {}) { item { Text("alice.test") } }
                    }
                }
            }
        }
        val band = onNodeWithTag(TestTags.WEB_FOOTER).getUnclippedBoundsInRoot()
        val page = onNodeWithTag(WINDOW).getUnclippedBoundsInRoot()
        assertTrue(abs((band.left - page.left).value) < 1f && abs((band.right - page.right).value) < 1f, "footer spans $page, was $band")
    }

    /** A list's side pane shares the shell's row: the list from the heading's edge, the pane ending at the row's, the footer under both. */
    @Test
    fun aSidePaneStandsInTheShellsRowBesideTheList() = runComposeUiTest {
        setContent {
            AppPreview(platform = UiPlatform.Web, width = null) {
                CompositionLocalProvider(
                    LocalWebChrome provides WebChrome(footer = { Text(FOOTER) }),
                    LocalContentAlignment provides ContentAlignment.Start(32.dp),
                ) {
                    Box(Modifier.requiredSize(1600.dp, window).testTag(WINDOW)) {
                        ListScreen(
                            title = "Imported activities",
                            onBack = {},
                            sidePane = { Box(Modifier.fillMaxWidth().height(400.dp).testTag("pane")) },
                        ) {
                            item { Box(Modifier.fillMaxWidth().height(40.dp).testTag("row")) }
                        }
                    }
                }
            }
        }
        val page = onNodeWithTag(WINDOW).getUnclippedBoundsInRoot()
        val row = onNodeWithTag("row").getUnclippedBoundsInRoot()
        val pane = onNodeWithTag("pane").getUnclippedBoundsInRoot()
        val band = onNodeWithTag(TestTags.WEB_FOOTER).getUnclippedBoundsInRoot()
        // The 1040dp row starts (1600 - 1104) / 2 + 32 = 280dp in.
        val edges = listOf(row.left, row.right, pane.left, pane.right, band.left, band.right).map { (it - page.left).value }
        listOf(280f, 1000f, 1024f, 1320f, 0f, 1600f).zip(edges).forEach { (expected, actual) ->
            assertTrue(abs(expected - actual) < 1.5f, "row, pane and footer edges were $edges")
        }
        assertTrue(abs((row.top - pane.top).value) < 1.5f, "the pane starts level with the list: ${row.top}, ${pane.top}")
        // Taller than the room above the footer at the window's foot: the footer waits below it.
        assertTrue(band.top >= pane.bottom, "the footer clears the pane: ${pane.bottom}, ${band.top}")
    }

    @Test
    fun aListWithOneRowHasTheFooterAtTheWindowsFoot() = runComposeUiTest {
        framed { ListScreen(title = "Blocked accounts", onBack = {}) { item { Text("alice.test") } } }
        assertFooterAtFoot()
    }

    /**
     * A first row with nothing in it (a settled refresh status) counts as scrolled past once the gap fills the window, which once took the
     * gap away and gave it back on alternate frames: the footer stays at the foot, frame after frame.
     */
    @Test
    fun anEmptyFirstRowLeavesTheFooterStillAtTheWindowsFoot() = runComposeUiTest {
        mainClock.autoAdvance = false
        framed {
            // No padding over the list, as Clubs has none under its view picker.
            val listState = rememberLazyListState()
            LazyColumn(Modifier.fillMaxSize(), state = listState) {
                item(key = "refresh") {}
                item { Text("alice.test") }
                webFooterItem(listState, 16.dp, PaddingValues())
            }
        }
        repeat(6) {
            mainClock.advanceTimeByFrame()
            assertFooterAtFoot()
        }
    }

    /** A club tab loads inside its page's list (clubs/trail-stewards): the spinner is a row, and the page keeps the one footer. */
    @Test
    fun aFirstLoadInsideAListIsARow() = runComposeUiTest {
        framed {
            val listState = rememberLazyListState()
            LazyColumn(Modifier.fillMaxSize(), state = listState) {
                item { ContentStateLayout(ContentState(""), UiError.Kind.LoadClubTrails, onRetry = {}) { Text(it) } }
                webFooterItem(listState, 16.dp, PaddingValues())
            }
        }
        assertFooterAtFoot()
    }

    @Test
    fun aLongListEndsWithTheFooterAfterItsLastRow() = runComposeUiTest {
        val listState = LazyListState()
        framed {
            ListScreen(title = "Muted", onBack = {}, listState = listState) {
                items((1..60).toList()) { Text("Row $it", Modifier.height(48.dp)) }
            }
        }
        onNodeWithText(FOOTER).assertDoesNotExist()
        onNode(hasScrollToIndexAction()).performScrollToIndex(60)
        val last = onNodeWithText("Row 60").getUnclippedBoundsInRoot().bottom
        assertTrue(onNodeWithText(FOOTER).getUnclippedBoundsInRoot().top > last, "the footer follows the last row")
    }

    @Test
    fun aListGrowingPastTheWindowMovesTheFooterAfterItsRows() = runComposeUiTest {
        var rows by mutableIntStateOf(1)
        val listState = LazyListState()
        framed {
            ListScreen(title = "Muted", onBack = {}, listState = listState) {
                items((1..rows).toList()) { Text("Row $it", Modifier.height(48.dp)) }
            }
        }
        assertFooterAtFoot()
        rows = 60
        waitForIdle()
        onNodeWithText(FOOTER).assertDoesNotExist()
        onNode(hasScrollToIndexAction()).performScrollToIndex(60)
        assertTrue(onNodeWithText(FOOTER).getUnclippedBoundsInRoot().top > onNodeWithText("Row 60").getUnclippedBoundsInRoot().bottom)
    }

    @Test
    fun aShortScrollingColumnHasTheFooterAtTheWindowsFoot() = runComposeUiTest {
        framed { ReadableScrollColumn(PaddingValues()) { Text("One line") } }
        assertFooterAtFoot()
    }

    @Test
    fun aFailedFirstLoadKeepsTheFooterAtTheWindowsFoot() = runComposeUiTest {
        framed {
            ListScreen<Unit>(
                title = "Muted",
                onBack = {},
                content = ContentState(Unit, null, LoadStatus.Failed(DataError.Network)),
                errorKind = UiError.Kind.LoadFeed,
                onRetry = {},
            ) {}
        }
        onNodeWithText("Retry").assertExists()
        assertFooterAtFoot()
    }

    @Test
    fun aLoadingPageKeepsTheFooterAtTheWindowsFoot() = runComposeUiTest {
        framed {
            ListScreen<Unit>(title = "Muted", onBack = {}, content = ContentState(Unit), errorKind = UiError.Kind.LoadFeed, onRetry = {}) {}
        }
        assertFooterAtFoot()
    }

    @Test
    fun aMapSheetPageShowsNoFooter() = runComposeUiTest {
        framed { MapSheetLayout(map = {}, sheet = { ListScreen(title = "Nearby", onBack = {}) { item { Text("A site") } } }) }
        onNodeWithText("A site").assertExists()
        onNodeWithText(FOOTER).assertDoesNotExist()
    }

    @Test
    fun shortPanesLeaveTheFooterAtTheWindowsFoot() = runComposeUiTest {
        framed { Panes(rows = 2) }
        assertFooterAtFoot()
    }

    @Test
    fun longPanesTakeTheWindowAndTheFooterFollowsThem() = runComposeUiTest {
        framed { Panes(rows = 60) }
        val footer = onNodeWithTag(TestTags.WEB_FOOTER).getUnclippedBoundsInRoot().top
        val foot = onNodeWithTag(WINDOW).getUnclippedBoundsInRoot().bottom
        assertTrue(footer >= foot - 1.dp, "the footer waits below the window, at $footer")
    }

    @Test
    fun scrollingTheShortPaneKeepsTheFooterBelowUntilTheLongPaneEnds() = runComposeUiTest {
        framed { Panes(rows = 60) }
        repeat(3) { onNodeWithTag(SHORT_PANE).performTouchInput { swipeUp() } }
        val footer = onNodeWithTag(TestTags.WEB_FOOTER).getUnclippedBoundsInRoot().top
        val foot = onNodeWithTag(WINDOW).getUnclippedBoundsInRoot().bottom
        assertTrue(footer >= foot - 1.dp, "the footer waits for the cards to end, at $footer")
    }

    /**
     * A pane whose first row is empty (a settled refresh status) and whose rows exactly fill the room above the footer counts that row as
     * scrolled past, which once took the panes' room away and gave it back on alternate frames: the footer stays at the foot.
     */
    @Test
    fun aPaneExactlyFillingTheRoomWithAnEmptyFirstRowLeavesTheFooterStill() = runComposeUiTest {
        mainClock.autoAdvance = false
        var rowHeight by mutableIntStateOf(100)
        framed {
            val list = rememberLazyListState()
            PanesThenFooter(persistentListOf(list)) { modifier ->
                LazyColumn(modifier, state = list) {
                    item(key = "refresh") {}
                    item { Box(Modifier.height(rowHeight.dp)) }
                }
            }
        }
        mainClock.advanceTimeByFrame()
        val band = onNodeWithTag(TestTags.WEB_FOOTER).getUnclippedBoundsInRoot()
        rowHeight = (window - (band.bottom - band.top)).value.toInt()
        repeat(6) {
            mainClock.advanceTimeByFrame()
            assertFooterAtFoot()
        }
    }

    /** Two columns scrolling on their own, as the activity page's pane and cards do. */
    @Composable
    private fun Panes(rows: Int) {
        val pane = rememberLazyListState()
        val cards = rememberLazyListState()
        PanesThenFooter(persistentListOf(pane, cards)) { modifier ->
            Row(modifier) {
                LazyColumn(Modifier.weight(1f).fillMaxHeight().testTag(SHORT_PANE), state = pane) { item { Text("Pane") } }
                LazyColumn(Modifier.weight(1f).fillMaxHeight(), state = cards) {
                    items((1..rows).toList()) { Text("Card $it", Modifier.height(48.dp)) }
                }
            }
        }
    }

    private companion object {
        const val FOOTER = "Site footer"
        const val WINDOW = "window"
        const val SHORT_PANE = "short-pane"
    }
}
