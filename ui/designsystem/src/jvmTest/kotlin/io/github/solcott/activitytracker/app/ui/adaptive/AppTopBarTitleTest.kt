package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import kotlin.test.Test

/** A bar whose page's headline names it (ui/card-pages): no title until the headline is gone, named for screen readers all along. */
@OptIn(ExperimentalTestApi::class)
class AppTopBarTitleTest {
    @Test
    fun theTitleShowsOnlyOnceTheHeadlineHasGone() = runComposeUiTest {
        var headlineGone by mutableStateOf(false)
        setContent { AppTheme { AppTopBar(title = "Blue Hole", titleShown = headlineGone) } }
        onNodeWithText("Blue Hole").assertDoesNotExist()
        onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Blue Hole")).assertExists()
        headlineGone = true
        onNodeWithText("Blue Hole").assertIsDisplayed()
        headlineGone = false
        waitForIdle()
        onNodeWithText("Blue Hole").assertDoesNotExist()
    }
}
