package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.site.SiteSamples
import io.github.solcott.activitytracker.app.site.SiteState
import io.github.solcott.activitytracker.app.site.SiteUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun DiveSiteLoaded() {
    ScreenPreview { SiteUi(SiteSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun DiveSiteStates(@PreviewParameter(DiveSiteStates::class) state: SiteState) {
    ScreenPreview { SiteUi(state) }
}

class DiveSiteStates : OtherSamples<SiteState>(SiteSamples.all)

/** Each strip open, a viewer with no dives, no conditions, and a proposed and a duplicate site with About open (DESIGN.md "Place page"). */
@PreviewTest
@PreviewTallPhoneSize
@Composable
private fun DiveSiteStrips(@PreviewParameter(DiveSiteStripStates::class) state: SiteState) {
    ScreenPreview { SiteUi(state) }
}

class DiveSiteStripStates :
    OtherSamples<SiteState>(SiteSamples.variants.filterKeys { it !in setOf("renamed", "votingUnavailable", "duplicate") })
