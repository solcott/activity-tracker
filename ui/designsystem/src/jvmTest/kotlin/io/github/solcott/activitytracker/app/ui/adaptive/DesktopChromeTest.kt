package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * A page's bar in desktop's shell (ui/app-shell): its large title inline, and its title, back and actions handed to the toolbar, which
 * shows the title once the large title has scrolled away.
 */
@OptIn(ExperimentalTestApi::class)
class DesktopChromeTest {
    @Test
    fun theBarIsTheLargeTitleAndTheToolbarTakesItsTitleBackAndActions() = runComposeUiTest {
        val chrome = DesktopChrome()
        var backs = 0
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalDesktopChrome provides chrome) {
                    Column(Modifier.requiredSize(1000.dp, 800.dp)) {
                        Row {
                            DesktopChromeTitle(chrome)
                            DesktopChromeActions(chrome)
                        }
                        AppTopBar(title = "Morning run", onBack = { backs++ }, scrollBehavior = rememberAppTopBarScrollBehavior()) {
                            Text("Share")
                        }
                    }
                }
            }
        }
        // In view: the large title alone, no back button of its own, and its action in the toolbar.
        onAllNodesWithText("Morning run").assertCountEquals(1)
        onAllNodesWithTag(TestTags.BACK, useUnmergedTree = true).assertCountEquals(0)
        onAllNodesWithText("Share").assertCountEquals(1)
        val page = checkNotNull(chrome.page)
        assertEquals("Morning run", page.title)
        runOnIdle { checkNotNull(page.back).invoke() }
        assertEquals(1, backs)
        val bar = checkNotNull(page.barState)
        runOnIdle { assertEquals(true, bar.heightOffsetLimit < 0f, "the large title can scroll away") }

        // Scrolled away: the toolbar shows the title too (the large title stays composed, clipped away).
        runOnIdle { bar.heightOffset = bar.heightOffsetLimit }
        onAllNodesWithText("Morning run").assertCountEquals(2)

        // Back at the top: the large title again, and no title in the toolbar.
        runOnIdle { bar.heightOffset = 0f }
        onAllNodesWithText("Morning run").assertCountEquals(1)
    }

    @Test
    fun aPageNamedByItsOwnHeadlineHasTheToolbarTitleOnceThatHasGone() = runComposeUiTest {
        val chrome = DesktopChrome()
        var headlineGone by mutableStateOf(false)
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalDesktopChrome provides chrome) {
                    Column(Modifier.requiredSize(1000.dp, 800.dp)) {
                        DesktopChromeTitle(chrome)
                        AppTopBar(title = "Morning run", titleShown = headlineGone, scrollBehavior = rememberAppTopBarScrollBehavior())
                    }
                }
            }
        }
        // The headline names it: no large title and none in the toolbar.
        onAllNodesWithText("Morning run").assertCountEquals(0)
        headlineGone = true
        // Gone: the toolbar shows it, and the page still draws no large title.
        onAllNodesWithText("Morning run").assertCountEquals(1)
        assertEquals(true, chrome.page?.headlineGone)
    }

    @Test
    fun aRootPageHandsNoBackAndTheChromeLetsThePageGo() = runComposeUiTest {
        val chrome = DesktopChrome()
        var shown by mutableStateOf(true)
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalDesktopChrome provides chrome, LocalIsNavRoot provides true) {
                    if (shown) AppTopBar(title = "Feed", onBack = {})
                }
            }
        }
        val page = assertNotNull(chrome.page)
        assertNull(page.back)
        shown = false
        waitForIdle()
        assertNull(chrome.page)
    }

    @Test
    fun rowsAndFormsThatPadThemselvesStartAtTheLargeTitle() = runComposeUiTest {
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalDesktopChrome provides DesktopChrome()) {
                    Column(Modifier.requiredSize(1200.dp, 800.dp)) {
                        AppTopBar(title = "Clubs")
                        Box(Modifier.readableWidth(paddedRowsMaxWidth())) {
                            Text("Row", Modifier.fillMaxWidth().padding(horizontal = PageRhythm.Gutter))
                        }
                        ReadableScrollColumn(PaddingValues()) { Text("Field", Modifier.fillMaxWidth()) }
                    }
                }
            }
        }
        val title = onNodeWithText("Clubs", useUnmergedTree = true).getUnclippedBoundsInRoot().left
        assertEquals(title, onNodeWithText("Row").getUnclippedBoundsInRoot().left)
        assertEquals(title, onNodeWithText("Field").getUnclippedBoundsInRoot().left)
    }
}
