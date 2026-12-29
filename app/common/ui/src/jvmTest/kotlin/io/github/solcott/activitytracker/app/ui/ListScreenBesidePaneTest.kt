package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.DesktopChrome
import io.github.solcott.activitytracker.app.ui.adaptive.LocalDesktopChrome
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** A list beside a side pane on desktop: its large title stands over the list, not the window's middle (DESIGN.md "Wide windows"). */
@OptIn(ExperimentalTestApi::class)
class ListScreenBesidePaneTest {
    @Test
    fun theLargeTitleStartsWithTheRows() = runComposeUiTest {
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalDesktopChrome provides DesktopChrome()) {
                    Box(Modifier.requiredSize(1500.dp, 800.dp)) {
                        ListScreen(title = "Discussions", onBack = null, sidePane = { Text("Threads") }) { item { Text("Row") } }
                    }
                }
            }
        }
        val title = onNodeWithText("Discussions", useUnmergedTree = true).getUnclippedBoundsInRoot().left
        assertEquals(title, onNodeWithText("Row").getUnclippedBoundsInRoot().left)
    }
}
