package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.profile.ClimbingPyramidSamples
import io.github.solcott.activitytracker.app.profile.ClimbingPyramidState
import io.github.solcott.activitytracker.app.profile.ClimbingPyramidUi

/** An athlete's pyramid of sends (climbing/route-ticks): chips, figures, the centred violet bars and the caption. */
@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ClimbingPyramidLoaded() {
    ScreenPreview { ClimbingPyramidUi(ClimbingPyramidSamples.all.loaded()) }
}

/** Its other states: loading, failed, no sends, refreshing, a tapped grade's routes, and a kind with several systems. */
@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClimbingPyramidStates(@PreviewParameter(ClimbingPyramidStates::class) state: ClimbingPyramidState) {
    ScreenPreview { ClimbingPyramidUi(state) }
}

class ClimbingPyramidStates : OtherSamples<ClimbingPyramidState>(ClimbingPyramidSamples.all)
