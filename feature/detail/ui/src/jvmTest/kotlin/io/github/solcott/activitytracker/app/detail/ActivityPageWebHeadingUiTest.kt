package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.ui.adaptive.ContentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.LocalContentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The activity page's heading in the web shell, whose sky the header goes on with (ui/web-shell, feed/activity-page-layout). */
@OptIn(ExperimentalTestApi::class)
class ActivityPageWebHeadingUiTest {
    /**
     * The heading once took the title as the panel's scrolled away, growing by a line, which moved the page back over the very place that
     * decides whether the panel's title has gone: a page left there flipped between the two on every frame.
     */
    @Test
    fun thePageHoldsStillWhereverItsScrolledTo() = runComposeUiTest {
        val ride = checkNotNull(ActivityDetailMosaicSamples.variants.getValue("photos").content.data)
        val activity =
            ride.activity.copy(record = ride.activity.record.copy(title = "Around the reservoir and home over the old pass road"))
        val page = ActivityDetailState(ContentStates.loaded(ride.copy(activity = activity)), eventSink = {})
        val chrome = WebChrome()
        setContent {
            AppPreview(platform = UiPlatform.Web) {
                CompositionLocalProvider(LocalWebChrome provides chrome) {
                    Box(Modifier.requiredSize(320.dp, 640.dp).testTag(WINDOW)) {
                        ActivityDetailUi(page)
                    }
                }
            }
        }
        val bar = runOnIdle { checkNotNull(chrome.page?.barState) }
        val full = bar.heightOffsetLimit
        mainClock.autoAdvance = false
        repeat(STEPS) { step ->
            onNodeWithTag(WINDOW).performMouseInput {
                moveTo(centerLeft + Offset(2f, 0f))
                scroll(STEP)
            }
            repeat(SETTLE_FRAMES) { mainClock.advanceTimeByFrame() }
            val frames =
                List(FRAMES) {
                    mainClock.advanceTimeByFrame()
                    bar.heightOffsetLimit to onAllNodesWithTag(SectionBarTags.BAR).fetchSemanticsNodes().size
                }
            assertEquals(1, frames.toSet().size, "the heading's height and the section bar, frame by frame after scroll $step: $frames")
        }
        onNodeWithTag(SectionBarTags.BAR).assertExists("the page scrolled past the header")
        assertEquals(full, bar.heightOffsetLimit, "the title isn't added to the heading")
    }

    /** The header names the page and the heading over it doesn't; its words stand on the shell's row, as the columns under it do. */
    @Test
    fun theHeaderAloneNamesTheRideOnTheShellsRow() = runComposeUiTest {
        val page = ActivityDetailSamples.variants.getValue("ownRide")
        setContent {
            AppPreview(platform = UiPlatform.Web, width = null) {
                CompositionLocalProvider(
                    LocalWebChrome provides WebChrome(),
                    LocalContentAlignment provides ContentAlignment.Start(32.dp),
                ) {
                    Box(Modifier.requiredSize(1600.dp, 900.dp).testTag(WINDOW)) { ActivityDetailUi(page) }
                }
            }
        }
        val title = checkNotNull(page.content.data).activity.record.title
        onAllNodesWithText(checkNotNull(title)).assertCountEquals(1)
        // The row starts (1600 - 1104) / 2 + 32 = 280dp in.
        val left = onNodeWithTag(WINDOW).getUnclippedBoundsInRoot().left + 280.dp
        val panel = onNodeWithTag(HeaderTags.FIGURES).getUnclippedBoundsInRoot()
        assertTrue(abs((panel.left - left).value) < 1.5f, "the figures start at the heading's edge ($left), was ${panel.left}")
    }

    /** From 600dp to 840dp too, where other web pages centre their column: the title over this one is the header's own. */
    @Test
    fun aMediumPageKeepsTheHeadingsMargins() = runComposeUiTest {
        setContent {
            AppPreview(platform = UiPlatform.Web, width = null) {
                CompositionLocalProvider(
                    LocalWebChrome provides WebChrome(),
                    LocalContentAlignment provides ContentAlignment.Start(32.dp),
                ) {
                    Box(Modifier.requiredSize(820.dp, 900.dp).testTag(WINDOW)) {
                        ActivityDetailUi(ActivityDetailSamples.variants.getValue("ownRide"))
                    }
                }
            }
        }
        val left = onNodeWithTag(WINDOW).getUnclippedBoundsInRoot().left + 32.dp
        val figures = onNodeWithTag(HeaderTags.FIGURES).getUnclippedBoundsInRoot()
        assertTrue(abs((figures.left - left).value) < 1.5f, "the figures start at the heading's edge ($left), was ${figures.left}")
    }

    private companion object {
        const val WINDOW = "window"
        const val STEPS = 420
        const val STEP = 0.4f
        const val SETTLE_FRAMES = 30
        const val FRAMES = 6
    }
}
