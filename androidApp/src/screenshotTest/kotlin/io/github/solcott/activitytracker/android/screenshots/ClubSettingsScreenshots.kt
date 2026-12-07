package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubSettingsSamples
import io.github.solcott.activitytracker.app.club.ClubSettingsState
import io.github.solcott.activitytracker.app.club.ClubSettingsUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ClubSettingsLoaded() {
    ScreenPreview { ClubSettingsUi(ClubSettingsSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubSettingsStates(@PreviewParameter(ClubSettingsStates::class) state: ClubSettingsState) {
    ScreenPreview { ClubSettingsUi(state) }
}

class ClubSettingsStates :
    OtherSamples<ClubSettingsState>(ClubSettingsSamples.all + ClubSettingsSamples.variants.filterKeys { !it.startsWith(STEWARDSHIP) })

/** Stewardship in each state (clubs/trail-stewards), on a window tall enough to reach it below the club's other settings. */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 2000, device = SCREENSHOT_DEVICE)
@Composable
private fun ClubStewardshipStates(@PreviewParameter(ClubStewardshipStates::class) state: ClubSettingsState) {
    ScreenPreview { ClubSettingsUi(state) }
}

class ClubStewardshipStates : OtherSamples<ClubSettingsState>(ClubSettingsSamples.variants.filterKeys { it.startsWith(STEWARDSHIP) })

private const val STEWARDSHIP = "stewardship-"
