package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.CreateClubSamples
import io.github.solcott.activitytracker.app.club.CreateClubState
import io.github.solcott.activitytracker.app.club.CreateClubUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun CreateClubFilled() {
    ScreenPreview { CreateClubUi(CreateClubSamples.filled) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun CreateClubStates(@PreviewParameter(CreateClubStates::class) state: CreateClubState) {
    ScreenPreview { CreateClubUi(state) }
}

class CreateClubStates : OtherSamples<CreateClubState>(CreateClubSamples.all)
