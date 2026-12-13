package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.site.CragRoutesSamples
import io.github.solcott.activitytracker.app.site.CragRoutesState
import io.github.solcott.activitytracker.app.site.CragRoutesUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun CragRoutesLoaded() {
    ScreenPreview { CragRoutesUi(CragRoutesSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun CragRoutesStates(@PreviewParameter(CragRoutesStates::class) state: CragRoutesState) {
    ScreenPreview { CragRoutesUi(state) }
}

class CragRoutesStates : OtherSamples<CragRoutesState>(CragRoutesSamples.all)

/** Sport chosen, and a search finding Breakfast Burrito. */
@PreviewTest
@PreviewPhoneSize
@Composable
private fun CragRoutesVariants(@PreviewParameter(CragRoutesVariantStates::class) state: CragRoutesState) {
    ScreenPreview { CragRoutesUi(state) }
}

class CragRoutesVariantStates : OtherSamples<CragRoutesState>(CragRoutesSamples.variants)
