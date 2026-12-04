package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The enlarged segment map (segments/segment-map-viewer): its figures and credit in a card under the map. */
@OptIn(ExperimentalTestApi::class)
class EnlargedSegmentMapUiTest {
    @Test
    fun theCardUnderTheMapShowsTheFiguresThenTheCreditWhichOpensItsLink() = runComposeUiTest {
        val opened = mutableListOf<String>()
        val handler =
            object : UriHandler {
                override fun openUri(uri: String) {
                    opened += uri
                }
            }
        // Inside the preview, which provides its own handler.
        setContent {
            AppPreview { CompositionLocalProvider(LocalUriHandler provides handler) { SegmentMapUi(SegmentMapSamples.credited) } }
        }
        val inCard = hasAnyAncestor(hasTestTag(TestTags.MAP_FIGURES))
        onNode(inCard and hasText("Distance"), useUnmergedTree = true).assertExists()
        onNode(inCard and hasText("Gain"), useUnmergedTree = true).assertExists()
        onNode(inCard and hasText("© OpenStreetMap contributors"), useUnmergedTree = true).assertExists()
        onNodeWithText("© OpenStreetMap contributors").performClick()
        assertTrue(opened.single().contains("openstreetmap.org"), "opened ${opened.single()}")
    }

    @Test
    fun anAthletesSegmentShowsItsFiguresWithNoCredit() = runComposeUiTest {
        setContent { AppPreview { SegmentMapUi(SegmentMapSamples.all.getValue("loaded")) } }
        onNodeWithTag(TestTags.MAP_FIGURES).assertExists()
        onNodeWithText("© OpenStreetMap contributors").assertDoesNotExist()
        assertEquals(3, SegmentMapSamples.all.getValue("loaded").figures(UnitSystem.Metric).size)
    }
}
