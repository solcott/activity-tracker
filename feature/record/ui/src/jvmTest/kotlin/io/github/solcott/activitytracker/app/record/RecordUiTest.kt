package io.github.solcott.activitytracker.app.record

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.ActivityFormTags
import io.github.solcott.activitytracker.app.ui.MapSheetDetent
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** The recording screen's phases and sheet heights (record/record-screen-layout, record/gps-recording). */
@OptIn(ExperimentalTestApi::class)
class RecordUiTest {
    private fun sample(name: String) = (RecordSamples.all + RecordSamples.variants).getValue(name)

    @Test
    fun readyOffersTheSportAndStartWithTheStatus() = runComposeUiTest {
        setContent { AppPreview { RecordUi(sample(SampleKind.LOADED)) } }
        onNodeWithText("Start").assertExists()
        onNodeWithText("Start without GPS").assertDoesNotExist()
        onNodeWithContentDescription("GPS is good").assertExists()
        onAllNodesWithText("Ride").onFirst().assertExists()
    }

    @Test
    fun readyBeforeAFixWaitsAndOffersStartWithoutGps() = runComposeUiTest {
        setContent { AppPreview { RecordUi(sample("searching")) } }
        onNodeWithText("Start without GPS").assertExists()
        onNodeWithText("Waiting for GPS", substring = true).assertExists()
        onNodeWithContentDescription("Searching for GPS").assertExists()
    }

    @Test
    fun theMiddleHeightShowsTheTimeOverThreeFiguresWithPauseAndFinish() = runComposeUiTest {
        setContent { AppPreview { RecordLayout(sample("recording")) } }
        onNodeWithTag(RecordTags.SHEET_MIDDLE).assertExists()
        onNodeWithText("42:00").assertExists()
        onNodeWithText("Distance").assertExists()
        onNodeWithText("Elevation").assertExists()
        onNodeWithText("Pause").assertExists()
        onNodeWithText("Finish").assertExists()
    }

    @Test
    fun pulledDownItKeepsTheTimeDistanceAndPause() = runComposeUiTest {
        setContent { AppPreview { RecordLayout(sample("recording"), sheet = MapSheetDetent.Peek) } }
        onNodeWithTag(RecordTags.SHEET_DOWN).assertExists()
        onNodeWithText("42:00 · 15", substring = true).assertExists()
        onNodeWithText("Pause").assertExists()
        onNodeWithText("Finish").assertDoesNotExist()
    }

    @Test
    fun pulledUpItShowsTilesLapsAndLap() = runComposeUiTest {
        setContent { AppPreview { RecordLayout(sample("laps"), sheet = MapSheetDetent.Full) } }
        onNodeWithTag(RecordTags.SHEET_UP).assertExists()
        onNodeWithText("Max speed").assertExists()
        onNodeWithText("Lap time").assertExists()
        onNodeWithText("Lap 3 · Now").assertExists()
        onNodeWithText("Lap 1").assertExists()
        onNodeWithText("Lap").assertExists()
    }

    @Test
    fun aTileChoosesItsFigure() = runComposeUiTest {
        var chosen: RecordEvent? = null
        setContent { AppPreview { RecordLayout(sample("recording").copy(eventSink = { chosen = it }), sheet = MapSheetDetent.Full) } }
        onNodeWithText("Max speed").performClick()
        onNodeWithText("Lap distance").performClick()
        assertEquals(RecordEvent.ChooseTile(4, FigureKind.LapDistance), chosen)
    }

    @Test
    fun aLostFixIsSaidInTheSheet() = runComposeUiTest {
        setContent { AppPreview { RecordUi(sample("lost")) } }
        onNodeWithText("GPS is lost. Time is still recorded.").assertExists()
        onNodeWithContentDescription("GPS is lost").assertExists()
    }

    @Test
    fun finishAsksInTheSheet() = runComposeUiTest {
        setContent { AppPreview { RecordUi(sample("finishing")) } }
        onNodeWithText("Finish this recording?").assertExists()
        onNodeWithText("Save ride").assertExists()
        onNodeWithText("Keep going").assertExists()
        onNodeWithText("Discard").assertExists()
        onNodeWithText("2 photos").assertExists()
    }

    @Test
    fun discardAsksFirst() = runComposeUiTest {
        var sent: RecordEvent? = null
        setContent { AppPreview { RecordUi(sample("finishing").copy(eventSink = { sent = it })) } }
        onNodeWithText("Discard").performClick()
        onNodeWithText("Discard this recording?", substring = true).assertExists()
        assertEquals(null, sent, "nothing is thrown away until confirmed")
    }

    @Test
    fun theSaveStepIsTheActivityForm() = runComposeUiTest {
        setContent { AppPreview { RecordUi(sample("saveStep")) } }
        onNodeWithTag(RecordTags.SAVE_STEP).assertExists()
        onNodeWithTag(ActivityFormTags.PHOTOS).assertExists()
        onNodeWithText("2 of 10 photos").assertExists()
        onNodeWithTag(ActivityFormTags.TITLE).assertExists()
        onNodeWithText("Gravel loop · Dusty climbs, then a tailwind home.").assertExists()
        onNodeWithTag(ActivityFormTags.GEAR).assertExists()
        onNodeWithTag(ActivityFormTags.VISIBILITY).assertExists()
    }

    @Test
    fun aRecoveredRecordingOffersResumeAndFinish() = runComposeUiTest {
        setContent { AppPreview { RecordUi(sample("recovered")) } }
        onNodeWithText("This recording stopped when the app closed", substring = true).assertExists()
        onNodeWithText("Resume").assertExists()
        onNodeWithText("Finish").assertExists()
    }

    @Test
    fun aFailedSaveIsShown() = runComposeUiTest {
        setContent { AppPreview { RecordUi(sample("saveFailed")) } }
        onNodeWithText("Couldn't save the recording on this device", substring = true).assertExists()
    }

    /** record/record-screen-layout, Photos can be taken while recording: the notice confirms it and Undo takes it back. */
    @Test
    fun aPhotoTakenIsConfirmedWithUndo() = runComposeUiTest {
        var sent: RecordEvent? = null
        setContent { AppPreview { RecordUi(sample("photoTaken").copy(eventSink = { sent = it })) } }
        onNodeWithTag(RecordTags.PHOTO_NOTICE).assertExists()
        onNodeWithText("Photo added").assertExists()
        onNodeWithText("Undo").performClick()
        assertEquals(RecordEvent.UndoPhoto, sent)
    }
}
