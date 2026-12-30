package io.github.solcott.activitytracker.app.detail

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.data.activity.ExportFormat
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf

/** The owner's export sheet (feed/activity-export). */
@OptIn(ExperimentalTestApi::class)
class ExportSheetUiTest {
    @Test
    fun aTypedDivesNoteFollowsTheFormatPicked() = runComposeUiTest {
        val export = ActivityExportState(persistentListOf(ExportFormat.FIT, ExportFormat.UDDF), summaryOnly = true)
        setContent { AppPreview { ExportSheet(export, eventSink = {}, onDismiss = {}) } }
        onNodeWithText("FIT also has no place for the dive site", substring = true).assertIsDisplayed()
        onNodeWithText("UDDF").performClick()
        onNodeWithText("It also leaves out bottom time", substring = true).assertIsDisplayed()
    }
}
