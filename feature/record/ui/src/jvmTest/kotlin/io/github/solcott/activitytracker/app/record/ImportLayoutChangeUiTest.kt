package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.ActivityFormTags
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test

/** The import form keeps its open strip when the window crosses 840dp, either way. */
@OptIn(ExperimentalTestApi::class)
class ImportLayoutChangeUiTest {
    @Test
    fun anOpenStripStaysOpenAcrossTheBreakpoint() = runComposeUiTest {
        var width by mutableStateOf(WindowWidth.Compact)
        val state = ImportActivitySamples.all.getValue("previewForm")
        setContent { AppPreview(width = width) { ImportActivityUi(state) } }
        // By its action: on a short test window the strip sits under the pinned Save bar.
        onNodeWithTag(ActivityFormTags.TITLE).performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithText("Description").assertExists()
        width = WindowWidth.Expanded
        waitForIdle()
        onNodeWithText("Description").assertExists()
        width = WindowWidth.Compact
        waitForIdle()
        onNodeWithText("Description").assertExists()
    }
}
