package io.github.solcott.activitytracker.app.moderation

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test

/** moderation/private-subjects: the subject card's badge and the notice under it. */
@OptIn(ExperimentalTestApi::class)
class ModerationUiTest {
    private val samples = ModerationSamples.all + ModerationSamples.variants

    @Test
    fun aFollowersCommentSaysTheLookWasRecorded() = runComposeUiTest {
        setContent { AppPreview { ModerationUi(samples.getValue("comment")) } }
        onNodeWithText("Followers").assertExists()
        onNodeWithText("this look was recorded", substring = true).assertExists()
    }

    @Test
    fun aPublicActivitySaysNothingAboutRecording() = runComposeUiTest {
        setContent { AppPreview { ModerationUi(samples.getValue("activity")) } }
        onNodeWithText("Public").assertExists()
        onNodeWithText("Anyone can see it.").assertExists()
        onNodeWithText("this look was recorded", substring = true).assertDoesNotExist()
    }

    @Test
    fun notUnderReviewIsANotice() = runComposeUiTest {
        setContent { AppPreview { ModerationUi(samples.getValue("notUnderReview")) } }
        onNodeWithText("Not under review").assertExists()
    }
}
