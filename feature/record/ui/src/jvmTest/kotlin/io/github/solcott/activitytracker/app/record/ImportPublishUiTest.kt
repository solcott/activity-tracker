package io.github.solcott.activitytracker.app.record

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBarTags
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertIs

/** One file's import saves from the shared publish bar (adopt-save-bar), saying what it saves or why it waits. */
@OptIn(ExperimentalTestApi::class)
class ImportPublishUiTest {
    @Test
    fun aReadFileSavesFromTheBar() = runComposeUiTest {
        var sent: ImportActivityEvent? = null
        val state = ImportActivitySamples.all.getValue("preview").copy(eventSink = { sent = it })
        setContent { AppPreview { ImportActivityUi(state) } }
        onNodeWithText("Saves to your log").assertExists()
        onNodeWithTag(AppSaveBarTags.SAVE).assertIsEnabled().performClick()
        assertIs<ImportActivityEvent.Save>(sent)
    }

    @Test
    fun aRecordingTooFarFromItsActivitySaysWhy() = runComposeUiTest {
        setContent { AppPreview { ImportActivityUi(ImportActivitySamples.variants.getValue("tooFar")) } }
        onNodeWithText("Adds to the activity").assertExists()
        onNodeWithText("Starts too far from that activity to add").assertExists()
        onNodeWithTag(AppSaveBarTags.SAVE).assertIsNotEnabled()
    }

    @Test
    fun wideTheBarLeadsTheSidePane() = runComposeUiTest {
        setContent { AppPreview(width = WindowWidth.Expanded) { ImportActivityUi(ImportActivitySamples.all.getValue("preview")) } }
        onNodeWithTag(AppSaveBarTags.BAR).assertExists()
        onNodeWithText("Saves to your log").assertExists()
    }
}
