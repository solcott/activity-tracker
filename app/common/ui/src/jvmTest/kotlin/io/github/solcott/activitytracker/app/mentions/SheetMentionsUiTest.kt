package io.github.solcott.activitytracker.app.mentions

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.names.ProposePlaceNameSamples
import io.github.solcott.activitytracker.app.names.ProposePlaceNameUi
import io.github.solcott.activitytracker.app.segment.TrailReportSamples
import io.github.solcott.activitytracker.app.segment.TrailReportSheets
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** Mentions in a trail report's sheet and a proposed name's (feed/mentions, "The list in a form"): the list opens over the sheet's foot. */
@OptIn(ExperimentalTestApi::class)
class SheetMentionsUiTest {
    private fun ComposeUiTest.field(text: String): Rect = onNode(hasSetTextAction() and hasText(text)).fetchSemanticsNode().boundsInRoot

    /** Shows [content] with the list closed then open over the field holding [text], which keeps its size and shows above the list. */
    private fun opensOver(text: String, content: @Composable (open: Boolean) -> Unit) = runComposeUiTest {
        var open by mutableStateOf(false)
        setContent { AppPreview { content(open) } }
        onNode(hasSetTextAction() and hasText(text)).requestFocus()
        waitForIdle()
        val before = field(text)
        val fieldHeight = onNode(hasSetTextAction() and hasText(text)).fetchSemanticsNode().size.height
        onAllNodesWithTag(TestTags.MENTION_LIST).assertCountEquals(0)

        open = true
        waitForIdle()
        val list = onNodeWithTag(TestTags.MENTION_LIST).fetchSemanticsNode().boundsInRoot
        assertEquals(before.width, list.width)
        val size = onNode(hasSetTextAction() and hasText(text)).fetchSemanticsNode().size
        assertEquals(before.width.toInt() to fieldHeight, size.width to size.height)
        assertTrue(list.height > 60 && field(text).top < list.top, "$list over ${field(text)}")

        open = false
        waitForIdle()
        onAllNodesWithTag(TestTags.MENTION_LIST).assertCountEquals(0)
    }

    @Test
    fun inATrailReportsNote() {
        val open = TrailReportSamples.sheetMentions.reports
        val sheet = open.sheet!!
        val closed = open.copy(sheet = sheet.copy(mentions = sheet.mentions.copy(rows = persistentListOf())))
        opensOver(sheet.note.text.toString()) { TrailReportSheets(if (it) open else closed, "Wiggly Woods") }
    }

    @Test
    fun inAProposedNamesPost() {
        val closed = ProposePlaceNameSamples.sharing
        val open = closed.copy(mentions = MentionSamples.picker(MentionText(closed.shareText.text.toString()), MentionSamples.found))
        opensOver(closed.shareText.text.toString()) { shown ->
            Box(Modifier.size(390.dp, 520.dp)) { ProposePlaceNameUi(if (shown) open else closed) }
        }
    }
}
