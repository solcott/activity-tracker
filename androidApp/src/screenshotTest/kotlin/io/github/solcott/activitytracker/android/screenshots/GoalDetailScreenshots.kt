package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.goals.GoalDetailSamples
import io.github.solcott.activitytracker.app.goals.GoalDetailState
import io.github.solcott.activitytracker.app.goals.GoalDetailUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun GoalDetailLoaded() {
    ScreenPreview { GoalDetailUi(GoalDetailSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun GoalDetailStates(@PreviewParameter(GoalDetailStates::class) state: GoalDetailState) {
    ScreenPreview { GoalDetailUi(state) }
}

class GoalDetailStates : OtherSamples<GoalDetailState>(GoalDetailSamples.all + GoalDetailSamples.variants)
