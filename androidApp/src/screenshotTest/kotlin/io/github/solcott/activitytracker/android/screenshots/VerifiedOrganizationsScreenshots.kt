package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.settings.VerifiedOrganizationsSamples
import io.github.solcott.activitytracker.app.settings.VerifiedOrganizationsState
import io.github.solcott.activitytracker.app.settings.VerifiedOrganizationsUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun VerifiedOrganizationsLoaded() {
    ScreenPreview { VerifiedOrganizationsUi(VerifiedOrganizationsSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun VerifiedOrganizationsStates(@PreviewParameter(VerifiedOrganizationsStates::class) state: VerifiedOrganizationsState) {
    ScreenPreview { VerifiedOrganizationsUi(state) }
}

class VerifiedOrganizationsStates :
    OtherSamples<VerifiedOrganizationsState>(VerifiedOrganizationsSamples.all + VerifiedOrganizationsSamples.variants)
