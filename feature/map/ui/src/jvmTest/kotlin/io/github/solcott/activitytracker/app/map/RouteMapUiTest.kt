package io.github.solcott.activitytracker.app.map

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test

/** The enlarged route map (feed/route-map-viewer): the feed card's figures in a card under the map, or none. */
@OptIn(ExperimentalTestApi::class)
class RouteMapUiTest {
    @Test
    fun theCardUnderTheMapShowsTheFeedCardsFigures() = runComposeUiTest {
        setContent { AppPreview { RouteMapUi(RouteMapSamples.all.getValue(SampleKind.LOADED)) } }
        val inCard = hasAnyAncestor(hasTestTag(TestTags.MAP_FIGURES))
        onNode(inCard and hasText("Distance"), useUnmergedTree = true).assertExists()
        onNode(inCard and hasText("Time"), useUnmergedTree = true).assertExists()
    }

    @Test
    fun withNoFiguresTheMapFillsThePage() = runComposeUiTest {
        setContent { AppPreview { RouteMapUi(RouteMapSamples.noFigures) } }
        onNodeWithTag(TestTags.MAP_FIGURES).assertDoesNotExist()
    }
}
