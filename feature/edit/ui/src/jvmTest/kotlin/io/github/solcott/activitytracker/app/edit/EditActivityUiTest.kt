package io.github.solcott.activitytracker.app.edit

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.record.CragEvent
import io.github.solcott.activitytracker.app.ui.ActivityFormTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBarTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Edit activity (feed/activity-visibility, ui/card-pages) from its samples: the cards, the save bar and the recording's rows. */
@OptIn(ExperimentalTestApi::class)
class EditActivityUiTest {
    @Test
    fun theSportStripOpensThePicker() = runComposeUiTest {
        setContent { AppPreview { EditActivityUi(EditActivitySamples.variants.getValue("full")) } }
        val before = onAllNodesWithText("Sport").fetchSemanticsNodes().size
        onNodeWithTag(ActivityFormTags.SPORT).performClick()
        waitForIdle()
        assertTrue(onAllNodesWithText("Sport").fetchSemanticsNodes().size > before, "the picker's field shows under the strip")
    }

    @Test
    fun theSaveBarNamesTwoChangesAndSaves() = runComposeUiTest {
        val events = mutableListOf<EditActivityEvent>()
        val state = EditActivitySamples.variants.getValue("twoChanges")
        setContent { AppPreview { EditActivityUi(state.copy(eventSink = { events += it })) } }
        onNodeWithText("2 changes").assertExists()
        onNodeWithText("Title, Who sees it").assertExists()
        onNodeWithTag(AppSaveBarTags.SAVE).assertIsEnabled().performClick()
        assertEquals(listOf<EditActivityEvent>(EditActivityEvent.Save), events)
    }

    /** sites/crags: a climb's Crag strip reads its pick, and opened lists the track's crags, then None, then the search. */
    @Test
    fun aClimbsCragStripListsItsCragsAndPicks() = runComposeUiTest {
        val picks = mutableListOf<CragEvent>()
        val state = EditActivitySamples.variants.getValue("cragPicker")
        setContent { AppPreview { EditActivityUi(state.copy(crag = state.crag?.copy(eventSink = { picks += it }))) } }
        onNodeWithText("Drive-By Crag · chosen").assertExists()
        onNodeWithTag(ActivityFormTags.CRAG).performClick()
        waitForIdle()
        onNodeWithText("Left Flank").assertExists()
        onNodeWithText("None").performClick()
        onNodeWithText("Search crags").assertExists()
        assertEquals(listOf<CragEvent>(CragEvent.Pick(null)), picks)
    }

    /** A run visits no crag: no strip. */
    @Test
    fun aRunHasNoCragStrip() = runComposeUiTest {
        setContent { AppPreview { EditActivityUi(EditActivitySamples.variants.getValue("full")) } }
        onNodeWithTag(ActivityFormTags.CRAG).assertDoesNotExist()
    }

    @Test
    fun nothingChangedLeavesSaveUnavailable() = runComposeUiTest {
        setContent { AppPreview { EditActivityUi(EditActivitySamples.variants.getValue("full")) } }
        onNodeWithText("No changes").assertExists()
        onNodeWithText("Nothing to save yet").assertExists()
        onNodeWithTag(AppSaveBarTags.SAVE).assertIsNotEnabled()
    }

    @Test
    fun aChangeLocksTheRecordingsRows() = runComposeUiTest {
        val events = mutableListOf<EditActivityEvent>()
        val state = EditActivitySamples.variants.getValue("twoChanges")
        setContent { AppPreview { EditActivityUi(state.copy(eventSink = { events += it })) } }
        onNodeWithTag(EditActivityTags.SAVE_FIRST).performScrollTo().assertExists()
        onNodeWithText("Save your changes first").assertExists()
        onNodeWithTag(EditActivityTags.TRIM).assertIsNotEnabled()
        onNodeWithTag(EditActivityTags.COMBINE).assertIsNotEnabled()
        assertTrue(events.isEmpty())
    }

    @Test
    fun aVisibilityChangeWaitingToUploadSaysSoUnderWhoSeesIt() = runComposeUiTest {
        setContent { AppPreview { EditActivityUi(EditActivitySamples.variants.getValue("visibilityWaiting")) } }
        onNodeWithTag(EditActivityTags.VISIBILITY_WAITING).performScrollTo().assertExists()
    }

    @Test
    fun noVisibilityChangeWaitingShowsNoNote() = runComposeUiTest {
        setContent { AppPreview { EditActivityUi(EditActivitySamples.variants.getValue("full")) } }
        onNodeWithTag(EditActivityTags.VISIBILITY_WAITING).assertDoesNotExist()
    }

    @Test
    fun anUnlockedRowOpensItsScreen() = runComposeUiTest {
        val events = mutableListOf<EditActivityEvent>()
        val state = EditActivitySamples.variants.getValue("full")
        setContent { AppPreview { EditActivityUi(state.copy(eventSink = { events += it })) } }
        onNodeWithTag(EditActivityTags.COMBINE).performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf<EditActivityEvent>(EditActivityEvent.OpenCombine), events)
    }

    @Test
    fun aDescriptionPastItsLimitKeepsItsStripOpenAndHoldsSaveBack() = runComposeUiTest {
        setContent { AppPreview { EditActivityUi(EditActivitySamples.variants.getValue("pastLimit")) } }
        onNodeWithTag(AppSaveBarTags.SAVE).assertIsNotEnabled()
        onNodeWithText("Description").assertExists()
        onNodeWithTag(ActivityFormTags.TITLE).performClick()
        waitForIdle()
        onNodeWithText("Description").assertExists()
    }

    /** feed/formy-adoption: a workout brought in from another app says under Who sees it that the app keeps its copy public. */
    @Test
    fun whoSeesItNamesTheAppThatKeepsItPublic() = runComposeUiTest {
        setContent { AppPreview { EditActivityUi(EditActivitySamples.variants.getValue("keptPublic")) } }
        onNodeWithText("Kimbia keeps this workout public, whatever you choose here.").performScrollTo().assertExists()
    }
}
