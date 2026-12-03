package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubSamples
import io.github.solcott.activitytracker.app.club.ClubState
import io.github.solcott.activitytracker.app.club.ClubUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ClubLoaded() {
    ScreenPreview { ClubUi(ClubSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubStates(@PreviewParameter(ClubStates::class) state: ClubState) {
    ScreenPreview { ClubUi(state) }
}

class ClubStates : OtherSamples<ClubState>(ClubSamples.all + ClubSamples.variants)
