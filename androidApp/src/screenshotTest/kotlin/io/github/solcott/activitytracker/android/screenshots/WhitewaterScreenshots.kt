package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.explore.ExploreSamples
import io.github.solcott.activitytracker.app.explore.ExploreState
import io.github.solcott.activitytracker.app.explore.ExploreUi
import io.github.solcott.activitytracker.app.segment.PathSamples
import io.github.solcott.activitytracker.app.segment.PathState
import io.github.solcott.activitytracker.app.segment.PathUi
import io.github.solcott.activitytracker.app.segment.SegmentSamples
import io.github.solcott.activitytracker.app.segment.SegmentUi
import io.github.solcott.activitytracker.app.ui.PlaceSignView
import io.github.solcott.activitytracker.data.units.UnitSystem

/*
 * Whitewater sections (segments/whitewater-sections), in US units as Westwater Canyon's samples are written: the section's page in each of
 * its flow states, a river segment's page and Explore's section rows, rapid marks and chosen rapid, on a tall phone and an expanded window,
 * light and dark.
 */

/** Westwater Canyon's page in each state: runnable and rising, low, stale, no range, no gauge, closed, and Skull open. */
@PreviewTest
@PreviewAmenityPageSizes
@Composable
private fun Section(@PreviewParameter(SectionStates::class) state: PathState) {
    ScreenPreview(units = UnitSystem.Imperial) { PathUi(state) }
}

class SectionStates : OtherSamples<PathState>(PathSamples.variants.filterKeys { it in PathSamples.riverKeys })

/** A segment of the canyon: its Rapids card after the profile, then Along the way with the portage. */
@PreviewTest
@PreviewAmenityPageSizes
@Composable
private fun RiverSegment() {
    ScreenPreview(units = UnitSystem.Imperial) { SegmentUi(SegmentSamples.riverSegment) }
}

/**
 * Explore under Paddle: the section's row and its card, then zoomed in on the canyon with Skull's "IV" and the portage, then Skull chosen.
 */
@PreviewTest
@PreviewAmenityPageSizes
@Composable
private fun ExploreSections(@PreviewParameter(ExploreSectionStates::class) state: ExploreState) {
    ScreenPreview(units = UnitSystem.Imperial) { ExploreUi(state) }
}

class ExploreSectionStates : OtherSamples<ExploreState>(ExploreSamples.riverVariants)

/** The water sign's river form: Westwater Canyon's class tile and figures, and the same section closed, light and dark. */
@PreviewTest
@Preview(name = "light", widthDp = 400, heightDp = 420, device = SCREENSHOT_DEVICE)
@Preview(name = "light-large-text", widthDp = 400, heightDp = 420, fontScale = 1.5f, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 420, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "dark-large-text", widthDp = 400, heightDp = 420, uiMode = UI_MODE_NIGHT_YES, fontScale = 1.5f, device = SCREENSHOT_DEVICE)
@Composable
private fun RiverSigns() {
    ComponentPreview {
        PathSamples.section.sign(UnitSystem.Imperial)?.let { PlaceSignView(it) }
        PathSamples.sectionClosed.sign(UnitSystem.Imperial)?.let { PlaceSignView(it) }
    }
}
