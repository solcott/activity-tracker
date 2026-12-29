package io.github.solcott.activitytracker.app.detail

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.SidePaneWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentSetOf

/** The activity page's order by width, its bar's title and its section bar (feed/activity-page-layout). */
@OptIn(ExperimentalTestApi::class)
class ActivityPageLayoutUiTest {
    private val ride = ActivityDetailMosaicSamples.variants.getValue("photos")

    @Test
    fun aPhoneLeadsWithTheMosaicEdgeToEdgeOverTheTitle() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ride) } }
        val mosaic = onNodeWithTag(TestTags.cardMosaicPhoto(0), useUnmergedTree = true).getBoundsInRoot()
        val header = onNodeWithTag(HeaderTags.HEADER).getBoundsInRoot()
        assertEquals(header.top, mosaic.top, "the mosaic opens the header")
        assertEquals(header.right, mosaic.right, "the mosaic runs to the header's edge")
        assertTrue(onNodeWithTag(HeaderTags.TITLE).getBoundsInRoot().top >= mosaic.bottom, "the title is under the mosaic")
    }

    @Test
    fun aMediumWindowFramesTheMosaicBesideTheWords() = runComposeUiTest {
        setContent { AppPreview(width = WindowWidth.Medium) { ActivityDetailUi(ride) } }
        val frame = onNodeWithTag(HeaderTags.FRAME, useUnmergedTree = true).getBoundsInRoot()
        val header = onNodeWithTag(HeaderTags.HEADER).getBoundsInRoot()
        assertTrue(frame.top > header.top && frame.bottom < header.bottom && frame.right < header.right, "violet all around the frame")
        assertTrue(onNodeWithTag(HeaderTags.FIGURES).getBoundsInRoot().right <= frame.left, "the figures are beside the picture")
    }

    @Test
    fun aWindowWithPanesStandsTheFrameOverItsTrailingColumn() = runComposeUiTest {
        setContent { AppPreview(width = WindowWidth.Expanded) { ActivityDetailUi(ride) } }
        val frame = onNodeWithTag(HeaderTags.FRAME, useUnmergedTree = true).getBoundsInRoot()
        val load = onNodeWithText("Training load").getBoundsInRoot()
        assertEquals(load.left.value, frame.left.value, 1f, "on the column's own edge")
        assertEquals(SidePaneWidth - 32.dp, frame.right - frame.left)
    }

    /** ui/web-shell: the heading names the activity on the line of its actions, so the header doesn't say it again. */
    @Test
    fun onTheWebTheHeadingHoldsTheTitleAndNoBackButton() = runComposeUiTest {
        setContent {
            AppPreview(width = WindowWidth.Expanded) {
                CompositionLocalProvider(LocalWebChrome provides WebChrome(), LocalUiPlatform provides UiPlatform.Web) {
                    ActivityDetailUi(ride)
                }
            }
        }
        val title = onNodeWithText(checkNotNull(ride.content.data?.activity?.record?.title)).getBoundsInRoot()
        val header = onNodeWithTag(HeaderTags.HEADER).getBoundsInRoot()
        assertTrue(title.bottom <= header.top, "the title is over the header")
        onNodeWithTag(HeaderTags.TITLE).assertDoesNotExist()
        onNodeWithTag(TestTags.BACK, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun aCombinedActivitysRecordingsFollowTheHeader() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("combined")) } }
        val panel = onNodeWithTag(HeaderTags.HEADER).getBoundsInRoot()
        val members = onNodeWithText("Edit", substring = true).getBoundsInRoot()
        assertTrue(members.top >= panel.bottom, "the members come after the header, outside it")
    }

    @Test
    fun theBarTakesTheTitleOnceTheHeadersHasScrolledAway() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ride) } }
        val shown = onNodeWithTag(HeaderTags.TITLE).fetchSemanticsNode().config[SemanticsProperties.Text].first().text
        val bar = hasText(shown).and(!hasTestTag(HeaderTags.TITLE))
        assertTrue(onAllNodes(bar).fetchSemanticsNodes().isEmpty(), "no title in the bar while the header shows it")
        onNode(hasScrollAction()).performScrollToIndex(4)
        waitForIdle()
        assertTrue(onAllNodes(bar).fetchSemanticsNodes().isNotEmpty(), "the bar names the page once the header's title has gone")
    }

    @Test
    fun theSectionBarWaitsForTheWholeHeader() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ride) } }
        val title = onNodeWithTag(HeaderTags.TITLE).getBoundsInRoot()
        val header = onNodeWithTag(HeaderTags.HEADER).getBoundsInRoot()
        assertTrue(header.bottom - title.bottom > 40.dp, "the header goes on under its title")
        // The title under the bar, the figures below it still in view.
        onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) {
            it(0f, with(density) { (title.bottom - header.top + 8.dp).toPx() })
        }
        waitForIdle()
        onNodeWithTag(SectionBarTags.BAR).assertDoesNotExist()
    }

    @Test
    fun theSectionBarShowsOnceTheHeaderHasGoneAndJumpsToLaps() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ride) } }
        onNodeWithTag(SectionBarTags.BAR).assertDoesNotExist()
        onNode(hasScrollAction()).performScrollToIndex(3)
        waitForIdle()
        onNodeWithTag(SectionBarTags.BUTTON).performClick()
        onAllNodesWithText("Laps").onLast().performClick()
        waitForIdle()
        onNodeWithTag(SectionBarTags.NAME).assertTextEquals("Laps")
    }

    @Test
    fun aWindowWithPanesStandsTheChartsBesideATrailingColumnThatStays() = runComposeUiTest {
        setContent { AppPreview(width = WindowWidth.Expanded) { ActivityDetailUi(ride) } }
        val header = onNodeWithTag(HeaderTags.HEADER).getBoundsInRoot()
        val load = onNodeWithText("Training load").getBoundsInRoot()
        assertTrue(load.top >= header.bottom, "the columns are under the header")
        assertTrue(load.left > header.right - SidePaneWidth, "training load is in the trailing column")
        val list = onNode(hasScrollToNodeAction() and hasAnyDescendant(hasText("Laps")))
        list.performTouchInput { swipeUp() }
        waitForIdle()
        onNodeWithTag(HeaderTags.HEADER).assertIsNotDisplayed()
        onNodeWithText("Training load").assertIsDisplayed()
    }

    @Test
    fun anEffortPictureStandsBesideTheWordsInsideThePadding() = runComposeUiTest {
        val strength = ActivityDetailMosaicSamples.variants.getValue("strength")
        setContent { AppPreview(width = WindowWidth.Medium) { ActivityDetailUi(strength) } }
        val header = onNodeWithTag(HeaderTags.HEADER).getBoundsInRoot()
        val picture = onNodeWithTag(TestTags.EFFORT_PICTURE, useUnmergedTree = true).getBoundsInRoot()
        assertTrue(picture.left >= onNodeWithTag(HeaderTags.FIGURES).getBoundsInRoot().right)
        assertTrue(picture.right < header.right && picture.top > header.top)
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
        val figures = onNodeWithTag(HeaderTags.FIGURES).getBoundsInRoot()
        assertTrue(picture.getBoundsInRoot().top >= figures.bottom, "an effort picture follows the figures")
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

    @Test
    fun anActivityWithNothingToPictureOpensWithItsTitle() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ActivityDetailMosaicSamples.variants.getValue("minimal")) } }
        onNodeWithTag(TestTags.cardMosaicPhoto(0), useUnmergedTree = true).assertDoesNotExist()
        onNodeWithTag(TestTags.EFFORT_PICTURE, useUnmergedTree = true).assertDoesNotExist()
        val gap = onNodeWithTag(HeaderTags.TITLE).getBoundsInRoot().top - onNodeWithTag(HeaderTags.HEADER).getBoundsInRoot().top
        assertTrue(gap <= 32.dp, "no space is left where a picture would be, but $gap is")
    }
}
