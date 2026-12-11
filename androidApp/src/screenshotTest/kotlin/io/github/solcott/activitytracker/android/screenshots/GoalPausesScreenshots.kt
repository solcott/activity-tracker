package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.goals.GoalPausesSamples
import io.github.solcott.activitytracker.app.goals.GoalPausesState
import io.github.solcott.activitytracker.app.goals.GoalPausesUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun GoalPausesLoaded() {
    ScreenPreview { GoalPausesUi(GoalPausesSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun GoalPausesStates(@PreviewParameter(GoalPausesStates::class) state: GoalPausesState) {
    ScreenPreview { GoalPausesUi(state) }
}

class GoalPausesStates : OtherSamples<GoalPausesState>(GoalPausesSamples.all + GoalPausesSamples.variants)
