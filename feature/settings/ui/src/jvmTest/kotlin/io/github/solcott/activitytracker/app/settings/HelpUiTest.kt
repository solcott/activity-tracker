package io.github.solcott.activitytracker.app.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import kotlin.test.Test
import kotlin.test.assertTrue

/** The Help page (ui/help): a question opens to its answer, and another's takes its place. */
@OptIn(ExperimentalTestApi::class)
class HelpUiTest {
    @Test
    fun oneAnswerShowsAtATime() = runComposeUiTest {
        setContent { AppPreview { HelpUi(HelpState()) } }

        onNodeWithText("You choose for each activity", substring = true).assertDoesNotExist()
        onNodeWithText("Who can see my activities?").performClick()
        onNodeWithText("You choose for each activity", substring = true).assertIsDisplayed()

        onNodeWithText("How do I hide where I live?").performClick()
        onNodeWithText("You choose for each activity", substring = true).assertDoesNotExist()
        onNodeWithText("Add a privacy zone", substring = true).assertIsDisplayed()
    }

    @Test
    fun everyTopicNamesItsStrings() {
        val names = (HelpTexts.topics.flatMap { listOf(it.question, it.answer) } + HelpTexts.title).map { (it as AppText.Named).name }
        val missing = names.filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }
}
