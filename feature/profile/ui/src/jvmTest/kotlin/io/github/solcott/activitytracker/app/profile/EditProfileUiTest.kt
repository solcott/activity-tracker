package io.github.solcott.activitytracker.app.profile

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test

/** Edit profile's note while the last save is waiting to upload (profile/private-details). */
@OptIn(ExperimentalTestApi::class)
class EditProfileUiTest {
    private val note = "Your last profile save is waiting to upload. Others see it once it's sent."

    @Test
    fun aSaveWaitingToUploadSaysSoAtTheTop() = runComposeUiTest {
        setContent { AppPreview { EditProfileUi(EditProfileSamples.variants.getValue("saveWaiting")) } }
        onNodeWithText(note).assertExists()
    }

    @Test
    fun nothingWaitingShowsNoNote() = runComposeUiTest {
        setContent { AppPreview { EditProfileUi(EditProfileSamples.all.getValue("loaded")) } }
        onNodeWithText(note).assertDoesNotExist()
    }
}
