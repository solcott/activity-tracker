package io.github.solcott.activitytracker.app.gear

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.test.Test
import kotlin.test.assertEquals

/** The gear list (gear/gear-items): each row's main total as value over unit, and the More card's Retired strip and Ignored devices. */
@OptIn(ExperimentalTestApi::class)
class GearListUiTest {
    private val loaded = GearListSamples.all.getValue("loaded")

    @Test
    fun theMixedListShowsEachTypesMainTotalAsValueOverUnit() = runComposeUiTest {
        setContent { AppPreview { GearListUi(loaded) } }
        onNodeWithText("3,200").assertExists()
        onAllNodesWithText("km")[0].assertExists()
        onNodeWithText("41,000").assertExists()
        onNodeWithText("120").assertExists()
        onNodeWithText("Gravel bike").assertExists()
        onAllNodesWithText("Followers", useUnmergedTree = true)[0].assertExists()
    }

    @Test
    fun totalsFollowTheAthletesUnits() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { GearListUi(loaded) } }
        onNodeWithText("1,988").assertExists()
        onAllNodesWithText("mi")[0].assertExists()
        onNodeWithText("134,514").assertExists()
    }

    @Test
    fun retiredFoldsIntoAStripThatOpensToItsItems() = runComposeUiTest {
        val events = mutableListOf<GearListEvent>()
        setContent { AppPreview { GearListUi(loaded.copy(eventSink = { events += it })) } }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Old road bike, Race flats"))
        onNodeWithText("Old road bike, Race flats").assertExists()
        onNodeWithText("Race flats").assertDoesNotExist()
        onNodeWithTag(GearListTags.RETIRED).performClick()
        waitForIdle()
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Race flats"))
        onNodeWithText("Race flats").performClick()
        assertEquals(GearListEvent.Open("3kgear6"), events.last())
    }

    @Test
    fun ignoredDevicesIsARowWithItsCount() = runComposeUiTest {
        val events = mutableListOf<GearListEvent>()
        setContent { AppPreview { GearListUi(loaded.copy(eventSink = { events += it })) } }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Ignored devices"))
        onNodeWithText("2").assertExists()
        onNodeWithText("Ignored devices").performClick()
        assertEquals(GearListEvent.OpenIgnoredSensors, events.last())
    }
}
