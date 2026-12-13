package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** [AppTopBar] in a pane beside another under one heading (ui/settings-layout): the page's small header, and the list's hidden bar. */
@OptIn(ExperimentalTestApi::class)
class PaneHeaderTest {
    // ui/settings-layout "A sport's zones": back and the title, deeper than the pane's first page, and the page's actions.
    @Test
    fun theCompactHeaderHasBackTheTitleAndActions() = runComposeUiTest {
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalPaneHeader provides PaneHeader.Compact) {
                    Column(Modifier.requiredSize(600.dp, 400.dp)) {
                        AppTopBar(title = "Run zones", onBack = {}, scrollBehavior = rememberAppTopBarScrollBehavior()) { Text("Save") }
                    }
                }
            }
        }
        onAllNodesWithText("Run zones").assertCountEquals(1)
        onAllNodesWithText("Save").assertCountEquals(1)
        onAllNodesWithTag(TestTags.BACK, useUnmergedTree = true).assertCountEquals(1)
        onNodeWithTag(TestTags.PANE_HEADER).assertHeightIsEqualTo(49.dp)
    }

    // ui/settings-layout "First page": the title with no back arrow.
    @Test
    fun theFirstPageHasNoBack() = runComposeUiTest {
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalPaneHeader provides PaneHeader.Compact, LocalIsPaneRoot provides true) {
                    AppTopBar(title = "Activity defaults", onBack = {})
                }
            }
        }
        onAllNodesWithText("Activity defaults").assertCountEquals(1)
        onAllNodesWithTag(TestTags.BACK, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun theHiddenBarDrawsNothingAndHandsItsTitleAndBackToTheHeading() = runComposeUiTest {
        val heading = SplitHeading()
        var backs = 0
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalPaneHeader provides PaneHeader.Hidden, LocalSplitHeading provides heading) {
                    AppTopBar(title = "Settings", onBack = { backs++ }) { Text("Search") }
                }
            }
        }
        onAllNodesWithText("Settings").assertCountEquals(0)
        onAllNodesWithText("Search").assertCountEquals(0)
        onAllNodesWithTag(TestTags.BACK, useUnmergedTree = true).assertCountEquals(0)
        runOnIdle {
            assertEquals("Settings", heading.title)
            checkNotNull(heading.back).invoke()
        }
        assertEquals(1, backs)
    }

    @Test
    fun aHiddenBarAtATabRootHandsNoBack() = runComposeUiTest {
        val heading = SplitHeading()
        setContent {
            CompositionLocalProvider(
                LocalPaneHeader provides PaneHeader.Hidden,
                LocalSplitHeading provides heading,
                LocalIsNavRoot provides true,
            ) {
                AppTopBar(title = "Settings", onBack = {})
            }
        }
        runOnIdle { assertEquals(null, heading.back) }
    }

    // ui/settings-layout "Desktop": the toolbar reads the title from the start, with no large title.
    @Test
    fun onDesktopWithoutALargeTitleTheToolbarHoldsTheTitleFromTheStart() = runComposeUiTest {
        val chrome = DesktopChrome()
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalDesktopChrome provides chrome, LocalShowLargeTitle provides false) {
                    Column(Modifier.requiredSize(1000.dp, 800.dp)) {
                        DesktopChromeTitle(chrome)
                        AppTopBar(title = "Settings", onBack = {}, scrollBehavior = rememberAppTopBarScrollBehavior())
                    }
                }
            }
        }
        onAllNodesWithText("Settings").assertCountEquals(1)
        val page = assertNotNull(chrome.page)
        assertTrue(page.titleInBar)
        assertTrue(page.back != null)
    }
}
