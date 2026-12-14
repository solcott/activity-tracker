package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.site.CreateRouteSamples
import io.github.solcott.activitytracker.app.site.CreateRouteState
import io.github.solcott.activitytracker.app.site.CreateRouteUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun CreateRouteLoaded() {
    ScreenPreview { CreateRouteUi(CreateRouteSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun CreateRouteStates(@PreviewParameter(CreateRouteStates::class) state: CreateRouteState) {
    ScreenPreview { CreateRouteUi(state) }
}

class CreateRouteStates : OtherSamples<CreateRouteState>(CreateRouteSamples.all)

/** The name of a route already at the crag: it's offered with Tick this instead, and Publish is unavailable (climbing/route-records). */
@PreviewTest
@PreviewTallPhoneSize
@PreviewScreenVariants
@Composable
private fun CreateRouteDuplicate() {
    ScreenPreview { CreateRouteUi(CreateRouteSamples.duplicate) }
}
