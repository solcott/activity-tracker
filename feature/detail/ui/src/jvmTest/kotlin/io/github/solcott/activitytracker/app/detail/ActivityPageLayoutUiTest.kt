package io.github.solcott.activitytracker.app.detail

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertTrue

/** The activity page's order by width, its bar's title and its section bar (feed/activity-page-layout). */
@OptIn(ExperimentalTestApi::class)
class ActivityPageLayoutUiTest {
    private val ride = ActivityDetailMosaicSamples.variants.getValue("photos")

    @Test
    fun aPhoneStacksThePanelUnderTheMosaic() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ride) } }
        val mosaic = onNodeWithTag(TestTags.cardMosaicPhoto(0), useUnmergedTree = true).getBoundsInRoot()
        val panel = onNodeWithTag(LogbookTags.PANEL).getBoundsInRoot()
        assertTrue(panel.top >= mosaic.bottom, "the panel is under the mosaic")
    }

    @Test
    fun aMediumWindowSetsThePanelBesideTheMosaic() = runComposeUiTest {
        setContent { AppPreview(width = WindowWidth.Medium) { ActivityDetailUi(ride) } }
        val mosaic = onNodeWithTag(TestTags.cardMosaicPhoto(0), useUnmergedTree = true).getBoundsInRoot()
        val panel = onNodeWithTag(LogbookTags.PANEL).getBoundsInRoot()
        assertTrue(panel.left >= mosaic.right && panel.top < mosaic.bottom, "the panel is beside the mosaic")
    }

    @Test
    fun aCombinedActivitysRecordingsFollowThePanel() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("combined")) } }
        val panel = onNodeWithTag(LogbookTags.PANEL).getBoundsInRoot()
        val members = onNodeWithText("Edit", substring = true).getBoundsInRoot()
        assertTrue(members.top >= panel.bottom, "the members come after the panel, outside it")
    }

    @Test
    fun theBarTakesTheTitleOnceThePanelsHasScrolledAway() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ride) } }
        val shown = onNodeWithTag(LogbookTags.TITLE).fetchSemanticsNode().config[SemanticsProperties.Text].first().text
        val bar = hasText(shown).and(!hasTestTag(LogbookTags.TITLE))
        assertTrue(onAllNodes(bar).fetchSemanticsNodes().isEmpty(), "no title in the bar while the panel shows it")
        onNode(hasScrollAction()).performScrollToIndex(4)
        waitForIdle()
        assertTrue(onAllNodes(bar).fetchSemanticsNodes().isNotEmpty(), "the bar names the page once the panel's title has gone")
    }

    @Test
    fun theSectionBarShowsOnceThePanelHasGoneAndJumpsToLaps() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ride) } }
        onNodeWithTag(SectionBarTags.BAR).assertDoesNotExist()
        onNode(hasScrollAction()).performScrollToIndex(3)
        waitForIdle()
        onNodeWithTag(SectionBarTags.BUTTON).performClick()
        onAllNodesWithText("Laps").onLast().performClick()
        waitForIdle()
        onNodeWithTag(SectionBarTags.NAME).assertTextEquals("Laps")
    }
}
