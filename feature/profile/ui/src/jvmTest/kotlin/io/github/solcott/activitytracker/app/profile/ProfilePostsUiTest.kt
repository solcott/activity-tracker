package io.github.solcott.activitytracker.app.profile

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** The profile's Posts list (feed/posts). */
@OptIn(ExperimentalTestApi::class)
class ProfilePostsUiTest {
    @Test
    fun choosingPostsAsksForThem() = runComposeUiTest {
        val events = mutableListOf<ProfileEvent>()
        setContent { AppPreview { ProfileUi(ProfileSamples.loaded.copy(eventSink = { events += it })) } }
        onNodeWithText("Posts").performClick()
        assertEquals(ProfileEvent.SelectTab(ProfileTab.Posts), events.last())
    }

    @Test
    fun postsListTheAthletesSharedProposals() = runComposeUiTest {
        setContent { AppPreview { ProfileUi(ProfileSamples.posts) } }
        // The header comes first, so the list scrolls to each post.
        val list = onAllNodes(hasScrollAction()).onFirst()
        list.performScrollToNode(hasText("Proposes “Wiggly Woods”"))
        onNodeWithText("Proposes “Wiggly Woods”").assertExists()
        list.performScrollToNode(hasText("Proposes “Rooty Run”"))
        onNodeWithText("Proposes “Rooty Run”").assertExists()
    }

    @Test
    fun noPostsSaysSo() = runComposeUiTest {
        setContent { AppPreview { ProfileUi(ProfileSamples.noPosts) } }
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("No posts yet"))
        onNodeWithText("No posts yet").assertExists()
    }
}
