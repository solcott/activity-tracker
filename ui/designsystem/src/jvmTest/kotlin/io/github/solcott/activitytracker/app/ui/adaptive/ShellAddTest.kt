package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** Add's presentations (ui/app-shell): Android's FAB menu and desktop's split button. */
@OptIn(ExperimentalTestApi::class)
class ShellAddTest {
    private val chosen = mutableListOf<String>()
    private val items =
        persistentListOf(
            AppMenuItem("Record", AppIcon.Record) { chosen += "record" },
            AppMenuItem("Manual activity", AppIcon.ManualEntry) { chosen += "manual" },
            AppMenuItem("Import a file", AppIcon.Import) { chosen += "import" },
        )

    @Test
    fun theFabMenuOpensChoosesAndCloses() = runComposeUiTest {
        val add = ShellAdd()
        setContent {
            AppTheme {
                Box(Modifier.requiredSize(400.dp, 800.dp)) {
                    ShellAddScrim(add)
                    ShellAddFab("Add activity", items, Modifier.align(Alignment.BottomEnd), add)
                }
            }
        }
        onNodeWithText("Manual activity").assertDoesNotExist()

        onNodeWithContentDescription("Add activity").performClick()
        onNodeWithText("Record").assertExists()
        onNodeWithText("Import a file").assertExists()
        // Open, the button closes it.
        onNodeWithContentDescription("Close").performClick()
        runOnIdle { assertFalse(add.expanded) }

        onNodeWithContentDescription("Add activity").performClick()
        onNodeWithText("Manual activity").performClick()
        runOnIdle {
            assertEquals(listOf("manual"), chosen)
            assertFalse(add.expanded, "choosing folds the menu away")
        }
    }

    @Test
    fun theSplitButtonsMainPartRunsManualAndItsArrowListsTheChoices() = runComposeUiTest {
        var main = 0
        val add = ShellAdd()
        setContent {
            AppTheme {
                ShellAddSplitButton("Add activity", onMain = { main++ }, items = persistentListOf(items[1], items[2]), add = add)
            }
        }
        onNodeWithText("Add activity").performClick()
        runOnIdle { assertEquals(1, main) }
        onNodeWithText("Import a file").assertDoesNotExist()

        onNodeWithContentDescription("More ways to add").performClick()
        runOnIdle { assertTrue(add.expanded) }
        onNodeWithText("Import a file").performClick()
        runOnIdle {
            assertEquals(listOf("import"), chosen)
            assertFalse(add.expanded)
        }
    }

    @Test
    fun theRailMenuOpensPastTheEndAndFlipsWhereThereIsNoRoom() {
        val beside = BesideAnchor(gap = 16)
        val rail = IntRect(left = 12, top = 40, right = 68, bottom = 96)
        val menu = IntSize(200, 180)

        assertEquals(IntOffset(84, 40), beside.calculatePosition(rail, IntSize(800, 600), LayoutDirection.Ltr, menu))
        // A rail at the right edge has no room past its end, so the menu opens before it.
        val atRight = IntRect(left = 732, top = 40, right = 788, bottom = 96)
        assertEquals(IntOffset(516, 40), beside.calculatePosition(atRight, IntSize(800, 600), LayoutDirection.Ltr, menu))
        // Right to left it opens to the left, and flips right where the left has no room.
        assertEquals(IntOffset(516, 40), beside.calculatePosition(atRight, IntSize(800, 600), LayoutDirection.Rtl, menu))
        assertEquals(IntOffset(84, 40), beside.calculatePosition(rail, IntSize(800, 600), LayoutDirection.Rtl, menu))
        // Low in a short window, it rises to stay inside.
        val low = IntRect(left = 12, top = 500, right = 68, bottom = 556)
        assertEquals(IntOffset(84, 420), beside.calculatePosition(low, IntSize(800, 600), LayoutDirection.Ltr, menu))
    }

    @Test
    fun aPageWithABottomBarCoversAddFromItsFirstFrameAndLeavesNoRoomForIt() = runComposeUiTest {
        val add = ShellAdd()
        var withBar by mutableStateOf(true)
        var bottom = (-1).dp
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalShellAdd provides add, LocalShellFabInset provides 88.dp) {
                    if (withBar) {
                        // Its bar draws nothing yet (a Save bar before any change), and still counts.
                        AppScaffold(topBar = {}, bottomBar = {}) { bottom = it.calculateBottomPadding() }
                    } else {
                        AppScaffold(topBar = {}) { bottom = it.calculateBottomPadding() }
                    }
                }
            }
        }
        runOnIdle {
            assertTrue(add.covered)
            assertEquals(0.dp, bottom)
        }

        withBar = false
        runOnIdle {
            assertFalse(add.covered, "leaving the page uncovers Add")
            assertEquals(88.dp, bottom)
        }
    }
}
