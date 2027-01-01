package io.github.solcott.activitytracker.app.gear

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.dataresult.DataError
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.LoadStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.persistentListOf

/**
 * A gear item's page (gear/gear-usage, gear-redesign): the ledger led by the main total, the year bars and their selection, Parts fitted
 * with the owner's menus, Yours only, the activities, and Edit for the owner.
 */
@OptIn(ExperimentalTestApi::class)
class GearUiTest {
    private fun show(state: GearState, units: UnitSystem = UnitSystem.Metric, checks: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { AppPreview(units = units) { GearUi(state) } }
        checks()
    }

    private fun ComposeUiTest.scrollTo(text: String) = onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text, substring = true))

    @Test
    fun theOwnersPageLeadsWithTheMainTotalAndItsStartingUsage() =
        show(GearSamples.all.getValue("loaded")) {
            onNodeWithText("Edit").assertExists()
            onNodeWithText("3,200 km").assertExists()
            onNodeWithText("Distance · includes 2,000 km before tracking").assertExists()
            onAllNodesWithText("Public", useUnmergedTree = true)[0].assertExists()
            scrollTo("By year")
            onNodeWithText("2025").assertExists()
        }

    @Test
    fun selectingAYearNamesItsShareUntilTappedAgain() =
        show(GearSamples.all.getValue("loaded")) {
            val note = "Distance · includes 2,000 km before tracking"
            val bar = hasContentDescription("2025", substring = true) and hasClickAction()
            onNode(hasScrollToNodeAction()).performScrollToNode(bar)
            onNode(bar).performClick()
            onNodeWithText("2025 · 480 km of 3,200 km").assertExists()
            onNodeWithText(note).assertDoesNotExist()
            onNode(bar).performClick()
            onNodeWithText(note).assertExists()
        }

    @Test
    fun aFollowerSeesNoEditAndNoAudience() =
        show(GearSamples.follower) {
            onNodeWithText("Edit").assertDoesNotExist()
            onAllNodesWithText("Public", useUnmergedTree = true).assertCountEquals(0)
            scrollTo("Gravel loop")
            onNodeWithText("Gravel loop", substring = true).assertExists()
        }

    @Test
    fun milesInImperial() = show(GearSamples.all.getValue("loaded"), UnitSystem.Imperial) { onNodeWithText("1,988 mi").assertExists() }

    @Test
    fun anItemTheViewerMayNotSeeSaysSo() =
        show(GearSamples.notFound) { onNodeWithText("This gear isn't available", substring = true).assertExists() }

    @Test
    fun onItNowListsTheComponentsWithMenusAndMountForTheOwner() =
        show(GearSamples.components) {
            scrollTo("Parts fitted")
            onNodeWithText("Chain #4").assertExists()
            onNodeWithText("Since Jul 1, 2026").assertExists()
            onNodeWithContentDescription("Actions for Chain #4").assertExists()
            scrollTo("Mount a component")
            onNodeWithText("Mount a component").assertExists()
            scrollTo("Previous")
            onNodeWithText("Chain #3", substring = true).assertExists()
        }

    @Test
    fun aFollowerSeesNoComponentMenus() =
        show(GearSamples.componentsFollower) {
            scrollTo("Chain #4")
            onNodeWithText("Chain #4").assertExists()
            onNodeWithText("Mount a component").assertDoesNotExist()
            onNodeWithContentDescription("Actions for Chain #4").assertDoesNotExist()
            onNodeWithText("Yours only").assertDoesNotExist()
        }

    @Test
    fun aChainShowsTheBikeItWasMountedOn() =
        show(GearSamples.chain) {
            scrollTo("Mounted on")
            onNodeWithText("Mounted on").assertExists()
            onNodeWithText("Gravel bike").assertExists()
        }

    @Test
    fun unlinkingADeviceSendsItsEvent() {
        val events = mutableListOf<GearEvent>()
        show(GearSamples.linked.copy(eventSink = { events += it })) {
            scrollTo("Linked devices")
            onNodeWithText("Linked devices").performClick()
            waitForIdle()
            onNodeWithContentDescription("Unlink SRAM 1052", substring = true).performClick()
            assertEquals(GearEvent.UnlinkSensor("meter"), events.last())
        }
    }

    @Test
    fun replacingAChainOffersTheOwnersOtherParts() =
        show(GearSamples.replacing) {
            onNodeWithText("Replace Chain #4").assertExists()
            onNodeWithText("Chain #5").assertExists()
            onNodeWithText("New item").assertExists()
        }

    @Test
    fun aBandSplitsTheActivities() =
        show(GearSamples.follower) {
            fun card(title: String) = onNode(hasClickAction() and hasText(title, substring = true))
            scrollTo("Morning Ride")
            val first = card("Gravel loop").getUnclippedBoundsInRoot()
            val second = card("Morning Ride").getUnclippedBoundsInRoot()
            assertEquals(10.dp, second.top - first.bottom)
        }

    @Test
    fun anUnreadMountPickerDoesNotSayNoneCanBeMounted() = runComposeUiTest {
        val picker = GearMountPicker(persistentListOf(), items = ContentState(Unit, null, LoadStatus.Failed(DataError.Network)))
        setContent { AppPreview { GearUi(GearSamples.all.getValue("loaded").copy(picker = picker)) } }
        onNodeWithTag(TestTags.LOAD_ERROR, useUnmergedTree = true).assertExists()
        onNodeWithText("None of your other gear can be mounted here.").assertDoesNotExist()
    }
}
