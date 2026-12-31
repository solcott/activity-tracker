package io.github.solcott.activitytracker.app.segment

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.WinnerBandTag
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf

/**
 * Lap tracks on the segment page and its board (segments/lap-tracks): a ranked track's Best laps card and its sessions' best laps, an
 * unranked one's sessions and the line saying why, and the board's best laps over their laps.
 */
@OptIn(ExperimentalTestApi::class)
class LapTrackUiTest {
    @Test
    fun aRankedTrackShowsBestLapsAndEachSessionsBestLap() = runComposeUiTest {
        setContent { TallPage { SegmentUi(LapTrackSamples.cycleCircuit) } }
        onNodeWithText("Best laps").assertExists()
        onNodeWithText("Leaderboard").assertDoesNotExist()
        onNodeWithText("Your efforts").assertExists()
        onNodeWithText("5:09.9").assertExists()
        onNodeWithText("10 laps · 54:00 on track").assertExists()
        onAllNodesWithText("best lap").onFirst().assertExists()
        onNodeWithTag(TestTags.PLACE_SIGN_KERB, useUnmergedTree = true).assertExists()
        onNodeWithTag(TestTags.PLACE_SIGN_CENTRE_LINE, useUnmergedTree = true).assertDoesNotExist()
        onNodeWithContentDescription("Lap ", substring = true).assertExists()
    }

    @Test
    fun aShortRunningTrackShowsNoLapTimeOrBoard() = runComposeUiTest {
        setContent { TallPage { SegmentUi(LapTrackSamples.runningTrack) } }
        onNodeWithText("Your sessions").assertExists()
        onNodeWithText("Best laps").assertDoesNotExist()
        onNodeWithText("38:20").assertExists()
        onNodeWithText("24 laps").assertExists()
        onNodeWithText("best lap").assertDoesNotExist()
        onNodeWithText("Laps on tracks under 800 m aren't ranked: GPS can't time them fairly.").assertExists()
        onNodeWithTag(TestTags.PLACE_SIGN_LANE_LINES, useUnmergedTree = true).assertExists()
    }

    @Test
    fun aShortTrackListsYourSessionsAndSaysWhyTheyArentRanked() = runComposeUiTest {
        setContent { TallPage { SegmentUi(LapTrackSamples.velodrome) } }
        onNodeWithText("Your sessions").assertExists()
        onNodeWithText("Best laps").assertDoesNotExist()
        onNodeWithText("Laps on tracks under 800 m aren't ranked: GPS can't time them fairly.").assertExists()
        onNodeWithText("51:02").assertExists()
        onNodeWithText("on track").assertExists()
        onNodeWithText("96 laps").assertExists()
        onNodeWithTag(TestTags.PLACE_SIGN_KERB, useUnmergedTree = true).assertExists()
    }

    @Test
    fun aShortTrackWithNoSessionsSaysOnlyWhy() = runComposeUiTest {
        setContent { TallPage { SegmentUi(LapTrackSamples.velodrome.copy(efforts = persistentListOf())) } }
        onNodeWithText("Laps on tracks under 800 m aren't ranked: GPS can't time them fairly.").assertExists()
        onNodeWithText("You have no efforts on this segment yet").assertDoesNotExist()
    }

    @Test
    fun aCircuitSaysItsLapsArentRanked() = runComposeUiTest {
        setContent { TallPage { SegmentUi(LapTrackSamples.kartCircuit) } }
        onNodeWithText("Your sessions").assertExists()
        onNodeWithText("Circuit laps aren't ranked.").assertExists()
        onNodeWithText("56.2").assertExists()
    }

    @Test
    fun theBoardOfBestLapsShowsEachBestLapOverItsLaps() = runComposeUiTest {
        setContent { AppPreview { SegmentLeaderboardUi(LapTrackSamples.bestLaps) } }
        onNodeWithText("Best laps").assertExists()
        onNodeWithTag(WinnerBandTag).assert(hasContentDescription("5:01.8", substring = true))
        onNodeWithTag(WinnerBandTag).assert(hasContentDescription("· 12 laps", substring = true))
        onNodeWithText("8.1 s behind 1st").assertExists()
    }
}
