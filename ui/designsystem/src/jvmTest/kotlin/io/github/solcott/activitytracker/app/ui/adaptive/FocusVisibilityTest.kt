package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Focus shows as a browser's `:focus-visible` does: after the keyboard moved it, not after a pointer press. */
@OptIn(ExperimentalTestApi::class)
class FocusVisibilityTest {
    private var visible = false
    private val focus = FocusRequester()

    private fun androidx.compose.ui.test.ComposeUiTest.control(tracked: Boolean) {
        setContent {
            val content =
                @androidx.compose.runtime.Composable {
                    val interactions = remember { MutableInteractionSource() }
                    val shown by interactions.collectIsFocusVisibleAsState()
                    visible = shown
                    Box(Modifier.size(48.dp).testTag(TAG).focusRequester(focus).clickable(interactions, null) {})
                }
            if (tracked) ProvideFocusVisibility { content() } else content()
        }
    }

    @Test
    fun aPointerPressHidesFocusAndAKeyShowsItAgain() = runComposeUiTest {
        control(tracked = true)
        onNodeWithTag(TAG).performClick()
        runOnIdle { focus.requestFocus() }
        waitForIdle()
        assertFalse(visible)
        onNodeWithTag(TAG).performKeyInput { pressKey(Key.ShiftLeft) }
        waitForIdle()
        assertTrue(visible)
    }

    @Test
    fun beforeAnyPressFocusShows() = runComposeUiTest {
        control(tracked = true)
        runOnIdle { focus.requestFocus() }
        waitForIdle()
        assertTrue(visible)
    }

    @Test
    fun untrackedFocusAlwaysShows() = runComposeUiTest {
        control(tracked = false)
        onNodeWithTag(TAG).performClick()
        runOnIdle { focus.requestFocus() }
        waitForIdle()
        assertTrue(visible)
    }

    private companion object {
        const val TAG = "control"
    }
}
