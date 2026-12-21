package io.github.solcott.activitytracker.app.post

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** ui/share-link: a post's top bar offers Copy link on desktop and web, which puts its link on the clipboard and says so. */
@OptIn(ExperimentalTestApi::class)
@Suppress("DEPRECATION") // The sharer writes through LocalClipboardManager, which these tests stand in for.
class PostShareUiTest {
    private class FakeClipboard : ClipboardManager {
        var copied: AnnotatedString? = null

        override fun getText(): AnnotatedString? = copied

        override fun setText(annotatedString: AnnotatedString) {
            copied = annotatedString
        }
    }

    @Test
    fun copyLinkPutsThePostsLinkOnTheClipboard() = runComposeUiTest {
        val clipboard = FakeClipboard()
        val page = PostPageSamples.page
        setContent {
            CompositionLocalProvider(LocalClipboardManager provides clipboard) {
                AppPreview { PostPageUi(PostPageState(ContentStates.loaded(page), eventSink = {})) }
            }
        }
        onNodeWithText("Link copied").assertDoesNotExist()
        onNodeWithContentDescription("Copy link").performClick()
        assertEquals(page.shareLink, clipboard.copied?.text)
        onNodeWithText("Link copied").assertExists()
    }

    @Test
    fun noLinkNoShare() = runComposeUiTest {
        setContent {
            AppPreview { PostPageUi(PostPageState(ContentStates.loaded(PostPageSamples.page.copy(shareLink = null)), eventSink = {})) }
        }
        onNodeWithContentDescription("Copy link").assertDoesNotExist()
    }
}
