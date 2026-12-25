package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.test.Test
import kotlin.test.assertEquals

/** The activity page's heading in the web shell, whose title the logbook panel shows instead (ui/web-shell, ui/card-pages). */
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
        onNodeWithTag(SectionBarTags.BAR).assertExists("the page scrolled past the panel's title")
        assertEquals(full, bar.heightOffsetLimit, "the title isn't added to the heading")
    }

    private companion object {
        const val WINDOW = "window"
        const val STEPS = 180
        const val STEP = 0.4f
        const val SETTLE_FRAMES = 30
        const val FRAMES = 6
    }
}
