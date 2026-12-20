package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/**
 * The `ui/adaptive` wrappers work from the keyboard (ui/accessibility): Tab reaches each control, Enter and Space activate a button, a chip
 * or an opening row, Space toggles a switch or checkbox, and Escape closes a dialog as its Cancel does.
 */
@OptIn(ExperimentalTestApi::class)
class KeyboardWrappersTest {
    private var presses = 0
    private val escape = Escape()

    /** What the window does with Escape: a completed back request through the scene's dispatcher. */
    private class Escape : NavigationEventInput() {
        fun press() = dispatchOnBackCompleted()
    }

    /** Hands [escape] to the scene's back dispatcher, as the window's input is. */
    @Composable
    private fun WithEscape(content: @Composable () -> Unit) {
        val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher
        androidx.compose.runtime.DisposableEffect(dispatcher) {
            dispatcher?.addInput(escape)
            onDispose { dispatcher?.removeInput(escape) }
        }
        content()
    }

    /** A focusable start, then [control] tagged [CONTROL]: Tab from the start must land on the control. */
    private fun ComposeUiTest.afterStart(control: @Composable (Modifier) -> Unit) {
        setContent {
            AppTheme(darkTheme = false) {
                Column {
                    Box(Modifier.size(8.dp).testTag(START).focusable())
                    control(Modifier.testTag(CONTROL))
                }
            }
        }
        onNodeWithTag(START).requestFocus()
        onNodeWithTag(START).performKeyInput { pressKey(Key.Tab) }
        onNodeWithTag(CONTROL).assertIsFocused()
    }

    private fun ComposeUiTest.press(key: Key) {
        onNodeWithTag(CONTROL).performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.activatesWithEnterAndSpace(control: @Composable (Modifier) -> Unit) {
        afterStart(control)
        press(Key.Enter)
        assertEquals(1, presses, "Enter")
        press(Key.Spacebar)
        assertEquals(2, presses, "Space")
    }

    @Test
    fun aButtonTakesFocusAndActivates() = runComposeUiTest {
        activatesWithEnterAndSpace { modifier -> AppButton({ presses++ }, modifier) { Text("Save") } }
    }

    @Test
    fun aTextButtonTakesFocusAndActivates() = runComposeUiTest {
        activatesWithEnterAndSpace { modifier -> AppTextButton({ presses++ }, modifier) { Text("Cancel") } }
    }

    @Test
    fun anIconButtonTakesFocusAndActivates() = runComposeUiTest {
        activatesWithEnterAndSpace { modifier -> AppIconButton(AppIcon.Close, "Close", { presses++ }, modifier) }
    }

    @Test
    fun aFilterChipTakesFocusAndActivates() = runComposeUiTest {
        activatesWithEnterAndSpace { modifier ->
            AppFilterChip(selected = false, onClick = { presses++ }, label = { Text("Rides") }, modifier)
        }
    }

    @Test
    fun anOpeningRowTakesFocusAndActivates() = runComposeUiTest {
        activatesWithEnterAndSpace { modifier -> AppItemRow(title = { Text("Gear") }, modifier = modifier, onClick = { presses++ }) }
    }

    @Test
    fun spaceTogglesASwitch() = runComposeUiTest {
        var checked by mutableStateOf(false)
        afterStart { modifier -> AppSwitch(checked, { checked = it }, modifier) }
        press(Key.Spacebar)
        assertTrue(checked)
    }

    @Test
    fun spaceTogglesACheckbox() = runComposeUiTest {
        var checked by mutableStateOf(false)
        afterStart { modifier -> AppCheckbox(checked, { checked = it }, modifier) }
        press(Key.Spacebar)
        assertTrue(checked)
    }

    @Test
    fun escapeClosesAConfirmDialogAsCancelDoes() = runComposeUiTest {
        var open by mutableStateOf(true)
        var confirmed = false
        setContent {
            AppTheme(darkTheme = false) {
                WithEscape {
                    if (open) {
                        AppConfirmDialog(
                            title = "Delete ride?",
                            message = "It can't be undone.",
                            confirmLabel = "Delete",
                            destructive = true,
                            onConfirm = { confirmed = true },
                            onDismiss = { open = false },
                            cancelLabel = "Cancel",
                        )
                    }
                }
            }
        }
        onNodeWithText("Cancel").requestFocus()
        runOnIdle { escape.press() }
        waitForIdle()
        assertFalse(open)
        assertFalse(confirmed)
    }

    @Test
    fun escapeRunsThePagesOwnBack() = runComposeUiTest {
        var backs = 0
        var root by mutableStateOf(false)
        setContent {
            CompositionLocalProvider(LocalUiPlatform provides UiPlatform.Desktop, LocalIsNavRoot provides root) {
                AppTheme(darkTheme = false) { WithEscape { AppTopBar(title = "Add activity", onBack = { backs++ }) } }
            }
        }
        runOnIdle { escape.press() }
        waitForIdle()
        assertEquals(1, backs)
        // A tab's root shows no back, so Escape leaves it to whatever else listens.
        root = true
        waitForIdle()
        runOnIdle { escape.press() }
        waitForIdle()
        assertEquals(1, backs)
    }

    @Test
    fun escapeClosesASheet() = runComposeUiTest {
        var open by mutableStateOf(true)
        setContent {
            AppTheme(darkTheme = false) {
                WithEscape {
                    if (open) {
                        val sheet = rememberAppSheetState()
                        AppBottomSheet(onDismiss = { open = false }, sheetState = sheet) {
                            var pressed by remember { mutableStateOf(false) }
                            AppTextButton({ pressed = !pressed }, Modifier.testTag(CONTROL)) { Text("Choose") }
                        }
                    }
                }
            }
        }
        onNodeWithTag(CONTROL).requestFocus()
        runOnIdle { escape.press() }
        waitUntil(timeoutMillis = TIMEOUT_MS) { !open }
    }

    @Test
    fun tabLeavesATextFieldOfSeveralLines() = runComposeUiTest {
        afterStart { modifier ->
            Column {
                AppTextField(
                    textFieldStateOf(""),
                    modifier,
                    label = "Distance",
                    inputTransformation = { if (!asCharSequence().all { it.isDigit() || it == '.' }) revertAllChanges() },
                )
                Box(Modifier.size(8.dp).testTag(END).focusable())
            }
        }
        press(Key.Tab)
        onNodeWithTag(END).assertIsFocused()
        onNodeWithTag(END).performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }
        onNodeWithTag(CONTROL).assertIsFocused()
    }

    @Test
    fun arrowsMoveBetweenSegmentsWithoutChoosing() = runComposeUiTest {
        var selected = 0
        setContent {
            AppTheme(darkTheme = false) {
                Column {
                    Box(Modifier.size(8.dp).testTag(START).focusable())
                    AppSegmentedControl(persistentListOf("Metric", "Imperial", "Nautical"), selected, onSelect = { selected = it })
                }
            }
        }
        onNodeWithTag(START).requestFocus()
        onNodeWithTag(START).performKeyInput { pressKey(Key.Tab) }
        onNodeWithText("Metric").assertIsFocused()
        onNodeWithText("Metric").performKeyInput { pressKey(Key.DirectionRight) }
        onNodeWithText("Imperial").assertIsFocused()
        // Round from the first to the last.
        onNodeWithText("Imperial").performKeyInput {
            pressKey(Key.DirectionLeft)
            pressKey(Key.DirectionLeft)
        }
        onNodeWithText("Nautical").assertIsFocused()
        assertEquals(0, selected, "an arrow moves focus without choosing")
        onNodeWithText("Nautical").performKeyInput { pressKey(Key.Spacebar) }
        waitForIdle()
        assertEquals(2, selected)
    }

    @Test
    fun tabReachesEachRangeThumbAndArrowsStepIt() = runComposeUiTest {
        var value by mutableStateOf(0.2f..0.8f)
        setContent {
            AppTheme(darkTheme = false) {
                Column {
                    Box(Modifier.size(8.dp).testTag(START).focusable())
                    AppRangeSlider(value, onValueChange = { value = it }, valueRange = 0f..1f)
                }
            }
        }
        onNodeWithTag(START).requestFocus()
        onNodeWithTag(START).performKeyInput { pressKey(Key.Tab) }
        onNode(isFocused()).performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertTrue(value.start > 0.2f && value.endInclusive == 0.8f, "the start thumb stepped: $value")
        onNode(isFocused()).performKeyInput {
            pressKey(Key.Tab)
            pressKey(Key.DirectionLeft)
        }
        waitForIdle()
        assertTrue(value.endInclusive < 0.8f, "the end thumb stepped: $value")
    }

    private companion object {
        const val START = "start"
        const val CONTROL = "control"
        const val END = "end"
        const val TIMEOUT_MS = 5_000L
    }
}
