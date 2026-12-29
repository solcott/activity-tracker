package io.github.solcott.activitytracker.app.gear

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.dataresult.DataError
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.LoadStatus
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf

/** Edit gear (gear-redesign): headed cards of strips, the save bar naming what changed, and Retire waiting while a change is unsaved. */
@OptIn(ExperimentalTestApi::class)
class EditGearUiTest {
    @Test
    fun theSaveBarNamesTheOneChange() = runComposeUiTest {
        setContent { AppPreview { EditGearUi(EditGearSamples.all.getValue("oneChange")) } }
        onNodeWithText("1 change").assertExists()
        onAllNodesWithText("Name and notes").assertCountEquals(2)
        onNode(hasText("Save") and hasClickAction()).assertIsEnabled()
    }

    @Test
    fun aSaveWaitingToUploadIsSaidAtTheTop() = runComposeUiTest {
        setContent { AppPreview { EditGearUi(EditGearSamples.variants.getValue("saveWaiting")) } }
        onNodeWithText("Your last save of this gear is waiting to upload. It's shown to others once it's sent.").assertExists()
    }

    @Test
    fun withNothingChangedSaveWaits() = runComposeUiTest {
        setContent { AppPreview { EditGearUi(EditGearSamples.all.getValue("loaded")) } }
        onNodeWithText("No changes").assertExists()
        onNode(hasText("Save") and hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun theTypeStripShowsTheTypesIcon() = runComposeUiTest {
        setContent { AppPreview { EditGearUi(EditGearSamples.all.getValue("loaded")) } }
        onNodeWithTag(EditGearTags.TYPE_ICON, useUnmergedTree = true).assertExists()
        onNodeWithText("Bike · Gravel").assertExists()
    }

    @Test
    fun retireWaitsWhileAChangeIsUnsaved() = runComposeUiTest {
        setContent { AppPreview { EditGearUi(EditGearSamples.variants.getValue("retireWaits")) } }
        onNodeWithText("Save your changes first").performScrollTo().assertExists()
        onNode(hasText("Retire") and hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun aNewItemOpensNameAndAsksForOne() = runComposeUiTest {
        setContent { AppPreview { EditGearUi(EditGearSamples.all.getValue("new")) } }
        onNodeWithText("New item").assertExists()
        onNodeWithText("Name it to save").assertExists()
        onNodeWithText("Notes").assertExists()
    }

    @Test
    fun unreadDefaultsSayWhyAndNotThatThereAreNone() = runComposeUiTest {
        val state =
            EditGearSamples.all
                .getValue("loaded")
                .copy(defaultFor = persistentListOf(), defaultsContent = ContentState(Unit, null, LoadStatus.Failed(DataError.Network)))
        setContent { AppPreview { EditGearUi(state) } }
        onNodeWithTag(TestTags.LOAD_ERROR, useUnmergedTree = true).assertExists()
        onNodeWithText("No activity types").assertDoesNotExist()
    }
}
