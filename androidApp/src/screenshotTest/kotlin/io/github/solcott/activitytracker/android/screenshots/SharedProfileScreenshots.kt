package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.profile.ProfileSamples
import io.github.solcott.activitytracker.app.profile.SharedProfileUi

/** A profile opened signed out (profile/signed-out-profile), at a phone's width and a desktop browser's, with its sign-in card. */
@PreviewTest
@Preview(name = "390x844", widthDp = 390, heightDp = 844, device = SCREENSHOT_DEVICE)
@Preview(name = "1440x900", widthDp = 1440, heightDp = 900, device = SCREENSHOT_DEVICE)
@Composable
private fun SharedProfileSignedOut() {
    ScreenPreview(isNavRoot = true) { SharedProfileUi(ProfileSamples.signedOut) }
}
