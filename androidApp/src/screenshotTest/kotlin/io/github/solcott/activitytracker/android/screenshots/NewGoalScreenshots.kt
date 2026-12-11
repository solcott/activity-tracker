package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.goals.NewGoalSamples
import io.github.solcott.activitytracker.app.goals.NewGoalState
import io.github.solcott.activitytracker.app.goals.NewGoalUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun NewGoalLoaded() {
    ScreenPreview { NewGoalUi(NewGoalSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun NewGoalStates(@PreviewParameter(NewGoalStates::class) state: NewGoalState) {
    ScreenPreview { NewGoalUi(state) }
}

class NewGoalStates : OtherSamples<NewGoalState>(NewGoalSamples.all + NewGoalSamples.variants)

/** The whole form, down to Say when it's met switched on (goals/goal-met-marks). */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Composable
private fun NewGoalSayWhenMet() {
    ScreenPreview { NewGoalUi(NewGoalSamples.variants.getValue("sayWhenMet")) }
}
