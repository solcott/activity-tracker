package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.LocalHourClock
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.test.Test
import kotlin.test.assertEquals

/** The time picker as it's typed on desktop and web (record/manual-entry), on both clocks. */
@OptIn(ExperimentalTestApi::class)
class AppTimePickerDialogTest {
    private val picked = mutableListOf<Int>()
    private var dismissed = 0

    /** Opened at 18:10. */
    private fun ComposeUiTest.open(twentyFourHour: Boolean) = setContent {
        CompositionLocalProvider(LocalHourClock provides twentyFourHour, LocalUiPlatform provides UiPlatform.Desktop) {
            AppTheme(darkTheme = false) {
                AppTimePickerDialog("Choose a start time", 18, 10, { hour, minute -> picked += listOf(hour, minute) }, { dismissed++ })
            }
        }
    }

    private fun ComposeUiTest.type(hour: String, minute: String) {
        onAllNodes(hasSetTextAction())[0].performTextReplacement(hour)
        waitForIdle()
        onAllNodes(hasSetTextAction())[1].performTextReplacement(minute)
        waitForIdle()
    }

    @Test
    fun aTimeTypedOnA24HourClock() = runComposeUiTest {
        open(twentyFourHour = true)
        onNodeWithText("Choose a start time").assertExists()
        assertEquals(0, onAllNodesWithText("PM").fetchSemanticsNodes().size)
        type("21", "45")
        onNodeWithText("OK").performClick()
        assertEquals(listOf(21, 45), picked)
    }

    @Test
    fun aTimeTypedOnA12HourClock() = runComposeUiTest {
        open(twentyFourHour = false)
        type("7", "05")
        onNodeWithText("OK").performClick()
        assertEquals(listOf(19, 5), picked, "still PM, as it opened")
        picked.clear()
        onNodeWithText("AM").performClick()
        onNodeWithText("OK").performClick()
        assertEquals(listOf(7, 5), picked)
    }

    @Test
    fun cancelPicksNothing() = runComposeUiTest {
        open(twentyFourHour = false)
        type("7", "05")
        onNodeWithText("Cancel").performClick()
        assertEquals(1, dismissed)
        assertEquals(emptyList(), picked)
    }

    @Test
    fun cancelPicksNothingOnA24HourClock() = runComposeUiTest {
        open(twentyFourHour = true)
        type("21", "45")
        onNodeWithText("Cancel").performClick()
        assertEquals(1, dismissed)
        assertEquals(emptyList(), picked)
    }
}
