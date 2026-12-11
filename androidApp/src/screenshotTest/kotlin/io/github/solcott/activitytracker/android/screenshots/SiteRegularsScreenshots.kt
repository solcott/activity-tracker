package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.site.SiteRegularsSamples
import io.github.solcott.activitytracker.app.site.SiteRegularsState
import io.github.solcott.activitytracker.app.site.SiteRegularsUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun DiveSiteRegularsLoaded() {
    ScreenPreview { SiteRegularsUi(SiteRegularsSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun DiveSiteRegularsStates(@PreviewParameter(DiveSiteRegularsStates::class) state: SiteRegularsState) {
    ScreenPreview { SiteRegularsUi(state) }
}

class DiveSiteRegularsStates : OtherSamples<SiteRegularsState>(SiteRegularsSamples.all)

@PreviewTest
@PreviewPhoneSize
@Composable
private fun DiveSiteRegularsVariants(@PreviewParameter(DiveSiteRegularsVariants::class) state: SiteRegularsState) {
    ScreenPreview { SiteRegularsUi(state) }
}

class DiveSiteRegularsVariants : OtherSamples<SiteRegularsState>(SiteRegularsSamples.variants)
