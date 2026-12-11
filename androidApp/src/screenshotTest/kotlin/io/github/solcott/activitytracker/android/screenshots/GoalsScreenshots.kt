package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.goals.GoalsSamples
import io.github.solcott.activitytracker.app.goals.GoalsState
import io.github.solcott.activitytracker.app.goals.GoalsUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun GoalsLoaded() {
    ScreenPreview { GoalsUi(GoalsSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun GoalsStates(@PreviewParameter(GoalsStates::class) state: GoalsState) {
    ScreenPreview { GoalsUi(state) }
}

class GoalsStates : OtherSamples<GoalsState>(GoalsSamples.all + GoalsSamples.variants)
