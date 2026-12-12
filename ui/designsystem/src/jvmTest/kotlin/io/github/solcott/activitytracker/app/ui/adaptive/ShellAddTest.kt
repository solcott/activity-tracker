package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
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
}
