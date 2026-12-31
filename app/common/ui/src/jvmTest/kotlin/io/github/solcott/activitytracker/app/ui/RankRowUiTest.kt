package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A board's row (segments/segment-leaderboards) on a small phone, at each text size: nothing in it breaks apart. */
@OptIn(ExperimentalTestApi::class)
class RankRowUiTest {
    private fun ComposeUiTest.row(scale: Float, name: String) = setContent {
        AppPreview {
            CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                RankRow(
                    "12",
                    false,
                    fakeProfileBasic(displayName = name),
                    "May 31, 2026",
                    "1:02:15",
                    {},
                    Modifier.width(360.dp),
                    badge = "Race",
                )
            }
        }
    }

    private fun ComposeUiTest.lines(text: String): List<String> {
        val layouts = mutableListOf<TextLayoutResult>()
        val node = onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
        val _ = node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        return List(layout.lineCount) { text.substring(layout.getLineStart(it), layout.getLineEnd(it)).trim() }
    }

    private fun ComposeUiTest.top(text: String) = onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top

    @Test
    fun atTheStandardSizeTheTimeStandsBesideTheName() = runComposeUiTest {
        row(1f, "Christopher")
        assertTrue(top("1:02:15") < top("May 31, 2026"))
    }

    private fun wholeAt(scale: Float) = runComposeUiTest {
        row(scale, "Erin Castellanos-Whitfield")
        val name = lines(breakingAtHyphens("Erin Castellanos-Whitfield")).map { it.replace("\u200B", "") }
        assertTrue(name.all { it in WHOLE }, "$name")
        for (text in listOf("12", "Race", "1:02:15", "May 31, 2026")) assertEquals(listOf(text), lines(text))
        val time = onNodeWithTag(RankRowValueTag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(time.top > top("Race"), "the time goes under the words")
        assertTrue(time.right > 330f, "and stays at the trailing edge")
    }

    @Test fun atLargeTextNothingBreaksApart() = wholeAt(1.5f)

    @Test fun atTheLargestTextNothingBreaksApart() = wholeAt(2f)

    private companion object {
        val WHOLE = setOf("Erin Castellanos-Whitfield", "Erin Castellanos-", "Erin", "Castellanos-", "Castellanos-Whitfield", "Whitfield")
    }
}
