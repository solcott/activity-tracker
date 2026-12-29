package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** A page's views (ui/card-pages "Switching a page's views"). */
@OptIn(ExperimentalTestApi::class)
class AppTabsTest {
    private val five = persistentListOf("Feed", "Events", "Discussions", "Stats", "About")

    private fun ComposeUiTest.tabs(labels: ImmutableList<String>, width: Dp, first: Int = 0) = setContent {
        AppTheme {
            var chosen by remember { mutableIntStateOf(first) }
            Box { AppTabs(labels, chosen, { chosen = it }, Modifier.width(width)) }
        }
    }

    @Test
    fun aNarrowRowScrollsTheChosenViewIntoSight() = runComposeUiTest {
        tabs(five, 360.dp, first = 4)
        waitForIdle()
        val about = onNodeWithText("About").assertIsSelected().getUnclippedBoundsInRoot()
        assertTrue(about.left >= 0.dp && about.right <= 360.dp, "About is cut off at $about")
        assertTrue(onNodeWithText("Feed").getUnclippedBoundsInRoot().left < 0.dp)
    }

    /** A club's unread count is read after its page opens on About, and widens the row. */
    @Test
    fun aNameThatGrowsKeepsTheChosenViewInSight() = runComposeUiTest {
        var labels by mutableStateOf(five)
        setContent { AppTheme { Box { AppTabs(labels, 4, {}, Modifier.width(360.dp)) } } }
        waitForIdle()
        labels = persistentListOf("Feed", "Events", "Discussions · 128", "Stats", "About")
        waitForIdle()
        val about = onNodeWithText("About").getUnclippedBoundsInRoot()
        assertTrue(about.left >= 0.dp && about.right <= 360.dp, "About is cut off at $about")
    }

    @Test
    fun aWideRowKeepsTabsTogetherAtTheStart() = runComposeUiTest {
        tabs(persistentListOf("Your clubs", "Discover"), 1280.dp)
        assertEquals(0f, onNodeWithText("Your clubs").getUnclippedBoundsInRoot().left.value, 0.5f)
        assertTrue(onNodeWithText("Discover").getUnclippedBoundsInRoot().right < 260.dp)
    }

    @Test
    fun aTapOpensAViewAndItReadsAsATab() = runComposeUiTest {
        tabs(five, 700.dp)
        onNodeWithText("Stats").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).performClick()
        onNodeWithText("Stats").assertIsSelected()
        onNodeWithText("Feed").assertIsNotSelected()
    }

    @Test
    fun arrowsMoveFocusWithoutOpening() = runComposeUiTest {
        tabs(five, 700.dp)
        onNodeWithText("Feed").requestFocus()
        onNodeWithText("Feed").performKeyInput { pressKey(Key.DirectionLeft) }
        onNodeWithText("About").assertIsFocused().assertIsNotSelected()
        onNodeWithText("Feed").assertIsSelected()
        onNodeWithText("About").performKeyInput { pressKey(Key.Enter) }
        onNodeWithText("About").assertIsSelected()
    }
}
