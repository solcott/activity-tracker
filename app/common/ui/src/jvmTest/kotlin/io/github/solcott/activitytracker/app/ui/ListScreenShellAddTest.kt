package io.github.solcott.activitytracker.app.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShellFabInset
import io.github.solcott.activitytracker.app.ui.adaptive.ShellAdd
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A list screen with no bar of its own leaves the shell's floating Add showing; one with a bar covers it (ui/app-shell). */
@OptIn(ExperimentalTestApi::class)
class ListScreenShellAddTest {
    @Test
    fun aListScreenWithoutABottomBarLeavesAddShowing() = runComposeUiTest {
        val add = ShellAdd()
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalShellAdd provides add, LocalShellFabInset provides 88.dp) {
                    ListScreen(title = "Gear", onBack = {}) { item { Text("Bike") } }
                }
            }
        }
        runOnIdle { assertFalse(add.covered) }
    }

    @Test
    fun aListScreenWithABottomBarCoversAdd() = runComposeUiTest {
        val add = ShellAdd()
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalShellAdd provides add, LocalShellFabInset provides 88.dp) {
                    ListScreen(title = "Board", onBack = {}, bottomBar = { Text("Your place") }) { item { Text("Alice") } }
                }
            }
        }
        runOnIdle { assertTrue(add.covered) }
    }
}
