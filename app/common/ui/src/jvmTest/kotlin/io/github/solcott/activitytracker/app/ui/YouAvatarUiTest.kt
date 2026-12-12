package io.github.solcott.activitytracker.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test

/** You in the shell's navigation (ui/app-shell): the athlete's photo once it loads, or the person icon. */
@OptIn(ExperimentalTestApi::class)
class YouAvatarUiTest {
    @Test
    fun withNoPhotoYouIsThePersonIcon() = runComposeUiTest {
        setContent { AppPreview { YouAvatar(url = null, selected = true, ring = Color.White) } }
        onNodeWithTag(YOU_ICON_TAG, useUnmergedTree = true).assertExists()
        onNodeWithTag(YOU_PHOTO_TAG, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun onceThePhotoLoadsYouIsThePhoto() = runComposeUiTest {
        // The preview's image handler answers at once with its placeholder, as a loaded photo.
        setContent { AppPreview { YouAvatar(url = "https://pds.test/avatar.jpg", selected = false, ring = Color.White) } }
        waitUntil { onAllNodesWithTag(YOU_ICON_TAG, useUnmergedTree = true).fetchSemanticsNodes().isEmpty() }
        onNodeWithTag(YOU_PHOTO_TAG, useUnmergedTree = true).assertExists()
    }
}
