package io.github.solcott.activitytracker.app.comments

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.NativeClipboard
import androidx.compose.ui.platform.asAwtTransferable
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.dragAndDrop
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import io.github.solcott.activitytracker.app.interactions.CommentEvent
import io.github.solcott.activitytracker.app.mentions.MentionEvent
import io.github.solcott.activitytracker.app.mentions.MentionPickerState
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import java.awt.datatransfer.DataFlavor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.toImmutableList

/** Mentions on the Comments screen (feed/mentions): the list an @ opens, its keys, the line over the field and the links in a comment. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class CommentMentionsUiTest {
    private val picked = mutableListOf<MentionEvent>()
    private val sent = mutableListOf<CommentEvent>()

    private fun sample(name: String, change: (MentionPickerState) -> MentionPickerState = { it }): CommentsScreenState {
        val state = CommentsSamples.mentions.getValue(name)
        val page = state.page!!
        val mentions = page.comments.mentions?.let { change(it.copy(eventSink = { event -> picked += event })) }
        val comments = page.comments.copy(mentions = mentions, eventSink = { event -> sent += event })
        return state.copy(content = state.content.copy(data = page.copy(comments = comments)))
    }

    private val isRow = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    private fun ComposeUiTest.rows(): List<String> =
        onAllNodes(isRow and hasAnyAncestor(hasTestTag(TestTags.MENTION_LIST))).fetchSemanticsNodes().map {
            it.config[SemanticsProperties.ContentDescription].single()
        }

    private fun ComposeUiTest.field() = onNode(hasSetTextAction())

    private fun ComposeUiTest.boundsOfField(): Rect = field().fetchSemanticsNode().boundsInRoot

    @Test
    fun peopleComeFirstThenPlacesEachReadAsOnePhrase() = runComposeUiTest {
        setContent { AppPreview { CommentsUi(sample("mentionList")) } }
        assertEquals(
            listOf(
                "Bob, @bob.test · Rode this",
                "Carol, @carol.test · Commented",
                "Wiggly Woods, Trail · Ride, Run, Hike · On this ride",
                "Ridge climb, Segment · Ride · On this ride",
            ),
            rows(),
        )
    }

    @Test
    fun aTapPicksASuggestion() = runComposeUiTest {
        setContent { AppPreview { CommentsUi(sample("mentionList")) } }
        val woods = CommentsSamples.mentions.getValue("mentionList").page!!.comments.mentions!!.rows[2]
        onNodeWithContentDescription("Wiggly Woods, Trail · Ride, Run, Hike · On this ride").performClick()
        assertEquals<List<MentionEvent>>(listOf(MentionEvent.Pick(woods.key)), picked)
    }

    @Test
    fun theListIsRightAboveTheFieldWhichStaysPut() = runComposeUiTest {
        val open = sample("mentionList")
        val closed = sample("mentionList") { it.copy(rows = MentionPickerState().rows) }
        var state by mutableStateOf(closed)
        setContent { AppPreview { CommentsUi(state) } }
        val before = boundsOfField()
        onAllNodesWithTag(TestTags.MENTION_LIST).assertCountEquals(0)

        state = open
        waitForIdle()
        assertEquals(before, boundsOfField())
        val list = onNodeWithTag(TestTags.MENTION_LIST).fetchSemanticsNode().boundsInRoot
        assertTrue(list.bottom < before.top && before.top - list.bottom < 40 * density.density, "$list over $before")
        assertTrue(list.top > 0)

        state = closed
        waitForIdle()
        assertEquals(before, boundsOfField())
    }

    @Test
    fun withAPointerTheListIsAsWideAsTheField() = runComposeUiTest {
        showOnDesktop("mentionList")
        val list = onNodeWithTag(TestTags.MENTION_LIST).fetchSemanticsNode().boundsInRoot
        assertEquals(boundsOfField().left, list.left)
        assertEquals(boundsOfField().right, list.right)
    }

    @Test
    fun someoneWhoCantBeMentionedSaysWhyAndCantBePicked() = runComposeUiTest {
        setContent { AppPreview { CommentsUi(sample("mentionRefused")) } }
        onNodeWithContentDescription("Dan Reyes, Only mutuals can mention Dan Reyes")
            .assertIsNotEnabled()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    @Test
    fun aScreenReaderHearsHowManySuggestionsThereAre() = runComposeUiTest {
        setContent { AppPreview { CommentsUi(sample("mentionList")) } }
        onNodeWithContentDescription("4 suggestions")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    private fun ComposeUiTest.showOnDesktop(name: String) {
        setContent { AppPreview(platform = UiPlatform.Desktop) { CommentsUi(sample(name)) } }
        field().performClick()
    }

    @Test
    fun aClickPicksAndLeavesTheCursorInTheField() = runComposeUiTest {
        showOnDesktop("mentionList")
        val bob = CommentsSamples.mentions.getValue("mentionList").page!!.comments.mentions!!.rows[0]
        onNodeWithContentDescription("Bob, @bob.test · Rode this").performMouseInput { click() }
        assertEquals<List<MentionEvent>>(listOf(MentionEvent.Pick(bob.key)), picked)
        field().assertIsFocused()
    }

    @Test
    fun theArrowsMoveTheHighlightAndEnterPicksIt() = runComposeUiTest {
        showOnDesktop("mentionSearch")
        val rows = CommentsSamples.mentions.getValue("mentionSearch").page!!.comments.mentions!!.rows
        onNodeWithContentDescription("Winnie, @winnie.test").assertIsSelected()
        field().performKeyInput {
            pressKey(Key.DirectionDown)
            pressKey(Key.DirectionDown)
        }
        onNode(hasContentDescription("Winnie, @winnie.test") and isSelected()).assertDoesNotExist()
        onNodeWithContentDescription("Wiggly Woods, Trail · Ride, Run, Hike · On this ride").assertIsSelected()
        field().performKeyInput { pressKey(Key.Enter) }

        assertEquals<List<MentionEvent>>(listOf(MentionEvent.Pick(rows[2].key)), picked)
        assertEquals(emptyList(), sent) // Enter was the list's, not Send.
        field().assert(SemanticsMatcher("no new line") { "\n" !in it.config[SemanticsProperties.EditableText].text })
    }

    @Test
    fun tabPicksAndEscapeClosesTheList() = runComposeUiTest {
        showOnDesktop("mentionSearch")
        val first = CommentsSamples.mentions.getValue("mentionSearch").page!!.comments.mentions!!.rows.first()
        field().performKeyInput {
            pressKey(Key.Tab)
            pressKey(Key.Escape)
        }
        assertEquals(listOf(MentionEvent.Pick(first.key), MentionEvent.Dismiss), picked)
        field().assert(SemanticsMatcher.expectValue(SemanticsProperties.Focused, true))
    }

    @Test
    fun theArrowsSkipSomeoneWhoCantBeMentioned() = runComposeUiTest {
        showOnDesktop("mentionRefused")
        field().performKeyInput {
            pressKey(Key.DirectionDown)
            pressKey(Key.Enter)
        }
        val dana = CommentsSamples.mentions.getValue("mentionRefused").page!!.comments.mentions!!.rows.first()
        assertEquals<List<MentionEvent>>(listOf(MentionEvent.Pick(dana.key)), picked)
    }

    @Test
    fun enterNeitherPicksNorSendsWhenNoOneInTheListCanBePicked() = runComposeUiTest {
        val refusedOnly = sample("mentionRefused") { it.copy(rows = it.rows.filterNot { row -> row.available }.toImmutableList()) }
        setContent { AppPreview(platform = UiPlatform.Desktop) { CommentsUi(refusedOnly) } }
        field().performClick()
        field().performKeyInput { pressKey(Key.Enter) }
        assertEquals(emptyList(), picked)
        assertEquals(emptyList(), sent)
        field().assert(SemanticsMatcher("no new line") { "\n" !in it.config[SemanticsProperties.EditableText].text })
    }

    @Test
    fun withTheListClosedTheFieldKeepsItsKeys() = runComposeUiTest {
        showOnDesktop("mentionUnseen")
        field().performKeyInput { pressKey(Key.DirectionUp) }
        assertEquals(emptyList(), picked)
    }

    @Test
    fun aPhoneHighlightsNothing() = runComposeUiTest {
        setContent { AppPreview { CommentsUi(sample("mentionList")) } }
        onNode(hasContentDescription("Bob, @bob.test · Rode this") and isSelected()).assertDoesNotExist()
    }

    @Test
    fun theLineSaysWhoWontSeeIt() = runComposeUiTest {
        setContent { AppPreview { CommentsUi(sample("mentionUnseen")) } }
        onNodeWithText("Dana won't see this. Only Bob's followers can.").assertExists()
    }

    @Test
    fun twoWhoWontSeeItAreCounted() = runComposeUiTest {
        setContent { AppPreview { CommentsUi(sample("mentionUnseenTwo")) } }
        onNodeWithText("2 people you mentioned won't see this. Only Bob's followers can.").assertExists()
    }

    @Test
    fun aDraftsMentionIsColoredInTheField() = runComposeUiTest {
        setContent { AppPreview { CommentsUi(sample("mentionUnseen")) } }
        val layouts = mutableListOf<TextLayoutResult>()
        field().fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
        val bold = layouts.single().layoutInput.text.spanStyles.filter { it.item.fontWeight == FontWeight.SemiBold }
        assertEquals(listOf(0 to "@dana.test".length), bold.map { it.start to it.end })
    }

    @Test
    fun aMentionInACommentIsALinkThatOpensIt() = runComposeUiTest {
        setContent { AppPreview { CommentsUi(sample("mentioned")) } }
        val comment = onNodeWithText("you should take Wiggly Woods down", substring = true)
        comment.performFirstLinkClick()
        comment.performFirstLinkClick { (it.item as LinkAnnotation.Clickable).tag.startsWith("at://") }
        val links = CommentsSamples.mentions.getValue("mentioned").page!!.comments.paging.items.first().root!!.facets!!
        assertEquals(2, links.size)
        val opened = sent.map { (it as CommentEvent.OpenMention).target }
        assertEquals("did:plc:winnie", opened.first())
        assertTrue(opened.last().endsWith("/woods"), "$opened")
    }

    @Test
    fun aCommentWithLinksCanStillBeSelectedWithAPointer() = runComposeUiTest {
        val clipboard = LastCopied()
        setContent {
            CompositionLocalProvider(LocalClipboard provides clipboard) {
                AppPreview(platform = UiPlatform.Desktop) { CommentsUi(sample("mentioned")) }
            }
        }
        val comment = onNodeWithText("you should take Wiggly Woods down", substring = true)
        val text = comment.fetchSemanticsNode().config[SemanticsProperties.Text].single().text
        // From the end back over both links: a press on a link itself belongs to the link.
        comment.performMouseInput { dragAndDrop(Offset(right - 1f, bottom - 1f), Offset(1f, 1f)) }
        // The copy shortcut follows the computer the test runs on.
        val command = if (System.getProperty("os.name").startsWith("Mac")) Key.MetaLeft else Key.CtrlLeft
        onRoot().performKeyInput { withKeyDown(command) { pressKey(Key.C) } }
        waitForIdle()
        assertEquals(text, clipboard.text)
        assertEquals(emptyList(), sent, "a drag over a link opens nothing")
    }

    /** A clipboard that keeps the text last copied. */
    private class LastCopied : Clipboard {
        var text: String? = null

        override val nativeClipboard: NativeClipboard
            get() = error("Not used")

        override suspend fun getClipEntry(): ClipEntry? = null

        override suspend fun setClipEntry(clipEntry: ClipEntry?) {
            text = clipEntry?.asAwtTransferable?.getTransferData(DataFlavor.stringFlavor) as String?
        }
    }
}
