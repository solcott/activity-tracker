package io.github.solcott.activitytracker.app.detail

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Share on the activity page (ui/share-link, feed/bluesky-cross-post): a viewer's Share shares at once, and the owner's Public activity
 * opens a menu with the share row first, then Post to Bluesky or Posted to Bluesky.
 */
@OptIn(ExperimentalTestApi::class)
class BlueskyShareUiTest {
    private fun page(name: String) = ActivityDetailSamples.variants.getValue(name).content.data as ActivityDetailPage

    @Test
    fun aViewersShareIsOneButtonWithNoBlueskyRow() = runComposeUiTest {
        setContent {
            AppPreview(platform = UiPlatform.Android) {
                ActivityDetailUi(ActivityDetailState(ContentStates.loaded(ActivityDetailSamples.page), eventSink = {}))
            }
        }
        onNodeWithContentDescription("Copy link").assertIsDisplayed()
        onNodeWithContentDescription("Share options").assertDoesNotExist()
    }

    @Test
    fun theOwnersShareOpensAMenuWhosePostToBlueskyOpensTheComposer() = runComposeUiTest {
        val sent = mutableListOf<ActivityDetailEvent>()
        val owned = page("postToBluesky").copy(eventSink = { sent += it })
        setContent {
            AppPreview(platform = UiPlatform.Android) { ActivityDetailUi(ActivityDetailState(ContentStates.loaded(owned), eventSink = {})) }
        }
        onNodeWithContentDescription("Share options").performClick()
        onNodeWithText("Copy link").assertIsDisplayed()
        onNodeWithText("Post to Bluesky").performClick()
        assertEquals(listOf<ActivityDetailEvent>(ActivityDetailEvent.PostToBluesky), sent)
    }

    @Test
    fun aPostedActivitysRowOpensThePost() = runComposeUiTest {
        val opened = mutableListOf<String>()
        val handler =
            object : UriHandler {
                override fun openUri(uri: String) {
                    opened += uri
                }
            }
        setContent {
            AppPreview(platform = UiPlatform.Android) {
                CompositionLocalProvider(LocalUriHandler provides handler) {
                    ActivityDetailUi(ActivityDetailSamples.variants.getValue("postedToBluesky"))
                }
            }
        }
        onNodeWithContentDescription("Share options").performClick()
        onNodeWithText("Posted to Bluesky").performClick()
        assertEquals(listOf("https://bsky.app/profile/did:plc:alice/post/3kpost"), opened)
    }

    @Test
    fun anActivityNoLongerPublicSaysItsStillPostedAndDeletesThePost() = runComposeUiTest {
        val sent = mutableListOf<ActivityDetailEvent>()
        val narrowed = page("stillPosted").copy(eventSink = { sent += it })
        setContent {
            AppPreview(platform = UiPlatform.Android) {
                ActivityDetailUi(ActivityDetailState(ContentStates.loaded(narrowed), eventSink = {}))
            }
        }
        onNodeWithText("Still posted to Bluesky").performScrollTo().assertIsDisplayed()
        onNodeWithText("Delete post").performScrollTo().performClick()
        assertEquals(listOf<ActivityDetailEvent>(ActivityDetailEvent.DeleteBlueskyPost), sent)
    }

    @Test
    fun aSessionThatCantDeleteThePostIsOfferedToSignInAgain() = runComposeUiTest {
        val sent = mutableListOf<ActivityDetailEvent>()
        val narrowed = page("stillPostedSignIn").copy(eventSink = { sent += it })
        setContent {
            AppPreview(platform = UiPlatform.Android) {
                ActivityDetailUi(ActivityDetailState(ContentStates.loaded(narrowed), eventSink = {}))
            }
        }
        onNodeWithText("Delete post").assertDoesNotExist()
        onNodeWithText("Sign in again").performScrollTo().performClick()
        assertEquals(listOf<ActivityDetailEvent>(ActivityDetailEvent.SignInAgain), sent)
    }

    @Test
    fun aPostOnItsWayIsADisabledRow() = runComposeUiTest {
        val pending = page("postToBluesky").copy(blueskyPost = BlueskyPostRow.Pending)
        setContent {
            AppPreview(platform = UiPlatform.Android) {
                ActivityDetailUi(ActivityDetailState(ContentStates.loaded(pending), eventSink = {}))
            }
        }
        onNodeWithContentDescription("Share options").performClick()
        onNodeWithText("Posting to Bluesky…").assertIsNotEnabled()
    }
}
