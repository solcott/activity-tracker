package io.github.solcott.activitytracker.app.uploads

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.Nsid
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.TimeZone

/** The upload queue (data/upload-queue), rendered from its samples. */
@OptIn(ExperimentalTestApi::class)
class UploadsUiTest {
    @Test
    fun theItemUploadingNowShowsItsProgress() = runComposeUiTest {
        setContent { AppPreview { UploadsUi(UploadsSamples.ownOnly) } }
        onNodeWithText("Uploading now").assertExists()
        onNodeWithText("Evening Run").assertExists()
        onNodeWithText("Uploading, 2 of 5").assertExists()
        // Uploading items can't be cancelled; waiting ones can.
        onNodeWithContentDescription("Cancel Evening Run").assertDoesNotExist()
        onNodeWithContentDescription("Cancel Morning Ride").assertIsEnabled()
        onNodeWithText("Updating Lunch Swim").assertExists()
    }

    @Test
    fun changesNotListedAreCounted() = runComposeUiTest {
        setContent { AppPreview { UploadsUi(UploadsSamples.counted) } }
        onNodeWithText("Uploading 40 routes for segments and groups…").assertExists()
        onNodeWithText("Uploading 3 other changes…").assertExists()
        onNodeWithText("Nothing to upload", substring = true).assertDoesNotExist()
    }

    @Test
    fun anEmptyQueueCountsNothing() = runComposeUiTest {
        setContent { AppPreview { UploadsUi(UploadsSamples.empty) } }
        onNodeWithText("Nothing to upload", substring = true).assertExists()
        onNodeWithText("Uploading", substring = true).assertDoesNotExist()
    }

    @Test
    fun anImportShowsItsCountsAndTimeLeft() = runComposeUiTest {
        setContent { AppPreview { UploadsUi(UploadsSamples.importPartWay) } }
        onNodeWithText("Strava export").assertExists()
        onNodeWithText("of 1,362 uploaded").assertExists()
        // What needs the athlete leads after the count: the refused ride and the skipped files.
        onNodeWithText("Needs you").assertExists()
        onNodeWithText("3 skipped: their files couldn't be read again").assertExists()
        onNodeWithText("About 1 day left").assertExists()
        onNodeWithText("Uploads continue only while the app is open.").assertExists()
        onNodeWithText("Pause imports").assertExists()
    }

    @Test
    fun aLargeImportShowsTheFirstActivitiesThenShowAll() = runComposeUiTest {
        val events = mutableListOf<UploadsEvent>()
        setContent { AppPreview { UploadsUi(UploadsSamples.importPartWay.copy(eventSink = { events += it })) } }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Show all (26)"))
        onNodeWithText("Show all (26)").performClick()
        assertEquals(UploadsEvent.ShowAll(UploadsSamples.IMPORT_ID), events.last())
    }

    @Test
    fun anExpandedImportHasNoShowAll() = runComposeUiTest {
        setContent { AppPreview { UploadsUi(UploadsSamples.importExpanded) } }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Gravel Loop"))
        onNodeWithText("Show all", substring = true).assertDoesNotExist()
    }

    @Test
    fun bothPausesAreSaid() = runComposeUiTest {
        val events = mutableListOf<UploadsEvent>()
        setContent {
            AppPreview(now = Fixed.NOW, timeZone = TimeZone.UTC, use24Hour = false) {
                UploadsUi(UploadsSamples.paused.copy(eventSink = { events += it }))
            }
        }
        onNodeWithText("Imports paused by you").assertExists()
        onNodeWithText("Uploads paused by the server until 3:40 PM").assertExists()
        onNodeWithText("Strava and Garmin exports").assertExists()
        onNodeWithText("Resume").performClick()
        assertEquals(listOf<UploadsEvent>(UploadsEvent.ResumeImports), events)
    }

    @Test
    fun refusedItemsCanBeSentAgainOrCancelled() = runComposeUiTest {
        val events = mutableListOf<UploadsEvent>()
        setContent { AppPreview { UploadsUi(UploadsSamples.refused.copy(eventSink = { events += it })) } }
        onNodeWithText("Run, May 31, 2026").assertExists()
        onNodeWithText("A like").assertExists()
        onNodeWithContentDescription("Send Run, May 31, 2026 again").performClick()
        onNodeWithContentDescription("Cancel A like").performClick()
        assertEquals(listOf(UploadsEvent.SendAgain("3k5"), UploadsEvent.Cancel("3klike")), events)
    }

    /** data/record-validation: a change the app refused says so in place of the server's refusal, and can still be sent again. */
    @Test
    fun changesTheAppRefusedSayTheyCouldntBePublished() = runComposeUiTest {
        val events = mutableListOf<UploadsEvent>()
        setContent { AppPreview { UploadsUi(UploadsSamples.invalidRecord.copy(eventSink = { events += it })) } }
        onAllNodesWithText("Couldn't publish this change").assertCountEquals(2)
        onAllNodesWithText("Refused by the server").assertCountEquals(1)
        onNodeWithContentDescription("Send Morning ride again").performClick()
        assertEquals(listOf<UploadsEvent>(UploadsEvent.SendAgain("3k5")), events)
    }

    /** design §8: a refused operation is listed by its label, with Retry and Discard like any refused change. */
    @Test
    fun refusedOperationsAreNamedByTheirLabels() = runComposeUiTest {
        val events = mutableListOf<UploadsEvent>()
        setContent { AppPreview { UploadsUi(UploadsSamples.refused.copy(eventSink = { events += it })) } }
        val list = onNode(hasScrollToNodeAction())
        list.performScrollToNode(hasText("Visibility of Morning Ride"))
        onNodeWithText("Visibility of Morning Ride").assertExists()
        onNodeWithContentDescription("Send Visibility of Morning Ride again").performClick()
        list.performScrollToNode(hasText("Activity defaults"))
        onNodeWithContentDescription("Cancel Activity defaults").performClick()
        list.performScrollToNode(hasText("Your profile"))
        onNodeWithText("Your profile").assertExists()
        assertEquals(listOf(UploadsEvent.SendAgain("3kmove"), UploadsEvent.Cancel("3kdefaults")), events)
    }

    @Test
    fun aChangeBeingSentCantBeTappedAgain() = runComposeUiTest {
        setContent { AppPreview { UploadsUi(UploadsSamples.sendingAgain) } }
        onNodeWithContentDescription("Send A like again").assertIsNotEnabled()
        onNodeWithContentDescription("Cancel A like").assertIsNotEnabled()
    }

    @Test
    fun finishedItemsOpenTheirActivityAndCanBeCleared() = runComposeUiTest {
        val events = mutableListOf<UploadsEvent>()
        setContent { AppPreview { UploadsUi(UploadsSamples.finished.copy(eventSink = { events += it })) } }
        onNodeWithText("Morning_Ride.fit and 14 more").assertExists()
        onNodeWithText("Hill Repeats").performClick()
        onNodeWithContentDescription("Clear finished uploads").performClick()
        assertEquals(
            listOf(UploadsEvent.OpenActivity(Fixed.uri(Fixed.ALICE, Nsid.FEED_ACTIVITY, "3k4").value), UploadsEvent.ClearFinished),
            events,
        )
    }

    @Test
    fun clearIsOffWithNothingFinished() = runComposeUiTest {
        setContent { AppPreview { UploadsUi(UploadsSamples.ownOnly) } }
        onNodeWithContentDescription("Clear finished uploads").assertIsNotEnabled()
    }

    @Test
    fun cancellingAsksFirst() = runComposeUiTest {
        val events = mutableListOf<UploadsEvent>()
        setContent { AppPreview { UploadsUi(UploadsSamples.confirmingCancel.copy(eventSink = { events += it })) } }
        onNodeWithText("Cancel this upload?").assertExists()
        onNode(hasText("Cancel upload") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(UploadsEvent.ConfirmCancel("3k2"), events.last())
    }

    @Test
    fun cancellingTheRestAsksFirst() = runComposeUiTest {
        val events = mutableListOf<UploadsEvent>()
        setContent { AppPreview { UploadsUi(UploadsSamples.confirmingCancelRest.copy(eventSink = { events += it })) } }
        onNodeWithText("Cancel the rest of this import?").assertExists()
        onNode(hasText("Cancel rest") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(UploadsEvent.ConfirmCancelRest(UploadsSamples.IMPORT_ID), events.last())
    }

    @Test
    fun anImportStillSavingSaysHowFarAndCanBeCancelled() = runComposeUiTest {
        val events = mutableListOf<UploadsEvent>()
        setContent { AppPreview { UploadsUi(UploadsSamples.saving.copy(eventSink = { events += it })) } }
        onNodeWithText("Saving 500 of 1,362").assertExists()
        onNodeWithText("of 500 uploaded").assertExists()
        // Cancel the rest comes last in the import's group.
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasContentDescription("Cancel the rest of Strava export"))
        onNodeWithContentDescription("Cancel the rest of Strava export").performClick()
        assertEquals(UploadsEvent.CancelRest(UploadsSamples.IMPORT_ID), events.last())
    }

    @Test
    fun cancellingTheRestOfAnImportStillSavingSaysItsUnsavedActivitiesGo() = runComposeUiTest {
        setContent { AppPreview { UploadsUi(UploadsSamples.confirmingCancelRestSaving) } }
        onNodeWithText("Activities not saved yet won't be saved", substring = true).assertExists()
    }

    @Test
    fun aStoppedImportSaysToPickTheFilesAgain() = runComposeUiTest {
        setContent { AppPreview { UploadsUi(UploadsSamples.stopped) } }
        onNodeWithText("Stopped after 120 of 400 · pick the files again to import the rest").assertExists()
        onNodeWithText("Cancel rest").assertDoesNotExist()
    }

    @Test
    fun aLateCancelSaysWhy() = runComposeUiTest {
        setContent { AppPreview { UploadsUi(UploadsSamples.cancelFailed) } }
        onNodeWithText("Couldn't cancel: it has started uploading", substring = true).assertExists()
    }

    @Test
    fun nothingToUploadSaysSo() = runComposeUiTest {
        setContent { AppPreview { UploadsUi(UploadsSamples.empty) } }
        onNodeWithText("Nothing to upload. Everything you saved has uploaded.").assertExists()
    }
}
