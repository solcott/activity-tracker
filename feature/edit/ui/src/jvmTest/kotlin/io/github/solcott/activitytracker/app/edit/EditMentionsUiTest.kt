package io.github.solcott.activitytracker.app.edit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescriptionExactly
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.mentions.MentionEvent
import io.github.solcott.activitytracker.app.mentions.MentionHost
import io.github.solcott.activitytracker.app.mentions.MentionPickerState
import io.github.solcott.activitytracker.app.ui.ActivityFormTags
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBarTags
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** Mentions in a form's description (feed/mentions, "The list in a form"): the list over the foot or by the field, its keys and lines. */
@OptIn(ExperimentalTestApi::class)
class EditMentionsUiTest {
    private val picked = mutableListOf<MentionEvent>()

    private fun EditActivityState.mentions(change: (MentionPickerState) -> MentionPickerState): EditActivityState =
        copy(details = details!!.let { it.copy(mentions = change(it.mentions.copy(eventSink = { event -> picked += event }))) })

    private fun sample(name: String) = EditActivitySamples.variants.getValue(name).mentions { it }

    private val open = sample("mentionList")
    private val closed = open.mentions { it.copy(rows = persistentListOf()) }

    private val description = hasSetTextAction() and hasText("@wi", substring = true)

    private fun ComposeUiTest.show(
        height: Dp = PHONE,
        width: Dp = 390.dp,
        platform: UiPlatform = UiPlatform.Android,
        state: () -> EditActivityState,
    ) {
        setContent { Box(Modifier.size(width, height)) { AppPreview(platform = platform) { EditActivityUi(state()) } } }
        onNodeWithTag(ActivityFormTags.TITLE).performScrollTo().performClick()
        waitForIdle()
        onNode(description).performScrollTo().performClick()
        onNode(description).performTextInputSelection(TextRange(open.details!!.description.text.length))
        waitForIdle()
    }

    private fun ComposeUiTest.bounds(matcher: SemanticsMatcher): Rect = onNode(matcher).fetchSemanticsNode().boundsInRoot

    private fun ComposeUiTest.list(): Rect = bounds(hasTestTag(TestTags.MENTION_LIST))

    /** Where the line being written, the last, ends. */
    private fun ComposeUiTest.lineBottom(): Float {
        val layouts = mutableListOf<TextLayoutResult>()
        val field = onNode(description).fetchSemanticsNode()
        val _ = field.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        // The text starts under the field's label.
        return field.positionInRoot.y + 24 + layouts.single().let { it.getLineBottom(it.lineCount - 1) }
    }

    private fun ComposeUiTest.rows(): List<Rect> =
        onAllNodes(
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button) and hasAnyAncestor(hasTestTag(TestTags.MENTION_LIST)),
            )
            .fetchSemanticsNodes()
            .map { it.boundsInRoot }

    @Test
    fun onAPhoneTheListIsOverTheSaveBarWhichComesBack() = runComposeUiTest {
        var state by mutableStateOf(closed)
        show { state }
        val bar = bounds(hasTestTag(AppSaveBarTags.SAVE))
        val field = bounds(description)
        onAllNodesWithTag(TestTags.MENTION_LIST).assertCountEquals(0)

        state = open
        waitForIdle()
        val list = list()
        assertTrue(list.top < bar.top && list.bottom >= bar.bottom, "$list over $bar")
        assertTrue(PHONE.value - list.bottom in 0f..16f, "$list")
        assertEquals(field.size, bounds(description).size)
        assertEquals(bar, bounds(hasTestTag(AppSaveBarTags.SAVE)))
        assertTrue(lineBottom() <= list.top, "${lineBottom()} above $list")

        state = closed
        waitForIdle()
        onAllNodesWithTag(TestTags.MENTION_LIST).assertCountEquals(0)
        assertEquals(bar, bounds(hasTestTag(AppSaveBarTags.SAVE)))
        assertEquals(field.size, bounds(description).size)
    }

    @Test
    fun theListIsAsWideAsTheCards() = runComposeUiTest {
        show { open }
        assertEquals(16f, list().left)
        assertEquals(374f, list().right)
    }

    /** A phone on its side: a camera at the left and a navigation bar at the right, which the cards keep clear of too. */
    @Test
    fun theListKeepsClearOfWhatTheCardsDo() = runComposeUiTest {
        setContent {
            Box(Modifier.size(600.dp, 400.dp)) {
                AppPreview(width = null) {
                    MentionHost(open.details!!.mentions) {
                        ReadableScrollColumn(PaddingValues(start = 40.dp, end = 24.dp, bottom = 80.dp)) {
                            Box(Modifier.fillMaxWidth().height(900.dp).testTag("card"))
                        }
                    }
                }
            }
        }
        val card = bounds(hasTestTag("card"))
        assertEquals(card.left to card.right, list().left to list().right)
        assertEquals(56f to 560f, list().left to list().right)
    }

    @Test
    fun aShortWindowShowsWholeRowsAndAtLeastOne() = runComposeUiTest {
        var height by mutableStateOf(PHONE)
        setContent { Box(Modifier.size(700.dp, height)) { AppPreview { EditActivityUi(open) } } }
        for (short in listOf(280.dp, 220.dp, 160.dp)) {
            height = short
            waitForIdle()
            val list = list()
            val whole = rows().count { it.height > 0 && it.bottom <= list.bottom }
            assertTrue(whole >= 1, "$short: ${rows()} in $list")
            assertTrue(list.top >= 0, "$short: $list")
            val row = rows().first().height
            assertEquals(0f, (list.height - 16) % row, 1f, "$short: no row is cut, $list with rows of $row")
        }
    }

    @Test
    fun noPartOfTheSaveBarShowsOrTakesATapBesideTheList() = runComposeUiTest {
        val events = mutableListOf<EditActivityEvent>()
        var state by mutableStateOf(closed.copy(eventSink = { events += it }))
        setContent { Box(Modifier.size(800.dp, 260.dp)) { AppPreview(width = null) { EditActivityUi(state) } } }
        val save = bounds(hasTestTag(AppSaveBarTags.SAVE))
        val edge = Offset(save.right - 12, save.center.y)
        state = open.copy(eventSink = { events += it })
        waitForIdle()
        assertTrue(edge.x > list().right, "$save sticks out beside ${list()}")
        onRoot().performTouchInput { click(edge) }
        assertEquals(emptyList(), events)

        state = closed.copy(eventSink = { events += it })
        waitForIdle()
        onRoot().performTouchInput { click(edge) }
        assertEquals(1, events.size)
    }

    @Test
    fun onDesktopItHangsFromTheField() = runComposeUiTest {
        show(platform = UiPlatform.Desktop) { open }
        val field = bounds(description)
        val list = list()
        assertEquals(field.left, list.left, 1f)
        assertEquals(field.right, list.right, 1f)
        assertTrue(list.top >= field.bottom || list.bottom <= field.top, "$list by $field")
    }

    @Test
    fun onDesktopItsAboveTheFieldWithNoRoomBelow() = runComposeUiTest {
        // As tall as the test's window, so the description's foot is near the window's.
        show(platform = UiPlatform.Desktop, height = 768.dp) { open }
        onNodeWithTag(ActivityFormTags.SPORT).assertExists()
        val field = bounds(description)
        val list = list()
        if (768 - field.bottom >= list.height + 16) assertTrue(list.top >= field.bottom, "$list under $field")
        else assertTrue(list.bottom <= field.top, "$list over $field")
    }

    @Test
    fun enterPicksThenStartsANewLineOnceClosed() = runComposeUiTest {
        var state by mutableStateOf(open)
        show(platform = UiPlatform.Desktop) { state }
        onNodeWithContentDescription("Winnie, @winnie.test").assertIsSelected()
        val before = open.details!!.description.text.toString()
        onNode(description).performKeyInput { pressKey(Key.Enter) }
        assertEquals<List<MentionEvent>>(listOf(MentionEvent.Pick(open.details!!.mentions.rows.first().key)), picked)
        assertEquals(before, open.details!!.description.text.toString())

        state = closed
        waitForIdle()
        onNode(description).performKeyInput { pressKey(Key.Enter) }
        assertEquals("$before\n", open.details!!.description.text.toString())
        assertEquals(1, picked.size)
    }

    @Test
    fun aTapPicks() = runComposeUiTest {
        show { open }
        onNodeWithContentDescription("Winnie, @winnie.test").performClick()
        assertEquals<List<MentionEvent>>(listOf(MentionEvent.Pick(open.details!!.mentions.rows.first().key)), picked)
    }

    @Test
    fun aScreenReaderHearsHowManySuggestionsThereAre() = runComposeUiTest {
        show { open }
        onNodeWithContentDescription("4 suggestions")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test
    fun whoWontSeeItIsSaidUnderTheFieldAndUnderTheChoices() = runComposeUiTest {
        val state = sample("mentionUnseen")
        setContent { AppPreview { EditActivityUi(state) } }
        onNodeWithTag(ActivityFormTags.TITLE).performScrollTo().performClick()
        waitForIdle()
        assertEquals("Dana won't see this. Only your mutuals can.", onNodeWithText("Dana won't see this", substring = true).text())
        // Past the row, so the save bar isn't over it.
        onNodeWithText("Show in club feeds").performScrollTo()
        onNodeWithText("The activity").performClick()
        waitForIdle()
        onNodeWithText("You mention Dana, who won't see it.").assertExists()
    }

    @Test
    fun theFirstLineUnderTheChoicesIsHeardAndTakesNoRoomBefore() = runComposeUiTest {
        val unseen = sample("mentionUnseen")
        var state by mutableStateOf(unseen.copy(visibility = unseen.visibility?.copy(unseenMentions = null)))
        setContent { AppPreview { EditActivityUi(state) } }
        onNodeWithText("The activity").performScrollTo().performClick()
        waitForIdle()
        val heard = SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion) and hasContentDescriptionExactly("")
        val before = onAllNodes(heard).fetchSemanticsNodes().single { it.layoutInfo.height == 0 }
        state = unseen
        waitForIdle()
        val after = onNodeWithContentDescription("You mention Dana, who won't see it.").fetchSemanticsNode()
        assertEquals(before.id, after.id, "the same live region, whose words changed")
    }

    @Test
    fun aMentionIsColoredInTheField() = runComposeUiTest {
        setContent { AppPreview { EditActivityUi(sample("mentionUnseen")) } }
        onNodeWithTag(ActivityFormTags.TITLE).performScrollTo().performClick()
        waitForIdle()
        val layouts = mutableListOf<TextLayoutResult>()
        val _ =
            onNode(hasSetTextAction() and hasText("@dana.test", substring = true))
                .fetchSemanticsNode()
                .config[SemanticsActions.GetTextLayoutResult]
                .action
                ?.invoke(layouts)
        val text = layouts.single().layoutInput.text
        val colored = text.spanStyles.map { text.text.substring(it.start, it.end) }
        assertEquals(setOf("Wiggly Woods", "@dana.test"), colored.toSet())
    }

    private fun SemanticsNodeInteraction.text(): String = fetchSemanticsNode().config[SemanticsProperties.Text].joinToString { it.text }

    private companion object {
        val PHONE = 700.dp
    }
}
