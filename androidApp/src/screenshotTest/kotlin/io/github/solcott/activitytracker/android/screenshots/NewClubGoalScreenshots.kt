package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.goals.NewClubGoalSamples
import io.github.solcott.activitytracker.app.goals.NewClubGoalState
import io.github.solcott.activitytracker.app.goals.NewClubGoalUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun NewClubGoalLoaded() {
    ScreenPreview { NewClubGoalUi(NewClubGoalSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun NewClubGoalStates(@PreviewParameter(NewClubGoalStates::class) state: NewClubGoalState) {
    ScreenPreview { NewClubGoalUi(state) }
}

class NewClubGoalStates : OtherSamples<NewClubGoalState>(NewClubGoalSamples.all + NewClubGoalSamples.variants)
