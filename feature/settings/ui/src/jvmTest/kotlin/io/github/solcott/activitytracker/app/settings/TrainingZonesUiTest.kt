package io.github.solcott.activitytracker.app.settings

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Training zones folds each set to a strip that opens in place to its zones and Edit, one at a time. */
@OptIn(ExperimentalTestApi::class)
class TrainingZonesUiTest {
    @Test
    fun aSetOpensToItsZonesAndEdit() = runComposeUiTest {
        val events = mutableListOf<TrainingZonesEvent>()
        setContent { AppPreview { TrainingZonesUi(TrainingZonesSamples.variants.getValue("sports").copy(eventSink = { events += it })) } }

        assertEquals(0, onAllNodesWithText("Edit").fetchSemanticsNodes().size)
        onNodeWithText("Default zones").performClick()
        onNodeWithText("Heart rate zones").assertExists()
        onNodeWithText("Edit").performScrollTo().performClick()
        assertEquals(listOf<TrainingZonesEvent>(TrainingZonesEvent.EditDefaults), events)
    }

    @Test
    fun openingAnotherSetClosesTheFirst() = runComposeUiTest {
        setContent { AppPreview { TrainingZonesUi(TrainingZonesSamples.variants.getValue("sports")) } }

        onNodeWithText("Default zones").performClick()
        onNodeWithText("Swim zones").performClick()
        assertEquals(1, onAllNodesWithText("Edit").fetchSemanticsNodes().size)
    }

    /** "Zone blocks": each closed set is one control holding its name, thresholds and the kind its blocks show, which a tap opens. */
    @Test
    fun aClosedSetShowsTheKindItIsTrainedByAsOneControl() = runComposeUiTest {
        setContent { AppPreview { TrainingZonesUi(TrainingZonesSamples.variants.getValue("runAndRide")) } }

        onNode(hasText("Ride zones") and hasContentDescription("Power zones")).assertHasClickAction()
        onNode(hasText("Run zones") and hasContentDescription("Pace zones")).assertExists()
        onNode(hasText("Default zones") and hasContentDescription("Heart rate zones")).assertExists()
    }

    @Test
    fun theBlocksSayWholeRangesUntilTheSetOpens() = runComposeUiTest {
        setContent { AppPreview { TrainingZonesUi(TrainingZonesSamples.all.getValue(SampleKind.LOADED)) } }

        for (range in listOf("0–116", "117–142", "143–161", "162–179", "180+")) {
            onNodeWithText(range, useUnmergedTree = true).assertExists()
        }
        onNodeWithContentDescription("Heart rate zones", useUnmergedTree = true).performClick()
        onNodeWithText("Edit").assertExists()
        assertEquals(0, onAllNodesWithContentDescription("Heart rate zones", useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    fun sevenZonesStandFourOverThreeOnAPhone() = runComposeUiTest {
        setContent { AppPreview(width = WindowWidth.Compact) { TrainingZonesUi(TrainingZonesSamples.variants.getValue("runAndRide")) } }

        fun top(range: String) = onNodeWithText(range, useUnmergedTree = true).getUnclippedBoundsInRoot().top
        assertEquals(top("5:48+"), top("4:46–4:30"))
        assertTrue(top("4:30–4:22") > top("5:48+"))
        assertEquals(top("4:30–4:22"), top("<4:03"))
    }

    @Test
    fun aTapOnABandWhereItRunsToThePagesEdgeOpensItsSet() = runComposeUiTest {
        setContent { AppPreview { TrainingZonesUi(TrainingZonesSamples.all.getValue(SampleKind.LOADED)) } }
        // The first band's own left edge, past the row's and the page's margins.
        onNodeWithContentDescription("Heart rate zones", useUnmergedTree = true).performTouchInput { click(Offset(2f, centerY)) }

        onNodeWithText("Edit").assertExists()
    }

    @Test
    fun aSetWithNoZonesSaysWhatItNeeds() = runComposeUiTest {
        setContent { AppPreview { TrainingZonesUi(TrainingZonesSamples.variants.getValue("noZones")) } }

        onNodeWithText("Enter your threshold heart rate to see these zones.").assertExists()
    }

    /** data/outbox: a change here or in an editor still waiting to upload says so above the zones. */
    @Test
    fun aChangeWaitingToUploadSaysSo() = runComposeUiTest {
        setContent { AppPreview { TrainingZonesUi(TrainingZonesSamples.variants.getValue("saveWaiting")) } }
        onNodeWithText("Your last change here is waiting to upload", substring = true).assertExists()
    }
}
