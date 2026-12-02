package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubInvitesSamples
import io.github.solcott.activitytracker.app.club.ClubInvitesState
import io.github.solcott.activitytracker.app.club.ClubInvitesUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ClubInvitesLoaded() {
    ScreenPreview { ClubInvitesUi(ClubInvitesSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubInvitesStates(@PreviewParameter(ClubInvitesStates::class) state: ClubInvitesState) {
    ScreenPreview { ClubInvitesUi(state) }
}

class ClubInvitesStates : OtherSamples<ClubInvitesState>(ClubInvitesSamples.all + ("answerFailed" to ClubInvitesSamples.answerFailed))
