package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubsHomeSamples
import io.github.solcott.activitytracker.app.club.ClubsHomeState
import io.github.solcott.activitytracker.app.club.ClubsHomeUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ClubsHomeLoaded() {
    ScreenPreview(isNavRoot = true) { ClubsHomeUi(ClubsHomeSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubsHomeStates(@PreviewParameter(ClubsHomeStates::class) state: ClubsHomeState) {
    ScreenPreview(isNavRoot = true) { ClubsHomeUi(state) }
}

class ClubsHomeStates : OtherSamples<ClubsHomeState>(ClubsHomeSamples.all + ClubsHomeSamples.variants)
