package io.github.solcott.activitytracker.app.detail

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Bluesky composer's sheet (feed/bluesky-cross-post): its count, the card, the replies note, and Post held back when it can't post. */
@OptIn(ExperimentalTestApi::class)
class BlueskyComposeUiTest {
    @Test
    fun theLoadedSheetCountsTheTextAndShowsTheCard() = runComposeUiTest {
        val events = mutableListOf<BlueskyComposeEvent>()
        val state = BlueskyComposeSamples.loaded.copy(eventSink = { events += it })
        setContent { AppPreview { BlueskyComposeUi(state) } }
        onNodeWithText("${state.graphemes} / 300").assertExists()
        onNodeWithText("Morning ride · 42.0 km · 1 h 38 min").assertExists()
        onNodeWithText("activitytracker.app").assertExists()
        onNodeWithText("Replies and likes stay on Bluesky.").assertExists()
        onNodeWithText("Post").assertIsEnabled().performClick()
        assertEquals(listOf<BlueskyComposeEvent>(BlueskyComposeEvent.Post), events)
    }

    @Test
    fun overTheLimitPostIsHeldBack() = runComposeUiTest {
        setContent { AppPreview { BlueskyComposeUi(BlueskyComposeSamples.all.getValue("overLimit")) } }
        onNodeWithText("Post").assertIsNotEnabled()
    }

    @Test
    fun aSessionThatCantPostOffersSigningInAgain() = runComposeUiTest {
        val events = mutableListOf<BlueskyComposeEvent>()
        val state = BlueskyComposeSamples.all.getValue("signInAgain").copy(eventSink = { events += it })
        setContent { AppPreview { BlueskyComposeUi(state) } }
        // The shared notice: why in its line, the Bluesky reason behind More.
        onNodeWithText("Sign in again to give Activity Tracker the permissions it now needs.").assertExists()
        onNodeWithText("Post").assertIsNotEnabled()
        onNodeWithText("Sign in again").performClick()
        assertEquals(listOf<BlueskyComposeEvent>(BlueskyComposeEvent.SignInAgain), events)
    }
}
