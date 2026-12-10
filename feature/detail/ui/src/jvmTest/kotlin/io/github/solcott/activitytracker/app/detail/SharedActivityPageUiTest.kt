package io.github.solcott.activitytracker.app.detail

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.fakeSharedActivity
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** Another app's shared activity on the activity page (feed/formy-activities): the app it came from, in place of likes and comments. */
@OptIn(ExperimentalTestApi::class)
class SharedActivityPageUiTest {
    @Test
    fun theAppItCameFromShowsInPlaceOfLikesAndComments() = runComposeUiTest {
        val page = ActivityDetailSamples.sharedPage
        setContent { AppPreview { ActivityDetailUi(ActivityDetailState(ContentStates.loaded(page), eventSink = {})) } }
        onNodeWithText("From Treeline").assertExists()
        onNodeWithText("Open in Treeline").assertExists()
        onNodeWithText("Add a comment").assertDoesNotExist()
        onNodeWithContentDescription("0 comments").assertDoesNotExist()
        onNodeWithText("Bring into the app").assertDoesNotExist()
    }

    @Test
    fun theOwnerCanBringTheirSharedWorkoutIntoTheApp() = runComposeUiTest {
        val events = mutableListOf<ActivityDetailEvent>()
        val page = ActivityDetailSamples.ownSharedPage.copy(eventSink = { events += it })
        setContent { AppPreview { ActivityDetailUi(ActivityDetailState(ContentStates.loaded(page), eventSink = {})) } }
        onNodeWithText("From Treeline").assertExists()
        onNodeWithText("read-only here", substring = true).assertExists()
        onNodeWithText("Open in Treeline").assertExists()
        onNodeWithText("Bring into the app").performClick()
        assertEquals(listOf<ActivityDetailEvent>(ActivityDetailEvent.BringIn), events)
    }

    @Test
    fun anUnnamedAppIsAnotherAppWithNoLink() = runComposeUiTest {
        val page = ActivityDetailSamples.sharedPage.copy(activity = fakeSharedActivity(app = null))
        setContent { AppPreview { ActivityDetailUi(ActivityDetailState(ContentStates.loaded(page), eventSink = {})) } }
        onNodeWithText("From another app").assertExists()
        onNodeWithText("Open in", substring = true).assertDoesNotExist()
    }
}
