package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubInvitePeopleSamples
import io.github.solcott.activitytracker.app.club.ClubInvitePeopleState
import io.github.solcott.activitytracker.app.club.ClubInvitePeopleUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ClubInvitePeopleLoaded() {
    ScreenPreview { ClubInvitePeopleUi(ClubInvitePeopleSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubInvitePeopleStates(@PreviewParameter(ClubInvitePeopleStates::class) state: ClubInvitePeopleState) {
    ScreenPreview { ClubInvitePeopleUi(state) }
}

class ClubInvitePeopleStates : OtherSamples<ClubInvitePeopleState>(ClubInvitePeopleSamples.all)
