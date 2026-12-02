package io.github.solcott.activitytracker.app.profile

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.People
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.people.RowFollowEvent
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** Followers, Following and the block lists as person rows (graph/people-lists). */
@OptIn(ExperimentalTestApi::class)
class FollowListUiTest {
    @Test
    fun ownFollowersAreMutualThenFollowsYouWithAFollowAction() = runComposeUiTest {
        val follows = mutableListOf<RowFollowEvent>()
        val loaded = FollowListSamples.all.getValue(SampleKind.END)
        setContent { AppPreview { FollowListUi(loaded.copy(follows = loaded.follows.copy(eventSink = { follows += it }))) } }
        onNodeWithText("Mutual (1)").assertExists()
        onNodeWithText("Follows you (1)").assertExists()
        onNodeWithText("Following").assertExists()
        onNodeWithText("Follow").performClick()
        assertEquals(RowFollowEvent.Toggle(People.follower), follows.single())
    }

    @Test
    fun someoneElsesFollowingPutsTheUnrelatedUnderOthers() = runComposeUiTest {
        setContent { AppPreview { FollowListUi(FollowListSamples.variants.getValue("following")) } }
        onNodeWithText("You follow (1)").assertExists()
        onNodeWithText("Others (2)").assertExists()
        onNodeWithText("Follows you (1)").assertExists()
    }

    @Test
    fun aRemovableFollowerHasRemoveBesideFollow() = runComposeUiTest {
        val events = mutableListOf<FollowListEvent>()
        setContent { AppPreview { FollowListUi(FollowListSamples.variants.getValue("removable").copy(eventSink = { events += it })) } }
        onNodeWithContentDescription("Remove Carol from your followers").performClick()
        assertEquals(FollowListEvent.Remove(People.follower.did), events.single())
    }

    @Test
    fun theEmptyListSaysSo() = runComposeUiTest {
        setContent { AppPreview { FollowListUi(FollowListSamples.variants.getValue("followingEmpty")) } }
        onNodeWithText("Not following anyone yet.").assertExists()
    }

    @Test
    fun aBlockedAccountHasUnblockAndNoActivity() = runComposeUiTest {
        val events = mutableListOf<BlockListEvent>()
        setContent { AppPreview { BlockListUi(BlockListSamples.all.getValue(SampleKind.END).copy(eventSink = { events += it })) } }
        onNodeWithText("Bob").assertExists()
        onNodeWithText("Ride", substring = true).assertDoesNotExist()
        onNodeWithText("Mutual").assertDoesNotExist()
        assertEquals(2, onAllNodesWithText("Unblock").fetchSemanticsNodes().size)
    }
}
