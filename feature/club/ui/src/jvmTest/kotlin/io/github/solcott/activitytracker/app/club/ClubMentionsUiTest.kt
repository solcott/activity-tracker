package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.mentions.MentionEvent
import io.github.solcott.activitytracker.app.mentions.MentionSamples
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Mentions in a club: the list as a thread is written, links where one is read, and the line under a description (feed/mentions). */
@OptIn(ExperimentalTestApi::class)
class ClubMentionsUiTest {
    private companion object {
        const val LABEL = 32f
    }

    private fun show(content: @Composable () -> Unit, checks: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { Box(Modifier.size(390.dp, 844.dp)) { AppPreview { content() } } }
        checks()
    }

    @Test
    fun aMemberIsPickedInANewThreadAndSomeoneOutsideTheClubIsNot() {
        val picked = mutableListOf<MentionEvent>()
        val draft = ClubMentionSamples.composing.let { it.copy(mentions = it.mentions.copy(eventSink = { event -> picked += event })) }
        show({ ClubThreadForm(draft) }) {
            onNodeWithText("@dave.test · Moderator", substring = true, useUnmergedTree = true).assertExists()
            onNodeWithContentDescription("Dan, Not in Lone Peak Riders").assertIsNotEnabled()
            onNodeWithContentDescription("@dana.test · Member", substring = true).performClick()
        }
        assertEquals<List<MentionEvent>>(listOf(MentionEvent.Pick(MentionSamples.dana.did.value)), picked)
    }

    /** On desktop the arrows pass over whoever can't be picked, and Enter picks the row they reached. */
    @Test
    fun byKeyboardOnlyAMemberIsReached() = runComposeUiTest {
        val picked = mutableListOf<MentionEvent>()
        val draft = ClubMentionSamples.composing.let { it.copy(mentions = it.mentions.copy(eventSink = { event -> picked += event })) }
        setContent { Box(Modifier.size(600.dp, 844.dp)) { AppPreview(platform = UiPlatform.Desktop) { ClubThreadForm(draft) } } }
        val field = onNode(hasSetTextAction() and hasText("Ask @da", substring = true))
        field.performClick()
        field.performTextInputSelection(TextRange(draft.text.text.length))
        waitForIdle()
        field.performKeyInput {
            repeat(2) { pressKey(Key.DirectionDown) }
            pressKey(Key.Enter)
        }
        val pick = picked.filterIsInstance<MentionEvent.Pick>().single()
        assertTrue(draft.mentions.rows.single { it.key == pick.key }.available, "picked ${pick.key}")
    }

    /** On a small phone at the largest text: the list never covers the line being written, and every row still says who and why. */
    @Test
    fun theLineBeingWrittenStaysAboveTheListAtTheLargestText() {
        fun form(text: String, content: @Composable () -> Unit) = runComposeUiTest {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 2f)) {
                    Box(Modifier.size(320.dp, 640.dp)) { AppPreview { content() } }
                }
            }
            val field = onNode(hasSetTextAction() and hasText("@da", substring = true))
            field.performScrollTo().performClick()
            field.performTextInputSelection(TextRange(text.length))
            waitForIdle()
            val list = onNodeWithTag(TestTags.MENTION_LIST).fetchSemanticsNode().boundsInRoot
            val written = field.fetchSemanticsNode()
            val layouts = mutableListOf<TextLayoutResult>()
            val _ = written.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            // The text starts under the field's label, 16px of padding below half of it.
            val line = written.positionInRoot.y + LABEL + layouts.single().let { it.getLineBottom(it.lineCount - 1) }
            assertTrue(line <= list.top, "$line above $list")
            assertTrue(list.left >= 0 && list.right <= 320, "$list")
            onNodeWithContentDescription("@dana.test · Member", substring = true).assertIsDisplayed()
        }
        form(ClubMentionSamples.composing.text.text.toString()) { ClubThreadForm(ClubMentionSamples.composing) }
        form(ClubMentionSamples.editing.about.text.toString()) { ClubForm(ClubMentionSamples.editing, opened = CLUB_FORM_ABOUT) }
    }

    @Test
    fun aReplyIsOfferedWhoStartedTheThreadAndWhoReplied() {
        show({ ClubThreadUi(ClubMentionSamples.replying) }) {
            onNodeWithTag(TestTags.MENTION_LIST).assertExists()
            onNodeWithText("Started this", substring = true, useUnmergedTree = true).assertExists()
            onNodeWithText("Replied", substring = true, useUnmergedTree = true).assertExists()
        }
    }

    @Test
    fun aThreadsMentionsAreLinksOnItsPageAndNotInItsRow() {
        val events = mutableListOf<ClubThreadEvent>()
        show({ ClubThreadUi(ClubMentionSamples.page.copy(eventSink = { events += it })) }) {
            onNodeWithText("Upper lot at 6:30", substring = true).performFirstLinkClick()
        }
        assertEquals<ClubThreadEvent>(ClubThreadEvent.OpenMention(MentionSamples.woods.key), events.last())
        val rows = mutableListOf<ClubEvent>()
        show({ ClubUi(ClubMentionSamples.threads.copy(eventSink = { rows += it })) }) {
            val row = hasContentDescription(ClubMentionSamples.thread.title, substring = true)
            onNode(hasScrollToIndexAction()).performScrollToNode(row)
            onNode(row).performClick()
        }
        assertEquals<ClubEvent>(ClubEvent.OpenThread(ClubMentionSamples.thread.uri.value), rows.last())
    }

    @Test
    fun aDescriptionsMentionsAreLinksOnAbout() {
        val events = mutableListOf<ClubEvent>()
        show({ ClubUi(ClubMentionSamples.about.copy(eventSink = { events += it })) }) {
            val about = hasText("Dawn rides from Wiggly Woods", substring = true)
            onNode(hasScrollToIndexAction()).performScrollToNode(about)
            onNode(about).performFirstLinkClick()
        }
        assertEquals<ClubEvent>(ClubEvent.OpenMention(MentionSamples.woods.key), events.last())
    }

    @Test
    fun namingSomeoneInAnOpenClubsDescriptionSaysAnyoneCanRead() {
        val line = "Anyone can read this, including the names of people you mention."
        fun form(state: CreateClubState, checks: ComposeUiTest.() -> Unit) = show({ ClubForm(state, opened = CLUB_FORM_ABOUT) }, checks)
        form(ClubMentionSamples.describing) { onNodeWithText(line, substring = true).performScrollTo().assertExists() }
        form(ClubMentionSamples.describing.copy(visibility = ClubVisibility.PRIVATE)) {
            onNodeWithText(line, substring = true).assertDoesNotExist()
        }
        form(CreateClubSamples.filled) { onNodeWithText(line, substring = true).assertDoesNotExist() }
        form(ClubMentionSamples.editing) { onNodeWithTag(TestTags.MENTION_LIST).assertExists() }
    }
}
