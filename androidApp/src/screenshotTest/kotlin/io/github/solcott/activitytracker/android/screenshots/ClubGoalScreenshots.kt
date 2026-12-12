package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.goals.ClubGoalSamples
import io.github.solcott.activitytracker.app.goals.ClubGoalState
import io.github.solcott.activitytracker.app.goals.ClubGoalUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ClubGoalLoaded() {
    ScreenPreview { ClubGoalUi(ClubGoalSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubGoalStates(@PreviewParameter(ClubGoalStates::class) state: ClubGoalState) {
    ScreenPreview { ClubGoalUi(state) }
}

class ClubGoalStates : OtherSamples<ClubGoalState>(ClubGoalSamples.all + ClubGoalSamples.variants)
