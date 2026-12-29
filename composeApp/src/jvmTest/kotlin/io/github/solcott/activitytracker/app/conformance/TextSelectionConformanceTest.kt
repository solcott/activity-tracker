package io.github.solcott.activitytracker.app.conformance

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.platform.asAwtTransferable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.click
import androidx.compose.ui.test.dragAndDrop
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.club.ClubEventSamples
import io.github.solcott.activitytracker.app.club.ClubEventUi
import io.github.solcott.activitytracker.app.club.ClubSamples
import io.github.solcott.activitytracker.app.club.ClubThreadSamples
import io.github.solcott.activitytracker.app.club.ClubThreadUi
import io.github.solcott.activitytracker.app.club.ClubUi
import io.github.solcott.activitytracker.app.comments.CommentsSamples
import io.github.solcott.activitytracker.app.comments.CommentsUi
import io.github.solcott.activitytracker.app.detail.ActivityDetailSamples
import io.github.solcott.activitytracker.app.detail.ActivityDetailUi
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.fakeCrag
import io.github.solcott.activitytracker.app.gear.GearSamples
import io.github.solcott.activitytracker.app.gear.GearUi
import io.github.solcott.activitytracker.app.mentions.LinkedText
import io.github.solcott.activitytracker.app.mentions.MentionSamples
import io.github.solcott.activitytracker.app.post.PostPageEvent
import io.github.solcott.activitytracker.app.post.PostPageSamples
import io.github.solcott.activitytracker.app.post.PostPageUi
import io.github.solcott.activitytracker.app.posts.PostCard
import io.github.solcott.activitytracker.app.posts.PostEvent
import io.github.solcott.activitytracker.app.profile.ProfileSamples
import io.github.solcott.activitytracker.app.profile.ProfileUi
import io.github.solcott.activitytracker.app.segment.SegmentSamples
import io.github.solcott.activitytracker.app.segment.SegmentUi
import io.github.solcott.activitytracker.app.segment.TrailReportSamples
import io.github.solcott.activitytracker.app.segment.TrailReportsUi
import io.github.solcott.activitytracker.app.site.RouteEvent
import io.github.solcott.activitytracker.app.site.RouteSamples
import io.github.solcott.activitytracker.app.site.RouteUi
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import java.awt.datatransfer.DataFlavor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/**
 * Which text can be selected and copied (ui/text-selection): what someone wrote, read in full, and the title or name that heads a page, on
 * each page that has one; and none of it on a card that opens.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class TextSelectionConformanceTest {
    private val clipboard = LastCopied()
    private val toolbar = LastToolbar()

    private fun show(content: @Composable () -> Unit, platform: UiPlatform = UiPlatform.Web, checks: ComposeUiTest.() -> Unit) =
        runComposeUiTest {
            setContent {
                CompositionLocalProvider(LocalClipboard provides clipboard, LocalTextToolbar provides toolbar) {
                    AppPreview(platform = platform) { content() }
                }
            }
            checks()
        }

    private val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    private fun ComposeUiTest.text(part: String, matcher: SemanticsMatcher? = null): SemanticsNodeInteraction {
        val words = hasText(part, substring = true)
        return onAllNodes(if (matcher == null) words else words and matcher).onFirst()
    }

    private fun ComposeUiTest.pressCopy() {
        // The copy shortcut follows the computer the test runs on.
        val command = if (System.getProperty("os.name").startsWith("Mac")) Key.MetaLeft else Key.CtrlLeft
        onRoot().performKeyInput { withKeyDown(command) { pressKey(Key.C) } }
        waitForIdle()
    }

    private fun SemanticsNodeInteraction.layout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        val _ = fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(results)
        return results.single()
    }

    /** Holds a finger on [node] past a long press, on the test's clock, and lifts it. */
    private fun ComposeUiTest.hold(node: SemanticsNodeInteraction, at: Offset) {
        node.performTouchInput { down(at) }
        mainClock.advanceTimeBy(LONG_PRESS_MILLIS)
        node.performTouchInput { up() }
        waitForIdle()
    }

    /** Drags over all of [node] with a mouse, from its last letter to its first, and copies: the whole text is on the clipboard. */
    private fun ComposeUiTest.assertCopies(node: SemanticsNodeInteraction) {
        clipboard.text = null
        val layout = node.layout()
        val whole = layout.layoutInput.text.text
        val last = layout.getBoundingBox(whole.lastIndex)
        node.performMouseInput { dragAndDrop(Offset(last.right - 0.5f, last.center.y), Offset(1f, layout.getBoundingBox(0).center.y)) }
        pressCopy()
        assertEquals(whole, clipboard.text)
    }

    @Test
    fun anActivity() =
        show({ ActivityDetailUi(ActivityDetailSamples.variants.getValue("mentions")) }) {
            val title = ActivityDetailSamples.variants.getValue("mentions").content.data!!.activity.record.title!!
            assertCopies(text(title, heading))
            assertCopies(text("dry all the way"))
        }

    @Test
    fun aThread() =
        show({ ClubThreadUi(ClubThreadSamples.all.getValue(SampleKind.LOADED)) }) {
            assertCopies(text("Saturday dawn patrol?", heading))
            assertCopies(text("Meeting at the Corner Canyon trailhead"))
        }

    @Test
    fun aClub() =
        show({ ClubUi(ClubSamples.all.getValue(SampleKind.LOADED)) }) {
            val name = ClubSamples.all.getValue(SampleKind.LOADED).content.data!!.basic.displayName
            assertCopies(text(name, heading))
        }

    @Test
    fun aClubEvent() {
        val state = ClubEventSamples.event.getValue(SampleKind.LOADED)
        show({ ClubEventUi(state) }) {
            assertCopies(text(state.page!!.event.name, heading))
            // It may start under the answer bar, which the drag would land on.
            onNode(hasScrollToIndexAction()).performScrollToNode(hasText(state.about!!))
            assertCopies(text(state.about!!))
        }
    }

    @Test fun gear() = show({ GearUi(GearSamples.all.getValue(SampleKind.LOADED)) }) { assertCopies(text("Gravel bike")) }

    @Test
    fun aProfile() =
        show({ ProfileUi(ProfileSamples.loaded) }) {
            assertCopies(text(ProfileSamples.profile.displayName!!))
            assertCopies(text("@alice.test"))
        }

    @Test
    fun aProfileWithNoDisplayName() {
        val nameless = ProfileSamples.profile.copy(displayName = null)
        val loaded = ProfileSamples.loaded
        show({ ProfileUi(loaded.copy(content = loaded.content.copy(data = nameless))) }) { assertCopies(text("alice.test")) }
    }

    @Test
    fun anOrganizationsProfile() {
        val state = ProfileSamples.variants.getValue("organization")
        val profile = state.content.data!!
        show({ ProfileUi(state) }) {
            assertCopies(text(profile.displayName!!))
            assertCopies(text("@${profile.handle.value}"))
        }
    }

    @Test fun aTrailReportsNote() = show({ TrailReportsUi(TrailReportSamples.reportsMentions) }) { assertCopies(text("Big tree down")) }

    @Test
    fun aSegment() {
        val name = SegmentSamples.loaded.content.data!!.record.name
        show({ SegmentUi(SegmentSamples.loaded) }) { assertCopies(text(name, heading)) }
    }

    @Test
    fun aRouteWhoseCragLineStillOpens() {
        val events = mutableListOf<RouteEvent>()
        val route = RouteSamples.loaded.content.data!!
        show({ RouteUi(RouteSamples.loaded.copy(eventSink = { events += it })) }) {
            assertCopies(text(route.record.name, heading))
            assertEquals(emptyList(), events.filter { it == RouteEvent.OpenCrag })
            text(fakeCrag().record.name, hasClickAction()).performClick()
        }
        assertEquals<RouteEvent>(RouteEvent.OpenCrag, events.last())
    }

    /** Under the Android look a long press selects the word under the finger, and doesn't open anything. */
    @Test
    fun aFingerSelectsAWordWithALongPress() =
        show({ CommentsUi(CommentsSamples.mentions.getValue("mentioned")) }, UiPlatform.Android) {
            clipboard.text = null
            // Unmerged: a comment's row reads as one, and the press is aimed within its words alone.
            val comment = onNode(hasText("you should take Wiggly Woods down", substring = true), useUnmergedTree = true)
            val layout = comment.layout()
            val word = layout.getBoundingBox(layout.layoutInput.text.text.indexOf("should") + 2)
            hold(comment, word.center)
            // A finger has no copy shortcut: it presses Copy on the toolbar over the selection.
            runOnIdle { toolbar.copy!!() }
            waitForIdle()
            assertEquals("should", clipboard.text)
        }

    /** On its own page a post's text can be selected, and the card isn't a button (its author and mentions still open). */
    @Test
    fun aPostOnItsPage() {
        val events = mutableListOf<PostPageEvent>()
        val posts = listOf(PostPageSamples.all.getValue(SampleKind.LOADED), PostPageSamples.signedOut)
        posts.forEach { state ->
            show({ PostPageUi(state.copy(eventSink = { events += it })) }) {
                val words = text("Everyone at the trailhead already calls it this.")
                assertCopies(words)
                words.assert(opensPost.not()).assert(hasAnyAncestor(opensPost).not())
            }
        }
        assertEquals(emptyList(), events.filter { it is PostPageEvent.Post })
    }

    @Test
    fun aPostInAListOpensAndSelectsNothing() {
        val events = mutableListOf<PostEvent>()
        show({ PostCard(PostPageSamples.post, viewerDid = "did:plc:bob", canReport = false, onEvent = { events += it }) }) {
            clipboard.text = null
            val words = onAllNodes(hasText("Everyone at the trailhead", substring = true), useUnmergedTree = true).onFirst()
            words.performMouseInput { dragAndDrop(Offset(right - 1f, bottom - 1f), Offset(1f, 1f)) }
            pressCopy()
            assertNull(clipboard.text)
            events.clear()
            words.performClick()
        }
        assertEquals(listOf<PostEvent>(PostEvent.OpenPost(PostPageSamples.post)), events)
    }

    /** The words beside a mention that wraps onto a second line are the text's own: a press on them doesn't open it. */
    @Test
    fun aWrappedMentionTakesNoPressOnTheWordsBesideIt() {
        val opened = mutableListOf<String>()
        val words = MentionSamples.text("@winnie.test you should take Wiggly Woods down", MentionSamples.winnie)
        show({ Box(Modifier.width(296.dp)) { LinkedText(words, { opened += it }) } }, UiPlatform.Android) {
            val linked = text("you should take")
            val layout = linked.layout()
            val place = words.text.indexOf("Wiggly Woods")
            assertEquals(1, layout.getLineForOffset(place + "Wiggly ".length) - layout.getLineForOffset(place), "the mention wraps")
            linked.performTouchInput { click(layout.getBoundingBox(words.text.indexOf("should") + 2).center) }
            assertEquals(emptyList(), opened)
            linked.performTouchInput { click(layout.getBoundingBox(place + 1).center) }
            assertEquals(1, opened.size)
        }
    }

    /**
     * Presses the description's first mention with [press], a real press on the link and not its semantics action, and counts the opens.
     */
    private fun opensOf(platform: UiPlatform, press: ComposeUiTest.(SemanticsNodeInteraction, Offset) -> Unit): Int {
        val state = ActivityDetailSamples.variants.getValue("mentions")
        var opened = 0
        val page = state.content.data!!.copy(eventSink = { opened++ })
        show({ ActivityDetailUi(state.copy(content = state.content.copy(data = page))) }, platform) {
            val description = text("dry all the way")
            val layout = description.layout()
            val mention = layout.layoutInput.text.getLinkAnnotations(0, layout.layoutInput.text.length).first()
            press(description, layout.getBoundingBox(mention.start + 1).center)
            waitForIdle()
        }
        return opened
    }

    @Test
    fun aMentionInSelectableTextStillOpens() {
        assertEquals(1, opensOf(UiPlatform.Android) { text, at -> text.performTouchInput { click(at) } })
        assertEquals(1, opensOf(UiPlatform.Web) { text, at -> text.performMouseInput { click(at) } })
    }

    /** A long press is how a finger starts a selection, so it opens nothing, and the tap after it still does. */
    @Test
    fun aLongPressOnAMentionDoesNotOpenIt() {
        assertEquals(0, opensOf(UiPlatform.Android) { text, at -> hold(text, at) })
        val thenATap =
            opensOf(UiPlatform.Android) { text, at ->
                hold(text, at)
                text.performTouchInput { click(at) }
            }
        assertEquals(1, thenATap)
    }

    /** On its own page a post's author and the post it quotes are still pressed to open. */
    @Test
    fun aPostOnItsPageStillOpensItsAuthorAndQuotedPost() {
        val events = mutableListOf<PostPageEvent>()
        val state = PostPageSamples.ownQuote
        val post = state.content.data!!.post
        show({ PostPageUi(state.copy(eventSink = { events += it })) }) {
            onAllNodes(clickSays("Open the quoted post")).onFirst().performClick()
            text(post.author.displayName!!, hasClickAction()).performClick()
        }
        val opened = events.filterIsInstance<PostPageEvent.Post>().map { it.event }
        assertIs<PostEvent.OpenQuoted>(opened.first())
        assertEquals<PostEvent>(PostEvent.OpenAuthor(post), opened.last())
    }

    private fun clickSays(label: String) =
        SemanticsMatcher("click labelled $label") { it.config.getOrNull(SemanticsActions.OnClick)?.label == label }

    private val opensPost = clickSays("Open the post")

    private companion object {
        const val LONG_PRESS_MILLIS = 1_000L
    }

    /** The toolbar over a selection, keeping what its Copy does. */
    private class LastToolbar : TextToolbar {
        var copy: (() -> Unit)? = null

        override val status = TextToolbarStatus.Hidden

        override fun showMenu(
            rect: Rect,
            onCopyRequested: (() -> Unit)?,
            onPasteRequested: (() -> Unit)?,
            onCutRequested: (() -> Unit)?,
            onSelectAllRequested: (() -> Unit)?,
        ) {
            copy = onCopyRequested
        }

        override fun showMenu(
            rect: Rect,
            onCopyRequested: (() -> Unit)?,
            onPasteRequested: (() -> Unit)?,
            onCutRequested: (() -> Unit)?,
            onSelectAllRequested: (() -> Unit)?,
            onAutofillRequested: (() -> Unit)?,
        ) = showMenu(rect, onCopyRequested, onPasteRequested, onCutRequested, onSelectAllRequested)

        override fun hide() = Unit
    }

    /** A clipboard that keeps the text last copied. */
    private class LastCopied : Clipboard {
        var text: String? = null

        override suspend fun getClipEntry(): ClipEntry? = null

        override suspend fun setClipEntry(clipEntry: ClipEntry?) {
            text = clipEntry?.asAwtTransferable?.getTransferData(DataFlavor.stringFlavor) as String?
        }
    }
}
