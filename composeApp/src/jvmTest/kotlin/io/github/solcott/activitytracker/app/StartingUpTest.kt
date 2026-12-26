package io.github.solcott.activitytracker.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class StartingUpTest {
    @Test
    fun saysTheDataIsBeingGotReadyOnlyOnceStartingIsSlow() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { AppTheme { StartingUp() } }

        mainClock.advanceTimeBy(SLOW_START.inWholeMilliseconds / 2)
        onNodeWithText("Getting your data ready", substring = true).assertDoesNotExist()

        mainClock.advanceTimeBy(SLOW_START.inWholeMilliseconds)
        waitForIdle()
        onNodeWithText("Getting your data ready", substring = true).assertIsDisplayed()
    }
}
