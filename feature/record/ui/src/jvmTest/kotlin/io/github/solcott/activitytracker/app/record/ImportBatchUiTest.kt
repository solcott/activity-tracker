package io.github.solcott.activitytracker.app.record

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.activityfile.ExportKind
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBarTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** Several activities to import at once (feed/batch-import). */
@OptIn(ExperimentalTestApi::class)
class ImportBatchUiTest {
    @Test
    fun aBatchListsItsRowsAndSendsToggleFilterAndOpen() = runComposeUiTest {
        val events = mutableListOf<ImportActivityEvent>()
        val state = ImportActivitySamples.all.getValue("batch").copy(eventSink = { events += it })
        setContent { AppPreview { ImportActivityUi(state) } }
        onNodeWithText("5 activities to import").assertExists()
        // A zone-less file's notice, in Before you save, says which file it's about.
        onNodeWithTag(ImportBatchTags.BEFORE_SAVE).performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithText("dives.uddf logs local time", substring = true).assertExists()
        onNodeWithTag(ImportBatchTags.BEFORE_SAVE).performSemanticsAction(SemanticsActions.OnClick)
        scrollTo("Easy run")
        scrollTo("Duplicates")
        onNodeWithText("Duplicates").performSemanticsAction(SemanticsActions.OnClick)
        scrollTo("Easy run")
        onNodeWithText("Easy run").performSemanticsAction(SemanticsActions.OnClick)
        scrollTo("Deselect all")
        assertEquals(
            listOf(ImportActivityEvent.FilterChanged(BatchFilter.Duplicates), ImportActivityEvent.ItemOpened(0)),
            events.filter { it is ImportActivityEvent.FilterChanged || it is ImportActivityEvent.ItemOpened },
        )
    }

    @Test
    fun anExportSaysWhereItsTitlesComeFromAndWhatWasntRead() = runComposeUiTest {
        setContent { AppPreview { ImportActivityUi(ImportActivitySamples.all.getValue("batchExport")) } }
        onNodeWithText("From a Strava export", substring = true).assertExists()
        onNodeWithText("4410.tcx.gz (damaged)", substring = true).assertExists()
        scrollTo("Private in the export, so saved as Only me")
    }

    @Test
    fun anExportWithoutPrivacySaysEveryActivityTakesTheChosenVisibility() = runComposeUiTest {
        val state = ImportActivitySamples.all.getValue("batchExport")
        setContent {
            AppPreview {
                ImportActivityUi(
                    state.copy(batch = state.batch?.copy(exports = persistentListOf(BatchExport(ExportKind.Strava, privacy = false)))),
                )
            }
        }
        onNodeWithText("doesn't say who could see each activity", substring = true).assertExists()
    }

    @Test
    fun twoExportsPickedTogetherEachGetANote() = runComposeUiTest {
        val state = ImportActivitySamples.all.getValue("batchExport")
        val exports = persistentListOf(BatchExport(ExportKind.Strava, privacy = true), BatchExport(ExportKind.Garmin, privacy = true))
        setContent { AppPreview { ImportActivityUi(state.copy(batch = state.batch?.copy(exports = exports))) } }
        onNodeWithText("From a Strava export", substring = true).assertExists()
        onNodeWithText("From a Garmin Connect export", substring = true).assertExists()
    }

    @Test
    fun exactCopiesAreLabelledAndCounted() = runComposeUiTest {
        // Filtered to duplicates, so the copy's row is near the top of the lazy list.
        setContent { AppPreview { ImportActivityUi(ImportActivitySamples.all.getValue("batchDuplicates")) } }
        scrollTo("Exact copy of #2 in this import")
        onNodeWithTag(ImportBatchTags.decision(2)).assertExists()
        onNodeWithText("An exact copy").assertExists()
    }

    @Test
    fun theDuplicatesFilterSetsEveryShownDuplicateAtOnce() = runComposeUiTest {
        val events = mutableListOf<ImportActivityEvent>()
        val state = ImportActivitySamples.all.getValue("batchDuplicates").copy(eventSink = { events += it })
        setContent { AppPreview { ImportActivityUi(state) } }
        scrollTo("Set every duplicate shown to:")
        // The bulk buttons come before the rows' own choices.
        onAllNodesWithText("Ignore").onFirst().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(
            listOf(ImportActivityEvent.ShownDuplicatesAction(DuplicateAction.Ignore)),
            events.filterIsInstance<ImportActivityEvent.ShownDuplicatesAction>(),
        )
    }

    @Test
    fun anOpenedDuplicateOpensCompare() = runComposeUiTest {
        val events = mutableListOf<ImportActivityEvent>()
        setContent { AppPreview { ImportActivityUi(ImportActivitySamples.batchPreview.copy(eventSink = { events += it })) } }
        onNodeWithText("Compare with Untitled activity", substring = true).performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(ImportActivityEvent.OpenCompare(2) in events)
    }

    @Test
    fun anOpenedActivityOffersOnlyItsTitleAndType() = runComposeUiTest {
        val events = mutableListOf<ImportActivityEvent>()
        val state = ImportActivitySamples.batchPreview.copy(eventSink = { events += it })
        setContent { AppPreview { ImportActivityUi(state) } }
        onNodeWithText("Title").assertExists()
        onNodeWithText("Description").assertDoesNotExist()
        onNodeWithText("Done").performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(ImportActivityEvent.ItemClosed in events)
    }

    @Test
    fun aSavedBatchSaysHowManyWereSavedAndSkipped() = runComposeUiTest {
        setContent { AppPreview { ImportActivityUi(ImportActivitySamples.all.getValue("batchSaved")) } }
        onNodeWithText("1,986 activities saved.", substring = true).assertExists()
        onNodeWithText("3 couldn't be read again", substring = true).assertExists()
    }

    @Test
    fun aSaveThatStoppedShortSaysWhatWasSavedBySave() = runComposeUiTest {
        setContent { AppPreview { ImportActivityUi(ImportActivitySamples.all.getValue("batchSaveFailed")) } }
        // Said in the save bar, by Save.
        onNodeWithTag(ImportBatchTags.SAVE_BAR).assertExists()
        onNodeWithText("Saved 3 of 5. Save again to save the rest. Couldn't save activity").assertExists()
    }

    @Test
    fun importOpenedDuringASaveShowsItAndOpensTheQueue() = runComposeUiTest {
        val events = mutableListOf<ImportActivityEvent>()
        val state = ImportActivitySamples.all.getValue("savingImport").copy(eventSink = { events += it })
        setContent { AppPreview { ImportActivityUi(state) } }
        onNodeWithText("412 of 1,362 saved", substring = true).assertExists()
        onNodeWithText("View uploads").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf<ImportActivityEvent>(ImportActivityEvent.Saved.ViewUploads), events)
    }

    @Test
    fun aStoppedImportSaysToPickTheFilesAgainAndCanBeDismissed() = runComposeUiTest {
        val events = mutableListOf<ImportActivityEvent>()
        val state = ImportActivitySamples.all.getValue("stoppedImport").copy(eventSink = { events += it })
        setContent { AppPreview { ImportActivityUi(state) } }
        onNodeWithText("stopped after saving 120 of 400", substring = true).assertExists()
        onNodeWithText("Dismiss").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf<ImportActivityEvent>(ImportActivityEvent.StoppedImportDismissed("3kbatch")), events)
    }

    @Test
    fun aSingleFileSaysOnlyThisDevicesActivitiesWereCheckedAndRetries() = runComposeUiTest {
        val events = mutableListOf<ImportActivityEvent>()
        val state = ImportActivitySamples.all.getValue("duplicateCheckFailed").copy(eventSink = { events += it })
        setContent { AppPreview { ImportActivityUi(state) } }
        onNodeWithText("only activities on this device were checked", substring = true).performScrollTo().assertExists()
        onNodeWithText("Retry").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf<ImportActivityEvent>(ImportActivityEvent.RetryDuplicateCheck), events)
    }

    /** feed/batch-import, Three duplicates and Changing one choice: the banner's Review, and the bar saying what saving does. */
    @Test
    fun duplicatesLeadAndTheBarSaysWhatSavingDoes() = runComposeUiTest {
        val events = mutableListOf<ImportActivityEvent>()
        val state = ImportActivitySamples.all.getValue("batch").copy(eventSink = { events += it })
        setContent { AppPreview { ImportActivityUi(state) } }
        onNodeWithText("2 duplicates need a look").assertExists()
        onNodeWithText("Review").performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(ImportActivityEvent.ReviewDuplicates in events)
        onNodeWithText("3 to save").assertExists()
        onNodeWithText("3 new · 2 ignored").assertExists()
        onNodeWithTag(AppSaveBarTags.SAVE).assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(events.any { it is ImportActivityEvent.SaveBatch })
    }

    /** feed/batch-import, One week: two taps on the grid, then the chip's clear. */
    @Test
    fun theGridTapsARangeAndTheChipClearsIt() = runComposeUiTest {
        val events = mutableListOf<ImportActivityEvent>()
        val state = ImportActivitySamples.all.getValue("batchRange").copy(eventSink = { events += it })
        setContent { AppPreview { ImportActivityUi(state) } }
        onNodeWithTag(io.github.solcott.activitytracker.app.ui.MonthGridTags.GRID).assertExists()
        scrollTo("2 of 5 shown")
        onNodeWithText("Show all").performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(ImportActivityEvent.RangeCleared in events)
    }

    private fun androidx.compose.ui.test.ComposeUiTest.scrollTo(text: String) {
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText(text, substring = true))
        onNodeWithText(text, substring = true).assertExists()
    }
}
