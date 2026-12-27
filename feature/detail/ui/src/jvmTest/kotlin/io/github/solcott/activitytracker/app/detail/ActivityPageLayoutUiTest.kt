package io.github.solcott.activitytracker.app.detail

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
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
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentSetOf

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

    /** Taps the picture of the sample named [name], and what the page was asked to do once it had scrolled down to its card. */
    private fun tapPicture(name: String, check: (ActivityDetailPage, List<ActivityDetailEvent>) -> Unit) = runComposeUiTest {
        val events = mutableListOf<ActivityDetailEvent>()
        val sample = ActivityDetailMosaicSamples.variants.getValue(name)
        val page = checkNotNull(sample.content.data)
        var open by mutableStateOf(page.openCards)
        // The strip a tap opens does open, as the presenter has it, which the scroll waits for.
        val sink = { event: ActivityDetailEvent ->
            events += event
            if (event is ActivityDetailEvent.ToggleCard) open = persistentSetOf(event.section)
        }
        setContent {
            val shown = page.copy(openCards = open, eventSink = sink)
            AppPreview { ActivityDetailUi(sample.copy(content = sample.content.copy(data = shown))) }
        }
        val picture = onNodeWithTag(TestTags.EFFORT_PICTURE, useUnmergedTree = true)
        assertTrue(onNodeWithTag(LogbookTags.PANEL).getBoundsInRoot().top >= picture.getBoundsInRoot().bottom, "the panel is under it")
        val before = picture.getBoundsInRoot().top
        picture.performClick()
        waitForIdle()
        // Gone from the list, or as far up as a short page scrolls.
        val after = onAllNodesWithTag(TestTags.EFFORT_PICTURE, useUnmergedTree = true)
        assertTrue(after.fetchSemanticsNodes().isEmpty() || after[0].getBoundsInRoot().top < before, "the page scrolled down")
        check(page, events)
    }

    @Test
    fun tappingASetsPictureScrollsToItsTableWhichIsAlreadyOpen() =
        tapPicture("strength") { page, events ->
            assertEquals(DetailSection.Sets, page.page.pictureCard)
            assertEquals(DetailSection.HeartRate, page.lead)
            assertEquals(emptyList(), events.filterIsInstance<ActivityDetailEvent.ToggleCard>())
        }

    @Test
    fun tappingAPowerPictureOpensItsStrip() =
        tapPicture("indoorRide") { page, events ->
            assertEquals(DetailSection.HeartRate, page.lead)
            assertEquals(DetailSection.Power, events.filterIsInstance<ActivityDetailEvent.ToggleCard>().single().section)
        }

    @Test
    fun aClimbsPictureShowsWhileItsChartsLoad() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ActivityDetailMosaicSamples.variants.getValue("climbLoading")) } }
        onNodeWithTag(TestTags.EFFORT_PICTURE, useUnmergedTree = true).assertExists()
    }

    @Test
    fun aPageWithARouteShowsNoPicture() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ride) } }
        onNodeWithTag(TestTags.EFFORT_PICTURE, useUnmergedTree = true).assertDoesNotExist()
    }
}
