package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.ShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.week.YourWeekSamples
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** The Your week card at the head of the feed (ui/app-shell). */
@OptIn(ExperimentalTestApi::class)
class YourWeekCardUiTest {
    private val spokenFull = "Your week, Jun 1 to 7: 6 hours 12 minutes, 31.4 miles, 4 activities. Active Monday, Wednesday and Thursday."

    @Test
    fun aPhoneShowsTheFiguresOverTheBarsAndReadsAsOneSentence() = runComposeUiTest {
        setContent {
            AppPreview(units = UnitSystem.Imperial) { YourWeekCard(YourWeekSamples.full, "Add activity", persistentListOf()) }
        }
        // One element for a screen reader: the sentence, with nothing inside it to stop on.
        onNodeWithContentDescription(spokenFull).assertExists()
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).assertCountEquals(0)
        val inside = { text: String -> onNodeWithText(text, useUnmergedTree = true) }
        inside("Your week").assertExists()
        inside("Jun 1 – 7").assertExists()
        val time = inside("6 h 12").getBoundsInRoot()
        inside("31.4 mi").assertExists()
        inside("4").assertExists()
        // Narrow: the bars' initials sit under the figures.
        val monday = inside("M").getBoundsInRoot()
        assertTrue(monday.top > time.bottom, "the bars are under the figures")
    }

    @Test
    fun aWideWindowPutsTheBarsBesideTheFigures() = runComposeUiTest {
        setContent {
            AppPreview(units = UnitSystem.Imperial, width = WindowWidth.Expanded) {
                YourWeekCard(YourWeekSamples.full, "Add activity", persistentListOf())
            }
        }
        val time = onNodeWithText("6 h 12", useUnmergedTree = true).getBoundsInRoot()
        val monday = onNodeWithText("M", useUnmergedTree = true).getBoundsInRoot()
        assertTrue(monday.left > time.right, "the bars are beside the figures")
    }

    @Test
    fun anEmptyWeekFoldsToOneLineWhoseAddOpensItsChoices() = runComposeUiTest {
        var chosen = ""
        setContent {
            AppPreview {
                YourWeekCard(
                    YourWeekSamples.folded,
                    "Add activity",
                    persistentListOf(
                        AppMenuItem("Manual activity") { chosen = "manual" },
                        AppMenuItem("Import a file") { chosen = "import" },
                    ),
                )
            }
        }
        onNodeWithContentDescription("Your week, nothing recorded yet").assertExists()
        onNodeWithText("Nothing recorded this week", useUnmergedTree = true).assertExists()
        onNodeWithContentDescription("Add activity").performClick()
        onNodeWithText("Manual activity").performClick()
        assertEquals("manual", chosen)
    }

    @Test
    fun underAShellsAddTheFoldedAddOpensTheShells() = runComposeUiTest {
        val add = ShellAdd()
        setContent {
            AppPreview {
                CompositionLocalProvider(LocalShellAdd provides add) {
                    YourWeekCard(YourWeekSamples.folded, "Add activity", persistentListOf(AppMenuItem("Manual activity") {}))
                }
            }
        }
        onNodeWithContentDescription("Add activity").performClick()
        runOnIdle { assertTrue(add.expanded) }
        onNodeWithText("Manual activity").assertDoesNotExist()
    }
}
