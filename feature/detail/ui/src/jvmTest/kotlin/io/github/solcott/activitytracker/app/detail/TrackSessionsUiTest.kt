package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.segment.LapTrackSamples
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.persistentListOf

/** The activity page's Tracks card (segments/lap-tracks): each track once with its swatch, line and value, opening the track. */
@OptIn(ExperimentalTestApi::class)
class TrackSessionsUiTest {
    @Test
    fun aTrackDayListsEachTrackAndOpensIt() = runComposeUiTest {
        val events = mutableListOf<ActivityDetailEvent>()
        val tracks = LapTrackSamples.trackSessions
        val page = ActivityDetailSamples.page.copy(tracks = tracks, eventSink = { events += it })
        setContent { AppPreview { LazyColumn { tracks(page) } } }
        onNodeWithText("Tracks").assertExists()
        onAllNodesWithTag(TestTags.TRACK_SWATCH, useUnmergedTree = true).assertCountEquals(3)
        onNodeWithText("Riverside Cycle Circuit").assertExists()
        onNodeWithText("5:09.9").assertExists()
        onNodeWithContentDescription("Personal record", substring = true).assertExists()
        onNodeWithText("Velodrome · 48 laps").assertExists()
        onNodeWithText("31:00").assertExists()
        onNodeWithText("23:00").assertExists()
        onNodeWithText("Valley Velodrome").performClick()
        assertEquals(tracks[1].open, events.single())
    }

    @Test
    fun aDayWithoutTracksHasNoCard() = runComposeUiTest {
        setContent { AppPreview { LazyColumn { tracks(ActivityDetailSamples.page.copy(tracks = persistentListOf())) } } }
        onNodeWithText("Tracks").assertDoesNotExist()
    }
}
