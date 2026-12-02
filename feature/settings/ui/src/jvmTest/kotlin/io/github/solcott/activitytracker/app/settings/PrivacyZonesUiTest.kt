package io.github.solcott.activitytracker.app.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** Privacy zones (profile/privacy-zones): the map of the stored circles, a strip per zone, and Hide start and end. */
@OptIn(ExperimentalTestApi::class)
class PrivacyZonesUiTest {
    private val map = hasContentDescription("Map of your privacy zones")

    @Test
    fun theMapShowsEachZoneLabelledByItsName() = runComposeUiTest {
        setContent { AppPreview { PrivacyZonesUi(PrivacyZonesSamples.variants.getValue("phone")) } }
        onNode(map).assertExists()
        // On the map and as its strip.
        assertEquals(2, onAllNodes(androidx.compose.ui.test.hasText("Home")).fetchSemanticsNodes().size)
        assertEquals(2, onAllNodes(androidx.compose.ui.test.hasText("Zone 2")).fetchSemanticsNodes().size)
    }

    @Test
    fun withNoZonesThePageHasNoMapAndSaysSo() = runComposeUiTest {
        setContent { AppPreview { PrivacyZonesUi(PrivacyZonesSamples.variants.getValue("empty")) } }
        onNode(map).assertDoesNotExist()
        onNodeWithText("No privacy zones yet.").assertExists()
    }

    @Test
    fun aZonesStripChangesItsRadiusAndRemovesIt() = runComposeUiTest {
        val events = mutableListOf<PrivacyZonesEvent>()
        setContent { AppPreview { PrivacyZonesUi(PrivacyZonesSamples.all.getValue("loaded").copy(eventSink = { events += it })) } }
        onAllNodes(androidx.compose.ui.test.hasText("Home"))[1].performScrollTo().performClick()
        onNodeWithText("0.60 km").performScrollTo().performClick()
        assertEquals(PrivacyZonesEvent.RadiusChanged(0, 600), events.last())
        onNodeWithText("Remove zone").performScrollTo().performClick()
        assertEquals(PrivacyZonesEvent.Remove(0), events.last())
    }

    @Test
    fun hideStartAndEndCanBeTurnedOff() = runComposeUiTest {
        val events = mutableListOf<PrivacyZonesEvent>()
        setContent { AppPreview { PrivacyZonesUi(PrivacyZonesSamples.all.getValue("loaded").copy(eventSink = { events += it })) } }
        onNodeWithText("Hide start and end").performScrollTo().performClick()
        onNodeWithText("Off").performScrollTo().performClick()
        assertEquals(PrivacyZonesEvent.HideEndsChanged(0), events.last())
    }
}
