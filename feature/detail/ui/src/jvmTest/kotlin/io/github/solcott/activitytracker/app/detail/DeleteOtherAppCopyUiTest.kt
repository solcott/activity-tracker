package io.github.solcott.activitytracker.app.detail

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test

/** Deleting an activity another app also keeps a copy of (feed/formy-mirror): the confirmation says that copy goes too, naming the app. */
@OptIn(ExperimentalTestApi::class)
class DeleteOtherAppCopyUiTest {
    private fun own(manage: ActivityManage) =
        ActivityDetailState(
            ContentStates.loaded(
                ActivityDetailSamples.page.copy(
                    viewerDid = Fixed.ALICE,
                    isOwn = true,
                    ownGroup = OwnGroupState(left = false),
                    manage = manage,
                ),
            ),
            eventSink = {},
        )

    private val manage = ActivityManage(otherRecordings = 0, canUngroup = false, canCombine = false, busy = false, error = null)

    @Test
    fun theConfirmationNamesTheOtherAppWhoseCopyGoesToo() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(own(manage.copy(otherAppCopy = true, otherApp = "treeline.world"))) } }
        onNodeWithContentDescription("More").performClick()
        onNodeWithText("Delete").performClick()
        onNodeWithText("The copy treeline.world keeps in your account will be deleted too.", substring = true).assertExists()
    }

    @Test
    fun withNoOtherAppsCopyTheConfirmationSaysNothingOfOne() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(own(manage)) } }
        onNodeWithContentDescription("More").performClick()
        onNodeWithText("Delete").performClick()
        onNodeWithText("Its likes and comments go with it.", substring = true).assertExists()
        onNodeWithText("will be deleted too", substring = true).assertDoesNotExist()
    }
}
