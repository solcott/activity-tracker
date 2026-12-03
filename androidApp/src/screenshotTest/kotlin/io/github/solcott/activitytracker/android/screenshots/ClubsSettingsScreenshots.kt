package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.settings.ClubsSettingsSamples
import io.github.solcott.activitytracker.app.settings.ClubsSettingsState
import io.github.solcott.activitytracker.app.settings.ClubsSettingsUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ClubsSettingsLoaded() {
    ScreenPreview { ClubsSettingsUi(ClubsSettingsSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubsSettingsStates(@PreviewParameter(ClubsSettingsStates::class) state: ClubsSettingsState) {
    ScreenPreview { ClubsSettingsUi(state) }
}

class ClubsSettingsStates : OtherSamples<ClubsSettingsState>(ClubsSettingsSamples.all + ClubsSettingsSamples.variants)
