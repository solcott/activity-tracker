package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.site.SiteBrowseSamples
import io.github.solcott.activitytracker.app.site.SiteBrowseState
import io.github.solcott.activitytracker.app.site.SiteBrowseUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun DiveSiteBrowseLoaded() {
    ScreenPreview { SiteBrowseUi(SiteBrowseSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun DiveSiteBrowseStates(@PreviewParameter(DiveSiteBrowseStates::class) state: SiteBrowseState) {
    ScreenPreview { SiteBrowseUi(state) }
}

class DiveSiteBrowseStates : OtherSamples<SiteBrowseState>(SiteBrowseSamples.variants)
