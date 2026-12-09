package io.github.solcott.activitytracker.app.profile

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** Edit profile: the note while the last save is waiting to upload (profile/private-details), and the save bar (adopt-save-bar). */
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

    @Test
    fun theSaveBarNamesTheChangesAndSaves() = runComposeUiTest {
        val events = mutableListOf<EditProfileEvent>()
        setContent { AppPreview { EditProfileUi(EditProfileSamples.all.getValue("loaded").copy(eventSink = { events += it })) } }
        onNodeWithText("2 changes").assertExists()
        onNodeWithText("Bio, Sports").assertExists()
        onNode(hasText("Save") and hasClickAction()).assertIsEnabled().performClick()
        assertEquals(listOf<EditProfileEvent>(EditProfileEvent.Save), events)
    }

    @Test
    fun manyChangesNameThreeThenHowManyMore() = runComposeUiTest {
        setContent { AppPreview { EditProfileUi(EditProfileSamples.variants.getValue("manyChanges")) } }
        onNodeWithText("5 changes").assertExists()
        onNodeWithText("Photo, Display name, Bio and 2 more").assertExists()
    }

    @Test
    fun withNothingChangedSaveWaits() = runComposeUiTest {
        setContent { AppPreview { EditProfileUi(EditProfileSamples.variants.getValue("unchanged")) } }
        onNodeWithText("No changes").assertExists()
        onNode(hasText("Save") and hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun backWithChangesAsksFirst() = runComposeUiTest {
        val events = mutableListOf<EditProfileEvent>()
        setContent {
            AppPreview { EditProfileUi(EditProfileSamples.variants.getValue("confirmDiscard").copy(eventSink = { events += it })) }
        }
        onNodeWithText("Discard your changes?").assertExists()
        onNode(hasText("Discard") and hasClickAction()).performClick()
        assertEquals(listOf<EditProfileEvent>(EditProfileEvent.Discard), events)
    }
}
