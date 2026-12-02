package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.persistentListOf

/** The shared explanation (one line, then More) and the choices of an open strip (DESIGN.md "Explanations", "Choices in a strip"). */
@OptIn(ExperimentalTestApi::class)
class AppExplanationTest {
    @Test
    fun moreOpensTheFullTextUnderTheLine() = runComposeUiTest {
        setContent { AppTheme { AppExplanation("Shares a copy of your routes.", more = "No one else sees it.") } }
        onNodeWithText("Shares a copy of your routes.").assertIsDisplayed()
        onNodeWithText("No one else sees it.").assertDoesNotExist()
        onNodeWithText("More").performClick()
        // A screen reader reads both: the line stays, and the rest follows it.
        onNodeWithText("Shares a copy of your routes.").assertIsDisplayed()
        onNodeWithText("No one else sees it.").assertIsDisplayed()
        onNodeWithText("Less").performClick()
        waitForIdle()
        onNodeWithText("No one else sees it.").assertDoesNotExist()
    }

    @Test
    fun moreSaysWhatItOpens() = runComposeUiTest {
        setContent { AppTheme { AppExplanation("One line.", more = "The rest.") } }
        onNodeWithText("More").assert(SemanticsMatcher("labels its action") { it.config[SemanticsActions.OnClick].label != null })
    }

    @Test
    fun aLineAloneOffersNoMore() = runComposeUiTest {
        setContent { AppTheme { AppExplanation("One line.") } }
        onNodeWithText("More").assertDoesNotExist()
    }

    @Test
    fun aChoiceRowIsOneRadioThatSendsItsKey() = runComposeUiTest {
        val chosen = mutableListOf<String>()
        setContent {
            AppTheme {
                AppChoiceList(
                    persistentListOf(
                        AppChoice("public", "Public", "Anyone"),
                        AppChoice("followers", "Followers", "People who follow you"),
                        AppChoice("wide", "Wider", "Too wide", unavailable = "Wider than new activities"),
                    ),
                    selected = "public",
                    onSelect = { chosen += it },
                )
            }
        }
        onNodeWithText("Public", useUnmergedTree = false).assertIsSelected()
        onNodeWithText("People who follow you").performClick()
        assertEquals(listOf("followers"), chosen)
        onNodeWithText("Wider than new activities").assertIsNotEnabled()
        onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)).assertCountEquals(3)
    }
}
