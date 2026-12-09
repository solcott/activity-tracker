package io.github.solcott.activitytracker.app.detail

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.fakeSharedActivity
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test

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
    }

    @Test
    fun anUnnamedAppIsAnotherAppWithNoLink() = runComposeUiTest {
        val page = ActivityDetailSamples.sharedPage.copy(activity = fakeSharedActivity(app = null))
        setContent { AppPreview { ActivityDetailUi(ActivityDetailState(ContentStates.loaded(page), eventSink = {})) } }
        onNodeWithText("From another app").assertExists()
        onNodeWithText("Open in", substring = true).assertDoesNotExist()
    }
}
