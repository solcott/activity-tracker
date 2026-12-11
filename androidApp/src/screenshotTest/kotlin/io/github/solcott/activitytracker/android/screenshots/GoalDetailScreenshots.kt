package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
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

/** A goal's page down to Say when it's met, switched on (goals/goal-met-marks). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_300, device = SCREENSHOT_DEVICE)
@Composable
private fun GoalDetailSayWhenMet() {
    ScreenPreview { GoalDetailUi(GoalDetailSamples.variants.getValue("sayWhenMet")) }
}
