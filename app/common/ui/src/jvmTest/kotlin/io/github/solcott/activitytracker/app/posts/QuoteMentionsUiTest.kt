package io.github.solcott.activitytracker.app.posts

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.mentions.MentionEvent
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** Mentions in the quote sheet (feed/mentions, "The list in a form"): the list over its foot, in a sheet that stays as tall as it was. */
@OptIn(ExperimentalTestApi::class)
class QuoteMentionsUiTest {
    private val picked = mutableListOf<MentionEvent>()

    private val open = QuoteSheetSamples.mentionList.let { it.copy(mentions = it.mentions.copy(eventSink = { event -> picked += event })) }
    private val closed = open.copy(mentions = open.mentions.copy(rows = persistentListOf()))

    private fun ComposeUiTest.show(window: Dp = 700.dp, fields: () -> QuoteFields) {
        setContent {
            AppPreview {
                Box(Modifier.size(390.dp, window), contentAlignment = Alignment.BottomCenter) {
                    QuoteSheet(fields(), "Bob", "Lovely evening.", Modifier.fillMaxWidth().testTag(SHEET))
                }
            }
        }
        onNodeWithTag(TestTags.QUOTE_TEXT).requestFocus()
        waitForIdle()
    }

    private fun ComposeUiTest.bounds(tag: String): Rect = onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    @Test
    fun theSheetStaysAsTallAsItWas() = runComposeUiTest {
        var fields by mutableStateOf(closed)
        show { fields }
        val sheet = bounds(SHEET)
        val field = bounds(TestTags.QUOTE_TEXT)

        fields = open
        waitForIdle()
        assertEquals(sheet, bounds(SHEET))
        assertEquals(field.size, bounds(TestTags.QUOTE_TEXT).size)
        val list = bounds(TestTags.MENTION_LIST)
        assertTrue(list.bottom <= sheet.bottom && list.top > sheet.top, "$list in $sheet")
        assertEquals(sheet.left + 16, list.left)
        assertEquals(sheet.right - 16, list.right)

        fields = closed
        waitForIdle()
        assertEquals(sheet, bounds(SHEET))
        assertEquals(field, bounds(TestTags.QUOTE_TEXT))
    }

    @Test
    fun aShortSheetShowsAWholeRow() = runComposeUiTest {
        show(window = 200.dp) { open }
        val list = bounds(TestTags.MENTION_LIST)
        val rows =
            onAllNodes(
                    SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button) and
                        hasAnyAncestor(hasTestTag(TestTags.MENTION_LIST)),
                )
                .fetchSemanticsNodes()
                .map { it.boundsInRoot }
        assertTrue(rows.any { it.height > 40 && it.bottom <= list.bottom }, "$rows in $list")
        assertTrue(bounds(TestTags.QUOTE_TEXT).top < list.top)
    }

    @Test
    fun aTapPicks() = runComposeUiTest {
        show { open }
        onNodeWithContentDescription("Winnie, @winnie.test").performClick()
        assertEquals<List<MentionEvent>>(listOf(MentionEvent.Pick(open.mentions.rows.first().key)), picked)
    }

    @Test
    fun whoWontSeeItIsSaidUnderTheField() = runComposeUiTest {
        show { QuoteSheetSamples.mentionUnseen }
        val line = onNodeWithText("Dana won't see this. Only your mutuals can.").fetchSemanticsNode().boundsInRoot
        assertTrue(line.top >= bounds(TestTags.QUOTE_TEXT).bottom)
    }

    private companion object {
        const val SHEET = "sheet"
    }
}
