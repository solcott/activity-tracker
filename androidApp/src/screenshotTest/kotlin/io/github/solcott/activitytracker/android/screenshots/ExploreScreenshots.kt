package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.explore.ExploreSamples
import io.github.solcott.activitytracker.app.explore.ExploreState
import io.github.solcott.activitytracker.app.explore.ExploreUi

/** Explore's map with its search, chips and list over it: a sheet up to Medium, a panel from Expanded (places/explore). */
@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ExploreLoaded() {
    ScreenPreview { ExploreUi(ExploreSamples.all.loaded()) }
}

/** A dive site chosen: its card in the sheet's place, or in the map's corner beside the panel. */
@PreviewTest
@PreviewScreenSizes
@Composable
private fun ExploreChosen() {
    ScreenPreview { ExploreUi(ExploreSamples.selectedSite) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ExploreStates(@PreviewParameter(ExploreStates::class) state: ExploreState) {
    ScreenPreview { ExploreUi(state) }
}

class ExploreStates : OtherSamples<ExploreState>(ExploreSamples.variants - "selectedSite" - "amenityPinned")
