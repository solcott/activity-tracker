package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.settings.OrganizationSettingsSamples
import io.github.solcott.activitytracker.app.settings.OrganizationSettingsState
import io.github.solcott.activitytracker.app.settings.OrganizationSettingsUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun OrganizationSettingsLoaded() {
    ScreenPreview { OrganizationSettingsUi(OrganizationSettingsSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun OrganizationSettingsStates(@PreviewParameter(OrganizationSettingsStates::class) state: OrganizationSettingsState) {
    ScreenPreview { OrganizationSettingsUi(state) }
}

class OrganizationSettingsStates :
    OtherSamples<OrganizationSettingsState>(OrganizationSettingsSamples.all + OrganizationSettingsSamples.variants - VERIFIES)

/** A league's Verified organizations row (clubs/delegated-verification), on a window tall enough to reach it below the declaration. */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1400, device = SCREENSHOT_DEVICE)
@Composable
private fun OrganizationSettingsVerifies() {
    ScreenPreview { OrganizationSettingsUi(OrganizationSettingsSamples.variants.getValue(VERIFIES)) }
}

private const val VERIFIES = "verifies"
