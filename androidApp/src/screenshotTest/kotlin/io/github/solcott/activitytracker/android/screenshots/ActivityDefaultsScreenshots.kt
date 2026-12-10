package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.settings.ActivityDefaultsSamples
import io.github.solcott.activitytracker.app.settings.ActivityDefaultsState
import io.github.solcott.activitytracker.app.settings.ActivityDefaultsUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ActivityDefaultsLoaded() {
    ScreenPreview { ActivityDefaultsUi(ActivityDefaultsSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ActivityDefaultsStates(@PreviewParameter(ActivityDefaultsStates::class) state: ActivityDefaultsState) {
    ScreenPreview { ActivityDefaultsUi(state) }
}

class ActivityDefaultsStates : OtherSamples<ActivityDefaultsState>(ActivityDefaultsSamples.all.filterKeys { it !in SHARING })

/** The share switch on, and a grant from before it (feed/formy-mirror), tall enough to reach the Other apps card at the form's end. */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 2000, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDefaultsSharing(@PreviewParameter(ActivityDefaultsSharingStates::class) state: ActivityDefaultsState) {
    ScreenPreview { ActivityDefaultsUi(state) }
}

class ActivityDefaultsSharingStates : OtherSamples<ActivityDefaultsState>(ActivityDefaultsSamples.all.filterKeys { it in SHARING })

private val SHARING = setOf("sharing", "sharingSignInAgain", "followDeletesOff", "bringInAll")
