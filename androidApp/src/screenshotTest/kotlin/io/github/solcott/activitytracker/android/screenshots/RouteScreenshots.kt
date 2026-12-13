package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.site.RouteLayout
import io.github.solcott.activitytracker.app.site.RouteSamples
import io.github.solcott.activitytracker.app.site.RouteState
import io.github.solcott.activitytracker.app.site.RouteUi
import io.github.solcott.activitytracker.app.ui.MapSheetDetent

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun RouteLoaded() {
    ScreenPreview { RouteUi(RouteSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun RouteStates(@PreviewParameter(RouteStates::class) state: RouteState) {
    ScreenPreview { RouteUi(state) }
}

class RouteStates : OtherSamples<RouteState>(RouteSamples.all)

/** The sheet up: the Grade card, then the Ascents with Alice's pinned in the "you" tint (climbing/route-ticks). */
@PreviewTest
@PreviewTallPhoneSize
@PreviewScreenVariants
@Composable
private fun RouteAscents() {
    ScreenPreview { RouteLayout(RouteSamples.loaded, sheet = MapSheetDetent.Full) }
}

/** A proposed route, one without a consensus ("Given 5.10d"), a boulder problem and one with no ascents, the sheet up. */
@PreviewTest
@PreviewTallPhoneSize
@Composable
private fun RouteVariants(@PreviewParameter(RouteVariantStates::class) state: RouteState) {
    ScreenPreview { RouteLayout(state, sheet = MapSheetDetent.Full) }
}

class RouteVariantStates : OtherSamples<RouteState>(RouteSamples.variants)
