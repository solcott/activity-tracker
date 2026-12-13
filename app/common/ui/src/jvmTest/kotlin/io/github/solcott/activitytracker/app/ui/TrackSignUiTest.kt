package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.segment.PlaceSign
import io.github.solcott.activitytracker.app.segment.PlaceSignLook
import io.github.solcott.activitytracker.app.segment.SignFigure
import io.github.solcott.activitytracker.app.segment.TrackTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** The lap tracks' signs (segments/lap-tracks): lane lines or a kerb band in the centre line's row, the lap tile, and the swatch. */
@OptIn(ExperimentalTestApi::class)
class TrackSignUiTest {
    private val tartan =
        PlaceSign(
            PlaceSignLook.Tartan,
            AppText.named("track_kind_running"),
            "Highland High Track",
            figures = persistentListOf(SignFigure(AppText.written("400 m"), TrackTexts.lapFigure)),
            lap = TrackTexts.lap(400, UnitSystem.Metric),
        )

    @Test
    fun aRunningTrackDrawsLaneLinesBetweenItsNameAndFigures() = runComposeUiTest {
        setContent { AppPreview { PlaceSignView(tartan, Modifier.width(360.dp)) } }
        val name = onNodeWithTag(TestTags.PLACE_SIGN_NAME, useUnmergedTree = true).getBoundsInRoot()
        val lanes = onNodeWithTag(TestTags.PLACE_SIGN_LANE_LINES, useUnmergedTree = true).getBoundsInRoot()
        assertTrue(lanes.top >= name.bottom, "lane lines at ${lanes.top} over the name, which ends at ${name.bottom}")
        onNodeWithTag(TestTags.PLACE_SIGN_CENTRE_LINE, useUnmergedTree = true).assertDoesNotExist()
        onNodeWithTag(TestTags.PLACE_SIGN_KERB, useUnmergedTree = true).assertDoesNotExist()
        onNodeWithContentDescription("Lap ", substring = true).assertExists()
    }

    @Test
    fun aVelodromeDrawsAKerbBand() = runComposeUiTest {
        setContent { AppPreview { PlaceSignView(tartan.copy(look = PlaceSignLook.Kerb)) } }
        onNodeWithTag(TestTags.PLACE_SIGN_KERB, useUnmergedTree = true).assertExists()
        onNodeWithTag(TestTags.PLACE_SIGN_LANE_LINES, useUnmergedTree = true).assertDoesNotExist()
        onNodeWithTag(TestTags.PLACE_SIGN_CENTRE_LINE, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun theSwatchIsTwentyDpSquare() = runComposeUiTest {
        setContent { AppPreview { TrackSwatch(PlaceSignLook.Tartan) } }
        val bounds = onNodeWithTag(TestTags.TRACK_SWATCH, useUnmergedTree = true).getBoundsInRoot()
        assertEquals(20.dp, bounds.right - bounds.left)
        assertEquals(20.dp, bounds.bottom - bounds.top)
    }

    @Test
    fun aKerbSignIsTheAsphaltsAndATartanItsOwn() {
        assertEquals(PlaceSignLook.Paved.colors(), PlaceSignLook.Kerb.colors())
        assertEquals(io.github.solcott.activitytracker.app.ui.theme.PlaceSignColors.Tartan, PlaceSignLook.Tartan.colors())
    }
}
