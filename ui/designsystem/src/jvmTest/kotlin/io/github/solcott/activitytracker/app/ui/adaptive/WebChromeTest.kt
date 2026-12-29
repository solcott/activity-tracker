package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A page's bar in the web shell (ui/web-shell): its heading in the sky, and its title handed to the shell's bar once the sky has gone. */
@OptIn(ExperimentalTestApi::class)
class WebChromeTest {
    @Test
    fun aBarInTheWebShellIsTheHeadingAndTheShellTakesItsTitleOnceScrolled() = runComposeUiTest {
        val chrome = WebChrome()
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalWebChrome provides chrome) {
                    Column(Modifier.requiredSize(1000.dp, 800.dp)) {
                        WebChromeTitle(chrome)
                        AppTopBar(title = "Settings", onBack = {}, scrollBehavior = rememberAppTopBarScrollBehavior())
                    }
                }
            }
        }
        // No back button: Back is the browser's.
        onAllNodesWithTag(TestTags.BACK, useUnmergedTree = true).assertCountEquals(0)
        // In view: the heading alone, and the page registered with the shell.
        onAllNodesWithText("Settings").assertCountEquals(1)
        val page = checkNotNull(chrome.page)
        assertEquals("Settings", page.title)
        val bar = checkNotNull(page.barState)
        runOnIdle { assertEquals(true, bar.heightOffsetLimit < 0f, "the sky can scroll away") }

        // Scrolled away: the shell's bar shows the title too (the heading stays composed, clipped out of the sky).
        runOnIdle { bar.heightOffset = bar.heightOffsetLimit }
        onAllNodesWithText("Settings").assertCountEquals(2)
        runOnIdle { assertEquals(1f, bar.collapsedFraction) }

        // Back at the top: the heading again, and no title in the shell's bar.
        runOnIdle { bar.heightOffset = 0f }
        onAllNodesWithText("Settings").assertCountEquals(1)
    }

    @Test
    fun aPageNamedByItsOwnSignKeepsOnlyItsActions() = runComposeUiTest {
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalWebChrome provides WebChrome()) {
                    Column(Modifier.requiredSize(1000.dp, 800.dp)) {
                        AppTopBar(title = "Ridge Trail", modifier = Modifier.testTag("named"), titleShown = false)
                        AppTopBar(title = "", modifier = Modifier.testTag("untitled"))
                        AppTopBar(title = "Settings", modifier = Modifier.testTag("heading"))
                    }
                }
            }
        }
        val strip = onNodeWithTag("named").getUnclippedBoundsInRoot().height
        assertTrue(strip <= 60.dp, "no ranges over its map, only a strip: $strip")
        assertTrue(onNodeWithTag("untitled").getUnclippedBoundsInRoot().height <= 60.dp, "nor over a page's own header")
        assertTrue(onNodeWithTag("heading").getUnclippedBoundsInRoot().height > 120.dp)
    }

    /** The web's strings load after the first frame, so a page's title is blank at first (Goals opened by its address). */
    @Test
    fun aTitleThatLoadsLateStillHeadsThePage() = runComposeUiTest {
        var title by mutableStateOf("")
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalWebChrome provides WebChrome()) {
                    Column(Modifier.requiredSize(1000.dp, 800.dp)) { AppTopBar(title = title, modifier = Modifier.testTag("heading")) }
                }
            }
        }
        assertTrue(onNodeWithTag("heading").getUnclippedBoundsInRoot().height <= 60.dp)
        title = "Goals"
        onAllNodesWithText("Goals").assertCountEquals(1)
        assertTrue(onNodeWithTag("heading").getUnclippedBoundsInRoot().height > 120.dp)
    }

    @Test
    fun withoutTheShellTheBarIsPlainAndRegistersNothing() = runComposeUiTest {
        val chrome = WebChrome()
        setContent { AppTheme { AppTopBar(title = "Settings", scrollBehavior = rememberAppTopBarScrollBehavior()) } }
        onAllNodesWithText("Settings").assertCountEquals(1)
        assertNull(chrome.page)
    }

    /** A form over a page names the browser tab while it's open, and the page does again after (ui/web-shell). */
    @Test
    fun aFullScreenFlowNamesTheTabWhileItIsOpen() = runComposeUiTest {
        val chrome = WebChrome()
        var editing by mutableStateOf(false)
        setContent {
            AppTheme {
                Column(Modifier.requiredSize(1000.dp, 800.dp)) {
                    CompositionLocalProvider(LocalWebChrome provides chrome) { AppTopBar(title = "Morning ride") }
                    if (editing) CompositionLocalProvider(LocalWebFlowChrome provides chrome) { AppTopBar(title = "Edit activity") }
                }
            }
        }
        runOnIdle { assertEquals("Morning ride", chrome.tabTitle) }
        editing = true
        runOnIdle { assertEquals("Edit activity", chrome.tabTitle) }
        editing = false
        runOnIdle { assertEquals("Morning ride", chrome.tabTitle) }
    }
}
