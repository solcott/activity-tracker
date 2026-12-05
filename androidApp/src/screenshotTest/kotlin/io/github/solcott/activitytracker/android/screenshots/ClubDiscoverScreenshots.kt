package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubDiscoverSamples
import io.github.solcott.activitytracker.app.club.ClubDiscoverState
import io.github.solcott.activitytracker.app.club.ClubDiscoverUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ClubDiscoverLoaded() {
    ScreenPreview { ClubDiscoverUi(ClubDiscoverSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubDiscoverStates(@PreviewParameter(ClubDiscoverStates::class) state: ClubDiscoverState) {
    ScreenPreview { ClubDiscoverUi(state) }
}

class ClubDiscoverStates : OtherSamples<ClubDiscoverState>(ClubDiscoverSamples.all + ClubDiscoverSamples.variants)
