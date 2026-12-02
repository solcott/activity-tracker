package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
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

class ClubSettingsStates : OtherSamples<ClubSettingsState>(ClubSettingsSamples.all + ClubSettingsSamples.variants)
