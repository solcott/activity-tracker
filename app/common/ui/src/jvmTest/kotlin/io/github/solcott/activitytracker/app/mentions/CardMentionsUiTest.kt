package io.github.solcott.activitytracker.app.mentions

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.activitylist.ActivityCardSamples
import io.github.solcott.activitytracker.app.posts.PostCard
import io.github.solcott.activitytracker.app.posts.PostCardSamples
import io.github.solcott.activitytracker.app.posts.PostEvent
import io.github.solcott.activitytracker.app.ui.ActivityCard
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Mentions on the cards (feed/mentions): links in a post, colour alone where the whole text is one button, plain where the cut runs. */
@OptIn(ExperimentalTestApi::class)
class CardMentionsUiTest {
    private fun ComposeUiTest.words(part: String): AnnotatedString =
        onNodeWithText(part, substring = true, useUnmergedTree = true).fetchSemanticsNode().config[SemanticsProperties.Text].single()

    private fun AnnotatedString.links() =
        getLinkAnnotations(0, length).filter { it.item is LinkAnnotation }.map { text.substring(it.start, it.end) }

    private fun AnnotatedString.colored() = spanStyles.map { text.substring(it.start, it.end) }

    private fun ComposeUiTest.showPost(events: MutableList<PostEvent>) {
        val post = PostCardSamples.mentions
        setContent { AppPreview { Box(Modifier.width(390.dp)) { PostCard(post, "did:plc:alice", canReport = false, { events += it }) } } }
    }

    private fun ComposeUiTest.showActivity(activity: ActivityView, onClick: () -> Unit = {}) {
        setContent {
            AppPreview {
                Box(Modifier.width(390.dp)) { ActivityCard(activity, onClick, onAuthorClick = null, onLike = null, onOpenMedia = {}) }
            }
        }
    }

    @Test
    fun aMentionInAPostOpensItsPageAndTheRestOpensThePost() = runComposeUiTest {
        val events = mutableListOf<PostEvent>()
        showPost(events)
        val text = onNodeWithText("named it first!", substring = true, useUnmergedTree = true)
        text.performFirstLinkClick()
        assertEquals("did:plc:alice", assertIs<PostEvent.OpenMention>(events.single()).target)
        // The end of the text's last line, past both links.
        text.performTouchInput { click(Offset(width - 2f, height - 4f)) }
        assertIs<PostEvent.OpenPost>(events.last())
    }

    @Test
    fun theQuotedPostColorsItsMentionsAndHasNoLinks() = runComposeUiTest {
        showPost(mutableListOf())
        val quoted = words("Everyone I ride with")
        assertEquals(emptyList(), quoted.links())
        assertEquals(setOf("Wiggly Woods", "@winnie.test"), quoted.colored().toSet())
    }

    @Test
    fun anActivityCardColorsThemAndATapOpensTheActivity() = runComposeUiTest {
        var opened = 0
        showActivity(ActivityCardSamples.mentions) { opened++ }
        val words = words("dry all the way")
        assertEquals(emptyList(), words.links())
        assertEquals(setOf("Wiggly Woods", "@winnie.test"), words.colored().toSet())
        onNodeWithText("dry all the way", substring = true, useUnmergedTree = true).performTouchInput { click(Offset(20f, 8f)) }
        assertEquals(1, opened)
    }

    /** At each width the text's second line ends somewhere else: before, in or after the mention. */
    @Test
    fun aMentionTheCutRunsThroughIsPlain() = runComposeUiTest {
        var width by mutableStateOf(390.dp)
        setContent {
            AppPreview {
                Box(Modifier.width(width)) {
                    ActivityCard(ActivityCardSamples.mentionCut, {}, onAuthorClick = null, onLike = null, onOpenMedia = {})
                }
            }
        }
        val seen = mutableSetOf<Boolean>()
        for (wide in 300..398 step 7) {
            width = wide.dp
            waitForIdle()
            val text = onNodeWithText("Up the canyon and back", substring = true, useUnmergedTree = true).fetchSemanticsNode().config
            val layouts = mutableListOf<TextLayoutResult>()
            text[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            val end = layouts.single().let { it.getLineEnd(it.lineCount - 1, visibleEnd = true) }
            val words = text[SemanticsProperties.Text].single()
            val start = words.text.indexOf(WINNIE)
            val cut = end > start && end < start + WINNIE.length
            assertEquals(if (cut) emptyList() else listOf(WINNIE), words.colored(), "cut at $end, $wide wide")
            seen += cut
        }
        assertEquals(setOf(true, false), seen, "some widths cut through the mention and some don't")
    }

    private companion object {
        const val WINNIE = "@winnie.test"
    }
}
