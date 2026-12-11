package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.profile.ProfileSamples
import io.github.solcott.activitytracker.app.profile.ProfileState
import io.github.solcott.activitytracker.app.profile.ProfileUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ProfileLoaded() {
    ScreenPreview { ProfileUi(ProfileSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ProfileStates(@PreviewParameter(ProfileStates::class) state: ProfileState) {
    ScreenPreview { ProfileUi(state) }
}

class ProfileStates : OtherSamples<ProfileState>(ProfileSamples.all)

/** The header's details: everything a viewer may see, a mutual who follows back, and the athlete's own profile with its marks. */
@PreviewTest
@PreviewPhoneSize
@Composable
private fun ProfileDetails(@PreviewParameter(ProfileDetailVariants::class) state: ProfileState) {
    ScreenPreview { ProfileUi(state) }
}

class ProfileDetailVariants :
    OtherSamples<ProfileState>(
        ProfileSamples.variants.filterKeys { it in setOf("details", "followsYou", "ownDetails", "ownApproving", "goals", "ownGoals") },
    )

/** The athlete's own list holding workouts other apps shared (feed/formy-adoption): the Bring in all banner, a tall phone to reach it. */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_600, device = SCREENSHOT_DEVICE)
@Composable
private fun ProfileOwnShared() {
    ScreenPreview { ProfileUi(ProfileSamples.variants.getValue("ownShared")) }
}
